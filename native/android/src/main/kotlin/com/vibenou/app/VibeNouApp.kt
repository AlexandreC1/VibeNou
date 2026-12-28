package com.vibenou.app

import android.app.Application
import com.vibenou.app.data.Alerts
import com.vibenou.app.data.Doorbell
import com.vibenou.app.data.GooglePush
import com.vibenou.app.data.KeystoreSessionVault
import com.vibenou.app.data.OnPhoneAuth
import com.vibenou.app.data.OnPhoneEraser
import com.vibenou.app.data.OnPhoneProfileStore
import com.vibenou.app.data.PhotoShrinker
import com.vibenou.app.data.PushTokens
import com.vibenou.app.data.Settings
import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.SecondStep
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.chat.ChatStore
import com.vibenou.core.chat.SampleChatStore
import com.vibenou.core.me.AccountEraser
import com.vibenou.core.me.ProfileStore
import com.vibenou.core.people.People
import com.vibenou.core.people.SampleDirectory
import com.vibenou.core.people.TodayRepository
import com.vibenou.core.safety.SafetyStore
import com.vibenou.core.safety.SampleSafetyStore
import com.vibenou.core.server.Live
import com.vibenou.core.server.Server
import com.vibenou.core.server.ServerAuth
import com.vibenou.core.server.ServerChatStore
import com.vibenou.core.server.ServerDevices
import com.vibenou.core.server.ServerEraser
import com.vibenou.core.server.ServerPeople
import com.vibenou.core.server.ServerProfileStore
import com.vibenou.core.server.ServerSafetyStore
import com.vibenou.core.server.ServerSecondStep
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.WebSockets
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow

class VibeNouApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.PUSH_APP.isNotEmpty()) doorbell
    }

    val settings by lazy { Settings(this) }
    val vault: SessionVault by lazy { KeystoreSessionVault(this) }
    val onPhoneOnly = BuildConfig.SERVER.isEmpty()
    val shrinker by lazy { PhotoShrinker(contentResolver) }
    private val onPhoneAuth by lazy { OnPhoneAuth(this) }
    private val onPhoneProfiles by lazy { OnPhoneProfileStore(this) }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val dropped = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val server by lazy { Server(http, BuildConfig.SERVER, vault) { dropped.tryEmit(Unit) } }
    val live by lazy { Live(http, BuildConfig.SERVER, vault) }
    val auth: AuthGateway by lazy { if (onPhoneOnly) onPhoneAuth else ServerAuth(server) { settings.language.code } }
    val profiles: ProfileStore by lazy { if (onPhoneOnly) onPhoneProfiles else ServerProfileStore(server) { settings.language.code } }
    val second: SecondStep by lazy { ServerSecondStep(server) }
    val eraser: AccountEraser by lazy { if (onPhoneOnly) OnPhoneEraser(onPhoneAuth, onPhoneProfiles) else ServerEraser(server) }
    val alerts by lazy { Alerts(this, settings, vault, ::people, ::chats) }
    val doorbell by lazy {
        val tokens = if (BuildConfig.PUSH_APP.isEmpty()) PushTokens { "lab-${settings.deviceId}" } else GooglePush(this)
        Doorbell(settings, vault, ServerDevices(server, "android"), tokens, alerts)
    }

    private val sampleDirectory by lazy { SampleDirectory() }
    private val sampleChats by lazy { SampleChatStore() }
    private val sampleSafety by lazy { SampleSafetyStore() }
    private val memberDirectory by lazy { ServerPeople(server) }
    private val memberChats by lazy { ServerChatStore(server) }
    private val memberSafety by lazy { ServerSafetyStore(server) }

    val withMembers: Boolean get() = !onPhoneOnly && vault.read() != null
    fun today(): TodayRepository = if (withMembers) memberDirectory else sampleDirectory
    fun people(): People = if (withMembers) memberDirectory else sampleDirectory
    fun chats(): ChatStore = if (withMembers) memberChats else sampleChats
    fun safety(): SafetyStore = if (withMembers) memberSafety else sampleSafety

    private val http by lazy {
        HttpClient(OkHttp) {
            install(WebSockets)
            engine {
                config {
                    connectTimeout(15, TimeUnit.SECONDS)
                    readTimeout(20, TimeUnit.SECONDS)
                }
            }
        }
    }
}
