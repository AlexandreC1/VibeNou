package com.vibenou.core.chat

import com.vibenou.core.me.Kept
import com.vibenou.core.people.Person
import com.vibenou.core.people.PromptId
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val MESSAGE_LIMIT = 2000
const val PAGE = 50

data class Room(
    val otherId: String,
    val last: String,
    val lastMine: Boolean,
    val lastAt: Long,
    val unread: Int,
    val mineFirst: Boolean,
    val answered: Boolean,
    val closed: Boolean = false,
    val stamp: String = "",
)

enum class LineState { Sent, Waiting, Refused }

data class Line(
    val id: String,
    val mine: Boolean,
    val text: String,
    val at: Long,
    val about: PromptId? = null,
    val stamp: String = "",
    val state: LineState = LineState.Sent,
)

@Serializable
data class Pending(val id: String, val to: String, val text: String, val about: PromptId?, val at: Long)

private val json = Json { ignoreUnknownKeys = true }

fun encodePending(waiting: List<Pending>): String = json.encodeToString(waiting)

fun decodePending(text: String?): List<Pending> =
    text?.let { runCatching { json.decodeFromString<List<Pending>>(it) }.getOrNull() }.orEmpty()

interface Outbox {
    fun read(owner: String): List<Pending>
    fun write(owner: String, waiting: List<Pending>)
}

interface ChatStore {
    suspend fun rooms(since: String? = null): Kept<List<Room>>
    suspend fun room(otherId: String): Kept<Room?>
    suspend fun lines(otherId: String, after: String? = null, before: String? = null): Kept<List<Line>>
    suspend fun send(message: Pending, room: Room?): Kept<Unit>
    suspend fun seen(otherId: String): Kept<Unit>
}

data class Chat(val person: Person, val room: Room)

enum class Turn { Mine, Theirs, Gone }

data class OpenChat(
    val person: Person,
    val lines: List<Line> = emptyList(),
    val draft: String = "",
    val turn: Turn = Turn.Mine,
    val loading: Boolean = true,
    val offline: Boolean = false,
    val hasOlder: Boolean = false,
    val photoShown: Boolean? = null,
    val photoBusy: Boolean = false,
    val photoFailed: Boolean = false,
)

data class ChatState(
    val chats: List<Chat> = emptyList(),
    val waiting: List<Pending> = emptyList(),
    val loading: Boolean = true,
    val offline: Boolean = false,
    val open: OpenChat? = null,
) {
    val unread: Int get() = chats.count { it.room.unread > 0 }
    val writtenTo: Set<String> get() = chats.mapTo(mutableSetOf()) { it.person.id } + waiting.map { it.to }
}
