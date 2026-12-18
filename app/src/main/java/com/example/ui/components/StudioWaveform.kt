package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.model.LocalAppStrings
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun StudioWaveform(
    bars: List<Float>,
    isListening: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform_idle")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "idle_phase"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val activeAccent = MaterialTheme.colorScheme.secondary
    val mutedColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        val count = bars.size.coerceAtLeast(1)
        val totalWidth = size.width
        val totalHeight = size.height
        val slotWidth = totalWidth / count
        val barWidth = (slotWidth * 0.52f).coerceAtLeast(3.dp.toPx())
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        val activeBrush = Brush.horizontalGradient(
            colors = listOf(primaryColor, activeAccent, primaryColor)
        )

        for (index in 0 until count) {
            val raw = bars[index].coerceIn(0.08f, 1f)
            val fraction = if (isListening) {
                val subtleWave = 0.08f * sin(phase + index * 0.45f).toFloat()
                (raw + subtleWave).coerceIn(0.14f, 1f)
            } else {
                val gentleBreath = 0.14f + 0.07f * sin(phase + index * 0.38f).toFloat()
                gentleBreath.coerceIn(0.10f, 0.28f)
            }

            val barHeight = (totalHeight * fraction).coerceAtLeast(barWidth)
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            val top = (totalHeight - barHeight) / 2f

            if (isListening) {
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner
                )
            } else {
                drawRoundRect(
                    color = mutedColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner
                )
            }
        }
    }
}

@Composable
fun RecordOrbButton(
    isListening: Boolean,
    isProcessing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "record_pulse")
    val outerPulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outer_pulse"
    )
    val innerPulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "inner_pulse"
    )

    val buttonScale by animateFloatAsState(
        targetValue = if (isListening) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "orb_scale"
    )

    val containerColor by animateColorAsState(
        targetValue = if (isListening) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(250),
        label = "orb_color"
    )

    val contentColor = if (isListening) {
        MaterialTheme.colorScheme.onSecondary
    } else {
        MaterialTheme.colorScheme.onPrimary
    }

    val ringColor = if (isListening) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(96.dp)
    ) {
        if (isListening) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .scale(outerPulse)
                    .clip(CircleShape)
                    .background(ringColor.copy(alpha = 0.16f))
            )
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .scale(innerPulse)
                    .clip(CircleShape)
                    .background(ringColor.copy(alpha = 0.28f))
            )
        }

        val interactionSource = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(74.dp)
                .scale(buttonScale)
                .shadow(
                    elevation = if (isListening) 12.dp else 6.dp,
                    shape = CircleShape,
                    ambientColor = ringColor,
                    spotColor = ringColor
                )
                .clip(CircleShape)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            containerColor,
                            containerColor.copy(alpha = 0.88f)
                        )
                    )
                )
                .clickable(
                    enabled = !isProcessing,
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = Color.White),
                    onClick = onClick
                )
                .testTag("record_mic_button")
        ) {
            val strings = LocalAppStrings.current
            Icon(
                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription = if (isListening) strings.cdStopButton else strings.cdMicButton,
                tint = contentColor,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}
