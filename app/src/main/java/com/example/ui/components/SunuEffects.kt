package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class PetalSpec(
    val xSeed: Float,
    val ySeed: Float,
    val speed: Float,
    val size: Float,
    val drift: Float,
    val rotSpeed: Float,
    val isSakura: Boolean
)

@Composable
fun SunuAtmosphere(
    modifier: Modifier = Modifier,
    showBackgroundImage: Boolean = true,
    petalDensity: Int = 18,
    content: @Composable BoxScope.() -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary
    val bg = MaterialTheme.colorScheme.background

    val petals = remember(petalDensity) {
        val rng = Random(42)
        List(petalDensity) { idx ->
            PetalSpec(
                xSeed = rng.nextFloat(),
                ySeed = rng.nextFloat(),
                speed = 0.04f + rng.nextFloat() * 0.08f,
                size = 5f + rng.nextFloat() * 9f,
                drift = 0.02f + rng.nextFloat() * 0.06f,
                rotSpeed = (rng.nextFloat() - 0.5f) * 180f,
                isSakura = idx % 3 != 0
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "sakura_bg")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "sakura_phase"
    )

    Box(modifier = modifier.fillMaxSize().background(bg)) {
        if (showBackgroundImage) {
            Image(
                painter = painterResource(id = R.drawable.img_sunu_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.32f)
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Soft neon top/bottom ambiance
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.16f),
                        Color.Transparent,
                        tertiary.copy(alpha = 0.12f),
                        bg.copy(alpha = 0.72f)
                    )
                )
            )

            // Animated floating cherry blossom petals & glowing particles
            petals.forEach { p ->
                val y = ((p.ySeed + phase * p.speed * 10f) % 1.15f) - 0.08f
                val sway = sin((phase * 2f * PI + p.ySeed * 12f)).toFloat() * p.drift
                val x = ((p.xSeed + sway + phase * 0.15f) % 1.08f) - 0.04f
                val cx = x * size.width
                val cy = y * size.height

                if (p.isSakura) {
                    rotate(degrees = phase * p.rotSpeed + p.xSeed * 360f, pivot = Offset(cx, cy)) {
                        val path = Path().apply {
                            moveTo(cx, cy - p.size)
                            cubicTo(
                                cx + p.size * 0.9f, cy - p.size * 0.3f,
                                cx + p.size * 0.6f, cy + p.size,
                                cx, cy + p.size * 0.55f
                            )
                            cubicTo(
                                cx - p.size * 0.6f, cy + p.size,
                                cx - p.size * 0.9f, cy - p.size * 0.3f,
                                cx, cy - p.size
                            )
                            close()
                        }
                        drawPath(path, color = tertiary.copy(alpha = 0.36f))
                    }
                } else {
                    val glowColor = if (p.xSeed > 0.5f) secondary else primary
                    drawCircle(
                        color = glowColor.copy(alpha = 0.28f),
                        radius = p.size * 0.45f,
                        center = Offset(cx, cy)
                    )
                }
            }
        }

        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
    backgroundAlpha: Float = 0.62f,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val surface = MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(cornerRadius)
    val baseMod = modifier
        .clip(shape)
        .background(
            Brush.linearGradient(
                listOf(
                    surface.copy(alpha = (backgroundAlpha + 0.14f).coerceAtMost(0.95f)),
                    surface.copy(alpha = backgroundAlpha)
                )
            )
        )
        .border(BorderStroke(1.dp, borderColor), shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(modifier = baseMod.padding(16.dp), content = content)
}

@Composable
fun SunuLogoBadge(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(primary, secondary))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "SUNU Logo",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = "SUNU AI",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "ULTRA PRO",
                style = MaterialTheme.typography.labelSmall,
                color = secondary,
                letterSpacing = 1.8.sp
            )
        }
    }
}

@Composable
fun SunuVoiceWaveform(
    level: Float,
    active: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 18
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val transition = rememberInfiniteTransition(label = "waveform")
    val animPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "wave_phase"
    )

    Canvas(modifier = modifier.height(34.dp)) {
        val gap = size.width / (barCount * 1.8f)
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val wave = if (active) {
                val base = (sin(animPhase + i * 0.55f) * 0.5f + 0.5f)
                val centerWeight = 1f - kotlin.math.abs(i - barCount / 2f) / (barCount / 2f)
                (0.22f + (base * 0.55f + level * 0.65f) * (0.45f + centerWeight * 0.55f)).coerceIn(0.14f, 1f)
            } else {
                0.14f
            }
            val barH = size.height * wave
            val x = i * (barWidth + gap)
            val y = (size.height - barH) / 2f
            val color = when (i % 3) {
                0 -> primary
                1 -> secondary
                else -> tertiary
            }
            drawRoundRect(
                color = color.copy(alpha = if (active) 0.92f else 0.35f),
                topLeft = Offset(x, y),
                size = androidx.compose.ui.geometry.Size(barWidth, barH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun StatePill(label: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontSize = 10.sp
            )
        }
    }
}
