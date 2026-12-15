package com.example.voicetorch

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.example.voicetorch.core.FlashlightController
import com.example.voicetorch.core.TorchStateHolder
import com.example.voicetorch.service.TorchTimerService
import com.example.voicetorch.ui.MainScreen
import com.example.voicetorch.ui.theme.VoiceTorchTheme
import com.example.voicetorch.voice.TorchCommand
import com.example.voicetorch.voice.VoiceRecognizerHelper

class MainActivity : ComponentActivity() {

    private lateinit var voiceHelper: VoiceRecognizerHelper
    private var pendingStartVoice = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true
        if (micGranted && pendingStartVoice) {
            pendingStartVoice = false
            voiceHelper.startListening()
        } else if (!micGranted && pendingStartVoice) {
            pendingStartVoice = false
            TorchStateHolder.update { it.copy(statusMessage = "需要麦克风权限才能使用语音控制") }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 初始化检测硬件最大亮度档位
        FlashlightController(this)

        voiceHelper = VoiceRecognizerHelper(this) { _, command ->
            handleVoiceCommand(command)
        }

        requestStartupPermissions()

        setContent {
            VoiceTorchTheme {
                val uiState by TorchStateHolder.state.collectAsState()
                MainScreen(
                    state = uiState,
                    onToggleTorch = {
                        if (uiState.isTorchOn) {
                            sendServiceAction(TorchTimerService.ACTION_STOP)
                        } else {
                            startTorch(0L)
                        }
                    },
                    onStartPreset = { sec -> startTorch(sec) },
                    onStartSos = { sendServiceAction(TorchTimerService.ACTION_SOS) },
                    onBrightnessChange = { level ->
                        val intent = Intent(this, TorchTimerService::class.java).apply {
                            action = TorchTimerService.ACTION_SET_BRIGHTNESS
                            putExtra(TorchTimerService.EXTRA_BRIGHTNESS, level)
                        }
                        startService(intent)
                    },
                    onVoiceButtonClick = {
                        if (uiState.isListening) {
                            voiceHelper.stopListening()
                        } else {
                            ensureMicAndListen()
                        }
                    },
                    onOpenHyperOsSettings = { openAppSettingsForHyperOs() }
                )
            }
        }
    }

    private fun handleVoiceCommand(command: TorchCommand) {
        val state = TorchStateHolder.state.value
        when (command) {
            is TorchCommand.TurnOn -> startTorch(command.durationSeconds ?: 0L)
            is TorchCommand.TurnOff -> {
                if (command.delaySeconds > 0L) {
                    startTorch(command.delaySeconds)
                } else {
                    sendServiceAction(TorchTimerService.ACTION_STOP)
                }
            }
            is TorchCommand.Extend -> {
                val intent = Intent(this, TorchTimerService::class.java).apply {
                    action = TorchTimerService.ACTION_EXTEND
                    putExtra(TorchTimerService.EXTRA_DURATION_SEC, command.addSeconds)
                }
                startForegroundService(intent)
            }
            is TorchCommand.SetBrightness -> {
                val max = state.maxBrightnessLevel
                val target = when {
                    command.ratio != null -> (max * command.ratio).toInt().coerceIn(1, max)
                    else -> (state.brightnessLevel + command.delta).coerceIn(1, max)
                }
                val intent = Intent(this, TorchTimerService::class.java).apply {
                    action = TorchTimerService.ACTION_SET_BRIGHTNESS
                    putExtra(TorchTimerService.EXTRA_BRIGHTNESS, target)
                }
                startService(intent)
                TorchStateHolder.update { it.copy(statusMessage = "已将亮度调整为 $target/$max") }
            }
            TorchCommand.StartSos -> sendServiceAction(TorchTimerService.ACTION_SOS)
            is TorchCommand.Unknown -> {
                TorchStateHolder.update {
                    it.copy(statusMessage = "未识别为手电筒指令，可说“开灯5分钟”或“关灯”")
                }
            }
        }
    }

    private fun startTorch(durationSec: Long) {
        val intent = Intent(this, TorchTimerService::class.java).apply {
            action = TorchTimerService.ACTION_START
            putExtra(TorchTimerService.EXTRA_DURATION_SEC, durationSec)
            putExtra(TorchTimerService.EXTRA_BRIGHTNESS, TorchStateHolder.state.value.brightnessLevel)
        }
        startForegroundService(intent)
    }

    private fun sendServiceAction(actionName: String) {
        val intent = Intent(this, TorchTimerService::class.java).apply {
            action = actionName
        }
        if (actionName == TorchTimerService.ACTION_STOP) {
            startService(intent)
        } else {
            startForegroundService(intent)
        }
    }

    private fun ensureMicAndListen() {
        val hasMic = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            voiceHelper.startListening()
        } else {
            pendingStartVoice = true
            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
        }
    }

    private fun requestStartupPermissions() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun openAppSettingsForHyperOs() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }

    override fun onDestroy() {
        voiceHelper.stopListening()
        super.onDestroy()
    }
}
