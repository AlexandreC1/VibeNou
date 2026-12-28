package com.vibenou.app

import android.animation.ValueAnimator
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibenou.app.ui.Edges
import com.vibenou.app.ui.LanguageSheet
import com.vibenou.app.ui.LocalCopy
import com.vibenou.app.ui.LocalEdges
import com.vibenou.app.ui.LocalLook
import com.vibenou.app.ui.Look
import com.vibenou.app.ui.MainAction
import com.vibenou.app.ui.MeScreen
import com.vibenou.app.ui.MessagesScreen
import com.vibenou.app.ui.SignInScreen
import com.vibenou.app.ui.Tab
import com.vibenou.app.ui.TabBar
import com.vibenou.app.ui.TodayScreen
import com.vibenou.app.ui.Tone
import com.vibenou.app.ui.Type
import com.vibenou.app.ui.Words
import com.vibenou.app.ui.WriteSheet
import com.vibenou.core.people.PhotoRef
import com.vibenou.core.text.copyFor
import kotlinx.coroutines.launch

private val photos = mapOf(
    PhotoRef.Window to R.drawable.photo_window,
    PhotoRef.Braids to R.drawable.photo_braids,
    PhotoRef.Jacket to R.drawable.photo_jacket,
    PhotoRef.Moto to R.drawable.photo_moto,
    PhotoRef.PortSalut to R.drawable.photo_port_salut,
)

private val albert = FontFamily(
    Font(R.font.albert_regular, FontWeight.Normal),
    Font(R.font.albert_semibold, FontWeight.SemiBold),
    Font(R.font.albert_bold, FontWeight.Bold),
)

@Composable
fun Root(model: MainViewModel) {
    val language by model.language.collectAsStateWithLifecycle()
    val inside by model.inside.collectAsStateWithLifecycle()
    val still = remember { !ValueAnimator.areAnimatorsEnabled() }
    var picking by rememberSaveable { mutableStateOf(false) }
    val look = remember(still) {
        Look(
            font = albert,
            photo = { painterResource(photos.getValue(it)) },
            street = { painterResource(R.drawable.photo_hillside) },
            reducedMotion = still,
        )
    }
    val top = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding()

    CompositionLocalProvider(
        LocalLook provides look,
        LocalCopy provides copyFor(language),
        LocalEdges provides Edges(top, bottom, keyboard),
    ) {
        Box(Modifier.fillMaxSize().background(Tone.Page)) {
            if (inside) Inside(model) { picking = true } else Door(model) { picking = true }
            if (picking) {
                BackHandler { picking = false }
                LanguageSheet(language, onPick = { model.setLanguage(it); picking = false }, onDismiss = { picking = false })
            }
        }
    }
}

@Composable
private fun Door(model: MainViewModel, onLanguage: () -> Unit) {
    val state by model.signIn.state.collectAsStateWithLifecycle()
    val language by model.language.collectAsStateWithLifecycle()
    val view = LocalView.current
    LaunchedEffect(state.session) { if (state.session != null) model.enter() }
    LaunchedEffect(state.notice) {
        if (state.notice != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        }
    }
    SignInScreen(
        state = state,
        language = language,
        onEmail = model.signIn::email,
        onPassword = model.signIn::password,
        onSubmit = model::submit,
        onReset = model::resetPassword,
        onLookAround = model::enter,
        onLanguage = onLanguage,
    )
}

@Composable
private fun Inside(model: MainViewModel, onLanguage: () -> Unit) {
    val state by model.today.state.collectAsStateWithLifecycle()
    val account by model.signIn.state.collectAsStateWithLifecycle()
    val language by model.language.collectAsStateWithLifecycle()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    val pager = rememberPagerState { state.people.size + 1 }

    BackHandler(tab == Tab.Today && pager.currentPage > 0) {
        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    BackHandler(tab != Tab.Today) { tab = Tab.Today }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                Tab.Today -> if (state.failed) {
                    Failed(model::load)
                } else if (state.people.isNotEmpty()) {
                    TodayScreen(state, pager, onWrite = model.today::startWriting, onHideMine = { tab = Tab.Me })
                }
                Tab.Messages -> MessagesScreen(state)
                Tab.Me -> MeScreen(
                    photo = state.myPhoto,
                    language = language,
                    signedInAs = account.session?.email,
                    onPhoto = model::setPhoto,
                    onLanguage = onLanguage,
                    onAccount = model::leave,
                )
            }
        }
        TabBar(tab) { tab = it }
    }

    state.writing?.let { writing ->
        BackHandler { model.today.stopWriting() }
        LaunchedEffect(writing.sent) {
            if (writing.sent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }
        }
        WriteSheet(
            writing = writing,
            onText = model.today::edit,
            onSend = model::send,
            onDismiss = model.today::stopWriting,
        )
    }
}

@Composable
private fun Failed(onRetry: () -> Unit) {
    val copy = LocalCopy.current
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = LocalEdges.current.top + 24.dp)) {
        Words(copy.loadFailed, Type.title())
        Spacer(Modifier.height(20.dp))
        MainAction(copy.tryAgain, Modifier.fillMaxWidth(), onClick = onRetry)
    }
}
