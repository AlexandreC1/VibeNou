package com.vibenou.core.server

import com.vibenou.core.chat.ChatStore
import com.vibenou.core.chat.Line
import com.vibenou.core.chat.Pending
import com.vibenou.core.chat.Room
import com.vibenou.core.chat.millisOf
import com.vibenou.core.me.Kept
import com.vibenou.core.people.Person
import com.vibenou.core.people.PromptId
import com.vibenou.core.safety.Blocked
import com.vibenou.core.safety.Report
import com.vibenou.core.safety.SafetyStore
import kotlinx.serialization.Serializable

@Serializable
private data class Place(
    val otherId: String, val last: String, val lastMine: Boolean, val stamp: String, val unread: Int,
    val mineFirst: Boolean, val answered: Boolean, val closed: Boolean = false,
) {
    fun room() = Room(otherId, last, lastMine, millisOf(stamp), unread, mineFirst, answered, closed, stamp)
}

@Serializable
private data class Places(val chats: List<Place> = emptyList())

@Serializable
private data class Said(val id: String, val mine: Boolean, val text: String, val about: String? = null, val stamp: String)

@Serializable
private data class SaidList(val lines: List<Said> = emptyList())

@Serializable
private data class Saying(val id: String, val text: String, val about: String? = null)

@Serializable
private data class Names(val people: List<Name> = emptyList())

@Serializable
private data class Name(val id: String, val name: String = "")

@Serializable
private data class Reason(val name: String, val reason: String)

@Serializable
private data class Harmed(val about: String, val harm: String, val words: String, val withChat: Boolean)

@Serializable
private data class Shown(val shown: Boolean = false)

class ServerChatStore(private val server: Server) : ChatStore {
    override suspend fun rooms(since: String?): Kept<List<Room>> = server.run {
        read<Places>(if (since == null) "/chats" else "/chats?since=$since").chats.map(Place::room)
    }

    override suspend fun room(otherId: String): Kept<Room?> = server.run {
        try {
            read<Place>("/chats/$otherId").room()
        } catch (e: Refusal) {
            if (e.status == 404) null else throw e
        }
    }

    override suspend fun lines(otherId: String, after: String?, before: String?): Kept<List<Line>> = server.run {
        val edge = after?.let { "?after=$it" } ?: before?.let { "?before=$it" }.orEmpty()
        read<SaidList>("/chats/$otherId/messages$edge").lines.map { one ->
            Line(one.id, one.mine, one.text, millisOf(one.stamp), PromptId.entries.firstOrNull { it.name == one.about }, one.stamp)
        }
    }

    override suspend fun send(message: Pending, room: Room?): Kept<Unit> = server.run {
        post("/chats/${message.to}/messages", encode(Saying(message.id, message.text, message.about?.name)))
    }.empty()

    override suspend fun seen(otherId: String): Kept<Unit> = server.run { post("/chats/$otherId/read") }.empty()
}

class ServerSafetyStore(private val server: Server) : SafetyStore {
    override suspend fun block(person: Person, reason: String): Kept<Unit> =
        server.run { put("/blocks/${person.id}", encode(Reason(person.name, reason))) }.empty()

    override suspend fun unblock(id: String): Kept<Unit> = server.run { delete("/blocks/$id") }.empty()

    override suspend fun blocked(): Kept<List<Blocked>> = server.run { read<Names>("/blocks").people.map { Blocked(it.id, it.name) } }

    override suspend fun left(): Kept<List<Blocked>> = server.run { read<Names>("/left").people.map { Blocked(it.id, it.name) } }

    override suspend fun report(report: Report): Kept<Unit> = server.run {
        val words = report.words.trim().ifEmpty { report.harm.name }
        put("/reports/${report.id}", encode(Harmed(report.about.id, report.harm.stored, words, report.lines.isNotEmpty())))
    }.empty()

    override suspend fun showPhoto(to: String, shown: Boolean): Kept<Unit> =
        server.run { if (shown) put("/me/photo/grants/$to") else delete("/me/photo/grants/$to") }.empty()

    override suspend fun showsPhoto(to: String): Kept<Boolean> = server.run { read<Shown>("/me/photo/grants/$to").shown }
}
