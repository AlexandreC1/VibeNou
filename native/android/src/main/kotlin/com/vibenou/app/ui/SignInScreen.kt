package com.vibenou.app.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vibenou.core.auth.SignInNotice
import com.vibenou.core.auth.SignInState
import com.vibenou.core.people.PhotoRef
import com.vibenou.core.text.Language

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
    val large = largeText()
    Bars(lightTop = typing || large, lightBottom = true)

    Night {
        BoxWithConstraints(Modifier.fillMaxSize().background(Tone.Page)) {
            val high = maxHeight
            val scene = !typing && !large
            val shade = Tone.Shade
            val lead = maxOf(16.dp, high - edges.top - edges.bottom - 580.dp)
            if (scene) {
                Image(
                    LocalLook.current.photo(PhotoRef.Window), null,
                    Modifier.fillMaxWidth().height(maxOf(high * 0.72f, edges.top + 296.dp + lead)).drawWithContent {
                        drawContent()
                        val head = (edges.top + 56.dp + lead).toPx()
                        val far = maxOf(head + 240.dp.toPx(), size.height)
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Transparent, ((head - 84.dp.toPx()) / far).coerceAtLeast(0f) to Color.Transparent,
                                head / far to shade.copy(alpha = 0.58f), ((head + 90.dp.toPx()) / far) to shade.copy(alpha = 0.76f), 1f to shade,
                                endY = far,
                            ),
                        )
                    },
                    alignment = BiasAlignment(0.1f, -1f),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = high)
                    .padding(bottom = maxOf(edges.bottom, edges.keyboard) + 12.dp),
            ) {
                val over = if (scene) Tone.Pen else Tone.Ink
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = edges.top + 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Lockup(over, Modifier.width(132.dp))
                    Row(
                        Modifier.press(onClick = onLanguage).heightIn(min = 48.dp).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Words(language.ownName, Type.control(16), over)
                        Icon(Glyph.Down, tint = over)
                    }
                }
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = if (scene) lead else 8.dp)) {
                    if (!typing) Hand(copy.promise, Modifier.padding(bottom = 6.dp).semantics { heading() }, size = 31, ruled = false)
                    val wrong = state.notice == SignInNotice.WrongCredentials
                    Field(
                        state.email, copy.email, onEmail,
                        wrong = wrong || state.notice == SignInNotice.NeedEmail,
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, autoCorrect = false),
                    )
                    Spacer(Modifier.height(12.dp))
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
                        if (notice == SignInNotice.PasswordChanged) Words(copy.notice(notice), Type.body(16, strong = true), modifier = live)
                        else Trouble(copy.notice(notice), live)
                    }
                    LinkAction(copy.forgot, enabled = !state.busy, onClick = onReset)
                    Spacer(Modifier.height(4.dp))
                    MainAction(if (state.busy) copy.entering else copy.enter, Modifier.fillMaxWidth(), enabled = !state.busy) {
                        focus.clearFocus()
                        onSubmit()
                    }
                    Spacer(Modifier.height(10.dp))
                    SecondAction(copy.createAccount, Modifier.fillMaxWidth(), onClick = onJoin)
                    LinkAction(copy.lookAround, Modifier.align(Alignment.CenterHorizontally), onClick = onLookAround)
                }
            }
        }
    }
}
