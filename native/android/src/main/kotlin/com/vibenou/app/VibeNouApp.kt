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
import com.vibenou.core.auth.FirebaseAuthGateway
import com.vibenou.core.auth.SecondStep
import com.vibenou.core.auth.ServerSecondStep
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.chat.ChatStore
import com.vibenou.core.chat.FirestoreChatStore
import com.vibenou.core.chat.FirestoreDevices
import com.vibenou.core.chat.SampleChatStore
import com.vibenou.core.firebase.Firestore
import com.vibenou.core.me.AccountEraser
import com.vibenou.core.me.FirestoreProfileStore
import com.vibenou.core.me.ProfileStore
import com.vibenou.core.me.ServerEraser
import com.vibenou.core.people.MemberDirectory
import com.vibenou.core.people.People
import com.vibenou.core.people.SampleDirectory
import com.vibenou.core.people.TodayRepository
import com.vibenou.core.safety.FirestoreSafetyStore
import com.vibenou.core.safety.SafetyStore
import com.vibenou.core.safety.SampleSafetyStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class VibeNouApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.PUSH_APP.isNotEmpty()) doorbell
    }

    val settings by lazy { Settings(this) }
    val vault: SessionVault by lazy { KeystoreSessionVault(this) }
    val onPhoneOnly = BuildConfig.LAB.isEmpty()
    val shrinker by lazy { PhotoShrinker(contentResolver) }
    private val onPhoneAuth by lazy { OnPhoneAuth(this, FirebaseAuthGateway(http, BuildConfig.FIREBASE_KEY)) }
    private val onPhoneProfiles by lazy { OnPhoneProfileStore(this) }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val auth: AuthGateway by lazy {
        if (onPhoneOnly) {
            onPhoneAuth
        } else {
            FirebaseAuthGateway(
                http, "lab",
                baseUrl = "http://${BuildConfig.LAB}:9099/identitytoolkit.googleapis.com/v1",
                tokenUrl = "http://${BuildConfig.LAB}:9099/securetoken.googleapis.com/v1",
            )
        }
    }
    private val firestore by lazy {
        Firestore(
            http, auth, vault, "demo-vibenou",
            baseUrl = "http://${BuildConfig.LAB}:8080/v1",
            callUrl = "http://${BuildConfig.LAB}:5001/demo-vibenou/us-central1",
        )
    }
    val profiles: ProfileStore by lazy {
        if (onPhoneOnly) onPhoneProfiles else FirestoreProfileStore(firestore) { settings.language.code }
    }

    val second: SecondStep by lazy { ServerSecondStep(firestore) }
    val eraser: AccountEraser by lazy {
        if (onPhoneOnly) OnPhoneEraser(onPhoneAuth, onPhoneProfiles) else ServerEraser(firestore)
    }
    val alerts by lazy { Alerts(this, settings, vault, ::people, ::chats) }
    val doorbell by lazy {
        val tokens = if (BuildConfig.PUSH_APP.isEmpty()) PushTokens { "lab-${settings.deviceId}" } else GooglePush(this)
        Doorbell(settings, vault, FirestoreDevices(firestore, "android"), tokens, alerts)
    }

    private val sampleDirectory by lazy { SampleDirectory() }
    private val sampleChats by lazy { SampleChatStore() }
    private val sampleSafety by lazy { SampleSafetyStore() }
    private val memberDirectory by lazy { MemberDirectory(firestore) }
    private val memberChats by lazy { FirestoreChatStore(firestore) }
    private val memberSafety by lazy { FirestoreSafetyStore(firestore) }

    val withMembers: Boolean get() = !onPhoneOnly && vault.read() != null
    fun today(): TodayRepository = if (withMembers) memberDirectory else sampleDirectory
    fun people(): People = if (withMembers) memberDirectory else sampleDirectory
    fun chats(): ChatStore = if (withMembers) memberChats else sampleChats
    fun safety(): SafetyStore = if (withMembers) memberSafety else sampleSafety

    private val http by lazy {
        HttpClient(OkHttp) {
            engine {
                config {
                    connectTimeout(15, TimeUnit.SECONDS)
                    readTimeout(20, TimeUnit.SECONDS)
                }
            }
        }
    }
}
