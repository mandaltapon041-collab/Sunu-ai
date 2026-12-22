package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SunuCharacterState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SunuCharacterAvatar(
    state: SunuCharacterState,
    modifier: Modifier = Modifier,
    size: Dp = 240.dp,
    voiceLevel: Float = 0f,
    outfitId: String = "obsidian_jacket",
    showStateBadge: Boolean = true
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val accentColor = when (state) {
        SunuCharacterState.LISTENING -> secondary
        SunuCharacterState.THINKING -> primary
        SunuCharacterState.SPEAKING -> tertiary
        SunuCharacterState.HAPPY -> Color(0xFFF472B6)
        SunuCharacterState.SURPRISED -> Color(0xFF38BDF8)
        SunuCharacterState.EXPLAINING -> primary
        SunuCharacterState.IDLE -> when (outfitId) {
            "starlight_silver" -> secondary
            "sakura_kimono" -> tertiary
            else -> primary
        }
    }

    val drawableRes = when (state) {
        SunuCharacterState.LISTENING, SunuCharacterState.SPEAKING, SunuCharacterState.SURPRISED -> R.drawable.img_sunu_listening
        SunuCharacterState.THINKING, SunuCharacterState.EXPLAINING -> R.drawable.img_sunu_thinking
        SunuCharacterState.IDLE, SunuCharacterState.HAPPY -> R.drawable.img_sunu_idle
    }

    val transition = rememberInfiniteTransition(label = "sunu_char")
    val floatPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "float_phase"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            tween(if (state == SunuCharacterState.SPEAKING) 420 else 2200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val floatY = sin(floatPhase) * (if (state == SunuCharacterState.IDLE) 6f else 9f)
    val speakingBoost = if (state == SunuCharacterState.SPEAKING) 1f + voiceLevel * 0.03f else 1f
    val shape = RoundedCornerShape(32.dp)

    Box(
        modifier = modifier.size(size + 28.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer animated aura, soundwave rings & orbiting thought particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseR = (this.size.minDimension / 2f) * 0.88f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.42f), Color.Transparent),
                    center = center,
                    radius = baseR * 1.25f * pulse
                ),
                radius = baseR * 1.25f * pulse,
                center = center
            )

            if (state == SunuCharacterState.LISTENING || state == SunuCharacterState.SPEAKING) {
                val ringScale = 1f + (sin(floatPhase * 3f) * 0.04f) + voiceLevel * 0.06f
                drawCircle(
                    color = accentColor.copy(alpha = 0.6f),
                    radius = baseR * ringScale,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            if (state == SunuCharacterState.THINKING || state == SunuCharacterState.EXPLAINING) {
                for (i in 0 until 6) {
                    val angle = floatPhase * 1.8f + i * (PI.toFloat() / 3f)
                    val px = center.x + cos(angle) * baseR * 1.02f
                    val py = center.y + sin(angle) * baseR * 1.02f
                    drawCircle(
                        color = if (i % 2 == 0) primary else tertiary,
                        radius = 4.5.dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }

            if (state == SunuCharacterState.HAPPY) {
                for (i in 0 until 8) {
                    val angle = floatPhase + i * (PI.toFloat() / 4f)
                    val dist = baseR * (0.98f + 0.06f * sin(floatPhase * 2f + i))
                    drawCircle(
                        color = Color(0xFFFDE68A).copy(alpha = 0.78f),
                        radius = 3.dp.toPx(),
                        center = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist)
                    )
                }
            }
        }

        // Character portrait with smooth state crossfade & float motion
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    translationY = floatY
                    scaleX = pulse * speakingBoost
                    scaleY = pulse * speakingBoost
                }
                .clip(shape)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(accentColor, secondary.copy(alpha = 0.8f), tertiary)),
                    shape = shape
                )
        ) {
            Crossfade(
                targetState = drawableRes,
                animationSpec = tween(420),
                label = "sunu_expression"
            ) { resId ->
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = "SUNU anime assistant in ${state.label} state",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (showStateBadge) {
            StatePill(
                label = state.label,
                color = accentColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
            )
        }
    }
}
