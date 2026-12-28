package com.vibenou.core.me

import com.vibenou.core.firebase.Firestore
import com.vibenou.core.firebase.bytes
import com.vibenou.core.firebase.children
import com.vibenou.core.firebase.flag
import com.vibenou.core.firebase.list
import com.vibenou.core.firebase.map
import com.vibenou.core.firebase.nothing
import com.vibenou.core.firebase.number
import com.vibenou.core.firebase.text
import com.vibenou.core.firebase.texts
import com.vibenou.core.people.Interest
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.PromptId
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.serialization.json.JsonObject

@OptIn(ExperimentalEncodingApi::class)
class FirestoreProfileStore(private val firestore: Firestore, private val language: () -> String) : ProfileStore {
    override suspend fun load(userId: String): Kept<MyProfile?> = firestore.run {
        val card = find("profiles/$userId") ?: return@run null
        val account = find("users/$userId") ?: JsonObject(emptyMap())
        MyProfile(
            name = card.text("name"),
            age = card.number("age"),
            from = card.text("from"),
            livesIn = card.text("livesIn"),
            gender = Gender.entries.firstOrNull { it.stored == account.text("gender") },
            seeking = Seeking.entries.firstOrNull { it.stored == account.text("preferredGender").ifEmpty { null } },
            interests = card.interests(),
            words = card.words().toMap(),
            photoChoice = if (card.flag("photoHidden")) PhotoChoice.Hidden else PhotoChoice.Shown,
            hasPhoto = card.flag("hasPhoto"),
        )
    }

    override suspend fun photo(userId: String): Kept<ByteArray?> = firestore.run {
        find("profiles/$userId/photo/current", "image")?.bytes("image")?.let { Base64.decode(it) }
    }

    override suspend fun save(userId: String, email: String, profile: MyProfile, photo: MyPhoto?, isNew: Boolean): Kept<Unit> =
        firestore.run {
            val first = isNew && find("users/$userId", "createdAt") == null
            val account = buildMap {
                put("name", text(profile.name))
                put("age", number(profile.age ?: 0))
                put("gender", profile.gender?.let { text(it.stored) } ?: nothing)
                put("preferredGender", profile.seeking?.stored?.let { text(it) } ?: nothing)
                put("interests", list(profile.interests.map { text(it.name) }))
                put("preferredLanguage", text(language()))
                if (first) {
                    put("uid", text(userId))
                    put("email", text(email))
                    put("bio", text(""))
                }
            }
            val card = mapOf(
                "name" to text(profile.name),
                "age" to number(profile.age ?: 0),
                "from" to text(profile.from),
                "livesIn" to text(profile.livesIn),
                "interests" to list(profile.interests.map { text(it.name) }),
                "moments" to list(
                    profile.words.map { (prompt, answer) -> map(mapOf("prompt" to text(prompt.name), "answer" to text(answer))) },
                ),
                "photoHidden" to flag(profile.photoChoice == PhotoChoice.Hidden),
                "hasPhoto" to flag(profile.hasPhoto || photo != null),
            )
            commit(
                buildList {
                    add(
                        firestore.write(
                            "users/$userId", account,
                            only = if (first) null else account.keys.toList(),
                            now = if (first) listOf("createdAt", "lastActive") else listOf("lastActive"),
                        ),
                    )
                    add(firestore.write("profiles/$userId", card, now = listOf("updatedAt")))
                    if (photo != null) {
                        val images = mapOf("image" to bytes(Base64.encode(photo.card)), "small" to bytes(Base64.encode(photo.small)))
                        add(firestore.write("profiles/$userId/photo/current", images, now = listOf("updatedAt")))
                    }
                },
            )
        }
}

internal fun JsonObject.interests(): Set<Interest> =
    texts("interests").mapNotNull { name -> Interest.entries.firstOrNull { it.name == name } }.toSet()

internal fun JsonObject.words(): List<Pair<PromptId, String>> = children("moments").mapNotNull { fields ->
    PromptId.entries.firstOrNull { it.name == fields.text("prompt") }?.let { it to fields.text("answer") }
}
