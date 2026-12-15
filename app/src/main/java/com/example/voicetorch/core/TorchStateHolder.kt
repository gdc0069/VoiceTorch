package com.example.voicetorch.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TorchUiState(
    val isTorchOn: Boolean = false,
    val isSosActive: Boolean = false,
    val remainingSeconds: Long = 0L,
    val totalSeconds: Long = 0L,
    val brightnessLevel: Int = 1,
    val maxBrightnessLevel: Int = 1,
    val isListening: Boolean = false,
    val lastVoiceText: String = "",
    val statusMessage: String = "点击语音按钮，说出“打开手电筒5分钟”"
)

object TorchStateHolder {
    private val _state = MutableStateFlow(TorchUiState())
    val state: StateFlow<TorchUiState> = _state.asStateFlow()

    fun update(transform: (TorchUiState) -> TorchUiState) {
        _state.update(transform)
    }
}
