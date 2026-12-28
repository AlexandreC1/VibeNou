package com.vibenou.core.me

import com.vibenou.core.people.Interest
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.PromptId
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val ADULT = 18
const val OLDEST = 120
const val NAME_LIMIT = 50
const val PLACE_LIMIT = 60
const val ANSWER_LIMIT = 160
const val PASSWORD_MIN = 8

enum class Gender(val stored: String) { Woman("female"), Man("male") }

enum class Seeking(val stored: String?) { Women("female"), Men("male"), Everyone(null) }

@Serializable
data class MyProfile(
    val name: String = "",
    val age: Int? = null,
    val from: String = "",
    val livesIn: String = "",
    val gender: Gender? = null,
    val seeking: Seeking? = null,
    val interests: Set<Interest> = emptySet(),
    val words: Map<PromptId, String> = emptyMap(),
    val photoChoice: PhotoChoice = PhotoChoice.Hidden,
)

private val json = Json { ignoreUnknownKeys = true }

fun encodeProfile(profile: MyProfile): String = json.encodeToString(profile)

fun decodeProfile(text: String): MyProfile? = runCatching { json.decodeFromString<MyProfile>(text) }.getOrNull()

class MyPhoto(val card: ByteArray, val small: ByteArray)

sealed interface Kept<out T> {
    data class Yes<T>(val value: T) : Kept<T>
    data class No(val offline: Boolean) : Kept<Nothing>
}

interface ProfileStore {
    suspend fun load(userId: String): Kept<MyProfile?>
    suspend fun photo(userId: String): Kept<ByteArray?>
    suspend fun save(userId: String, email: String, profile: MyProfile, photo: MyPhoto?, isNew: Boolean): Kept<Unit>
}
