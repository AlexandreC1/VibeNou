package com.vibenou.app

import android.app.Application
import com.vibenou.app.data.KeystoreSessionVault
import com.vibenou.app.data.OnPhoneAuth
import com.vibenou.app.data.OnPhoneProfileStore
import com.vibenou.app.data.PhotoShrinker
import com.vibenou.app.data.Settings
import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.FirebaseAuthGateway
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.me.FirestoreProfileStore
import com.vibenou.core.me.ProfileStore
import com.vibenou.core.people.LocalNoteSender
import com.vibenou.core.people.NoteSender
import com.vibenou.core.people.SampleTodayRepository
import com.vibenou.core.people.TodayRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.util.concurrent.TimeUnit

class VibeNouApp : Application() {
    val settings by lazy { Settings(this) }
    val vault: SessionVault by lazy { KeystoreSessionVault(this) }
    val onPhoneOnly = BuildConfig.LAB.isEmpty()
    val shrinker by lazy { PhotoShrinker(contentResolver) }
    val auth: AuthGateway by lazy {
        if (onPhoneOnly) {
            OnPhoneAuth(this, FirebaseAuthGateway(http, BuildConfig.FIREBASE_KEY))
        } else {
            FirebaseAuthGateway(
                http, "lab",
                baseUrl = "http://${BuildConfig.LAB}:9099/identitytoolkit.googleapis.com/v1",
                tokenUrl = "http://${BuildConfig.LAB}:9099/securetoken.googleapis.com/v1",
            )
        }
    }
    val profiles: ProfileStore by lazy {
        if (onPhoneOnly) {
            OnPhoneProfileStore(this)
        } else {
            FirestoreProfileStore(
                http, auth, vault, "demo-vibenou", { settings.language.code },
                baseUrl = "http://${BuildConfig.LAB}:8080/v1",
            )
        }
    }
    val people: TodayRepository by lazy { SampleTodayRepository() }
    val notes: NoteSender by lazy { LocalNoteSender() }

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
