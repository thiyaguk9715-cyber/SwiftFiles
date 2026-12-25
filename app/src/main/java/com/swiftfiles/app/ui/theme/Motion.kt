package com.swiftfiles.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay

/**
 * Tuned Material 3 Expressive motion tokens designed for crisp 120Hz OLED panels.
 */
object SwiftMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing = FastOutSlowInEasing

    const val DurationShort = 180
    const val DurationMedium = 280
    const val DurationNav = 320

    val SnappySpring = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMedium
    )

    val GentleSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 380f
    )

    val BouncySpring = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = 460f
    )
}

/**
 * Subtle tactile press-down scale + optional haptic feedback for premium clickable surfaces.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.expressiveClickable(
    enabled: Boolean = true,
    scaleDown: Float = 0.965f,
    hapticOnClick: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleDown else 1f,
        animationSpec = SwiftMotion.SnappySpring,
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClick = {
                if (hapticOnClick) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        )
}

/**
 * Tactile press-down scale for items supporting both tap and long-press (file rows / cards).
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.expressiveCombinedClickable(
    enabled: Boolean = true,
    scaleDown: Float = 0.975f,
    indication: Indication? = null,
    useDefaultIndication: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleDown else 1f,
        animationSpec = SwiftMotion.SnappySpring,
        label = "combinedPressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = if (useDefaultIndication) LocalIndication.current else indication,
            onClick = onClick,
            onLongClick = if (onLongClick != null) {
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            } else null
        )
}

/**
 * Lightweight spring fade + vertical lift entrance used sparingly for dashboard sections.
 */
fun Modifier.staggeredFadeSlide(
    index: Int,
    stepDelayMs: Long = 35L,
    offsetY: Float = 26f
): Modifier = composed {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (index > 0) delay((index * stepDelayMs).coerceAtMost(240L))
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = SwiftMotion.DurationMedium, easing = SwiftMotion.EmphasizedDecelerate),
        label = "staggerAlpha"
    )
    val ty by animateFloatAsState(
        targetValue = if (visible) 0f else offsetY,
        animationSpec = SwiftMotion.GentleSpring,
        label = "staggerY"
    )
    this.graphicsLayer {
        this.alpha = alpha
        translationY = ty
    }
}

/**
 * Sleek OLED-friendly shimmer brush for skeleton placeholders while loading folders.
 */
@Composable
fun rememberShimmerBrush(): Brush {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(progress - 350f, progress - 350f),
        end = Offset(progress, progress)
    )
}
