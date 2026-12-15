package com.example.voicetorch.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.voicetorch.MainActivity
import com.example.voicetorch.core.FlashlightController
import com.example.voicetorch.core.TorchStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TorchTimerService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var torchController: FlashlightController
    private var timerJob: Job? = null
    private var sosJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        torchController = FlashlightController(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val durationSec = intent.getLongExtra(EXTRA_DURATION_SEC, 0L)
                val level = intent.getIntExtra(
                    EXTRA_BRIGHTNESS,
                    TorchStateHolder.state.value.brightnessLevel
                )
                startTorch(durationSec, level)
            }

            ACTION_EXTEND -> {
                val addSec = intent.getLongExtra(EXTRA_DURATION_SEC, 300L)
                val currentRemain = TorchStateHolder.state.value.remainingSeconds
                val newDuration = if (TorchStateHolder.state.value.isTorchOn && currentRemain > 0) {
                    currentRemain + addSec
                } else {
                    addSec
                }
                startTorch(newDuration, TorchStateHolder.state.value.brightnessLevel)
            }

            ACTION_SET_BRIGHTNESS -> {
                val level = intent.getIntExtra(EXTRA_BRIGHTNESS, torchController.maxStrengthLevel)
                    .coerceIn(1, torchController.maxStrengthLevel)
                TorchStateHolder.update { it.copy(brightnessLevel = level) }
                if (TorchStateHolder.state.value.isTorchOn && !TorchStateHolder.state.value.isSosActive) {
                    torchController.setTorch(true, level)
                }
            }

            ACTION_SOS -> startSosMode()

            ACTION_STOP -> stopTorchAndSelf()
        }
        return START_NOT_STICKY
    }

    private fun startTorch(durationSec: Long, level: Int) {
        sosJob?.cancel()
        timerJob?.cancel()
        cancelBackupAlarm()

        val safeLevel = level.coerceIn(1, torchController.maxStrengthLevel)
        val ok = torchController.setTorch(true, safeLevel)
        if (!ok) {
            TorchStateHolder.update { it.copy(statusMessage = "无法打开闪光灯，可能正被相机占用") }
            return
        }

        acquireWakeLock(durationSec)

        val initText = if (durationSec > 0) {
            "将在 ${formatTime(durationSec)} 后自动关闭"
        } else {
            "手电筒常亮中"
        }

        promoteToForeground(initText)

        TorchStateHolder.update {
            it.copy(
                isTorchOn = true,
                isSosActive = false,
                brightnessLevel = safeLevel,
                totalSeconds = durationSec,
                remainingSeconds = durationSec,
                statusMessage = initText
            )
        }

        if (durationSec > 0) {
            scheduleBackupAlarm(durationSec)
            timerJob = serviceScope.launch {
                var remain = durationSec
                while (remain > 0 && isActive) {
                    val label = "将在 ${formatTime(remain)} 后自动关闭"
                    TorchStateHolder.update {
                        it.copy(remainingSeconds = remain, statusMessage = label)
                    }
                    updateNotification(label)
                    delay(1000L)
                    remain--
                }
                stopTorchAndSelf("定时已到，手电筒已自动关闭")
            }
        }
    }

    private fun startSosMode() {
        timerJob?.cancel()
        sosJob?.cancel()
        cancelBackupAlarm()
        acquireWakeLock(0L)
        promoteToForeground("SOS 求救闪烁中")

        TorchStateHolder.update {
            it.copy(
                isTorchOn = true,
                isSosActive = true,
                remainingSeconds = 0L,
                totalSeconds = 0L,
                statusMessage = "SOS 闪烁模式运行中"
            )
        }

        // SOS 摩尔斯电码：... --- ...
        val pattern = longArrayOf(
            200, 200, 200, 200, 200, 400,
            600, 200, 600, 200, 600, 400,
            200, 200, 200, 200, 200, 1200
        )

        sosJob = serviceScope.launch {
            while (isActive) {
                for (i in pattern.indices) {
                    if (!isActive) break
                    val on = (i % 2 == 0)
                    torchController.setTorch(on, torchController.maxStrengthLevel)
                    delay(pattern[i])
                }
            }
        }
    }

    private fun stopTorchAndSelf(message: String = "手电筒已关闭") {
        timerJob?.cancel()
        sosJob?.cancel()
        cancelBackupAlarm()
        releaseWakeLock()
        torchController.setTorch(false)

        TorchStateHolder.update {
            it.copy(
                isTorchOn = false,
                isSosActive = false,
                remainingSeconds = 0L,
                totalSeconds = 0L,
                statusMessage = message
            )
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun promoteToForeground(text: String) {
        val notification = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun scheduleBackupAlarm(durationSec: Long) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + durationSec * 1000L + 1500L
        val pi = alarmPendingIntent()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    private fun cancelBackupAlarm() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(alarmPendingIntent())
    }

    private fun alarmPendingIntent(): PendingIntent {
        val intent = Intent(this, TorchAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            this, 2001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun acquireWakeLock(durationSec: Long) {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VoiceTorch::TimerWakeLock").apply {
            if (durationSec > 0) {
                acquire((durationSec + 10) * 1000L)
            } else {
                acquire(60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "手电筒定时控制",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "显示手电筒运行状态与倒计时"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val openPi = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TorchTimerService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val extendIntent = Intent(this, TorchTimerService::class.java).apply {
            action = ACTION_EXTEND
            putExtra(EXTRA_DURATION_SEC, 300L)
        }
        val extendPi = PendingIntent.getService(
            this, 2, extendIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("声光定 · 手电筒运行中")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(openPi)
            .addAction(0, "+5分钟", extendPi)
            .addAction(0, "立即关闭", stopPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text))
    }

    private fun formatTime(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) String.format("%02d:%02d:%02d", h, m, s)
        else String.format("%02d:%02d", m, s)
    }

    override fun onDestroy() {
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "voicetorch_timer_channel"
        const val NOTIF_ID = 1001
        const val ACTION_START = "com.example.voicetorch.ACTION_START"
        const val ACTION_STOP = "com.example.voicetorch.ACTION_STOP"
        const val ACTION_EXTEND = "com.example.voicetorch.ACTION_EXTEND"
        const val ACTION_SET_BRIGHTNESS = "com.example.voicetorch.ACTION_SET_BRIGHTNESS"
        const val ACTION_SOS = "com.example.voicetorch.ACTION_SOS"
        const val EXTRA_DURATION_SEC = "extra_duration_sec"
        const val EXTRA_BRIGHTNESS = "extra_brightness"
    }
}
