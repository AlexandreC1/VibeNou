package com.vibenou.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibenou.core.auth.SignInModel
import com.vibenou.core.me.JoinModel
import com.vibenou.core.me.JoinStep
import com.vibenou.core.me.MeModel
import com.vibenou.core.me.MyProfile
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.TodayModel
import com.vibenou.core.text.Language
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VibeNouApp
    val signIn = SignInModel(app.auth, app.vault)
    val today = TodayModel(app.people, app.notes)
    val me = MeModel(app.auth, app.profiles, app.vault)
    val join = JoinModel(
        app.auth, app.profiles, app.vault, app.settings,
        confirms = !app.onPhoneOnly,
        language = { app.settings.language.code },
    )
    val onPhoneOnly = app.onPhoneOnly

    private val mutableLanguage = MutableStateFlow(app.settings.language)
    val language: StateFlow<Language> = mutableLanguage.asStateFlow()

    private val mutableInside = MutableStateFlow(signIn.state.value.session != null)
    val inside: StateFlow<Boolean> = mutableInside.asStateFlow()

    private val mutableJoining = MutableStateFlow(false)
    val joining: StateFlow<Boolean> = mutableJoining.asStateFlow()

    private val mutablePhotoFailed = MutableStateFlow(false)
    val photoFailed: StateFlow<Boolean> = mutablePhotoFailed.asStateFlow()

    init {
        today.setMyPhoto(app.settings.photo)
        load()
        loadMe()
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
            me.state.value.profile?.let(::show)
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
        if (me.state.value.email == null) loadMe()
    }

    fun submit() {
        viewModelScope.launch {
            signIn.submit()
            if (signIn.state.value.session != null) loadMe()
        }
    }

    fun resetPassword() {
        viewModelScope.launch { signIn.resetPassword() }
    }

    fun send() {
        viewModelScope.launch { today.send() }
    }

    fun enter() {
        mutableInside.value = true
    }

    fun leave() {
        signIn.signOut()
        me.clear()
        app.settings.write(null)
        app.settings.photo = PhotoChoice.Hidden
        today.setMyPhoto(PhotoChoice.Hidden)
        today.setMyInterests(emptySet())
        mutableInside.value = false
    }
}
