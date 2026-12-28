package com.vibenou.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vibenou.core.auth.SignInNotice
import com.vibenou.core.auth.SignInState
import com.vibenou.core.text.Language

@Composable
fun SignInScreen(
    state: SignInState,
    language: Language,
    leaving: Boolean,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onSubmit: () -> Unit,
    onReset: () -> Unit,
    onLookAround: () -> Unit,
    onLanguage: (Language) -> Unit,
    startOpen: Float = 0f,
) {
    val copy = LocalCopy.current
    val look = LocalLook.current
    val edges = LocalEdges.current
    val focus = LocalFocusManager.current
    var secret by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    var arrived by remember { mutableStateOf(startOpen > 0f || look.reducedMotion) }
    LaunchedEffect(Unit) { arrived = true }

    val tilt by animateFloatAsState(
        when {
            leaving -> 1f
            !arrived -> 0f
            secret && !shown -> 0f
            else -> 0.78f
        },
        if (look.reducedMotion) tween(0) else tween(if (arrived && !secret) 900 else 320, easing = FastOutSlowInEasing),
    )
    val swing by animateFloatAsState(if (leaving) 1f else 0f, tween(if (look.reducedMotion) 0 else 620, easing = FastOutSlowInEasing))

    BoxWithConstraints(Modifier.fillMaxSize().background(Paint.Night)) {
        val full = maxHeight
        val typing = edges.keyboard > 0.dp
        val windowHeight by animateDpAsState(
            when {
                leaving -> full
                typing -> edges.top + 96.dp
                full < 740.dp -> full * 0.3f
                else -> full * 0.42f
            },
            spring(dampingRatio = 0.92f, stiffness = 320f),
        )
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(windowHeight)) {
                ShutteredWindow(
                    painter = look.hillside(),
                    color = Paint.Coral,
                    trim = Paint.NightDeep,
                    swing = { swing },
                    tilt = { tilt },
                    shape = androidx.compose.ui.graphics.RectangleShape,
                    frame = 0.dp,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(12.dp).background(Paint.Mango))
            }
            Column(
                Modifier.fillMaxWidth().weight(1f)
                    .graphicsLayer { alpha = if (leaving) 0f else 1f }
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = maxOf(edges.bottom, edges.keyboard) + 8.dp),
            ) {
                Spacer(Modifier.height(if (typing) 18.dp else 22.dp))
                if (!typing) {
                    Lockup(Modifier.width(158.dp))
                    Spacer(Modifier.height(14.dp))
                    Words(copy.promise, Type.display(38, 40), Paint.Shell, Modifier.semantics { heading() })
                    Spacer(Modifier.height(20.dp))
                }
                Field(
                    state.email, copy.email, onEmail, Paint.Shell, Paint.NightSoft, Paint.Mango,
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, autoCorrect = false),
                )
                Spacer(Modifier.height(10.dp))
                Field(
                    state.password, copy.password, onPassword, Paint.Shell, Paint.NightSoft, Paint.Mango,
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go, autoCorrect = false),
                    actions = KeyboardActions(onGo = { focus.clearFocus(); onSubmit() }),
                    transform = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
                    onFocus = { secret = it },
                    trailing = {
                        QuietAction(if (shown) copy.hide else copy.show, Paint.Mango, Modifier.padding(horizontal = 8.dp)) { shown = !shown }
                    },
                )
                Notice(state.notice)
                Spacer(Modifier.height(14.dp))
                SolidAction(
                    if (state.busy) copy.entering else copy.enter,
                    Paint.Mango, Paint.Night, Modifier.fillMaxWidth(), enabled = !state.busy,
                ) { focus.clearFocus(); onSubmit() }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    QuietAction(copy.lookAround, Paint.Shell, onClick = onLookAround)
                    QuietAction(copy.forgot, Paint.Shell.copy(alpha = 0.78f), enabled = !state.busy, onClick = onReset)
                }
                Languages(language, Paint.Shell, onLanguage)
            }
        }
    }
}

@Composable
private fun Notice(notice: SignInNotice?) {
    val good = notice == SignInNotice.ResetSent
    if (notice != null) {
        Words(
            LocalCopy.current.notice(notice),
            Type.body(16, strong = true),
            if (good) Color(0xFFCBE48F) else Color(0xFFFF9C82),
            Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
fun Languages(current: Language, ink: Color, onPick: (Language) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
        Language.entries.forEach { language ->
            val on = language == current
            QuietAction(
                language.ownName,
                ink.copy(alpha = if (on) 1f else 0.62f),
                Modifier.semantics { selected = on },
            ) { onPick(language) }
        }
    }
}
