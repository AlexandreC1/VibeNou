package com.vibenou.core.chat

import com.vibenou.core.me.Kept

class SampleChatStore : ChatStore {
    private val kept = mutableMapOf<String, List<Line>>()

    override suspend fun room(otherId: String): Kept<Room?> =
        Kept.Yes((rooms() as Kept.Yes).value.firstOrNull { it.otherId == otherId })

    override suspend fun rooms(since: String?): Kept<List<Room>> = Kept.Yes(
        kept.map { (id, lines) ->
            Room(id, lines.last().text, lastMine = true, lines.last().at, unread = 0, mineFirst = true, answered = false)
        }.sortedByDescending { it.lastAt },
    )

    override suspend fun lines(otherId: String, after: String?, before: String?): Kept<List<Line>> =
        Kept.Yes(if (after == null && before == null) kept[otherId].orEmpty() else emptyList())

    override suspend fun send(message: Pending, room: Room?): Kept<Unit> {
        kept[message.to] = kept[message.to].orEmpty() +
            Line(message.id, mine = true, message.text, message.at, message.about, stamp = message.at.toString())
        return Kept.Yes(Unit)
    }

    override suspend fun seen(otherId: String): Kept<Unit> = Kept.Yes(Unit)
}
