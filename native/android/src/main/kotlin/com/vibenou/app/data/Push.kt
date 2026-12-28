package com.vibenou.app.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.vibenou.app.BuildConfig
import com.vibenou.app.VibeNouApp
import kotlin.coroutines.resume
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

class GooglePush(context: Context) : PushTokens {
    init {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApplicationId(BuildConfig.PUSH_APP)
                .setApiKey(BuildConfig.FIREBASE_KEY)
                .setProjectId(BuildConfig.PUSH_PROJECT)
                .setGcmSenderId(BuildConfig.PUSH_SENDER)
                .build()
            FirebaseApp.initializeApp(context, options)
        }
    }

    override suspend fun token(): String? = suspendCancellableCoroutine { waiting ->
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            waiting.resume(if (task.isSuccessful) task.result else null)
        }
    }
}

class PushService : FirebaseMessagingService() {
    private val app get() = application as VibeNouApp

    override fun onMessageReceived(message: RemoteMessage) {
        runBlocking { withTimeoutOrNull(8_000) { app.alerts.arrived(message.data["to"], message.data["chat"]) } }
    }

    override fun onNewToken(token: String) {
        app.scope.launch { app.doorbell.settle() }
    }
}
