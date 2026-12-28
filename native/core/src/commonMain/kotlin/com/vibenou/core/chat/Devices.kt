package com.vibenou.core.chat

import com.vibenou.core.auth.Session
import com.vibenou.core.firebase.Firestore
import com.vibenou.core.firebase.text
import com.vibenou.core.me.Kept

interface Devices {
    suspend fun add(id: String, token: String): Kept<Unit>
    suspend fun remove(session: Session, id: String): Kept<Unit>
}

class FirestoreDevices(private val firestore: Firestore, private val system: String) : Devices {
    override suspend fun add(id: String, token: String): Kept<Unit> = firestore.run {
        commit(firestore.write("users/$me/devices/$id", mapOf("token" to text(token), "system" to text(system)), now = listOf("at")))
    }

    override suspend fun remove(session: Session, id: String): Kept<Unit> = firestore.with(session) {
        commit(firestore.remove("users/$me/devices/$id"))
    }
}
