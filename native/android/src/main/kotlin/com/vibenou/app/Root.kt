package com.vibenou.app

import android.Manifest
import android.app.Activity
import android.animation.ValueAnimator
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.provider.Settings
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.vibenou.app.ui.AlertSheet
import com.vibenou.app.ui.ChatScreen
import com.vibenou.app.ui.CodeScreen
import com.vibenou.app.ui.Edges
import com.vibenou.app.ui.JoinScreen
import com.vibenou.app.ui.LanguageSheet
import com.vibenou.app.ui.LeaveScreen
import com.vibenou.app.ui.LocalBars
import com.vibenou.app.ui.LocalCopy
import com.vibenou.app.ui.LocalEdges
import com.vibenou.app.ui.LocalLook
import com.vibenou.app.ui.Look
import com.vibenou.app.ui.MeScreen
import com.vibenou.app.ui.MessagesScreen
import com.vibenou.app.ui.Notice
import com.vibenou.app.ui.ProfileScreen
import com.vibenou.app.ui.ResetScreen
import com.vibenou.app.ui.SafetySheet
import com.vibenou.app.ui.SignInScreen
import com.vibenou.app.ui.StepScreen
import com.vibenou.app.ui.Tab
import com.vibenou.app.ui.TabBar
import com.vibenou.app.ui.TodayScreen
import com.vibenou.app.ui.Tone
import com.vibenou.app.ui.WriteSheet
import com.vibenou.core.auth.StepPage
import com.vibenou.core.auth.StepState
import com.vibenou.core.chat.AlertChoice
import com.vibenou.core.chat.OpenChat
import com.vibenou.core.me.JoinNotice
import com.vibenou.core.me.JoinStep
import com.vibenou.core.people.Person
import com.vibenou.core.people.PhotoRef
import com.vibenou.core.safety.SafetyCase
import com.vibenou.core.safety.SafetyStep
import com.vibenou.core.text.copyFor
import java.util.TimeZone
import kotlinx.coroutines.launch

private val photos = mapOf(
    PhotoRef.Window to R.drawable.photo_window,
    PhotoRef.Braids to R.drawable.photo_braids,
    PhotoRef.Jacket to R.drawable.photo_jacket,
    PhotoRef.Moto to R.drawable.photo_moto,
    PhotoRef.PortSalut to R.drawable.photo_port_salut,
)

private val letter = FontFamily(
    Font(R.font.letter_medium, FontWeight.Normal),
    Font(R.font.letter_bold, FontWeight.Bold),
)

private val handwriting = FontFamily(Font(R.font.pen, FontWeight.Normal))

