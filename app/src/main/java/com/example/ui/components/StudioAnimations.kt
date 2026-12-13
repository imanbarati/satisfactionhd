package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StudioSpectrumWaveCanvas(
    isPlaying: Boolean,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier,
) {
    val phase = if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "studio_spectrum")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spectrum_wave_phase"
        ).value
    } else 0f
    val energy by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.16f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "spectrum_energy"
    )
    val gradientBrush = remember(primaryColor, secondaryColor) {
        Brush.horizontalGradient(
            colors = listOf(primaryColor, Color(0xFFF3B768), secondaryColor)
        )
    }

    Canvas(modifier = modifier) {
        val barCount = 26
        val gap = size.width * 0.015f
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
        val centerY = size.height * 0.66f
        val maxUpper = size.height * 0.60f
        val maxLower = size.height * 0.28f

        for (i in 0 until barCount) {
            val norm = i.toFloat() / (barCount - 1).toFloat()
            val bellEnvelope = sin(norm * PI).toFloat().coerceAtLeast(0.25f)
            val harmonicA = abs(sin(phase + i * 0.42f))
            val harmonicB = abs(sin(phase * 1.7f - i * 0.65f))
            val harmonicC = abs(cos(phase * 2.3f + i * 0.25f))
            val rawLevel = (0.45f * harmonicA + 0.35f * harmonicB + 0.20f * harmonicC) * bellEnvelope
            val level = (0.10f + 0.90f * rawLevel * energy).coerceIn(0.08f, 1f)

            val upperHeight = maxUpper * level
            val lowerHeight = maxLower * level * 0.72f
            val x = i * (barWidth + gap)

            // Main upward bar
            drawRoundRect(
                brush = gradientBrush,
                topLeft = Offset(x, centerY - upperHeight),
                size = Size(barWidth, upperHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )

            // Floating peak cap
            drawRoundRect(
                color = if (norm > 0.6f) secondaryColor else primaryColor,
                topLeft = Offset(x, (centerY - upperHeight - 6f).coerceAtLeast(2f)),
                size = Size(barWidth, 3f),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )

            // Mirrored studio reflection
            drawRoundRect(
                brush = gradientBrush,
                topLeft = Offset(x, centerY + 3f),
                size = Size(barWidth, lowerHeight),
                alpha = 0.28f,
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun ReelToReelTapeDeckCanvas(
    isPlaying: Boolean,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    surfaceColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    inkColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    val spinAngle: Float
    val vuSwing: Float
    if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "tape_deck")
        spinAngle = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "reel_spin"
        ).value
        vuSwing = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vu_swing"
        ).value
    } else {
        spinAngle = 0f
        vuSwing = 0f
    }
    val activeFactor by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "reel_active"
    )

    Canvas(modifier = modifier) {
        val leftCenter = Offset(size.width * 0.27f, size.height * 0.44f)
        val rightCenter = Offset(size.width * 0.73f, size.height * 0.44f)
        val reelRadius = (size.minDimension * 0.34f).coerceAtMost(size.width * 0.19f)
        val rotationRad = if (isPlaying) (spinAngle * PI / 180.0) else 0.0

        // Magnetic tape ribbon stretched across rollers to playhead
        val headY = size.height * 0.80f
        drawLine(
            color = primaryColor.copy(alpha = 0.65f),
            start = Offset(leftCenter.x - reelRadius * 0.35f, leftCenter.y + reelRadius * 0.85f),
            end = Offset(size.width * 0.35f, headY),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = primaryColor.copy(alpha = 0.85f),
            start = Offset(size.width * 0.35f, headY),
            end = Offset(size.width * 0.65f, headY),
            strokeWidth = 3.5f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = primaryColor.copy(alpha = 0.65f),
            start = Offset(size.width * 0.65f, headY),
            end = Offset(rightCenter.x + reelRadius * 0.35f, rightCenter.y + reelRadius * 0.85f),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )

        // Central magnetic playhead block
        drawRoundRect(
            color = surfaceColor,
            topLeft = Offset(size.width * 0.43f, headY - 12f),
            size = Size(size.width * 0.14f, 22f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawCircle(
            color = if (isPlaying) secondaryColor else inkColor.copy(alpha = 0.3f),
            radius = 4f,
            center = Offset(size.width * 0.50f, headY - 1f)
        )

        // Draw Left & Right NAB Aluminum Reels
        listOf(leftCenter to 1.0, rightCenter to 1.15).forEach { (center, speedMul) ->
            // Tape pack ring
            drawCircle(
                color = Color(0xFF1A1410),
                radius = reelRadius * 0.88f,
                center = center
            )
            // Outer aluminum flange
            drawCircle(
                color = primaryColor.copy(alpha = 0.85f),
                radius = reelRadius,
                center = center,
                style = Stroke(width = 3.5f)
            )
            // Inner aluminum hub
            drawCircle(
                color = surfaceColor,
                radius = reelRadius * 0.32f,
                center = center
            )
            drawCircle(
                color = primaryColor,
                radius = reelRadius * 0.32f,
                center = center,
                style = Stroke(width = 2f)
            )
            // 3 rotating spokes
            for (spoke in 0 until 3) {
                val angle = rotationRad * speedMul + spoke * (2.0 * PI / 3.0)
                val inner = Offset(
                    x = center.x + (cos(angle) * reelRadius * 0.32f).toFloat(),
                    y = center.y + (sin(angle) * reelRadius * 0.32f).toFloat()
                )
                val outer = Offset(
                    x = center.x + (cos(angle) * reelRadius * 0.92f).toFloat(),
                    y = center.y + (sin(angle) * reelRadius * 0.92f).toFloat()
                )
                drawLine(
                    color = inkColor.copy(alpha = 0.78f),
                    start = inner,
                    end = outer,
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }
            // Center spindle
            drawCircle(
                color = inkColor,
                radius = 4.5f,
                center = center
            )
        }

        // Dual warm backlit analog VU meters at bottom corners
        val meterW = size.width * 0.22f
        val meterH = size.height * 0.20f
        val meterY = size.height * 0.74f
        listOf(size.width * 0.05f to 0f, size.width * 0.73f to 1.1f).forEach { (mx, phaseOffset) ->
            drawRoundRect(
                color = primaryColor.copy(alpha = 0.16f + 0.10f * activeFactor),
                topLeft = Offset(mx, meterY),
                size = Size(meterW, meterH),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = primaryColor.copy(alpha = 0.55f),
                topLeft = Offset(mx, meterY),
                size = Size(meterW, meterH),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 1.5f)
            )
            val needlePivot = Offset(mx + meterW * 0.5f, meterY + meterH * 0.92f)
            val swing = if (isPlaying) {
                (-0.45f + 0.95f * abs(sin(vuSwing + phaseOffset))) * activeFactor
            } else {
                -0.55f
            }
            val needleAngle = -PI / 2.0 + swing * 0.9
            val needleLen = meterH * 0.80f
            drawLine(
                color = if (swing > 0.35f) Color(0xFFE05A47) else primaryColor,
                start = needlePivot,
                end = Offset(
                    x = needlePivot.x + (cos(needleAngle) * needleLen).toFloat(),
                    y = needlePivot.y + (sin(needleAngle) * needleLen).toFloat()
                ),
                strokeWidth = 2.5f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun MorphingPlayPauseButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    onClick: () -> Unit,
    size: Dp = 72.dp,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val cornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 22.dp else size / 2,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "play_btn_corner"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1.04f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "play_btn_scale"
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        shape = RoundedCornerShape(cornerRadius),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp,
        modifier = modifier
            .size(size)
            .scale(scale)
            .testTag("player_play_pause_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isBuffering) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(30.dp)
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.player_pause_desc
                        else R.string.player_play_desc
                    ),
                    modifier = Modifier.size(38.dp)
                )
            }
        }
    }
}

@Composable
fun VoiceSearchIconButton(
    prompt: String,
    onResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                onResult(spoken)
            }
        }
    }

    IconButton(
        onClick = {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            }
            runCatching { speechLauncher.launch(intent) }
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("voice_search_button")
    ) {
        Icon(
            imageVector = Icons.Filled.Mic,
            contentDescription = stringResource(R.string.voice_search_desc),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}
