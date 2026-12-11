package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ludo.PlayerColor
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalNavyElevated
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight
import com.example.ui.theme.WarmIvory
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun RoyalAvatarBadge(
    avatarKey: String,
    accentColor: Color,
    size: Dp = 44.dp,
    isSpeaking: Boolean = false,
    speakingRms: Int = 0,
    modifier: Modifier = Modifier,
) {
    val icon = when (avatarKey) {
        "crown" -> Icons.Rounded.WorkspacePremium
        "lion" -> Icons.Rounded.Pets
        "tiger" -> Icons.Rounded.Bolt
        "eagle" -> Icons.Rounded.Flight
        "phoenix" -> Icons.Rounded.LocalFireDepartment
        else -> Icons.Rounded.Star
    }

    val waveScale by animateFloatAsState(
        targetValue = if (isSpeaking) 1.12f + (speakingRms / 320f) else 1f,
        animationSpec = spring(dampingRatio = 0.55f),
        label = "voice_wave_scale",
    )

    Box(
        modifier = modifier.size(size + 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isSpeaking) {
            Box(
                modifier = Modifier
                    .size(size + 10.dp)
                    .scale(waveScale)
                    .clip(CircleShape)
                    .background(SaffronGold.copy(alpha = 0.32f))
                    .border(2.dp, SaffronGoldLight, CircleShape)
            )
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(accentColor, accentColor.copy(alpha = 0.72f))
                    )
                )
                .border(2.dp, WarmIvory.copy(alpha = 0.88f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "$avatarKey avatar",
                tint = Color.White,
                modifier = Modifier.size(size * 0.56f),
            )
        }
    }
}

@Composable
fun AnimatedLudoDie(
    value: Int,
    isRolling: Boolean,
    isEnabled: Boolean,
    seatColor: PlayerColor,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "dice_spin")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(260, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dice_angle",
    )

    val readyPulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dice_ready_pulse",
    )

    val scale by animateFloatAsState(
        targetValue = if (isRolling) 1.14f else if (isEnabled) readyPulse else 0.94f,
        animationSpec = spring(dampingRatio = 0.55f),
        label = "dice_scale",
    )

    val rotation = if (isRolling) spinAngle else 0f
    val displayValue = if (isRolling) ((spinAngle / 60f).toInt() % 6) + 1 else value.coerceIn(0, 6)

    Box(
        modifier = modifier
            .size(74.dp)
            .scale(scale)
            .rotate(rotation)
            .shadow(10.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isEnabled || isRolling) {
                    Brush.linearGradient(listOf(Color.White, Color(0xFFF3EBD8)))
                } else {
                    Brush.linearGradient(listOf(RoyalNavyElevated, RoyalNavyDeep))
                }
            )
            .border(
                width = 3.dp,
                color = if (isEnabled || isRolling) seatColor.primary else seatColor.primary.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(enabled = isEnabled && !isRolling, onClick = onClick)
            .testTag("roll_dice_button"),
        contentAlignment = Alignment.Center,
    ) {
        if (displayValue == 0) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Tap to roll dice",
                tint = if (isEnabled) seatColor.primary else Color.White.copy(alpha = 0.4f),
                modifier = Modifier.size(34.dp),
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotColor = if (displayValue == 6) seatColor.dark else RoyalNavyDeep
                val r = size.minDimension * 0.085f
                val left = size.width * 0.27f
                val center = size.width * 0.50f
                val right = size.width * 0.73f
                val top = size.height * 0.27f
                val mid = size.height * 0.50f
                val bottom = size.height * 0.73f

                val pips = when (displayValue) {
                    1 -> listOf(Offset(center, mid))
                    2 -> listOf(Offset(left, top), Offset(right, bottom))
                    3 -> listOf(Offset(left, top), Offset(center, mid), Offset(right, bottom))
                    4 -> listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom))
                    5 -> listOf(Offset(left, top), Offset(right, top), Offset(center, mid), Offset(left, bottom), Offset(right, bottom))
                    else -> listOf(
                        Offset(left, top), Offset(right, top),
                        Offset(left, mid), Offset(right, mid),
                        Offset(left, bottom), Offset(right, bottom),
                    )
                }
                pips.forEach { pt ->
                    drawCircle(color = dotColor, radius = r, center = pt)
                }
            }
        }
    }
}

private data class ConfettiParticle(
    val xFraction: Float,
    val speed: Float,
    val phase: Float,
    val sizeDp: Float,
    val color: Color,
    val spinSpeed: Float,
)

@Composable
fun VictoryConfettiOverlay(
    modifier: Modifier = Modifier,
) {
    val particles = remember {
        val palette = listOf(SaffronGold, LudoRed, LudoGreen, LudoBlue, LudoYellow, WarmIvory)
        List(56) { idx ->
            val rnd = Random(idx * 97 + 13)
            ConfettiParticle(
                xFraction = rnd.nextFloat(),
                speed = 0.55f + rnd.nextFloat() * 0.75f,
                phase = rnd.nextFloat(),
                sizeDp = 7f + rnd.nextFloat() * 8f,
                color = palette[idx % palette.size],
                spinSpeed = 120f + rnd.nextFloat() * 240f,
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "confetti_fall")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "confetti_progress",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        particles.forEach { p ->
            val yFrac = (p.phase + progress * p.speed) % 1f
            val xDrift = sin((yFrac * 6.28f + p.phase * 10f).toDouble()).toFloat() * 24f
            val cx = p.xFraction * size.width + xDrift
            val cy = yFrac * size.height
            val pxSize = p.sizeDp.dp.toPx()
            rotate(degrees = progress * p.spinSpeed, pivot = Offset(cx, cy)) {
                drawRoundRect(
                    color = p.color.copy(alpha = 0.9f),
                    topLeft = Offset(cx - pxSize / 2f, cy - pxSize / 3f),
                    size = Size(pxSize, pxSize * 0.6f),
                    cornerRadius = CornerRadius(3f, 3f),
                )
            }
        }
    }
}
