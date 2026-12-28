package com.vibenou.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.vibenou.core.people.Moment
import com.vibenou.core.people.NOTE_LIMIT
import com.vibenou.core.people.PhotoRef
import com.vibenou.core.people.ShutterLevel
import com.vibenou.core.people.Writing
import com.vibenou.core.text.Language

@Composable
fun Sheet(ground: Color, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val look = LocalLook.current
    val edges = LocalEdges.current
    val rise = remember { Animatable(if (look.reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, spring(0.9f, 420f)) }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = rise.value.coerceIn(0f, 1f) }
                .background(Paint.NightDeep.copy(alpha = 0.62f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(top = edges.top + 24.dp)
                .graphicsLayer { translationY = (1f - rise.value) * size.height }
                .background(ground, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = maxOf(edges.bottom, edges.keyboard) + 18.dp),
        ) { content() }
    }
}

@Composable
fun WriteSheet(
    writing: Writing,
    onText: (String) -> Unit,
    onSend: () -> Unit,
    onDismiss: () -> Unit,
    focusOnStart: Boolean = true,
) {
    val copy = LocalCopy.current
    val paint = writing.person.house.paint
    Sheet(paint.trim, onDismiss) {
        if (writing.sent) {
            Sent(writing, onDismiss)
        } else {
            val said = writing.person.moments.filterIsInstance<Moment.Words>().firstOrNull { it.prompt == writing.prompt }
            if (said != null) {
                Words("${writing.person.name}. ${copy.prompt(said.prompt)}", Type.body(16, strong = true), Paint.Night)
                Spacer(Modifier.height(6.dp))
                Words(said.answer, Type.display(24, 28), Paint.Night)
            } else {
                Words("${copy.write} ${writing.person.name}", Type.display(36, 40), Paint.Night, Modifier.semantics { heading() })
            }
            Spacer(Modifier.height(20.dp))
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { if (focusOnStart) focus.requestFocus() }
            BasicTextField(
                value = writing.text,
                onValueChange = onText,
                textStyle = Type.body(21).copy(color = Paint.Night),
                cursorBrush = SolidColor(paint.shutter),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = copy.answerHint },
                decorationBox = { inner ->
                    Box(
                        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp))
                            .heightIn(min = 124.dp).padding(18.dp),
                    ) {
                        if (writing.text.isEmpty()) Words(copy.answerHint, Type.body(21), Paint.Night.copy(alpha = 0.6f))
                        inner()
                    }
                },
            )
            if (writing.failed) {
                Words(
                    copy.sendFailed, Type.body(16, strong = true), Color(0xFFA3240F),
                    Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            val left = NOTE_LIMIT - writing.text.length
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                QuietAction(copy.close, Paint.Night, Modifier.padding(end = 20.dp), onClick = onDismiss)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (left < 60) Words(left.toString(), Type.body(15, strong = true), Paint.Night, Modifier.padding(end = 16.dp))
                }
                SolidAction(copy.send, Paint.Night, Paint.Shell, enabled = writing.canSend, onClick = onSend)
            }
        }
    }
}

@Composable
private fun Sent(writing: Writing, onDismiss: () -> Unit) {
    val copy = LocalCopy.current
    val look = LocalLook.current
    val paint = writing.person.house.paint
    val meet = remember { Animatable(if (look.reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) { meet.animateTo(1f, spring(0.62f, 170f)) }
    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        MeetingMark(Modifier.padding(start = 14.dp).size(112.dp)) { meet.value }
        Spacer(Modifier.height(10.dp))
        Words(copy.sent, Type.display(48, 50), Paint.Night)
        if (writing.person.isSample) {
            Spacer(Modifier.height(8.dp))
            Words(copy.sentSample, Type.body(18), Paint.Night)
        }
        Spacer(Modifier.height(24.dp))
        SolidAction(copy.close, Paint.Night, Paint.Shell, Modifier.fillMaxWidth(), onClick = onDismiss)
    }
}

@Composable
fun MyShuttersSheet(
    level: ShutterLevel,
    language: Language,
    signedInAs: String?,
    onLevel: (ShutterLevel) -> Unit,
    onLanguage: (Language) -> Unit,
    onAccount: () -> Unit,
    onDismiss: () -> Unit,
) {
    val copy = LocalCopy.current
    val look = LocalLook.current
    val ink = Paint.Shell
    val time = if (look.reducedMotion) 0 else 520
    val swing by animateFloatAsState(level.swing, tween(time))
    val tilt by animateFloatAsState(level.tilt, tween(time))
    Sheet(Paint.Night, onDismiss) {
        Words(copy.myShutters, Type.display(38, 42), ink, Modifier.semantics { heading() })
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.fillMaxWidth().background(Paint.Mango, RoundedCornerShape(20.dp)).padding(horizontal = 26.dp, vertical = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            ShutteredWindow(
                painter = if (level == ShutterLevel.Open) look.photo(PhotoRef.Jacket) else look.veil(PhotoRef.Jacket),
                color = Paint.Coral,
                trim = Color(0xFFFFE9BD),
                swing = { swing },
                tilt = { tilt },
                shape = ArchShape(22.dp, 3.dp),
                modifier = Modifier.fillMaxWidth().height(236.dp),
                alignment = Alignment.TopCenter,
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShutterLevel.entries.forEach { option ->
                val on = option == level
                Box(
                    Modifier.weight(1f).press { onLevel(option) }
                        .background(if (on) ink else Paint.NightSoft, RoundedCornerShape(50))
                        .heightIn(min = 52.dp).semantics { selected = on },
                    contentAlignment = Alignment.Center,
                ) { Words(copy.shutterName(option), Type.body(17, strong = true), if (on) Paint.Night else ink) }
            }
        }
        Spacer(Modifier.height(14.dp))
        Words(copy.shutterMeaning(level), Type.body(18), ink, Modifier.heightIn(min = 76.dp))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Languages(language, ink, onLanguage)
        }
        QuietAction(if (signedInAs != null) copy.signOut else copy.signIn, Paint.Mango, onClick = onAccount)
    }
}
