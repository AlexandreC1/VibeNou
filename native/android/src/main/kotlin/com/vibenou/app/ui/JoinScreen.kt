package com.vibenou.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vibenou.core.me.ANSWER_LIMIT
import com.vibenou.core.me.Gender
import com.vibenou.core.me.JoinModel
import com.vibenou.core.me.JoinNotice
import com.vibenou.core.me.JoinState
import com.vibenou.core.me.JoinStep
import com.vibenou.core.me.Seeking
import com.vibenou.core.people.Interest
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.PromptId

@Composable
fun JoinScreen(
    state: JoinState,
    model: JoinModel,
    onPhoneOnly: Boolean,
    savedPhoto: ByteArray?,
    photoFailed: Boolean,
    onPickPhoto: () -> Unit,
    onNext: () -> Unit,
    onSendAgain: () -> Unit,
    onBack: () -> Unit,
) {
    val copy = LocalCopy.current
    val edges = LocalEdges.current
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    LaunchedEffect(state.step) {
        focus.clearFocus()
        scroll.scrollTo(0)
    }
    val go = {
        focus.clearFocus()
        onNext()
    }
    Column(Modifier.fillMaxSize().background(Tone.Page).padding(bottom = maxOf(edges.bottom, edges.keyboard))) {
        Progress(state, onBack)
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 24.dp)) {
            Words(copy.title(state.step), Type.title(), modifier = Modifier.semantics { heading() })
            val note = copy.note(state.step, state.session?.email ?: state.email)
            if (note.isNotEmpty()) Words(note, Type.body(17), Tone.Quiet, Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(20.dp))
            when (state.step) {
                JoinStep.Account -> Account(state, model, onPhoneOnly, go)
                JoinStep.About -> About(state, model, go)
                JoinStep.Seeking -> Seek(state, model)
                JoinStep.Interests -> Likes(state, model)
                JoinStep.Words -> Lines(state, model)
                JoinStep.Photo -> Picture(state, model, savedPhoto, photoFailed, onPickPhoto)
                JoinStep.Confirm -> {
                    LinkAction(copy.sendAgain, enabled = !state.busy, onClick = onSendAgain)
                    LinkAction(copy.later, enabled = !state.busy, onClick = model::later)
                }
            }
        }
        Rule()
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            state.notice?.let { notice ->
                val live = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }
                if (notice == JoinNotice.SentAgain) Words(copy.notice(notice), Type.body(16, strong = true), modifier = live)
                else Trouble(copy.notice(notice), live)
            }
            val text = when {
                state.busy -> copy.saving
                state.step == JoinStep.Account -> copy.createAccount
                state.step == JoinStep.Confirm -> copy.confirmed
                state.editing || state.step == JoinStep.Photo -> copy.save
                else -> copy.next
            }
            MainAction(text, Modifier.fillMaxWidth(), enabled = !state.busy, onClick = go)
        }
    }
}

@Composable
private fun Progress(state: JoinState, onBack: () -> Unit) {
    val copy = LocalCopy.current
    val top = LocalEdges.current.top
    Row(
        Modifier.fillMaxWidth().padding(start = if (state.canGoBack) 6.dp else 20.dp, end = 20.dp, top = top).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.canGoBack) IconAction(Glyph.Back, copy.back, onClick = onBack)
        val place = if (state.editing) copy.myProfile else copy.step(state.position + 1, state.steps.size)
        Words(place, Type.control(16, cap = 1.4f), maxLines = 1)
    }
    if (!state.editing) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(Tone.Line)) {
            Box(Modifier.fillMaxWidth((state.position + 1f) / state.steps.size).height(3.dp).background(Tone.Ink))
        }
    }
}

@Composable
private fun Account(state: JoinState, model: JoinModel, onPhoneOnly: Boolean, onGo: () -> Unit) {
    val copy = LocalCopy.current
    var shown by remember { mutableStateOf(false) }
    if (onPhoneOnly) {
        Words(
            copy.onPhoneOnly, Type.body(16),
            modifier = Modifier.fillMaxWidth().background(Tone.Soft, RoundedCornerShape(12.dp)).padding(14.dp),
        )
        Spacer(Modifier.height(18.dp))
    }
    Field(
        state.email, copy.email, model::email,
        wrong = state.notice == JoinNotice.NeedEmail || state.notice == JoinNotice.EmailTaken,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, autoCorrect = false),
    )
    Spacer(Modifier.height(18.dp))
    Field(
        state.password, copy.password, model::password,
        wrong = state.notice == JoinNotice.NeedPassword || state.notice == JoinNotice.WeakPassword,
        note = copy.passwordRule,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go, autoCorrect = false),
        actions = KeyboardActions(onGo = { onGo() }),
        transform = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        trailing = {
            LinkAction(if (shown) copy.hide else copy.show, Modifier.padding(start = 10.dp)) { shown = !shown }
        },
    )
}

