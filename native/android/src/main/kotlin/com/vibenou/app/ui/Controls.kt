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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp

data class Edges(val top: Dp = 0.dp, val bottom: Dp = 0.dp, val keyboard: Dp = 0.dp)

val LocalEdges = staticCompositionLocalOf { Edges() }

private val corner = RoundedCornerShape(14.dp)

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
    val ground = if (!filled) Tone.Page else if (enabled) Tone.Ink else Tone.Quiet
    val ink = if (filled) Color.White else Tone.Ink
    Row(
        modifier.press(enabled, onClick)
            .then(if (label == text) Modifier else Modifier.semantics { contentDescription = label })
            .background(ground, corner)
            .then(if (filled) Modifier else Modifier.border(1.5.dp, Tone.Edge, corner))
            .heightIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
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
fun IconAction(glyph: Glyph, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.press(onClick = onClick).size(48.dp).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(glyph) }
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
                .pointerInput(Unit) { detectTapGestures { focus.requestFocus() } }
                .padding(bottom = if (note == null) 6.dp else 2.dp),
        )
        if (note != null) Words(note, Type.body(15), Tone.Quiet, Modifier.padding(bottom = 8.dp))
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
                        .border(if (focused || wrong) 2.dp else 1.5.dp, edge, RoundedCornerShape(12.dp))
                        .heightIn(min = 54.dp)
                        .padding(start = 14.dp, end = 12.dp),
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
            .background(if (chosen) Tone.Ink else Tone.Page, CircleShape)
            .border(1.5.dp, if (chosen) Tone.Ink else Tone.Edge, CircleShape)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chosen) {
            Icon(Glyph.Check, tint = Color.White, size = 18.dp)
            Spacer(Modifier.width(7.dp))
        }
        Words(text, Type.body(17, strong = true), if (chosen) Color.White else Tone.Ink)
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
) {
    Column(modifier) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            textStyle = Type.body(18).copy(color = Tone.Ink),
            cursorBrush = SolidColor(Tone.Ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth()
                        .border(2.dp, if (wrong) Tone.Alert else Tone.Ink, RoundedCornerShape(12.dp))
                        .heightIn(min = 104.dp)
                        .padding(14.dp),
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
fun Notice(title: String, note: String, action: String?, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Tone.Page).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = LocalEdges.current.top + 24.dp, bottom = 24.dp),
    ) {
        Words(title, Type.title(), modifier = Modifier.semantics { heading() })
        if (note.isNotEmpty()) Words(note, Type.body(17), Tone.Quiet, Modifier.padding(top = 10.dp))
        if (action != null) {
            Spacer(Modifier.height(24.dp))
            MainAction(action, Modifier.fillMaxWidth(), onClick = onAction)
        }
    }
}
