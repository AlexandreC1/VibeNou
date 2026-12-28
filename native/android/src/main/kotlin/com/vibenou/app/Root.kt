package com.vibenou.app

import android.animation.ValueAnimator
import android.app.Activity
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibenou.app.ui.Edges
import com.vibenou.app.ui.LocalCopy
import com.vibenou.app.ui.LocalEdges
import com.vibenou.app.ui.LocalLook
import com.vibenou.app.ui.Look
import com.vibenou.app.ui.MyShuttersSheet
import com.vibenou.app.ui.Paint
import com.vibenou.app.ui.SignInScreen
import com.vibenou.app.ui.SolidAction
import com.vibenou.app.ui.TodayScreen
import com.vibenou.app.ui.Type
import com.vibenou.app.ui.Words
import com.vibenou.app.ui.WriteSheet
import com.vibenou.core.people.PhotoRef
import com.vibenou.core.text.copyFor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val photos = mapOf(
    PhotoRef.Braids to (R.drawable.photo_braids to R.drawable.veil_braids),
    PhotoRef.Moto to (R.drawable.photo_moto to R.drawable.veil_moto),
    PhotoRef.Jacket to (R.drawable.photo_jacket to R.drawable.veil_jacket),
    PhotoRef.PortSalut to (R.drawable.photo_port_salut to R.drawable.veil_port_salut),
    PhotoRef.Bass to (R.drawable.photo_bass to R.drawable.veil_bass),
    PhotoRef.Bow to (R.drawable.photo_bow to R.drawable.veil_bow),
)

private val display = FontFamily(Font(R.font.dm_serif_display))
private val body = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_semibold, FontWeight.SemiBold),
)

@Composable
fun Root(model: MainViewModel) {
    val language by model.language.collectAsStateWithLifecycle()
    val inside by model.inside.collectAsStateWithLifecycle()
    val still = remember { !ValueAnimator.areAnimatorsEnabled() }
    val look = remember(still) {
        Look(
            display = display,
            body = body,
            photo = { painterResource(photos.getValue(it).first) },
            veil = { painterResource(photos.getValue(it).second) },
            hillside = { painterResource(R.drawable.photo_hillside) },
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
        Box(Modifier.fillMaxSize().background(Paint.Night)) {
            Crossfade(inside, animationSpec = tween(if (still) 0 else 420), label = "inside") { open ->
                if (open) Inside(model) else Door(model)
            }
        }
    }
}

@Composable
private fun Bars(darkIcons: Boolean) {
    val view = LocalView.current
    LaunchedEffect(darkIcons) {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
}

@Composable
private fun Door(model: MainViewModel) {
    val state by model.signIn.state.collectAsStateWithLifecycle()
    val language by model.language.collectAsStateWithLifecycle()
    val view = LocalView.current
    var leaving by remember { mutableStateOf(false) }
    Bars(darkIcons = false)
    LaunchedEffect(state.session) { if (state.session != null) leaving = true }
    LaunchedEffect(state.notice) {
        if (state.notice != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        }
    }
    LaunchedEffect(leaving) {
        if (leaving) {
            delay(if (ValueAnimator.areAnimatorsEnabled()) 640 else 0)
            model.enter()
        }
    }
    SignInScreen(
        state = state,
        language = language,
        leaving = leaving,
        onEmail = model.signIn::email,
        onPassword = model.signIn::password,
        onSubmit = model::submit,
        onReset = model::resetPassword,
        onLookAround = { leaving = true },
        onLanguage = model::setLanguage,
    )
}

@Composable
private fun Inside(model: MainViewModel) {
    val state by model.today.state.collectAsStateWithLifecycle()
    val account by model.signIn.state.collectAsStateWithLifecycle()
    val language by model.language.collectAsStateWithLifecycle()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var mine by rememberSaveable { mutableStateOf(false) }

    if (state.failed) {
        Failed(model::load)
        return
    }
    if (state.people.isEmpty()) return

    val pager = rememberPagerState { state.people.size + 1 }
    Bars(darkIcons = pager.currentPage < state.people.size && state.writing == null && !mine)

    BackHandler(pager.currentPage > 0 && state.writing == null && !mine) {
        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }

    TodayScreen(
        state = state,
        pager = pager,
        onWrite = model.today::startWriting,
        onMine = { mine = true },
    )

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

    if (mine) {
        BackHandler { mine = false }
        MyShuttersSheet(
            level = state.myShutters,
            language = language,
            signedInAs = account.session?.email,
            onLevel = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                model.setShutters(it)
            },
            onLanguage = model::setLanguage,
            onAccount = {
                mine = false
                model.leave()
            },
            onDismiss = { mine = false },
        )
    }
}

@Composable
private fun Failed(onRetry: () -> Unit) {
    val copy = LocalCopy.current
    val edges = LocalEdges.current
    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = edges.top + 24.dp, bottom = edges.bottom + 20.dp)) {
        Spacer(Modifier.weight(1f))
        Words(copy.loadFailed, Type.display(40), Paint.Shell)
        Spacer(Modifier.height(28.dp))
        SolidAction(copy.tryAgain, Paint.Mango, Paint.Night, Modifier.fillMaxWidth(), onClick = onRetry)
    }
}