@Composable
private fun About(state: JoinState, model: JoinModel, onGo: () -> Unit) {
    val copy = LocalCopy.current
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
    Field(state.draft.name, copy.name, model::name, wrong = state.notice == JoinNotice.NeedName, keyboard = words, note = copy.nameNote)
    Spacer(Modifier.height(18.dp))
    Field(
        state.ageText, copy.age, model::age,
        wrong = state.notice == JoinNotice.NeedAge || state.notice == JoinNotice.TooYoung,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
    )
    Spacer(Modifier.height(18.dp))
    Field(state.draft.from, copy.from, model::from, keyboard = words)
    Spacer(Modifier.height(18.dp))
    Field(
        state.draft.livesIn, copy.livesIn, model::livesIn,
        wrong = state.notice == JoinNotice.NeedPlace,
        keyboard = words.copy(imeAction = ImeAction.Go),
        actions = KeyboardActions(onGo = { onGo() }),
        note = copy.livesInNote,
    )
}

@Composable
private fun Seek(state: JoinState, model: JoinModel) {
    val copy = LocalCopy.current
    val head = Modifier.padding(bottom = 4.dp).semantics { heading() }
    Words(copy.iAm, Type.body(18, strong = true), modifier = head)
    Column(Modifier.selectableGroup()) {
        Gender.entries.forEach { gender -> ChoiceRow(copy.gender(gender), null, gender == state.draft.gender) { model.gender(gender) } }
    }
    Rule(Modifier.padding(vertical = 16.dp))
    Words(copy.seeking, Type.body(18, strong = true), modifier = head)
    Column(Modifier.selectableGroup()) {
        Seeking.entries.forEach { who -> ChoiceRow(copy.seeking(who), null, who == state.draft.seeking) { model.seeking(who) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Likes(state: JoinState, model: JoinModel) {
    val copy = LocalCopy.current
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Interest.entries.forEach { interest ->
            Chip(copy.interest(interest).replaceFirstChar { it.uppercase() }, interest in state.draft.interests) { model.interest(interest) }
        }
    }
}

@Composable
private fun Lines(state: JoinState, model: JoinModel) {
    val copy = LocalCopy.current
    Column(Modifier.selectableGroup()) {
        PromptId.entries.forEachIndexed { index, prompt ->
            if (index > 0) Rule()
            val chosen = prompt == state.prompt
            val answer = state.draft.words[prompt].orEmpty()
            ChoiceRow(copy.prompt(prompt), if (chosen) null else answer.ifEmpty { null }, chosen) { model.prompt(prompt) }
            if (chosen) {
                LongField(answer, copy.prompt(prompt), ANSWER_LIMIT, model::answer, Modifier.padding(bottom = 16.dp))
            }
        }
    }
}

@Composable
private fun Picture(state: JoinState, model: JoinModel, saved: ByteArray?, failed: Boolean, onPick: () -> Unit) {
    val copy = LocalCopy.current
    val photo = state.photo?.card ?: saved
    if (photo != null) {
        MyPicture(photo, Modifier.fillMaxWidth().aspectRatio(1.1f).clip(RoundedCornerShape(14.dp)))
        Spacer(Modifier.height(14.dp))
    }
    SecondAction(if (photo == null) copy.addPhoto else copy.changePhoto, Modifier.fillMaxWidth(), enabled = !state.busy, onClick = onPick)
    if (failed) Trouble(copy.photoFailed, Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
    Words(copy.photoNote, Type.body(15), Tone.Quiet, Modifier.padding(top = 10.dp))
    Rule(Modifier.padding(top = 20.dp, bottom = 18.dp))
    Words(copy.whoSeesMe, Type.body(18, strong = true), modifier = Modifier.padding(bottom = 4.dp).semantics { heading() })
    Column(Modifier.selectableGroup()) {
        PhotoChoice.entries.forEach { choice ->
            ChoiceRow(copy.choice(choice), copy.choiceMeaning(choice), choice == state.draft.photoChoice) { model.photoChoice(choice) }
        }
    }
}
