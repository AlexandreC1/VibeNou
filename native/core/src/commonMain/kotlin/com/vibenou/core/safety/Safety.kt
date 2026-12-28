package com.vibenou.core.safety

import com.vibenou.core.chat.Line
import com.vibenou.core.chat.roomId
import com.vibenou.core.firebase.Firestore
import com.vibenou.core.firebase.Refusal
import com.vibenou.core.firebase.flag
import com.vibenou.core.firebase.list
import com.vibenou.core.firebase.map
import com.vibenou.core.firebase.text
import com.vibenou.core.me.Kept
import com.vibenou.core.people.Person
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

const val REPORT_LIMIT = 500
const val REPORT_LINES = 30

enum class Harm(val stored: String) {
    Threats("harassment"),
    Money("spam"),
    Fake("fake"),
    Underage("underage"),
    Improper("inappropriate"),
    Other("other"),
}

data class Blocked(val id: String, val name: String)

class Report(val id: String, val about: Person, val harm: Harm, val words: String, val lines: List<Line>)

interface SafetyStore {
    suspend fun block(person: Person, reason: String): Kept<Unit>
    suspend fun unblock(id: String): Kept<Unit>
    suspend fun blocked(): Kept<List<Blocked>>
    suspend fun report(report: Report): Kept<Unit>
    suspend fun showPhoto(to: String, shown: Boolean): Kept<Unit>
    suspend fun showsPhoto(to: String): Kept<Boolean>
}

class FirestoreSafetyStore(private val firestore: Firestore) : SafetyStore {
    override suspend fun block(person: Person, reason: String): Kept<Unit> = firestore.run {
        val mark = firestore.write(
            "users/$me/blockedUsers/${person.id}",
            mapOf("reason" to text(reason), "name" to text(person.name), "who" to text(person.id)),
            now = listOf("blockedAt"),
        )
        val room = "chatRooms/${roomId(me, person.id)}"
        val open = look(room)?.let { it.text("closedBy").isEmpty() } == true
        commit(
            listOfNotNull(
                mark,
                firestore.remove("profiles/$me/shownTo/${person.id}"),
                if (open) firestore.write(room, mapOf("closedBy" to text(me)), only = listOf("closedBy"), exists = true) else null,
            ),
        )
    }

    override suspend fun unblock(id: String): Kept<Unit> = firestore.run {
        val room = "chatRooms/${roomId(me, id)}"
        val mine = look(room)?.text("closedBy") == me
        commit(
            listOfNotNull(
                firestore.remove("users/$me/blockedUsers/$id"),
                if (mine) firestore.write(room, emptyMap(), only = listOf("closedBy"), exists = true) else null,
            ),
        )
    }

    override suspend fun blocked(): Kept<List<Blocked>> = firestore.run {
        val body = buildJsonObject {
            put("from", JsonArray(listOf(buildJsonObject { put("collectionId", "blockedUsers") })))
            put("limit", JsonPrimitive(200))
        }
        query("users/$me", body).map { Blocked(it.id, it.fields.text("name")) }
    }

    override suspend fun report(report: Report): Kept<Unit> = firestore.run {
        val body = buildMap<String, JsonElement> {
            put("reporterId", text(me))
            put("reportedUserId", text(report.about.id))
            put("category", text(report.harm.stored))
            put("reason", text(report.words.trim().ifEmpty { report.harm.name }))
            put("status", text("pending"))
            put("reviewed", flag(false))
            if (report.lines.isNotEmpty()) {
                put("chatRoomId", text(roomId(me, report.about.id)))
                put("messages", list(report.lines.takeLast(REPORT_LINES).map { line ->
                    map(
                        mapOf(
                            "id" to text(line.id),
                            "senderId" to text(if (line.mine) me else report.about.id),
                            "message" to text(line.text),
                            "sentAt" to text(line.stamp),
                        ),
                    )
                }))
            }
        }
        try {
            commit(firestore.write("reports/${report.id}", body, now = listOf("timestamp"), exists = false))
        } catch (e: Refusal) {
            if (e.status !in listOf(403, 409) || look("reports/${report.id}") == null) throw e
        }
    }

    override suspend fun showPhoto(to: String, shown: Boolean): Kept<Unit> = firestore.run {
        val place = "profiles/$me/shownTo/$to"
        if (shown == (find(place) != null)) return@run
        commit(if (shown) firestore.write(place, emptyMap(), now = listOf("shownAt")) else firestore.remove(place))
    }

    override suspend fun showsPhoto(to: String): Kept<Boolean> = firestore.run { find("profiles/$me/shownTo/$to") != null }

    private suspend fun Firestore.Desk.look(path: String) = try {
        find(path)
    } catch (e: Refusal) {
        if (e.status == 403) null else throw e
    }
}

class SampleSafetyStore : SafetyStore {
    private val blocked = mutableListOf<Blocked>()
    private val shown = mutableSetOf<String>()

    override suspend fun block(person: Person, reason: String): Kept<Unit> {
        if (blocked.none { it.id == person.id }) blocked += Blocked(person.id, person.name)
        return Kept.Yes(Unit)
    }

    override suspend fun unblock(id: String): Kept<Unit> {
        blocked.removeAll { it.id == id }
        return Kept.Yes(Unit)
    }

    override suspend fun blocked(): Kept<List<Blocked>> = Kept.Yes(blocked.toList())

    override suspend fun report(report: Report): Kept<Unit> = Kept.Yes(Unit)

    override suspend fun showPhoto(to: String, shown: Boolean): Kept<Unit> {
        if (shown) this.shown += to else this.shown -= to
        return Kept.Yes(Unit)
    }

    override suspend fun showsPhoto(to: String): Kept<Boolean> = Kept.Yes(to in shown)
}
