package com.vibenou.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibenou.core.auth.SignInModel
import com.vibenou.core.people.ShutterLevel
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

    private val mutableLanguage = MutableStateFlow(app.settings.language)
    val language: StateFlow<Language> = mutableLanguage.asStateFlow()

    private val mutableInside = MutableStateFlow(signIn.state.value.session != null)
    val inside: StateFlow<Boolean> = mutableInside.asStateFlow()

    init {
        today.setMyShutters(app.settings.shutters)
        load()
    }

    fun load() {
        viewModelScope.launch { today.load() }
    }

    fun setLanguage(language: Language) {
        app.settings.language = language
        mutableLanguage.value = language
    }

    fun setShutters(level: ShutterLevel) {
        app.settings.shutters = level
        today.setMyShutters(level)
    }

    fun submit() {
        viewModelScope.launch { signIn.submit() }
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
        mutableInside.value = false
    }
}
