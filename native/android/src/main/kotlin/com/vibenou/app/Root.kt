package com.vibenou.app

import android.animation.ValueAnimator
import android.graphics.BitmapFactory
import android.os.Build
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.vibenou.app.ui.ChatScreen
import com.vibenou.app.ui.Edges
import com.vibenou.app.ui.JoinScreen
import com.vibenou.app.ui.LanguageSheet
import com.vibenou.app.ui.LocalCopy
import com.vibenou.app.ui.LocalEdges
import com.vibenou.app.ui.LocalLook
import com.vibenou.app.ui.Look
import com.vibenou.app.ui.MainAction
import com.vibenou.app.ui.MeScreen
import com.vibenou.app.ui.MessagesScreen
import com.vibenou.app.ui.Notice
import com.vibenou.app.ui.ProfileScreen
import com.vibenou.app.ui.SafetySheet
import com.vibenou.app.ui.SignInScreen
import com.vibenou.app.ui.Tab
import com.vibenou.app.ui.TabBar
import com.vibenou.app.ui.TodayScreen
import com.vibenou.app.ui.Tone
import com.vibenou.app.ui.Type
import com.vibenou.app.ui.Words
import com.vibenou.app.ui.WriteSheet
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

private val albert = FontFamily(
    Font(R.font.albert_regular, FontWeight.Normal),
    Font(R.font.albert_semibold, FontWeight.SemiBold),
    Font(R.font.albert_bold, FontWeight.Bold),
)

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
            font = albert,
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

    CompositionLocalProvider(
        LocalLook provides look,
        LocalCopy provides copyFor(language),
        LocalEdges provides Edges(top, bottom, keyboard),
    ) {
        Box(Modifier.fillMaxSize().background(Tone.Page)) {
            val open = chat.open
            val seen = viewing
            when {
                joining -> Joining(model)
                inside && seen != null -> {
                    BackHandler { viewing = null }
                    ProfileScreen(seen, today.myInterests, today.myPhoto, { model.startSafety(seen) }, { viewing = null })
                }
                inside && open != null -> Talking(model, open) { viewing = open.person }
                inside -> places.SaveableStateProvider("inside") { Inside(model) { picking = true } }
                else -> Door(model) { picking = true }
            }
            safety.case?.let { case ->
                LaunchedEffect(case.step) { if (case.step == SafetyStep.Reported) viewing = null }
                Guarding(model, case)
            }
            LaunchedEffect(safety.blocked.size) { if (safety.blocked.any { it.id == viewing?.id }) viewing = null }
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
private fun Inside(model: MainViewModel, onLanguage: () -> Unit) {
    val state by model.today.state.collectAsStateWithLifecycle()
    val me by model.me.state.collectAsStateWithLifecycle()
    val language by model.language.collectAsStateWithLifecycle()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    val copy = LocalCopy.current
    val chat by model.chat.state.collectAsStateWithLifecycle()
    val safety by model.safety.state.collectAsStateWithLifecycle()
    val pager = rememberPagerState { state.people.size + 1 }

    BackHandler(tab == Tab.Today && pager.currentPage > 0) {
        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    BackHandler(tab != Tab.Today) { tab = Tab.Today }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                Tab.Today -> when {
                    model.withMembers && me.unreachable -> Failed(model::loadMe)
                    model.withMembers && me.loading -> Notice(copy.reload, "", null) {}
                    model.withMembers && me.profile == null ->
                        Notice(copy.profileFirst, copy.profileFirstNote, copy.makeProfile, model::startJoining)
                    model.withMembers && me.unconfirmed ->
                        Notice(copy.confirmFirst, copy.confirmFirstNote(me.email.orEmpty()), copy.confirmEmail, model::confirmEmail)
                    state.failed -> Failed(model::load)
                    state.loading && state.people.isEmpty() -> Notice(copy.reload, "", null) {}
                    state.people.isEmpty() ->
                        Notice(copy.emptyDay, copy.emptyDayNote, if (model.withMembers) copy.changeSeeking else null) { model.editPart(JoinStep.Seeking) }
                    else -> TodayScreen(
                        state, pager, chat.writtenTo,
                        onWrite = model.today::startWriting,
                        onOpenChat = model::openChat,
                        onMore = model::startSafety,
                        onHideMine = { tab = Tab.Me },
                    )
                }
                Tab.Messages -> MessagesScreen(chat, model::openChat)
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
                )
            }
        }
        TabBar(tab, chat.unread) { tab = it }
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
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = LocalEdges.current.top + 24.dp)) {
        Words(copy.loadFailed, Type.title())
        Spacer(Modifier.height(20.dp))
        MainAction(copy.tryAgain, Modifier.fillMaxWidth(), onClick = onRetry)
    }
}
