package com.vibenou.core

import com.vibenou.core.chat.ChatModel
import com.vibenou.core.chat.ChatStore
import com.vibenou.core.chat.Line
import com.vibenou.core.chat.LineState
import com.vibenou.core.chat.Outbox
import com.vibenou.core.chat.Pending
import com.vibenou.core.chat.Room
import com.vibenou.core.chat.Turn
import com.vibenou.core.chat.clockOf
import com.vibenou.core.chat.millisOf
import com.vibenou.core.me.Kept
import com.vibenou.core.people.Delivery
import com.vibenou.core.people.People
import com.vibenou.core.people.Person
import com.vibenou.core.people.Picture
import com.vibenou.core.safety.Harm
import com.vibenou.core.safety.Report
import com.vibenou.core.safety.SafetyModel
import com.vibenou.core.safety.SafetyStep
import com.vibenou.core.safety.SafetyStore
import com.vibenou.core.safety.SampleSafetyStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun person(id: String) = Person(id, id, 30, "Miyami", "Okap", Picture.None, emptyList(), emptySet(), isSample = false)

private class Server : ChatStore {
    var online = true
    var loseAnswer = false
    var room: Room? = null
    val lines = mutableListOf<Line>()
    private var clock = 0L

    override suspend fun rooms(since: String?): Kept<List<Room>> =
        if (online) Kept.Yes(listOfNotNull(room).filter { since == null || it.stamp > since }) else Kept.No(offline = true)
    override suspend fun room(otherId: String): Kept<Room?> = if (online) Kept.Yes(room) else Kept.No(offline = true)
    override suspend fun lines(otherId: String, after: String?, before: String?): Kept<List<Line>> = when {
        !online -> Kept.No(offline = true)
        room?.closed == true -> Kept.No(offline = false, refused = true)
        else -> Kept.Yes(lines.filter { after == null || it.stamp > after })
    }

    override suspend fun send(message: Pending, room: Room?): Kept<Unit> {
        if (!online) return Kept.No(offline = true)
        if (this.room?.closed == true) return Kept.No(offline = false, refused = true)
        if (lines.none { it.id == message.id }) put(message.id, message.text, mine = true)
        if (loseAnswer) {
            loseAnswer = false
            return Kept.No(offline = true)
        }
        return Kept.Yes(Unit)
    }

    override suspend fun seen(otherId: String): Kept<Unit> {
        room = room?.copy(unread = 0)
        return Kept.Yes(Unit)
    }

    fun put(id: String, text: String, mine: Boolean) {
        clock++
        lines += Line(id, mine, text, clock, stamp = clock.toString().padStart(6, '0'))
        val now = room ?: Room("ralph", "", mine, clock, 0, mineFirst = mine, answered = false)
        room = now.copy(
            last = text, lastMine = mine, lastAt = clock, unread = if (mine) 0 else now.unread + 1,
            answered = now.answered || mine != now.mineFirst, stamp = lines.last().stamp,
        )
    }
}

private class Box : Outbox {
    var kept = listOf<Pending>()
    override fun read(owner: String) = kept
    override fun write(owner: String, waiting: List<Pending>) {
        kept = waiting
    }
}

private class Everyone : People {
    override suspend fun person(id: String): Kept<Person?> = Kept.Yes(com.vibenou.core.person(id))
    override suspend fun picture(id: String, small: Boolean): Kept<Picture> = Kept.Yes(Picture.None)
}

class ChatTest {
    private val server = Server()
    private val box = Box()
    private val ralph = person("ralph")
    private fun model() = ChatModel({ server }, { Everyone() }, { SampleSafetyStore() }, box, { "me" }, { 5 })
    private val ChatModel.lines get() = state.value.open!!.lines.map { it.text to it.state }

