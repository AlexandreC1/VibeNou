package com.vibenou.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vibenou.core.chat.Line

data class Edges(val top: Dp = 0.dp, val bottom: Dp = 0.dp, val keyboard: Dp = 0.dp)

val LocalEdges = staticCompositionLocalOf { Edges() }

private val corner = CircleShape

fun Modifier.press(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val dim by animateFloatAsState(if (down) 0.62f else 1f, tween(90))
    graphicsLayer { alpha = dim }.clickable(source, null, enabled, role = Role.Button, onClick = onClick)
}

@Composable
fun Words(
    text: String,
    style: TextStyle,
    color: Color = Tone.Ink,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(text, modifier, style.copy(color = color), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Rule(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(Tone.Line))

@Composable
fun MainAction(
    text: String,
    modifier: Modifier = Modifier,
    glyph: Glyph? = null,
    label: String = text,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = Action(text, true, modifier, glyph, label, enabled, onClick)

@Composable
fun SecondAction(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Action(text, false, modifier, null, text, enabled, onClick)

@Composable
private fun Action(
    text: String,
    filled: Boolean,
    modifier: Modifier,
    glyph: Glyph?,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val ground = if (!filled) Tone.Soft else if (enabled) Tone.Fill else Tone.Edge
    val ink = if (filled) Tone.OnFill else Tone.Ink
    Row(
        modifier.press(enabled, onClick)
            .then(if (label == text) Modifier else Modifier.semantics { contentDescription = label })
            .background(ground, corner)
            .then(if (filled) Modifier else Modifier.border(1.4.dp, Tone.Edge, corner))
            .heightIn(min = 56.dp)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            Icon(glyph, tint = ink, size = 20.dp)
            Spacer(Modifier.width(9.dp))
        }
        Words(text, Type.control().copy(textAlign = TextAlign.Center), ink, maxLines = 2)
    }
}

@Composable
fun LinkAction(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.press(enabled, onClick).heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        Words(text, Type.body(16, strong = true).copy(textDecoration = TextDecoration.Underline))
    }
}

@Composable
fun IconAction(glyph: Glyph, label: String, modifier: Modifier = Modifier, tint: Color = Tone.Ink, onClick: () -> Unit) {
    Box(
        modifier.press(onClick = onClick).size(48.dp).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(glyph, tint = tint) }
}

@Composable
fun ChoiceRow(text: String, note: String?, chosen: Boolean, onChoose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(chosen, remember { MutableInteractionSource() }, null, role = Role.RadioButton, onClick = onChoose)
            .heightIn(min = 56.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = if (note == null) Alignment.CenterVertically else Alignment.Top,
    ) {
        Box(
            Modifier.size(24.dp).border(if (chosen) 7.dp else 2.dp, if (chosen) Tone.Ink else Tone.Edge, CircleShape),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Words(text, Type.body(17, strong = true))
            if (note != null) Words(note, Type.body(16), Tone.Quiet, Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
fun Field(
    value: String,
    label: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    wrong: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    transform: VisualTransformation = VisualTransformation.None,
    note: String? = null,
    focus: FocusRequester = remember { FocusRequester() },
    trailing: @Composable (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val edge = when {
        wrong -> Tone.Alert
        focused -> Tone.Ink
        else -> Tone.Edge
    }
    Column(modifier.fillMaxWidth()) {
        Words(
            label, Type.body(16, strong = true),
            modifier = Modifier.clearAndSetSemantics {}
                .pointerInput(Unit) { detectTapGestures { focus.requestFocus() } },
        )
        if (note != null) Words(note, Type.body(15), Tone.Quiet, Modifier.padding(top = 2.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = Type.body(18).copy(color = Tone.Ink),
            cursorBrush = SolidColor(Tone.Ink),
            keyboardOptions = keyboard,
            keyboardActions = actions,
            visualTransformation = transform,
            modifier = Modifier.fillMaxWidth()
                .focusRequester(focus)
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label },
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth()
                        .drawBehind {
                            val thick = (if (focused || wrong) 3.dp else 1.5.dp).toPx()
                            drawLine(edge, Offset(0f, size.height - thick / 2), Offset(size.width, size.height - thick / 2), thick)
                        }
                        .heightIn(min = 50.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f).padding(vertical = 12.dp)) { inner() }
                    trailing?.invoke()
                }
            },
        )
    }
}

@Composable
fun Trouble(text: String, modifier: Modifier = Modifier) {
    Row(modifier) {
        Icon(Glyph.Alert, Modifier.padding(top = 1.dp), Tone.Alert, 20.dp)
        Spacer(Modifier.width(8.dp))
        Words(text, Type.body(16, strong = true), Tone.Alert)
    }
}

@Composable
fun Chip(text: String, chosen: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.toggleable(chosen, remember { MutableInteractionSource() }, null, role = Role.Checkbox) { onToggle() }
            .background(if (chosen) Tone.Page else Tone.Soft, CircleShape)
            .circled(chosen)
            .heightIn(min = 50.dp)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Words(text, Type.body(18, strong = true)) }
}

@Composable
fun Pick(text: String, chosen: Boolean, onChoose: () -> Unit) {
    Box(
        Modifier.selectable(chosen, remember { MutableInteractionSource() }, null, role = Role.RadioButton, onClick = onChoose)
            .background(if (chosen) Tone.Page else Tone.Soft, CircleShape)
            .circled(chosen)
            .heightIn(min = 58.dp)
            .padding(horizontal = 26.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Words(text, Type.body(20, strong = true)) }
}

private class DateShape(private val shape: String, private val quiet: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val typed = text.text
        val shown = buildAnnotatedString {
            shape.forEachIndexed { index, letter ->
                if (index == 2 || index == 4) withStyle(SpanStyle(if (index < typed.length) Color.Unspecified else quiet)) { append(" / ") }
                if (index < typed.length) append(typed[index]) else withStyle(SpanStyle(quiet)) { append(letter) }
            }
        }
        val places = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset + (if (offset >= 2) 3 else 0) + (if (offset >= 4) 3 else 0)
            override fun transformedToOriginal(offset: Int) = (offset - (if (offset > 2) minOf(3, offset - 2) else 0) - (if (offset > 7) minOf(3, offset - 7) else 0)).coerceIn(0, typed.length)
        }
        return TransformedText(shown, places)
    }
}

@Composable
fun Blank(
    value: String,
    label: String,
    onChange: (String) -> Unit,
    after: String? = null,
    note: String? = null,
    shape: String? = null,
    wrong: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
) {
    val quiet = Tone.Quiet
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val edge = if (wrong) Tone.Alert else if (focused) Tone.Ink else Tone.Edge
    val lead = Modifier.clearAndSetSemantics {}.pointerInput(Unit) { detectTapGestures { focus.requestFocus() } }
    val field: @Composable (Modifier) -> Unit = { place ->
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = if (shape == null) Type.pen(27, line = 1.7f, cap = 1.35f).copy(color = Tone.Ink) else Type.body(21).copy(color = Tone.Ink),
            visualTransformation = if (shape == null) VisualTransformation.None else remember(shape, quiet) { DateShape(shape, quiet) },
            cursorBrush = SolidColor(Tone.Ink),
            keyboardOptions = keyboard,
            keyboardActions = actions,
            modifier = place.focusRequester(focus).onFocusChanged { focused = it.isFocused }.semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth()
                        .drawBehind {
                            val thick = (if (focused || wrong) 3.dp else 1.5.dp).toPx()
                            val y = size.height - 5.dp.toPx()
                            drawLine(edge, Offset(0f, y), Offset(size.width, y), thick, StrokeCap.Round)
                        }
                        .heightIn(min = 56.dp)
                        .padding(start = 6.dp, end = 6.dp, bottom = if (shape == null) 0.dp else 12.dp),
                    contentAlignment = Alignment.BottomStart,
                ) { inner() }
            },
        )
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        if (largeText()) {
            Words(label, Type.body(20), modifier = lead)
            field(Modifier.fillMaxWidth())
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Words(label, Type.body(20), modifier = lead.padding(bottom = 10.dp, end = 10.dp))
                field(Modifier.weight(1f))
                if (after != null) Words(after, Type.body(20), modifier = Modifier.padding(start = 10.dp, bottom = 10.dp))
            }
        }
        if (note != null) Words(note, Type.body(15), Tone.Quiet, Modifier.padding(top = 2.dp))
    }
}

