package com.vibenou.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vibenou.core.auth.ProofNotice
import com.vibenou.core.auth.ResetNotice
import com.vibenou.core.auth.ResetState
import com.vibenou.core.auth.SignInState
import com.vibenou.core.auth.StepPage
import com.vibenou.core.auth.StepState
import com.vibenou.core.chat.AlertChoice
import com.vibenou.core.me.LeaveState

@Composable
private fun Task(
    place: String,
    title: String,
    page: Any,
    notice: String?,
    action: String,
    enabled: Boolean,
    onAction: () -> Unit,
    onBack: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val copy = LocalCopy.current
    val edges = LocalEdges.current
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    LaunchedEffect(page) {
        focus.clearFocus()
        scroll.scrollTo(0)
    }
    Bars()
    Column(Modifier.fillMaxSize().background(Tone.Page).padding(bottom = maxOf(edges.bottom, edges.keyboard))) {
        Row(
            Modifier.fillMaxWidth().padding(start = if (onBack != null) 6.dp else 20.dp, end = 20.dp, top = edges.top).heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) IconAction(Glyph.Back, copy.back, onClick = onBack)
            Words(place, Type.control(16, cap = 1.4f), maxLines = 1)
        }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 24.dp)) {
            Words(title, Type.title(), modifier = Modifier.semantics { heading() })
            content()
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            if (notice != null) {
                Trouble(notice, Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
            }
            MainAction(action, Modifier.fillMaxWidth(), enabled = enabled) {
                focus.clearFocus()
                onAction()
            }
        }
    }
}

@Composable
private fun Paragraph(text: String) = Words(text, Type.body(17), modifier = Modifier.padding(top = 10.dp))

@Composable
private fun PasswordField(
    value: String,
    label: String,
    wrong: Boolean,
    onChange: (String) -> Unit,
    onGo: () -> Unit,
    then: FocusRequester? = null,
) {
    val copy = LocalCopy.current
    var shown by remember { mutableStateOf(false) }
    Field(
        value, label, onChange,
        wrong = wrong,
        keyboard = KeyboardOptions(
            keyboardType = KeyboardType.Password, imeAction = if (then == null) ImeAction.Go else ImeAction.Next, autoCorrect = false,
        ),
        actions = KeyboardActions(onGo = { onGo() }, onNext = { then?.requestFocus() }),
        transform = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        trailing = {
            LinkAction(if (shown) copy.hide else copy.show, Modifier.padding(start = 10.dp)) { shown = !shown }
        },
    )
}

@Composable
private fun CodeField(
    value: String,
    wrong: Boolean,
    onChange: (String) -> Unit,
    onGo: () -> Unit,
    spare: Boolean = true,
    focus: FocusRequester = remember { FocusRequester() },
) {
    val copy = LocalCopy.current
    Field(
        value, copy.codeLabel, onChange,
        wrong = wrong,
        note = if (spare) copy.codeLost else null,
        focus = focus,
        keyboard = KeyboardOptions(
            keyboardType = if (spare) KeyboardType.Ascii else KeyboardType.Number, imeAction = ImeAction.Go, autoCorrect = false,
        ),
        actions = KeyboardActions(onGo = { onGo() }),
    )
}

private val ProofNotice?.aboutCode get() = this is ProofNotice.WrongCode

@Composable
fun CodeScreen(state: SignInState, onCode: (String) -> Unit, onGo: () -> Unit, onBack: () -> Unit) {
    val copy = LocalCopy.current
    Task(
        state.halfway?.email.orEmpty(), copy.codeTitle, "code", state.codeNotice?.let(copy::proof),
        if (state.busy) copy.entering else copy.enter, !state.busy && state.code.isNotBlank(), onGo, onBack,
    ) {
        Paragraph(copy.codeNote)
        Spacer(Modifier.height(22.dp))
        CodeField(state.code, state.codeNotice.aboutCode, onCode, onGo)
    }
}

