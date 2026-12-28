package com.vibenou.core.chat

import com.vibenou.core.firebase.Document
import com.vibenou.core.firebase.Firestore
import com.vibenou.core.firebase.Refusal
import com.vibenou.core.firebase.child
import com.vibenou.core.firebase.flag
import com.vibenou.core.firebase.list
import com.vibenou.core.firebase.map
import com.vibenou.core.firebase.number
import com.vibenou.core.firebase.stamp
import com.vibenou.core.firebase.text
import com.vibenou.core.firebase.texts
import com.vibenou.core.me.Kept
import com.vibenou.core.people.PromptId
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

fun roomId(a: String, b: String) = if (a < b) "${a}_$b" else "${b}_$a"

class FirestoreChatStore(private val firestore: Firestore) : ChatStore {
    override suspend fun room(otherId: String): Kept<Room?> = firestore.run {
        look("chatRooms/${roomId(me, otherId)}")?.let { room(it, me) }
    }

    override suspend fun rooms(since: String?): Kept<List<Room>> = firestore.run {
        val body = buildJsonObject {
            put("from", from("chatRooms"))
            val mine = filter("participants", "ARRAY_CONTAINS", text(me))
            put("where", if (since == null) mine else all(mine, filter("lastMessageTime", "GREATER_THAN", time(since))))
            put("orderBy", order("lastMessageTime", "DESCENDING"))
            put("limit", JsonPrimitive(100))
        }
        query("", body).mapNotNull { room(it.fields, me) }
    }

    override suspend fun lines(otherId: String, after: String?, before: String?): Kept<List<Line>> = firestore.run {
        val body = buildJsonObject {
            put("from", from("messages"))
            val edge = after?.let { filter("timestamp", "GREATER_THAN", time(it)) }
                ?: before?.let { filter("timestamp", "LESS_THAN", time(it)) }
            if (edge != null) put("where", edge)
            put("orderBy", order("timestamp", if (after != null) "ASCENDING" else "DESCENDING"))
            put("limit", JsonPrimitive(PAGE))
        }
        val found = query("chatRooms/${roomId(me, otherId)}", body).map { line(it, me) }
        if (after != null) found else found.asReversed()
    }

    override suspend fun send(message: Pending, room: Room?): Kept<Unit> = firestore.run {
        val id = roomId(me, message.to)
        try {
            commit(delivery(me, id, message, room))
        } catch (e: Refusal) {
            if (e.status !in listOf(400, 403, 404, 409)) throw e
            if (exists("chatRooms/$id/messages/${message.id}")) return@run
            val now = look("chatRooms/$id")?.let { room(it, me) }
            if (now == null && room == null || now == room) throw e
            commit(delivery(me, id, message, now))
        }
    }

    override suspend fun seen(otherId: String): Kept<Unit> = firestore.run {
        val field = "unreadCount.`$me`"
        commit(
            firestore.write(
                "chatRooms/${roomId(me, otherId)}",
                mapOf("unreadCount" to map(mapOf(me to number(0)))),
                only = listOf(field),
                exists = true,
            ),
        )
    }

    private fun delivery(me: String, id: String, message: Pending, room: Room?): List<JsonObject> {
        val last = mapOf(
            "lastMessage" to text(message.text.replace('\n', ' ').take(140)),
            "lastSender" to text(me),
        )
        val place = "chatRooms/$id"
        val head = if (room == null) {
            firestore.write(
                place,
                last + mapOf(
                    "participants" to list(listOf(me, message.to).sorted().map { text(it) }),
                    "first" to text(me),
                    "answered" to flag(false),
                    "unreadCount" to map(mapOf(message.to to number(1))),
                ),
                now = listOf("lastMessageTime"),
                exists = false,
            )
        } else {
            val answer = if (!room.mineFirst && !room.answered) mapOf("answered" to flag(true)) else emptyMap()
            firestore.write(
                place, last + answer,
                only = (last + answer).keys.toList(),
                now = listOf("lastMessageTime"),
                add = mapOf("unreadCount.`${message.to}`" to 1),
                exists = true,
            )
        }
        val body = buildMap<String, JsonElement> {
            put("senderId", text(me))
            put("receiverId", text(message.to))
            put("message", text(message.text))
            put("isRead", flag(false))
            message.about?.let { put("about", text(it.name)) }
        }
        return listOf(head, firestore.write("$place/messages/${message.id}", body, now = listOf("timestamp"), exists = false))
    }

    private suspend fun Firestore.Desk.look(path: String): JsonObject? = try {
        find(path)
    } catch (e: Refusal) {
        if (e.status == 403) null else throw e
    }

    private suspend fun Firestore.Desk.exists(path: String) = look(path) != null

    private fun room(fields: JsonObject, me: String): Room? {
        val other = fields.texts("participants").firstOrNull { it != me } ?: return null
        return Room(
            otherId = other,
            last = fields.text("lastMessage"),
            lastMine = fields.text("lastSender") == me,
            lastAt = millisOf(fields.stamp("lastMessageTime")),
            unread = fields.child("unreadCount").number(me) ?: 0,
            mineFirst = fields.text("first") == me,
            answered = fields.flag("answered"),
            closed = fields.text("closedBy").isNotEmpty(),
            stamp = fields.stamp("lastMessageTime"),
        )
    }

    private fun line(document: Document, me: String): Line {
        val stamp = document.fields.stamp("timestamp")
        return Line(
            id = document.id,
            mine = document.fields.text("senderId") == me,
            text = document.fields.text("message"),
            at = millisOf(stamp),
            about = PromptId.entries.firstOrNull { it.name == document.fields.text("about") },
            stamp = stamp,
        )
    }

    private fun from(collection: String) = JsonArray(listOf(buildJsonObject { put("collectionId", collection) }))

    private fun time(stamp: String) = JsonObject(mapOf("timestampValue" to JsonPrimitive(stamp)))

    private fun all(vararg filters: JsonObject) = buildJsonObject {
        put("compositeFilter", buildJsonObject {
            put("op", "AND")
            put("filters", JsonArray(filters.toList()))
        })
    }

    private fun filter(field: String, operator: String, value: JsonObject) = buildJsonObject {
        put("fieldFilter", buildJsonObject {
            put("field", buildJsonObject { put("fieldPath", field) })
            put("op", operator)
            put("value", value)
        })
    }

    private fun order(field: String, direction: String) = JsonArray(
        listOf(
            buildJsonObject {
                put("field", buildJsonObject { put("fieldPath", field) })
                put("direction", direction)
            },
        ),
    )
}