    @Test
    fun oneMessageUntilTheyAnswer() = runTest {
        val chat = model()
        assertEquals(Delivery.Sent, chat.write(ralph, null, "Bonjou"))
        chat.open(ralph)
        assertEquals(Turn.Theirs, chat.state.value.open?.turn)
        chat.draft("Ou la?")
        chat.send()
        assertEquals(1, server.lines.size)
        server.put("r1", "Wi", mine = false)
        chat.look()
        assertEquals(Turn.Mine, chat.state.value.open?.turn)
        assertEquals(listOf("Bonjou", "Wi"), chat.lines.map { it.first })
        assertEquals(0, server.room?.unread)
        chat.draft(" Sak pase? ")
        chat.send()
        assertEquals("Sak pase?", server.lines.last().text)
        assertEquals("", chat.state.value.open?.draft)
    }

    @Test
    fun waitsForConnectionAndSendsOnceAfterRestart() = runTest {
        server.put("r1", "Bonjou", mine = false)
        val chat = model()
        chat.refresh()
        chat.open(ralph)
        server.online = false
        listOf("Premye", "Dezyèm").forEach {
            chat.draft(it)
            chat.send()
        }
        assertEquals(listOf("Bonjou" to LineState.Sent, "Premye" to LineState.Waiting, "Dezyèm" to LineState.Waiting), chat.lines)
        assertEquals(2, box.kept.size)
        val later = model()
        server.online = true
        server.loseAnswer = true
        later.refresh()
        assertEquals(2, box.kept.size)
        later.refresh()
        later.open(ralph)
        assertEquals(listOf("Bonjou", "Premye", "Dezyèm"), later.lines.map { it.first })
        assertTrue(later.lines.all { it.second == LineState.Sent })
        assertEquals(3, server.lines.size)
        assertTrue(box.kept.isEmpty())
    }

    @Test
    fun aClosedChatLeavesQuietly() = runTest {
        server.put("m1", "Bonjou", mine = true)
        server.put("r1", "Bonjou", mine = false)
        val chat = model()
        chat.refresh()
        assertEquals(1, chat.state.value.unread)
        chat.open(ralph)
        server.room = server.room?.copy(closed = true)
        chat.draft("Ou la?")
        chat.send()
        assertEquals(Turn.Gone, chat.state.value.open?.turn)
        assertEquals(LineState.Refused, chat.lines.last().second)
        assertTrue(box.kept.isEmpty())
        chat.close()
        chat.refresh()
        assertTrue(chat.state.value.chats.isEmpty())
    }

    @Test
    fun reportsWithTheChatThenBlocks() = runTest {
        server.put("r1", "Voye lajan pou mwen", mine = false)
        var sent: Report? = null
        var gone: String? = null
        val sample = SampleSafetyStore()
        val store = object : SafetyStore by sample {
            override suspend fun report(report: Report): Kept<Unit> {
                sent = report
                return Kept.Yes(Unit)
            }
        }
        val safety = SafetyModel({ store }, { server }, { gone = it })
        safety.start(ralph, hasChat = true)
        safety.go(SafetyStep.Report)
        safety.report()
        assertTrue(safety.state.value.case!!.needsHarm)
        safety.harm(Harm.Money)
        server.online = false
        safety.report()
        assertTrue(safety.state.value.case!!.offline)
        assertNull(sent)
        server.online = true
        safety.report()
        assertEquals(listOf("Voye lajan pou mwen"), sent?.lines?.map { it.text })
        assertEquals("ralph", gone)
        assertEquals(SafetyStep.Reported, safety.state.value.case?.step)
        assertEquals(1, safety.state.value.blocked.size)
        assertTrue(safety.unblock("ralph"))
        assertFalse(safety.state.value.blocked.any())
    }

    @Test
    fun readsServerTimes() {
        val at = millisOf("2026-12-28T18:29:24.175123Z")
        assertEquals(1_798_482_564_175, at)
        val haiti = clockOf(at, -300)
        assertEquals(listOf(12, 28, 13, 29), listOf(haiti.month, haiti.dayOfMonth, haiti.hour, haiti.minute))
        val late = clockOf(millisOf("2027-01-01T02:05:00Z"), -300)
        assertEquals(listOf(12, 31, 21, 5), listOf(late.month, late.dayOfMonth, late.hour, late.minute))
    }
}
