package app.masroof.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.masroof.R
import app.masroof.data.Category
import app.masroof.ui.theme.C

@Composable
fun isArabic(): Boolean = LocalConfiguration.current.locales[0].language == "ar"

@Composable
fun Category.label(): String = if (isArabic()) nameAr else name

@Composable
fun TopBar(title: String?, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp).clip(CircleShape).background(C.Card).border(1.dp, C.Line, CircleShape)
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
            Spacer(Modifier.width(12.dp))
        }
        if (title != null) Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
        else Spacer(Modifier.weight(1f))
        actions()
    }
}

@Composable
fun CardBox(modifier: Modifier = Modifier, padding: Int = 14, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.Card)
            .border(1.dp, C.Line, RoundedCornerShape(20.dp)).padding(padding.dp),
        content = content
    )
}

@Composable
fun InkCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(C.Strong).padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
fun ProgressBar(fraction: Float, color: Color, track: Color, height: Int = 8) {
    val anim = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(fraction) {
        anim.animateTo(fraction.coerceIn(0f, 1f), androidx.compose.animation.core.tween(Motion.LONG, easing = Motion.Ease))
    }
    val animColor by androidx.compose.animation.animateColorAsState(color, label = "bar")
    Box(Modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(50)).background(track)) {
        Box(
            Modifier.fillMaxWidth(anim.value).height(height.dp).clip(RoundedCornerShape(50)).background(animColor)
        )
    }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color) {
    Text(
        text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val bg by androidx.compose.animation.animateColorAsState(if (selected) C.Strong else C.Card, label = "chipBg")
    val fg by androidx.compose.animation.animateColorAsState(if (selected) C.Lime else C.Ink, label = "chipFg")
    val line by androidx.compose.animation.animateColorAsState(if (selected) C.Strong else C.Line, label = "chipLine")
    Box(
        Modifier.pressable(onClick = onClick).heightIn(min = 40.dp).clip(shape)
            .background(bg)
            .border(1.dp, line, shape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.97f else 1f, label = "btn")
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Button(
        onClick = {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            onClick()
        },
        enabled = enabled, interactionSource = source,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale }.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = C.Primary, contentColor = C.OnPrimary)
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = C.Ink)
    ) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
}

@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = C.Muted)
        }
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        Switch(
            checked = checked,
            onCheckedChange = {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onChange(it)
            },
            colors = SwitchDefaults.colors(checkedTrackColor = C.SwitchTrack, checkedThumbColor = C.SwitchThumb)
        )
    }
}

@Composable
fun NavRow(title: String, value: String?, onClick: () -> Unit, showDivider: Boolean = true) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (value != null) Text("$value ›", fontSize = 13.sp, color = C.Muted)
        }
        if (showDivider) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = C.Muted, letterSpacing = 0.5.sp,
        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp)
    )
}

/** Letter tile used for merchants. */
@Composable
fun InitialTile(text: String, color: Color, size: Int = 40) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(13.dp)).background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Text(text.take(1).uppercase(), color = color, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun TxnRow(
    initialColor: Color, merchant: String, meta: String, amount: String, amountColor: Color,
    onClick: () -> Unit, showDivider: Boolean
) {
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            InitialTile(merchant, initialColor)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(merchant, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta, fontSize = 12.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Text(amount, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = amountColor)
        }
        if (showDivider) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
    }
}


/** One button revealed behind a row when it is swiped. */
data class SwipeAction(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val bg: Color,
    val fg: Color,
    val onClick: () -> Unit,
)

/**
 * A row that slides to reveal a button. Swiping left shows [left] on the right edge,
 * swiping right shows [right] on the left edge. Directions are physical, so they stay
 * the same in Arabic. With [fullSwipe], dragging past half the row runs the action at once.
 * Only one row is open at a time: [openKey] holds the open row's key.
 */
@Composable
fun SwipeRow(
    rowKey: Any,
    openKey: androidx.compose.runtime.MutableState<Any?>,
    left: SwipeAction?,
    right: SwipeAction?,
    fullSwipe: Boolean = false,
    corner: androidx.compose.ui.unit.Dp = 14.dp,
    contentBackground: Color = C.Card,
    content: @Composable () -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val revealDp = 92.dp
    val reveal = with(density) { revealDp.toPx() }
    val offset = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var width by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val spring = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.85f, stiffness = 500f)

    fun close() {
        scope.launch { offset.animateTo(0f, spring) }
        if (openKey.value == rowKey) openKey.value = null
    }
    fun run(a: SwipeAction) {
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        close(); a.onClick()
    }
    androidx.compose.runtime.LaunchedEffect(openKey.value) {
        if (openKey.value != rowKey && offset.value != 0f) offset.animateTo(0f, spring)
    }

    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(corner))
            .onSizeChanged { width = it.width }
    ) {
        val v = offset.value
        if (v < 0f && left != null) {
            Box(Modifier.matchParentSize().background(left.bg)) {
                ActionCell(left, revealDp, androidx.compose.ui.AbsoluteAlignment.CenterRight) { run(left) }
            }
        } else if (v > 0f && right != null) {
            Box(Modifier.matchParentSize().background(right.bg)) {
                ActionCell(right, revealDp, androidx.compose.ui.AbsoluteAlignment.CenterLeft) { run(right) }
            }
        }
        Box(
            Modifier.fillMaxWidth()
                .absoluteOffset { androidx.compose.ui.unit.IntOffset(offset.value.toInt(), 0) }
                .background(contentBackground, RoundedCornerShape(corner))
                .pointerInput(left != null, right != null, fullSwipe, width) {
                    detectHorizontalDragGestures(
                        onDragStart = { openKey.value = rowKey },
                        onDragEnd = {
                            val x = offset.value
                            val full = width * 0.5f
                            when {
                                fullSwipe && x <= -full && left != null -> run(left)
                                fullSwipe && x >= full && right != null -> run(right)
                                x < -reveal / 2 && left != null -> scope.launch { offset.animateTo(-reveal, spring) }
                                x > reveal / 2 && right != null -> scope.launch { offset.animateTo(reveal, spring) }
                                else -> close()
                            }
                        },
                        onDragCancel = { close() },
                        onHorizontalDrag = { change, d ->
                            change.consume()
                            val maxLeft = if (left == null) 0f else if (fullSwipe) width.toFloat() else reveal * 1.25f
                            val maxRight = if (right == null) 0f else if (fullSwipe) width.toFloat() else reveal * 1.25f
                            scope.launch { offset.snapTo((offset.value + d).coerceIn(-maxLeft, maxRight)) }
                        },
                    )
                }
        ) {
            content()
            // While open, a tap on the row just closes it.
            if (offset.value != 0f) {
                Box(Modifier.matchParentSize().clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                ) { close() })
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.ActionCell(
    a: SwipeAction, w: androidx.compose.ui.unit.Dp, align: Alignment, onClick: () -> Unit,
) {
    Column(
        Modifier.align(align).width(w).fillMaxHeight().clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        androidx.compose.material3.Icon(a.icon, contentDescription = null, tint = a.fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(a.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = a.fg, maxLines = 1)
    }
}
