package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Fluid, organic motion tokens with reduced-motion accessibility:
 * - Natural spring physics for layout morphs, button presses, and icon transitions
 * - Expressive ease-out deceleration for entrances and subtle reveals
 * - Soft symmetric easing for ambient breathing indicators
 */
object MotionTokens {
    val EaseOutStrong = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val EaseInOutStrong = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

    const val DurationQuickMs = 150
    const val DurationStandardMs = 230
    const val DurationPanelMs = 280

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.88f,
        stiffness = 440f
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = 0.86f,
        stiffness = 300f
    )

    fun <T> tactileSpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 500f
    )

    fun <T> pageSpring() = spring<T>(
        dampingRatio = 0.88f,
        stiffness = 360f
    )

    fun <T> indicatorSpring() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = 430f
    )

    fun <T> listItemSpring() = spring<T>(
        dampingRatio = 0.84f,
        stiffness = 380f
    )
}

@Composable
fun rememberPrefersReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Applies GPU-only organic spring scale + subtle alpha response on press without triggering layout passes.
 * Respects system reduced-motion settings automatically.
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val reducedMotion = rememberPrefersReducedMotion()
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetScale = if (enabled && !reducedMotion && isPressed) pressedScale else 1f
    val targetAlpha = if (enabled && !reducedMotion && isPressed) 0.88f else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (isPressed) {
            tween(durationMillis = 90, easing = MotionTokens.EaseOutStrong)
        } else {
            MotionTokens.tactileSpring()
        },
        label = "pressScale"
    )
    val pressAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 120, easing = MotionTokens.EaseOutStrong),
        label = "pressAlpha"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = pressAlpha
    }
}

/**
 * Subtle, calm GPU-only staggered fade + vertical settle entrance for empty states and expandable trays.
 * Renders immediately with zero delay when system reduced-motion is active.
 */
fun Modifier.staggeredEntrance(
    stepIndex: Int,
    stepDelayMs: Long = 45L,
    offsetY: Dp = 10.dp
): Modifier = composed {
    val reducedMotion = rememberPrefersReducedMotion()
    if (reducedMotion) return@composed this

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (stepIndex > 0) delay(stepIndex * stepDelayMs)
        shown = true
    }

    val offsetPx = with(LocalDensity.current) { offsetY.toPx() }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = MotionTokens.DurationPanelMs, easing = MotionTokens.EaseOutStrong),
        label = "staggerAlpha"
    )
    val translationY by animateFloatAsState(
        targetValue = if (shown) 0f else offsetPx,
        animationSpec = MotionTokens.gentleSpring(),
        label = "staggerTranslationY"
    )

    this.graphicsLayer {
        this.alpha = alpha
        this.translationY = translationY
    }
}