@Composable
fun Root(model: MainViewModel) {
    val language by model.language.collectAsStateWithLifecycle()
    val inside by model.inside.collectAsStateWithLifecycle()
    val joining by model.joining.collectAsStateWithLifecycle()
    val chat by model.chat.state.collectAsStateWithLifecycle()
    val today by model.today.state.collectAsStateWithLifecycle()
    val safety by model.safety.state.collectAsStateWithLifecycle()
    var viewing by remember { mutableStateOf<Person?>(null) }
    val owner = LocalLifecycleOwner.current
    val erasing by model.erasing.state.collectAsStateWithLifecycle()
    val step by model.step.state.collectAsStateWithLifecycle()
    val followed by model.followed.collectAsStateWithLifecycle()
    LaunchedEffect(followed) { if (followed > 0) viewing = null }
    var alerting by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(inside, owner) {
        if (inside) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.stayFresh() }
    }
    val places = rememberSaveableStateHolder()
    LaunchedEffect(inside) { if (!inside) places.removeState("inside") }
    val still = remember { !ValueAnimator.areAnimatorsEnabled() }
    var picking by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val look = remember(still) {
        Look(
            font = letter,
            pen = handwriting,
            photo = { painterResource(photos.getValue(it)) },
            street = { painterResource(R.drawable.photo_hillside) },
            decode = { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() },
            offset = { TimeZone.getDefault().getOffset(it) / 60_000 },
            now = System::currentTimeMillis,
            wholeDay = DateFormat.is24HourFormat(context),
            reducedMotion = still,
        )
    }
    val top = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding()

    val view = LocalView.current
    val bars = remember(view) {
        val control = (context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        val set: (Boolean, Boolean) -> Unit = { lightTop, lightBottom ->
            control?.isAppearanceLightStatusBars = !lightTop
            control?.isAppearanceLightNavigationBars = !lightBottom
        }
        set
    }

    CompositionLocalProvider(
        LocalBars provides bars,
        LocalLook provides look,
        LocalCopy provides copyFor(language),
        LocalEdges provides Edges(top, bottom, keyboard),
    ) {
        Box(Modifier.fillMaxSize().background(Tone.Page)) {
            val open = chat.open
            val seen = viewing
            when {
                joining -> Joining(model)
                inside && erasing != null -> Erasing(model)
                inside && step.page != null -> Stepping(model, step)
                inside && seen != null -> {
                    BackHandler { viewing = null }
                    ProfileScreen(seen, today.myInterests, today.myPhoto, { model.startSafety(seen) }, { viewing = null })
                }
                inside && open != null -> Talking(model, open) { viewing = open.person }
                inside -> places.SaveableStateProvider("inside") { Inside(model, { alerting = true }) { picking = true } }
                else -> Door(model) { picking = true }
            }
            safety.case?.let { case ->
                LaunchedEffect(case.step) { if (case.step == SafetyStep.Reported) viewing = null }
                Guarding(model, case)
            }
            LaunchedEffect(safety.blocked.size) { if (safety.blocked.any { it.id == viewing?.id }) viewing = null }
            if (alerting) {
                val choice by model.alerts.collectAsStateWithLifecycle()
                BackHandler { alerting = false }
                AlertSheet(choice, model::setAlerts) { alerting = false }
            }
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
    if (state.halfway != null) {
        BackHandler { model.forgetHalfway() }
        CodeScreen(state, model.signIn::code, model::prove, model::forgetHalfway)
        return
    }
    state.reset?.let { reset ->
        BackHandler(onBack = model.signIn::leaveReset)
        ResetScreen(
            reset, LocalCopy.current.saving, model.signIn::resetCode, model.signIn::resetPassword,
            model::changePassword, model::resetCodeAgain, model.signIn::leaveReset,
        )
        return
    }
    SignInScreen(
        state = state,
        language = language,
        onEmail = model.signIn::email,
        onPassword = model.signIn::password,
        onSubmit = model::submit,
        onReset = model::forgot,
        onJoin = model::startJoining,
        onLookAround = model::enter,
        onLanguage = onLanguage,
    )
}

@Composable
private fun Joining(model: MainViewModel) {
    val state by model.join.state.collectAsStateWithLifecycle()
    val me by model.me.state.collectAsStateWithLifecycle()
    val photoFailed by model.photoFailed.collectAsStateWithLifecycle()
    val view = LocalView.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) model.pickedPhoto(uri)
    }
    val back = { if (!model.join.back()) model.stopJoining() }
    BackHandler(onBack = back)
    LaunchedEffect(state.done) { if (state.done) model.stopJoining() }
    LaunchedEffect(state.notice) {
        if (state.notice != null && state.notice != JoinNotice.SentAgain && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        }
    }
    JoinScreen(
        state = state,
        model = model.join,
        onPhoneOnly = model.onPhoneOnly,
        savedPhoto = if (state.editing) me.photo else null,
        photoFailed = photoFailed,
        onPickPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onNext = model::nextStep,
        onSendAgain = model::sendAgain,
        onBack = back,
    )
}

@Composable
private fun Talking(model: MainViewModel, open: OpenChat, onProfile: () -> Unit) {
    val me by model.me.state.collectAsStateWithLifecycle()
    val today by model.today.state.collectAsStateWithLifecycle()
    BackHandler { model.chat.close() }
    ChatScreen(
        chat = open,
        myPhoto = today.myPhoto,
        iHavePhoto = me.photo != null || me.profile?.hasPhoto == true,
        onDraft = model.chat::draft,
        onSend = model::sendMessage,
        onOlder = model::olderMessages,
        onShowPhoto = model::showPhotoHere,
        onProfile = onProfile,
        onMore = { model.startSafety(open.person) },
        onBack = model.chat::close,
    )
}

@Composable
private fun Guarding(model: MainViewModel, case: SafetyCase) {
    BackHandler { model.safety.stop() }
    SafetySheet(
        case = case,
        onStep = model.safety::go,
        onHarm = model.safety::harm,
        onWords = model.safety::words,
        onWithChat = model.safety::withChat,
        onAlsoBlock = model.safety::alsoBlock,
        onBlock = model::block,
        onReport = model::report,
        onDismiss = model.safety::stop,
    )
}

@Composable
private fun Erasing(model: MainViewModel) {
    val state by model.erasing.state.collectAsStateWithLifecycle()
    val me by model.me.state.collectAsStateWithLifecycle()
    BackHandler { model.erasing.close() }
    state?.let {
        LeaveScreen(
            it, me.email.orEmpty(), model.onPhoneOnly, model.erasing::password, model.erasing::code, model::erase, model.erasing::close,
        )
    }
}

