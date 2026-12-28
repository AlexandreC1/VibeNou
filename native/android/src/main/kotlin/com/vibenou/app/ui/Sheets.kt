package com.vibenou.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vibenou.core.people.Delivery
import com.vibenou.core.people.Moment
import com.vibenou.core.people.NOTE_LIMIT
import com.vibenou.core.people.Writing
import com.vibenou.core.text.Language

@Composable
fun Sheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val still = LocalLook.current.reducedMotion
    val edges = LocalEdges.current
    val rise = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = rise.value }
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(top = edges.top + 16.dp)
                .graphicsLayer { translationY = (1f - rise.value) * size.height }
                .background(Tone.Page, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = maxOf(edges.bottom, edges.keyboard) + 14.dp),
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
    Sheet(onDismiss) {
        if (writing.over) {
            Sent(writing, onDismiss)
            return@Sheet
        }
        Words("${copy.write} ${writing.person.name}", Type.title(24), modifier = Modifier.semantics { heading() })
        writing.person.moments.filterIsInstance<Moment.Words>().firstOrNull { it.prompt == writing.prompt }?.let { said ->
            Words(copy.prompt(said.prompt), Type.body(15, strong = true), Tone.Quiet, Modifier.padding(top = 10.dp))
            Words(said.answer, Type.body(18), modifier = Modifier.padding(top = 2.dp))
        }
        Words(copy.answerHint, Type.body(16, strong = true), modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
        val refused = writing.delivery == Delivery.Refused
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { if (focusOnStart) focus.requestFocus() }
        LongField(
            writing.text, copy.answerHint, NOTE_LIMIT, onText,
            wrong = refused, byHand = true, focus = focus,
        )
        if (refused) Trouble(copy.gone, Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondAction(copy.close, Modifier.weight(0.4f), onClick = onDismiss)
            MainAction(copy.send, Modifier.weight(0.6f), enabled = writing.canSend, onClick = onSend)
        }
    }
}

@Composable
private fun Sent(writing: Writing, onDismiss: () -> Unit) {
    val copy = LocalCopy.current
    val waiting = writing.delivery == Delivery.Waiting
    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Envelope(Modifier.padding(top = 4.dp).size(176.dp, 112.dp).clip(RoundedCornerShape(5.dp)), if (waiting) null else Glyph.Check, 40.dp)
        Words(if (waiting) copy.willLeave else copy.sent, Type.title(), modifier = Modifier.padding(top = 10.dp))
        val note = when {
            writing.person.isSample -> copy.sentSample
            else -> copy.writeAgain(writing.person.name)
        }
        Words(note, Type.body(17), Tone.Quiet, Modifier.padding(top = 6.dp))
    }
    Spacer(Modifier.height(22.dp))
    MainAction(copy.close, Modifier.fillMaxWidth(), onClick = onDismiss)
}

@Composable
fun LanguageSheet(current: Language, onPick: (Language) -> Unit, onDismiss: () -> Unit) {
    Sheet(onDismiss) {
        Words(LocalCopy.current.language, Type.title(24), modifier = Modifier.padding(bottom = 8.dp).semantics { heading() })
        Language.entries.forEach { language ->
            ChoiceRow(language.ownName, null, language == current) { onPick(language) }
        }
    }
}
