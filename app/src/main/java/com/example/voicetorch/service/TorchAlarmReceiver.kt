package com.example.voicetorch.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class TorchAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val stopIntent = Intent(context, TorchTimerService::class.java).apply {
            action = TorchTimerService.ACTION_STOP
        }
        context.startService(stopIntent)
    }
}
