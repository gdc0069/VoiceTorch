package com.example.voicetorch.core

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build

class FlashlightController(context: Context) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var backCameraId: String? = null

    var maxStrengthLevel: Int = 1
        private set

    init {
        backCameraId = try {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                if (hasFlash && isBack && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    maxStrengthLevel = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                }
                hasFlash && isBack
            }
        } catch (_: Exception) {
            null
        }

        TorchStateHolder.update {
            it.copy(
                maxBrightnessLevel = maxStrengthLevel,
                brightnessLevel = maxStrengthLevel
            )
        }
    }

    fun setTorch(enable: Boolean, level: Int = maxStrengthLevel): Boolean {
        val id = backCameraId ?: return false
        return try {
            if (!enable) {
                cameraManager.setTorchMode(id, false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxStrengthLevel > 1) {
                val safeLevel = level.coerceIn(1, maxStrengthLevel)
                cameraManager.turnOnTorchWithStrengthLevel(id, safeLevel)
            } else {
                cameraManager.setTorchMode(id, true)
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
