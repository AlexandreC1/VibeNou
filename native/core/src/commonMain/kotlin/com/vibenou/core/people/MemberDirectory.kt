package com.vibenou.core.people

import com.vibenou.core.firebase.Firestore
import com.vibenou.core.firebase.Refusal
import com.vibenou.core.firebase.bytes
import com.vibenou.core.firebase.flag
import com.vibenou.core.firebase.number
import com.vibenou.core.firebase.text
import com.vibenou.core.me.Kept
import com.vibenou.core.me.interests
import com.vibenou.core.me.words
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

class MemberDirectory(private val firestore: Firestore) : TodayRepository, People {
    override suspend fun today(): Kept<List<Person>> = firestore.run {
        val ids = call("today").getValue("people").jsonArray.map { it.jsonPrimitive.content }
        coroutineScope { ids.map { id -> async { card(id) } }.awaitAll() }.filterNotNull()
    }

    override suspend fun person(id: String): Kept<Person?> = firestore.run { card(id) }

    @OptIn(ExperimentalEncodingApi::class)
    override suspend fun picture(id: String, small: Boolean): Kept<Picture> = firestore.run {
        val field = if (small) "small" else "image"
        try {
            find("profiles/$id/photo/current", field)?.bytes(field)?.let { Picture.Here(Base64.decode(it)) } ?: Picture.None
        } catch (e: Refusal) {
            if (e.status == 403) Picture.Hidden else throw e
        }
    }

    private suspend fun Firestore.Desk.card(id: String): Person? {
        val fields = try {
            find("profiles/$id")
        } catch (e: Refusal) {
            if (e.status == 403) null else throw e
        } ?: return null
        return Person(
            id = id,
            name = fields.text("name"),
            age = fields.number("age") ?: return null,
            livesIn = fields.text("livesIn"),
            from = fields.text("from"),
            picture = when {
                fields.flag("photoHidden") -> Picture.Hidden
                fields.flag("hasPhoto") -> Picture.Waiting
                else -> Picture.None
            },
            moments = fields.words().map { (prompt, answer) -> Moment.Words(prompt, answer) },
            interests = fields.interests(),
            isSample = false,
        )
    }
}
