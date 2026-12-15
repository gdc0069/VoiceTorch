package com.example.voicetorch.voice

sealed class TorchCommand {
    data class TurnOn(val durationSeconds: Long? = null) : TorchCommand()
    data class TurnOff(val delaySeconds: Long = 0L) : TorchCommand()
    data class Extend(val addSeconds: Long) : TorchCommand()
    data class SetBrightness(val ratio: Float? = null, val delta: Int = 0) : TorchCommand()
    object StartSos : TorchCommand()
    data class Unknown(val rawText: String) : TorchCommand()
}

object VoiceCommandParser {

    fun parse(rawText: String): TorchCommand {
        val cleaned = normalizeChineseNumbers(rawText.replace(" ", "").lowercase())
        val seconds = extractDurationSeconds(cleaned)

        return when {
            cleaned.contains("sos") || cleaned.contains("求救") || cleaned.contains("闪烁") ->
                TorchCommand.StartSos

            cleaned.contains("延长") || cleaned.contains("再开") || cleaned.contains("加时") ||
                (cleaned.contains("加") && seconds != null) ->
                if (seconds != null) TorchCommand.Extend(seconds) else TorchCommand.Extend(300L)

            cleaned.contains("最亮") || cleaned.contains("最大亮度") ->
                TorchCommand.SetBrightness(ratio = 1.0f)

            cleaned.contains("最暗") || cleaned.contains("最小亮度") || cleaned.contains("微亮") ->
                TorchCommand.SetBrightness(ratio = 0.2f)

            cleaned.contains("一半") || cleaned.contains("中等亮度") ->
                TorchCommand.SetBrightness(ratio = 0.5f)

            cleaned.contains("调亮") || cleaned.contains("亮一点") || cleaned.contains("更亮") ->
                TorchCommand.SetBrightness(delta = +1)

            cleaned.contains("调暗") || cleaned.contains("暗一点") || cleaned.contains("低一点") ->
                TorchCommand.SetBrightness(delta = -1)

            (cleaned.contains("关") || cleaned.contains("熄") || cleaned.contains("停")) && seconds != null ->
                TorchCommand.TurnOff(delaySeconds = seconds)

            cleaned.contains("关") || cleaned.contains("熄") || cleaned.contains("停") ->
                TorchCommand.TurnOff(delaySeconds = 0L)

            cleaned.contains("开") || cleaned.contains("亮") || cleaned.contains("手电") ||
                cleaned.contains("照明") || seconds != null ->
                TorchCommand.TurnOn(durationSeconds = seconds)

            else -> TorchCommand.Unknown(rawText)
        }
    }

    private fun extractDurationSeconds(text: String): Long? {
        if (text.contains("半小时") || text.contains("半个小时")) return 1800L
        if (text.contains("一刻钟")) return 900L

        var totalSeconds = 0L
        var matched = false

        Regex("(\\d+)(?:个)?(?:小时|时)").find(text)?.let {
            totalSeconds += it.groupValues[1].toLong() * 3600L
            matched = true
        }
        Regex("(\\d+)(?:分钟|分)").find(text)?.let {
            totalSeconds += it.groupValues[1].toLong() * 60L
            matched = true
        }
        Regex("(\\d+)(?:秒钟|秒)").find(text)?.let {
            totalSeconds += it.groupValues[1].toLong()
            matched = true
        }

        return if (matched && totalSeconds > 0L) totalSeconds else null
    }

    private fun normalizeChineseNumbers(input: String): String {
        val replacements = listOf(
            "九十" to "90", "八十" to "80", "七十" to "70", "六十" to "60",
            "五十" to "50", "四十五" to "45", "四十" to "40", "三十" to "30",
            "二十五" to "25", "二十" to "20", "十九" to "19", "十八" to "18",
            "十七" to "17", "十六" to "16", "十五" to "15", "十四" to "14",
            "十三" to "13", "十二" to "12", "十一" to "11", "十" to "10",
            "两" to "2", "一" to "1", "二" to "2", "三" to "3", "四" to "4",
            "五" to "5", "六" to "6", "七" to "7", "八" to "8", "九" to "9"
        )
        var result = input
        for ((cn, num) in replacements) {
            result = result.replace(cn, num)
        }
        return result
    }
}
