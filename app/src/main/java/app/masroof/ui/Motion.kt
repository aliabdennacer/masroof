package app.masroof.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Shared timings so every motion in the app feels like one family. */
object Motion {
    const val SHORT = 200
    const val MEDIUM = 320
    const val LONG = 900
    val Ease = FastOutSlowInEasing
}

/** Fades and lifts content in when it first appears; [index] staggers lists. */
@Composable
fun Modifier.appear(index: Int = 0): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(minOf(index, 10) * 45L)
        progress.animateTo(1f, tween(380, easing = Motion.Ease))
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 18.dp.toPx()
    }
}

/** Clickable that gently shrinks while pressed, with the normal ripple. */
@Composable
fun Modifier.pressable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled) {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** Counts up to [minor] (in fils) the first time and whenever it changes. */
@Composable
fun AnimatedAmount(minor: Long, color: Color, fontSize: TextUnit, modifier: Modifier = Modifier) {
    val value = remember { Animatable(0f) }
    LaunchedEffect(minor) { value.animateTo(minor.toFloat(), tween(Motion.LONG, easing = Motion.Ease)) }
    val shown = if (value.value.toLong() == minor) minor else (value.value.toLong() / 100) * 100
    Text(Money.plain(shown, compact = true), color = color, fontSize = fontSize, fontWeight = FontWeight.SemiBold, modifier = modifier,
        fontFamily = app.masroof.ui.theme.Fonts.Display, letterSpacing = (-1).sp)
}
