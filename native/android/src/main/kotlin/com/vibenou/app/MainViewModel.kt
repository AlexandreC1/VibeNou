package com.vibenou.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibenou.app.data.isOnPhone
import com.vibenou.app.ui.haitiToday
import com.vibenou.core.auth.SignInModel
import com.vibenou.core.auth.StepModel
import com.vibenou.core.chat.AlertChoice
import com.vibenou.core.chat.ChatModel
import com.vibenou.core.me.JoinModel
import com.vibenou.core.me.JoinStep
import com.vibenou.core.me.LeaveModel
import com.vibenou.core.me.MeModel
import com.vibenou.core.me.MyProfile
import com.vibenou.core.people.Person
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.TodayModel
import com.vibenou.core.safety.Blocked
import com.vibenou.core.safety.SafetyModel
import com.vibenou.core.text.Language
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VibeNouApp
    val signIn = SignInModel(app.auth, app.vault, { app.settings.language.code }) { if (app.onPhoneOnly) null else app.second }
    val step = StepModel(app.auth, { app.second }, app.vault)
    val erasing = LeaveModel(app.auth, app.eraser, app.vault)
    val chat = ChatModel(
        app::chats, app::people, app::safety, app.settings,
        owner = { app.vault.read()?.userId ?: "guest" },
        now = System::currentTimeMillis,
    )
    val today = TodayModel(app::today, app::people, chat)
    val safety = SafetyModel(app::safety, app::chats) { id ->
        today.without(id)
        chat.without(id)
    }
    val me = MeModel(app.auth, app.profiles, app.vault)
    val join = JoinModel(
        app.auth, app.profiles, app.vault, app.settings,
        confirms = !app.onPhoneOnly,
        language = { app.settings.language.code },
        today = ::haitiToday,
    )
    val onPhoneOnly = app.onPhoneOnly
    val withMembers: Boolean get() = app.withMembers
    val canErase: Boolean get() = app.vault.read()?.let { !app.onPhoneOnly || it.isOnPhone() } == true

    private val mutableLanguage = MutableStateFlow(app.settings.language)
    val language: StateFlow<Language> = mutableLanguage.asStateFlow()

    private val mutableInside = MutableStateFlow(signIn.state.value.session != null)
    val inside: StateFlow<Boolean> = mutableInside.asStateFlow()

    private val mutableJoining = MutableStateFlow(false)
    val joining: StateFlow<Boolean> = mutableJoining.asStateFlow()

    private val mutablePhotoFailed = MutableStateFlow(false)
    val photoFailed: StateFlow<Boolean> = mutablePhotoFailed.asStateFlow()

    private val mutableAlerts = MutableStateFlow(app.settings.alerts)
    val alerts: StateFlow<AlertChoice> = mutableAlerts.asStateFlow()

    private val mutableAllowed = MutableStateFlow(app.alerts.allowed)
    val alertsAllowed: StateFlow<Boolean> = mutableAllowed.asStateFlow()

    private val mutableAsked = MutableStateFlow(app.settings.askedAlerts)
    val alertsAsked: StateFlow<Boolean> = mutableAsked.asStateFlow()

    private val mutableFollowed = MutableStateFlow(0)
    val followed: StateFlow<Int> = mutableFollowed.asStateFlow()

    private var shownTo: String? = null

    init {
        today.setMyPhoto(app.settings.photo)
        loadMe()
        viewModelScope.launch { app.dropped.collect { if (inside.value && app.vault.read() != null) signedOut() } }
    }

    fun load() {
        viewModelScope.launch { today.load() }
    }

    fun setLanguage(language: Language) {
        app.settings.language = language
        mutableLanguage.value = language
    }

    fun loadMe() {
        viewModelScope.launch {
            me.load()
            step.look()
            me.state.value.profile?.let(::show)
            loadPeople()
        }
    }

    fun prove() {
        viewModelScope.launch {
            signIn.prove()
            if (signIn.state.value.session != null) loadMe()
        }
    }

    fun forgetHalfway() = signIn.signOut()

    fun stepNext() {
        viewModelScope.launch { step.next() }
    }

    fun erase() {
        viewModelScope.launch {
            val owner = app.vault.read()?.userId ?: return@launch
            erasing.erase()
            if (erasing.state.value?.gone != true) return@launch
            app.settings.forget(owner)
            app.alerts.clear()
            signIn.erased()
            erasing.close()
            emptied()
        }
    }

    fun seen(now: Boolean) {
        app.alerts.onScreen = now
        if (!now) return
        app.alerts.clear()
        checkAlerts()
    }

    fun checkAlerts() {
        mutableAllowed.value = app.alerts.allowed
        settleAlerts()
    }

    private fun settleAlerts() {
        if (app.withMembers && !me.state.value.unconfirmed) app.scope.launch { app.doorbell.settle() }
    }

    fun setAlerts(choice: AlertChoice) {
        app.settings.alerts = choice
        mutableAlerts.value = choice
        settleAlerts()
    }

    fun askedAlerts() {
        app.settings.askedAlerts = true
        mutableAsked.value = true
        checkAlerts()
    }

    fun follow(id: String) {
        if (!app.withMembers) return
        viewModelScope.launch {
            startOver()
            chat.refresh()
            val person = chat.state.value.chats.firstOrNull { it.person.id == id }?.person ?: return@launch
            mutableFollowed.value++
            chat.open(person)
        }
    }

    private fun startOver() {
        val who = app.vault.read()?.userId
        if (who == shownTo) return
        shownTo = who
        today.clear()
        chat.clear()
        safety.clear()
    }

    private suspend fun loadPeople() {
        startOver()
        val now = me.state.value
        if (app.withMembers && (now.profile == null || now.unconfirmed)) return
        coroutineScope {
            launch { today.load() }
            launch { chat.refresh() }
            launch { safety.load() }
        }
        settleAlerts()
    }

    suspend fun stayFresh() {
        if (!app.withMembers) return
        if (me.state.value.unconfirmed) loadMe()
        coroutineScope {
            launch { app.live.listen { heard(it) } }
            launch { checkNow() }
        }
    }

    private suspend fun heard(id: String?) {
        if (me.state.value.profile == null || me.state.value.unconfirmed) return
        if (chat.state.value.open?.person?.id == id) chat.look() else chat.refresh(all = id == null)
    }

    private suspend fun checkNow() {
        var turn = 0
        while (true) {
            val open = chat.state.value.open != null
            delay(if (app.live.connected) 60_000 else if (open) 5_000 else 20_000)
            if (me.state.value.profile == null || me.state.value.unconfirmed) continue
            if (chat.state.value.open != null) chat.look() else chat.refresh(all = turn++ % 15 == 14)
        }
    }

    fun openChat(person: Person) {
        viewModelScope.launch { chat.open(person) }
    }

    fun sendMessage() {
        viewModelScope.launch { chat.send() }
    }

    fun olderMessages() {
        viewModelScope.launch { chat.older() }
    }

    fun showPhotoHere(shown: Boolean) {
        viewModelScope.launch { chat.showPhoto(shown) }
    }

    fun startSafety(person: Person) = safety.start(person, hasChat = chat.state.value.chats.any { it.person.id == person.id })

    fun startSafety(gone: Blocked) = safety.start(gone)

    fun block() {
        viewModelScope.launch { safety.block() }
    }

    fun report() {
        viewModelScope.launch { safety.report() }
    }

    fun unblock(id: String) {
        viewModelScope.launch {
            if (safety.unblock(id)) chat.refresh()
        }
    }

    private fun show(profile: MyProfile) {
        app.settings.photo = profile.photoChoice
        today.setMyPhoto(profile.photoChoice)
        today.setMyInterests(profile.interests)
    }

    fun setPhoto(choice: PhotoChoice) {
        val before = app.settings.photo
        app.settings.photo = choice
        today.setMyPhoto(choice)
        viewModelScope.launch {
            if (!me.choose(choice)) {
                app.settings.photo = before
                today.setMyPhoto(before)
            }
        }
    }

    fun startJoining() {
        mutablePhotoFailed.value = false
        join.start(app.vault.read())
        mutableJoining.value = true
    }

    fun editPart(step: JoinStep) {
        val session = app.vault.read() ?: return
        val profile = me.state.value.profile ?: return
        mutablePhotoFailed.value = false
        join.edit(step, session, profile.copy(photoChoice = app.settings.photo), null)
        mutableJoining.value = true
    }

    fun confirmEmail() {
        val session = app.vault.read() ?: return
        join.edit(JoinStep.Confirm, session, me.state.value.profile ?: return, null)
        mutableJoining.value = true
    }

    fun nextStep() {
        viewModelScope.launch {
            val step = join.state.value.step
            join.next()
            val now = join.state.value
            val session = now.session
            if (session != null && (now.step == JoinStep.Confirm || now.done)) {
                if (step != JoinStep.Confirm) {
                    me.keep(session, now.draft, now.photo)
                    show(now.draft)
                }
                if (now.done && step == JoinStep.Confirm) me.confirmed()
                if (!now.done) me.waitingToConfirm()
            }
        }
    }

    fun sendAgain() {
        viewModelScope.launch { join.sendAgain() }
    }

    fun pickedPhoto(uri: Uri) {
        viewModelScope.launch {
            val photo = app.shrinker.shrink(uri)
            mutablePhotoFailed.value = photo == null
            if (photo != null) join.photo(photo)
        }
    }

    fun stopJoining() {
        mutableJoining.value = false
        val session = app.vault.read() ?: return
        if (!inside.value) {
            signIn.joined(session)
            mutableInside.value = true
        }
        when {
            me.state.value.email == null -> loadMe()
            today.state.value.people.isEmpty() || shownTo != session.userId -> viewModelScope.launch { loadPeople() }
        }
    }

    fun submit() {
        viewModelScope.launch {
            signIn.submit()
            if (signIn.state.value.session != null) loadMe()
        }
    }

    fun forgot() {
        viewModelScope.launch { signIn.forgot() }
    }

    fun changePassword() {
        viewModelScope.launch { signIn.changePassword() }
    }

    fun resetCodeAgain() {
        viewModelScope.launch { signIn.sendCodeAgain() }
    }

    fun send() {
        viewModelScope.launch { today.send() }
    }

    fun enter() {
        mutableInside.value = true
    }

    fun leave() {
        app.vault.read()?.takeIf { app.withMembers }?.let {
            app.scope.launch {
                app.doorbell.leave(it)
                app.auth.signOut(it)
            }
        }
        signedOut()
    }

    private fun signedOut() {
        app.alerts.clear()
        signIn.signOut()
        emptied()
    }

    private fun emptied() {
        step.look()
        mutableAlerts.value = app.settings.alerts
        me.clear()
        startOver()
        viewModelScope.launch { loadPeople() }
        app.settings.write(null)
        app.settings.photo = PhotoChoice.Hidden
        today.setMyPhoto(PhotoChoice.Hidden)
        today.setMyInterests(emptySet())
        mutableInside.value = false
    }
}
