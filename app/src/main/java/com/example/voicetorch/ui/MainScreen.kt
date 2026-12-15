package com.example.voicetorch.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.voicetorch.core.TorchUiState
import com.example.voicetorch.ui.theme.AmberGlow
import com.example.voicetorch.ui.theme.AmberPrimary
import com.example.voicetorch.ui.theme.DarkSurface
import com.example.voicetorch.ui.theme.DarkSurfaceElevated
import com.example.voicetorch.ui.theme.OledBlack
import com.example.voicetorch.ui.theme.SosRed
import com.example.voicetorch.ui.theme.TextPrimary
import com.example.voicetorch.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(
    state: TorchUiState,
    onToggleTorch: () -> Unit,
    onStartPreset: (Long) -> Unit,
    onStartSos: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onVoiceButtonClick: () -> Unit,
    onOpenHyperOsSettings: () -> Unit
) {
    val activeColor by animateColorAsState(
        targetValue = when {
            state.isSosActive -> SosRed
            state.isTorchOn -> AmberPrimary
            else -> DarkSurfaceElevated
        },
        label = "torchColor"
    )

    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
    val micScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (state.isListening) 1.12f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 顶部栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "声光定",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Redmi K70 · 语音定时手电筒",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(14.dp)
            ) {
                IconButton(onClick = onOpenHyperOsSettings) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = "HyperOS 省电设置",
                        tint = AmberGlow
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // 中央环形倒计时与手电筒主开关
        Box(
            modifier = Modifier
                .size(230.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleTorch),
            contentAlignment = Alignment.Center
        ) {
            val progress = if (state.totalSeconds > 0) {
                state.remainingSeconds.toFloat() / state.totalSeconds.toFloat()
            } else if (state.isTorchOn) {
                1f
            } else {
                0f
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 12.dp.toPx()
                drawArc(
                    color = DarkSurfaceElevated,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                if (progress > 0f) {
                    drawArc(
                        color = activeColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }

            Surface(
                modifier = Modifier.size(186.dp),
                shape = CircleShape,
                color = if (state.isTorchOn) activeColor.copy(alpha = 0.16f) else DarkSurface
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = when {
                            state.isSosActive -> Icons.Rounded.Warning
                            state.isTorchOn -> Icons.Rounded.FlashlightOn
                            else -> Icons.Rounded.FlashlightOff
                        },
                        contentDescription = null,
                        tint = if (state.isTorchOn) activeColor else TextSecondary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when {
                            state.isSosActive -> "SOS"
                            state.remainingSeconds > 0 -> formatCountdown(state.remainingSeconds)
                            state.isTorchOn -> "常亮中"
                            else -> "点击开启"
                        },
                        color = TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 状态与识别反馈卡片
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = DarkSurface,
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (state.lastVoiceText.isNotBlank()) {
                    Text(
                        text = "“${state.lastVoiceText}”",
                        color = AmberGlow,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = state.statusMessage,
                    color = TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 多档亮度调节（硬件支持时自动展示）
        if (state.maxBrightnessLevel > 1) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("亮度", color = TextSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.width(12.dp))
                Slider(
                    value = state.brightnessLevel.toFloat(),
                    onValueChange = { onBrightnessChange(it.toInt()) },
                    valueRange = 1f..state.maxBrightnessLevel.toFloat(),
                    steps = (state.maxBrightnessLevel - 2).coerceAtLeast(0),
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = AmberPrimary,
                        activeTrackColor = AmberPrimary,
                        inactiveTrackColor = DarkSurfaceElevated
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "${state.brightnessLevel}/${state.maxBrightnessLevel}",
                    color = TextPrimary,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 快捷定时胶囊
        val presets = listOf(
            "1分钟" to 60L,
            "5分钟" to 300L,
            "15分钟" to 900L,
            "30分钟" to 1800L
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (label, sec) ->
                AssistChip(
                    onClick = { onStartPreset(sec) },
                    label = { Text(label, color = TextPrimary) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = DarkSurface
                    ),
                    border = null
                )
            }
            AssistChip(
                onClick = onStartSos,
                label = { Text("SOS", color = SosRed, fontWeight = FontWeight.Bold) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = SosRed.copy(alpha = 0.14f)
                ),
                border = null
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // 底部大号语音控制按钮
        Surface(
            modifier = Modifier
                .size(84.dp)
                .scale(micScale)
                .clip(CircleShape)
                .clickable(onClick = onVoiceButtonClick),
            shape = CircleShape,
            color = if (state.isListening) SosRed else AmberPrimary
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = "语音控制",
                    tint = Color.Black,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (state.isListening) "点击停止收音" else "点击说话 · 如“开灯5分钟”",
            color = TextSecondary,
            fontSize = 13.sp
        )
    }
}

private fun formatCountdown(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format("%02d:%02d:%02d", h, m, s)
    else String.format("%02d:%02d", m, s)
}
