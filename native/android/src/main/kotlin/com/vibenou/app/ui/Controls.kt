package com.vibenou.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class Edges(val top: Dp = 0.dp, val bottom: Dp = 0.dp, val keyboard: Dp = 0.dp)

val LocalEdges = staticCompositionLocalOf { Edges() }

fun Modifier.press(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) 0.97f else 1f, tween(120))
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(source, null, enabled, role = Role.Button, onClick = onClick)
}

@Composable
fun Words(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(text, modifier, style.copy(color = color), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun SolidAction(
    text: String,
    ground: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .press(enabled, onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .background(ground, RoundedCornerShape(50))
            .heightIn(min = 60.dp)
            .padding(horizontal = 28.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Words(text, Type.body(19, strong = true), ink) }
}

@Composable
fun QuietAction(text: String, ink: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.press(enabled, onClick).defaultMinSize(48.dp, 48.dp),
        contentAlignment = Alignment.Center,
    ) { Words(text, Type.body(17, strong = true), ink) }
}

@Composable
fun MeetingActions(
    left: String,
    right: String,
    leftGround: Color,
    leftInk: Color,
    rightGround: Color,
    rightInk: Color,
    meet: Color,
    modifier: Modifier = Modifier,
    rightLabel: String = right,
    onLeft: () -> Unit,
    onRight: () -> Unit,
) {
    val split = 0.33f
    val lap = 40.dp
    Box(
        modifier.fillMaxWidth().heightIn(min = 64.dp).drawBehind {
            val r = CornerRadius(size.height / 2)
            val edge = size.width * split
            val half = lap.toPx() / 2
            val a = Path().apply { addRoundRect(RoundRect(0f, 0f, edge + half, size.height, r)) }
            val b = Path().apply { addRoundRect(RoundRect(edge - half, 0f, size.width, size.height, r)) }
            drawPath(a, leftGround)
            drawPath(b, rightGround)
            drawPath(Path.combine(PathOperation.Intersect, a, b), meet)
        },
    ) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(split).heightIn(min = 64.dp).press(onClick = onLeft).padding(start = 10.dp, end = 26.dp),
                contentAlignment = Alignment.Center,
            ) { Words(left, Type.label(cap = 1.1f), leftInk, maxLines = 1) }
            Box(
                Modifier.weight(1f - split).heightIn(min = 64.dp).press(onClick = onRight)
                    .padding(start = 34.dp, end = 18.dp)
                    .semantics { contentDescription = rightLabel },
                contentAlignment = Alignment.Center,
            ) { Words(right, Type.label(cap = 1.1f), rightInk, maxLines = 1) }
        }
    }
}

@Composable
fun Field(
    value: String,
    label: String,
    onChange: (String) -> Unit,
    ink: Color,
    ground: Color,
    accent: Color,
    modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    transform: VisualTransformation = VisualTransformation.None,
    onFocus: (Boolean) -> Unit = {},
    trailing: @Composable (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val lit by animateFloatAsState(if (focused) 1f else 0f, tween(180))
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = Type.body(19).copy(color = ink),
        cursorBrush = SolidColor(accent),
        keyboardOptions = keyboard,
        keyboardActions = actions,
        visualTransformation = transform,
        modifier = modifier.fillMaxWidth()
            .onFocusChanged { focused = it.isFocused; onFocus(it.isFocused) }
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth()
                    .drawBehind {
                        drawRoundRect(ground, cornerRadius = CornerRadius(14.dp.toPx()))
                        val inset = 16.dp.toPx()
                        drawRoundRect(
                            accent.copy(alpha = lit),
                            Offset(inset, size.height - 2.5.dp.toPx()),
                            Size((size.width - inset * 2) * lit, 2.5.dp.toPx()),
                            CornerRadius(2.dp.toPx()),
                        )
                    }
                    .heightIn(min = 58.dp)
                    .padding(start = 18.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).padding(vertical = 14.dp)) {
                    if (value.isEmpty()) Words(label, Type.body(19), ink.copy(alpha = 0.72f))
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}