@Composable
private fun Stepping(model: MainViewModel, state: StepState) {
    val context = LocalContext.current
    var missing by remember(state.page) { mutableStateOf(false) }
    var copied by remember(state.page) { mutableStateOf(false) }
    if (state.page == StepPage.Codes) BackHandler {} else BackHandler { model.step.close() }
    StepScreen(
        state = state,
        appMissing = missing,
        copied = copied,
        onPassword = model.step::password,
        onCode = model.step::code,
        onOpenApp = { link ->
            missing = runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isFailure
        },
        onCopy = { text ->
            val clip = ClipData.newPlainText("", text)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
            }
            context.getSystemService(ClipboardManager::class.java)!!.setPrimaryClip(clip)
            copied = true
        },
        onNext = model::stepNext,
        onBack = model.step::close,
    )
}

@Composable
private fun rememberAllowing(model: MainViewModel): () -> Unit {
    val context = LocalContext.current
    val asked by model.alertsAsked.collectAsStateWithLifecycle()
    val settings = {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { model.askedAlerts() }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !asked) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else settings()
    }
}

@Composable
private fun Inside(model: MainViewModel, onAlerts: () -> Unit, onLanguage: () -> Unit) {
    val state by model.today.state.collectAsStateWithLifecycle()
    val me by model.me.state.collectAsStateWithLifecycle()
    val language by model.language.collectAsStateWithLifecycle()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    val copy = LocalCopy.current
    val chat by model.chat.state.collectAsStateWithLifecycle()
    val safety by model.safety.state.collectAsStateWithLifecycle()
    val step by model.step.state.collectAsStateWithLifecycle()
    val alerts by model.alerts.collectAsStateWithLifecycle()
    val allowed by model.alertsAllowed.collectAsStateWithLifecycle()
    val asked by model.alertsAsked.collectAsStateWithLifecycle()
    val allow = rememberAllowing(model)
    val pager = rememberPagerState { state.people.size + 1 }

    BackHandler(tab == Tab.Today && pager.currentPage > 0) {
        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    BackHandler(tab != Tab.Today) { tab = Tab.Today }

    val meeting = !model.withMembers || (!me.unreachable && !me.loading && me.profile != null && !me.unconfirmed)
    val night = tab == Tab.Today && (!meeting || state.failed || state.people.isEmpty() || pager.currentPage >= state.people.size)
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                Tab.Today -> when {
                    model.withMembers && me.unreachable -> Failed(model::loadMe)
                    model.withMembers && me.loading -> Notice(copy.reload, "", null) {}
                    model.withMembers && me.profile == null ->
                        Notice(copy.profileFirst, copy.profileFirstNote, copy.makeProfile, onAction = model::startJoining)
                    model.withMembers && me.unconfirmed ->
                        Notice(copy.confirmFirst, copy.confirmFirstNote(me.email.orEmpty()), copy.confirmEmail, onAction = model::confirmEmail)
                    state.failed -> Failed(model::load)
                    state.loading && state.people.isEmpty() -> Notice(copy.reload, "", null) {}
                    state.people.isEmpty() ->
                        Notice(copy.emptyDay, copy.emptyDayNote, if (model.withMembers) copy.changeSeeking else null, byHand = true) { model.editPart(JoinStep.Seeking) }
                    else -> TodayScreen(
                        state, pager, chat.writtenTo,
                        onWrite = model.today::startWriting,
                        onOpenChat = model::openChat,
                        onMore = model::startSafety,
                        onHideMine = { tab = Tab.Me },
                    )
                }
                Tab.Messages -> MessagesScreen(
                    chat,
                    askAlerts = model.withMembers && !allowed && !asked && alerts != AlertChoice.Off,
                    onAllow = allow,
                    onLater = model::askedAlerts,
                    onOpen = model::openChat,
                )
                Tab.Me -> MeScreen(
                    me = me,
                    photo = state.myPhoto,
                    language = language,
                    onPart = model::editPart,
                    onMake = model::startJoining,
                    onConfirm = model::confirmEmail,
                    onReload = model::loadMe,
                    onPhoto = model::setPhoto,
                    onLanguage = onLanguage,
                    onAccount = model::leave,
                    blocked = safety.blocked,
                    unblockFailed = safety.unblockFailed,
                    onUnblock = model::unblock,
                    left = safety.left,
                    onReportLeft = model::startSafety,
                    alerts = if (model.withMembers) alerts else null,
                    alertsAllowed = allowed,
                    onAlerts = onAlerts,
                    onAllow = allow,
                    stepOn = if (model.withMembers) step.on else null,
                    onStep = model.step::open,
                    onErase = if (me.email != null && model.canErase) model.erasing::open else null,
                )
            }
        }
        TabBar(tab, chat.unread, night) { tab = it }
    }

    state.writing?.let { writing ->
        BackHandler { model.today.stopWriting() }
        LaunchedEffect(writing.over) {
            if (writing.over && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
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
    Notice(copy.loadFailed, "", copy.tryAgain, onAction = onRetry)
}
