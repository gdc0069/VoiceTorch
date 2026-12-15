package com.example.voicetorch.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.voicetorch.core.TorchStateHolder

class VoiceRecognizerHelper(
    private val context: Context,
    private val onCommandRecognized: (rawText: String, command: TorchCommand) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            TorchStateHolder.update {
                it.copy(
                    isListening = false,
                    statusMessage = "未检测到系统语音识别服务，请在系统设置中启用语音输入"
                )
            }
            return
        }

        stopListening()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    TorchStateHolder.update {
                        it.copy(isListening = true, statusMessage = "正在聆听，请说出指令…")
                    }
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    TorchStateHolder.update { it.copy(isListening = false) }
                }

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "未听清指令，请重试"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "未检测到说话，请点击重试"
                        SpeechRecognizer.ERROR_AUDIO -> "麦克风录音失败"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "请先授予麦克风权限"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "网络语音超时，请检查网络或下载离线语音包"
                        else -> "语音识别出错（错误码：$error）"
                    }
                    TorchStateHolder.update {
                        it.copy(isListening = false, statusMessage = msg)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty()
                    TorchStateHolder.update {
                        it.copy(isListening = false, lastVoiceText = best)
                    }
                    if (best.isNotBlank()) {
                        val cmd = VoiceCommandParser.parse(best)
                        onCommandRecognized(best, cmd)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        TorchStateHolder.update { it.copy(lastVoiceText = partial) }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        TorchStateHolder.update { it.copy(isListening = false) }
    }
}