@Composable
fun ResetScreen(
    state: ResetState,
    busyText: String,
    onCode: (String) -> Unit,
    onPassword: (String) -> Unit,
    onGo: () -> Unit,
    onAgain: () -> Unit,
    onBack: () -> Unit,
) {
    val copy = LocalCopy.current
    val sent = state.notice == ResetNotice.SentAgain
    Task(
        state.email, copy.resetTitle, "reset", state.notice?.takeIf { !sent }?.let(copy::reset),
        if (state.busy) busyText else copy.changePassword, !state.busy, onGo, onBack,
    ) {
        Paragraph(copy.resetNote(state.email))
        Spacer(Modifier.height(22.dp))
        MailCode(state.code, state.notice == ResetNotice.NeedCode || state.notice == ResetNotice.WrongCode, ImeAction.Next, onCode)
        if (sent) Words(copy.reset(ResetNotice.SentAgain), Type.body(16, strong = true), modifier = Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
        LinkAction(copy.sendAgain, enabled = !state.busy, onClick = onAgain)
        Spacer(Modifier.height(10.dp))
        PasswordField(state.password, copy.newPassword, state.notice == ResetNotice.NeedPassword, onPassword, onGo)
    }
}

@Composable
fun MailCode(value: String, wrong: Boolean, then: ImeAction, onCode: (String) -> Unit, onGo: () -> Unit = {}) {
    val copy = LocalCopy.current
    Field(
        value, copy.mailCode, onCode, wrong = wrong, note = copy.mailCodeNote,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = then, autoCorrect = false),
        actions = if (then == ImeAction.Go) KeyboardActions(onGo = { onGo() }) else KeyboardActions.Default,
    )
}

@Composable
fun StepScreen(
    state: StepState,
    appMissing: Boolean,
    copied: Boolean,
    onPassword: (String) -> Unit,
    onCode: (String) -> Unit,
    onOpenApp: (String) -> Unit,
    onCopy: (String) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
) {
    val copy = LocalCopy.current
    val page = state.page ?: return
    val title = when (page) {
        StepPage.Explain -> copy.twoSteps
        StepPage.Key -> copy.stepKeyTitle
        StepPage.Codes -> copy.spareTitle
        StepPage.TurnOff -> copy.turnOffTitle
    }
    val action = when {
        state.busy -> copy.saving
        page == StepPage.Explain -> copy.start
        page == StepPage.Key -> copy.turnOn
        page == StepPage.Codes -> copy.spareKept
        else -> copy.turnOff
    }
    val ready = when (page) {
        StepPage.Explain -> state.password.isNotEmpty()
        StepPage.Key, StepPage.TurnOff -> state.code.isNotBlank()
        StepPage.Codes -> true
    }
    Task(
        copy.security, title, page, state.notice?.let(copy::proof), action, ready && !state.busy, onNext,
        if (page == StepPage.Codes) null else onBack,
    ) {
        when (page) {
            StepPage.Explain -> {
                Paragraph(copy.stepExplain)
                Paragraph(copy.stepNeeds)
                Spacer(Modifier.height(22.dp))
                PasswordField(state.password, copy.passwordAgain, state.notice == ProofNotice.WrongPassword, onPassword, onNext)
            }
            StepPage.Key -> {
                val key = state.key
                Paragraph(copy.stepKeyNote)
                Spacer(Modifier.height(18.dp))
                if (key != null) {
                    SecondAction(copy.openCodeApp, Modifier.fillMaxWidth()) { onOpenApp(key.link) }
                    if (appMissing) {
                        Words(copy.noCodeApp, Type.body(16, strong = true), modifier = Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    Words(copy.yourKey, Type.body(16, strong = true), modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))
                    Slab(key.secret.chunked(4).chunked(4))
                    LinkAction(if (copied) copy.copied else copy.copyIt) { onCopy(key.secret) }
                }
                Spacer(Modifier.height(12.dp))
                CodeField(state.code, state.notice.aboutCode, onCode, onNext, spare = false)
            }
            StepPage.Codes -> {
                Paragraph(copy.spareNote)
                Spacer(Modifier.height(18.dp))
                Slab(state.codes.chunked(2))
                LinkAction(if (copied) copy.copied else copy.copyIt) { onCopy(state.codes.joinToString("\n")) }
            }
            StepPage.TurnOff -> {
                Paragraph(copy.turnOffNote)
                Spacer(Modifier.height(22.dp))
                CodeField(state.code, state.notice.aboutCode, onCode, onNext)
            }
        }
    }
}

@Composable
private fun Slab(rows: List<List<String>>) {
    Column(Modifier.fillMaxWidth().background(Tone.Soft, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { Words(it, Type.body(17, strong = true).copy(fontFamily = FontFamily.Monospace), modifier = Modifier.weight(1f).padding(vertical = 4.dp)) }
            }
        }
    }
}

