package com.vibenou.core.server

import com.vibenou.core.me.Gender
import com.vibenou.core.me.Kept
import com.vibenou.core.me.MyPhoto
import com.vibenou.core.me.MyProfile
import com.vibenou.core.me.ProfileStore
import com.vibenou.core.me.Seeking
import com.vibenou.core.people.Interest
import com.vibenou.core.people.Moment
import com.vibenou.core.people.People
import com.vibenou.core.people.Person
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.Picture
import com.vibenou.core.people.PromptId
import com.vibenou.core.people.TodayRepository
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.serialization.Serializable

@Serializable
private data class Words(val prompt: String, val answer: String)

@Serializable
private data class Photo(val state: String = "none", val card: String? = null, val small: String? = null)

@Serializable
private data class Card(
    val id: String, val name: String, val age: Int, val from: String = "", val livesIn: String = "",
    val interests: List<String> = emptyList(), val moments: List<Words> = emptyList(), val photoHidden: Boolean = true,
    val hasPhoto: Boolean = false, val photo: Photo = Photo(),
)

@Serializable
private data class Day(val people: List<Card> = emptyList())

@Serializable
private data class Mine(
    val born: String? = null, val gender: String? = null, val seeking: String? = null, val profile: MyCard? = null, val photo: Photo? = null,
)

@Serializable
private data class MyCard(
    val name: String, val from: String = "", val livesIn: String = "", val interests: List<String> = emptyList(),
    val moments: List<Words> = emptyList(), val photoHidden: Boolean = true, val hasPhoto: Boolean = false,
)

@Serializable
private data class Saved(
    val name: String, val born: String, val from: String, val livesIn: String, val gender: String, val seeking: String?,
    val language: String, val photoHidden: Boolean, val interests: List<String>, val moments: List<Words>,
)

private fun interests(names: List<String>) = names.mapNotNull { name -> Interest.entries.firstOrNull { it.name == name } }.toSet()
private fun answers(words: List<Words>) = words.mapNotNull { one -> PromptId.entries.firstOrNull { it.name == one.prompt }?.let { it to one.answer } }

class ServerPeople(private val server: Server) : TodayRepository, People {
    private val fresh = mutableMapOf<String, Pair<Photo, TimeMark>>()

    override suspend fun today(): Kept<List<Person>> = server.run { read<Day>("/today").people.map(::person) }

    override suspend fun person(id: String): Kept<Person?> = server.run {
        try {
            person(read<Card>("/members/$id"))
        } catch (e: Refusal) {
            if (e.status == 404) null else throw e
        }
    }

    override suspend fun picture(id: String, small: Boolean): Kept<Picture> = server.run {
        val kept = fresh.remove(id)?.takeIf { it.second.elapsedNow() < 4.minutes }?.first
        val photo = kept ?: try {
            read<Card>("/members/$id").photo
        } catch (e: Refusal) {
            if (e.status == 404) Photo("hidden") else throw e
        }
        val link = if (small) photo.small else photo.card
        when {
            photo.state == "hidden" -> Picture.Hidden
            link == null -> Picture.None
            else -> Picture.Here(server.bytes(link))
        }
    }

    private fun person(card: Card): Person {
        fresh[card.id] = card.photo to TimeSource.Monotonic.markNow()
        return Person(
            id = card.id, name = card.name, age = card.age, livesIn = card.livesIn, from = card.from,
            picture = when (card.photo.state) {
                "hidden" -> Picture.Hidden
                "open" -> Picture.Waiting
                else -> Picture.None
            },
            moments = answers(card.moments).map { (prompt, answer) -> Moment.Words(prompt, answer) },
            interests = interests(card.interests),
            isSample = false,
        )
    }
}

class ServerProfileStore(private val server: Server, private val language: () -> String) : ProfileStore {
    override suspend fun load(userId: String): Kept<MyProfile?> = server.run {
        val mine = read<Mine>("/me")
        val card = mine.profile ?: return@run null
        MyProfile(
            name = card.name, born = mine.born, from = card.from, livesIn = card.livesIn,
            gender = Gender.entries.firstOrNull { it.stored == mine.gender },
            seeking = Seeking.entries.firstOrNull { it.stored == mine.seeking },
            interests = interests(card.interests), words = answers(card.moments).toMap(),
            photoChoice = if (card.photoHidden) PhotoChoice.Hidden else PhotoChoice.Shown, hasPhoto = card.hasPhoto,
        )
    }

    override suspend fun photo(userId: String): Kept<ByteArray?> = server.run { read<Mine>("/me").photo?.card?.let { server.bytes(it) } }

    override suspend fun save(userId: String, email: String, profile: MyProfile, photo: MyPhoto?, isNew: Boolean): Kept<Unit> = server.run {
        val body = Saved(
            name = profile.name, born = profile.born.orEmpty(), from = profile.from, livesIn = profile.livesIn,
            gender = (profile.gender ?: Gender.Woman).stored, seeking = profile.seeking?.stored, language = language(),
            photoHidden = profile.photoChoice == PhotoChoice.Hidden, interests = profile.interests.map { it.name },
            moments = profile.words.map { (prompt, answer) -> Words(prompt.name, answer) },
        )
        put("/me/profile", encode(body))
        if (photo != null) upload("/me/photo?small=${photo.small.size}", photo.small + photo.card)
    }.empty()
}
