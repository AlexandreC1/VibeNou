package com.vibenou.app.data

import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.chat.AlertChoice
import com.vibenou.core.chat.Devices
import com.vibenou.core.me.Kept
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun interface PushTokens {
    suspend fun token(): String?
}

class Doorbell(
    private val settings: Settings,
    private val vault: SessionVault,
    private val devices: Devices,
    private val tokens: PushTokens,
    private val alerts: Alerts,
) {
    private val turn = Mutex()

    suspend fun settle() = turn.withLock {
        val session = vault.read() ?: return@withLock
        val wanted = settings.alerts != AlertChoice.Off && alerts.allowed
        val token = if (wanted) tokens.token() ?: return@withLock else null
        val mark = token?.let { "${session.userId} $it" }
        if (mark == settings.registered) return@withLock
        val kept = if (token != null) devices.add(settings.deviceId, token) else devices.remove(session, settings.deviceId)
        if (kept is Kept.Yes) settings.registered = mark
    }

    suspend fun leave(session: Session) = turn.withLock {
        if (settings.registered != null) devices.remove(session, settings.deviceId)
        settings.registered = null
    }
}