@Composable
fun LeaveScreen(
    state: LeaveState,
    email: String,
    onPhoneOnly: Boolean,
    onPassword: (String) -> Unit,
    onCode: (String) -> Unit,
    onErase: () -> Unit,
    onBack: () -> Unit,
) {
    val copy = LocalCopy.current
    val code = remember { FocusRequester() }
    val ready = state.password.isNotEmpty() && (!state.withCode || state.code.isNotBlank())
    Task(
        email, copy.deleteTitle, "leave", state.notice?.let(copy::proof), if (state.busy) copy.deleting else copy.deleteAccount,
        ready && !state.busy, onErase, onBack,
    ) {
        Words(copy.deleteForever, Type.body(17), Tone.Quiet, Modifier.padding(top = 8.dp))
        Bullets(copy.deleteGoes, copy.deleteGoesList)
        Bullets(copy.deleteStays, if (onPhoneOnly) listOf(copy.deleteOnPhoneStays) else copy.deleteStaysList)
        Spacer(Modifier.height(24.dp))
        PasswordField(state.password, copy.passwordAgain, state.notice == ProofNotice.WrongPassword, onPassword, onErase, code.takeIf { state.withCode })
        if (state.withCode) {
            Spacer(Modifier.height(18.dp))
            CodeField(state.code, state.notice.aboutCode, onCode, onErase, focus = code)
        }
    }
}

@Composable
private fun Bullets(title: String, lines: List<String>) {
    Words(title, Type.body(18, strong = true), modifier = Modifier.padding(top = 20.dp, bottom = 2.dp).semantics { heading() })
    lines.forEach { line ->
        Row(Modifier.padding(top = 6.dp)) {
            Words("•", Type.body(17))
            Spacer(Modifier.width(10.dp))
            Words(line, Type.body(17))
        }
    }
}

@Composable
fun AlertSheet(current: AlertChoice, onPick: (AlertChoice) -> Unit, onDismiss: () -> Unit) {
    val copy = LocalCopy.current
    Sheet(onDismiss) {
        Words(copy.alerts, Type.title(24), modifier = Modifier.padding(bottom = 8.dp).semantics { heading() })
        Column(Modifier.selectableGroup()) {
            AlertChoice.entries.forEach { choice ->
                ChoiceRow(copy.alert(choice), copy.alertMeaning(choice), choice == current) { onPick(choice) }
            }
        }
        Words(copy.alertsPhoneNote, Type.body(15), Tone.Quiet, Modifier.padding(top = 8.dp, bottom = 16.dp))
        MainAction(copy.close, Modifier.fillMaxWidth(), onClick = onDismiss)
    }
}

@Composable
fun AskAlerts(onYes: () -> Unit, onLater: () -> Unit) {
    val copy = LocalCopy.current
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).background(Tone.Soft, RoundedCornerShape(14.dp)).padding(16.dp)) {
        Words(copy.alertsAsk, Type.body(18, strong = true))
        Words(copy.alertsAskNote, Type.body(16), modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        MainAction(copy.alertsAllow, Modifier.fillMaxWidth(), onClick = onYes)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { LinkAction(copy.alertsLater, onClick = onLater) }
    }
}
