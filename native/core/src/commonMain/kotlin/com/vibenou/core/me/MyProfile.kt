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
    val born: String? = null,
    val from: String = "",
    val livesIn: String = "",
    val gender: Gender? = null,
    val seeking: Seeking? = null,
    val interests: Set<Interest> = emptySet(),
    val words: Map<PromptId, String> = emptyMap(),
    val photoChoice: PhotoChoice = PhotoChoice.Hidden,
    val hasPhoto: Boolean = false,
)

fun ageOn(born: String, today: String): Int? {
    val (year, month, day) = parts(born) ?: return null
    val (thisYear, thisMonth, thisDay) = parts(today) ?: return null
    return thisYear - year - if (thisMonth * 100 + thisDay < month * 100 + day) 1 else 0
}

fun dateFrom(digits: String): String? {
    if (digits.length != 8) return null
    val day = digits.substring(0, 2)
    val month = digits.substring(2, 4)
    return "${digits.substring(4)}-$month-$day".takeIf { parts(it) != null }
}

fun digitsOf(born: String): String = born.split('-').reversed().joinToString("")

private fun parts(date: String): Triple<Int, Int, Int>? {
    val found = date.split('-').mapNotNull(String::toIntOrNull)
    if (found.size != 3) return null
    val (year, month, day) = found
    val leap = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
    val days = when (month) {
        2 -> if (leap) 29 else 28
        4, 6, 9, 11 -> 30
        in 1..12 -> 31
        else -> return null
    }
    return if (day in 1..days && year >= 1900) Triple(year, month, day) else null
}

private val json = Json { ignoreUnknownKeys = true }

fun encodeProfile(profile: MyProfile): String = json.encodeToString(profile)

fun decodeProfile(text: String): MyProfile? = runCatching { json.decodeFromString<MyProfile>(text) }.getOrNull()

class MyPhoto(val card: ByteArray, val small: ByteArray)

interface ProfileStore {
    suspend fun load(userId: String): Kept<MyProfile?>
    suspend fun photo(userId: String): Kept<ByteArray?>
    suspend fun save(userId: String, email: String, profile: MyProfile, photo: MyPhoto?, isNew: Boolean): Kept<Unit>
}