@Composable
fun LongField(
    value: String,
    label: String,
    limit: Int,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    wrong: Boolean = false,
    byHand: Boolean = false,
    rows: Int = 3,
    focus: FocusRequester = remember { FocusRequester() },
) {
    val hand = byHand && handles(value)
    val style = if (hand) Type.pen(25) else Type.body(18).let { it.copy(lineHeight = it.fontSize * 1.7f, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.None)) }
    val line = if (wrong) Tone.Alert else Tone.Edge
    val step = with(LocalDensity.current) { style.lineHeight.toDp() }
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    Column(modifier) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            textStyle = style.copy(color = Tone.Ink),
            cursorBrush = SolidColor(Tone.Ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            onTextLayout = { laid = it },
            modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = step * rows + 8.dp).drawBehind {
                        laid?.let { rules(it, line, rows) }
                    },
                ) { inner() }
            },
        )
        val left = limit - value.length
        if (left < 60) Words(left.toString(), Type.body(15), Tone.Quiet, Modifier.padding(top = 6.dp))
    }
}

@Composable
fun TickRow(text: String, note: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    val box = RoundedCornerShape(6.dp)
    Row(
        Modifier.fillMaxWidth()
            .toggleable(on, remember { MutableInteractionSource() }, null, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = 52.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = if (note == null) Alignment.CenterVertically else Alignment.Top,
    ) {
        Box(
            Modifier.size(24.dp).background(if (on) Tone.Ink else Tone.Page, box).border(2.dp, if (on) Tone.Ink else Tone.Edge, box),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(Glyph.Check, tint = Color.White, size = 18.dp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Words(text, Type.body(17))
            if (note != null) Words(note, Type.body(15), Tone.Quiet, Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
fun Notice(title: String, note: String, action: String?, byHand: Boolean = false, onAction: () -> Unit) {
    Scene(title, note, byHand) {
        if (action != null) {
            Spacer(Modifier.height(24.dp))
            MainAction(action, Modifier.fillMaxWidth(), onClick = onAction)
        }
    }
}
