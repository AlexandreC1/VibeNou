package com.vibenou.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class KnockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as VibeNouApp
        val waiting = goAsync()
        app.scope.launch {
            withTimeoutOrNull(8_000) { app.alerts.arrived(intent.getStringExtra("to"), intent.getStringExtra("chat")) }
            waiting.finish()
        }
    }
}
