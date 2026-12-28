package com.vibenou.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import com.vibenou.core.auth.SignInNotice
import com.vibenou.core.auth.SignInState
import com.vibenou.core.text.Language
import kotlinx.coroutines.delay

@Composable
fun SignInScreen(
    state: SignInState,
    language: Language,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onSubmit: () -> Unit,
    onReset: () -> Unit,
    onJoin: () -> Unit,
    onLookAround: () -> Unit,
    onLanguage: () -> Unit,
) {
    val copy = LocalCopy.current
    val edges = LocalEdges.current
    val focus = LocalFocusManager.current
    var shown by remember { mutableStateOf(false) }
    val typing = edges.keyboard > 0.dp

    BoxWithConstraints(Modifier.fillMaxSize().background(Tone.Page)) {
        val street = (maxHeight - edges.top - edges.bottom - 640.dp).coerceAtMost(maxHeight * 0.22f)
        val roomy = street >= 96.dp && !largeText()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(bottom = maxOf(edges.bottom, edges.keyboard) + 16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = edges.top + 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Lockup(Tone.Ink, Modifier.width(138.dp))
                Row(
                    Modifier.press(onClick = onLanguage).heightIn(min = 48.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Words(language.ownName, Type.control(16))
                    Icon(Glyph.Down)
                }
            }
            if (!typing) {
                if (roomy) {
                    Image(
                        LocalLook.current.street(), null,
                        Modifier.padding(top = 10.dp).fillMaxWidth().height(street),
                        contentScale = ContentScale.Crop,
                    )
                }
                Meet(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp))
            }
            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(if (typing) 12.dp else 20.dp))
                val wrong = state.notice == SignInNotice.WrongCredentials
                Field(
                    state.email, copy.email, onEmail,
                    wrong = wrong || state.notice == SignInNotice.NeedEmail,
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, autoCorrect = false),
                )
                Spacer(Modifier.height(14.dp))
                Field(
                    state.password, copy.password, onPassword,
                    wrong = wrong || state.notice == SignInNotice.NeedPassword,
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go, autoCorrect = false),
                    actions = KeyboardActions(onGo = { focus.clearFocus(); onSubmit() }),
                    transform = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
                    trailing = {
                        LinkAction(if (shown) copy.hide else copy.show, Modifier.padding(start = 10.dp)) { shown = !shown }
                    },
                )
                state.notice?.let { notice ->
                    val live = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }
                    if (notice == SignInNotice.ResetSent) Words(copy.notice(notice), Type.body(16, strong = true), modifier = live)
                    else Trouble(copy.notice(notice), live)
                }
                LinkAction(copy.forgot, enabled = !state.busy, onClick = onReset)
                Spacer(Modifier.height(4.dp))
                MainAction(if (state.busy) copy.entering else copy.enter, Modifier.fillMaxWidth(), enabled = !state.busy) {
                    focus.clearFocus()
                    onSubmit()
                }
                Spacer(Modifier.height(12.dp))
                SecondAction(copy.createAccount, Modifier.fillMaxWidth(), onClick = onJoin)
                Spacer(Modifier.height(4.dp))
                LinkAction(copy.lookAround, Modifier.align(Alignment.CenterHorizontally), onClick = onLookAround)
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun Meet(modifier: Modifier) {
    val copy = LocalCopy.current
    val still = LocalLook.current.reducedMotion
    val last = copy.places.lastIndex
    var at by rememberSaveable { mutableIntStateOf(if (still) last else 0) }
    LaunchedEffect(Unit) {
        while (at < last) {
            delay(1000)
            at++
        }
    }
    val whole = "${copy.meet} ${copy.places.last()} ${copy.discreet}"
    Column(modifier.fillMaxWidth().clearAndSetSemantics { heading(); contentDescription = whole }) {
        Words(copy.meet, Type.title(30))
        AnimatedContent(at, transitionSpec = { fadeIn(tween(220, 120)) togetherWith fadeOut(tween(120)) }, label = "place") {
            Words(copy.places[it], Type.title(30))
        }
        Words(copy.discreet, Type.body(18), Tone.Quiet, Modifier.padding(top = 6.dp))
    }
}
