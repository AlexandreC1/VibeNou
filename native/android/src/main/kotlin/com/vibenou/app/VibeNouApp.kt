package com.vibenou.app

import android.app.Application
import com.vibenou.app.data.KeystoreSessionVault
import com.vibenou.app.data.Settings
import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.FirebaseAuthGateway
import com.vibenou.core.auth.SessionVault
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
    val auth: AuthGateway by lazy { FirebaseAuthGateway(http, BuildConfig.FIREBASE_KEY) }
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
