package com.vibenou.core.chat

import com.vibenou.core.auth.Session
import com.vibenou.core.me.Kept

interface Devices {
    suspend fun add(id: String, token: String): Kept<Unit>
    suspend fun remove(session: Session, id: String): Kept<Unit>
}
