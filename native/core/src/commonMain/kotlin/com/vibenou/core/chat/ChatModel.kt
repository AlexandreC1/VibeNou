package com.vibenou.core.chat

import com.vibenou.core.me.Kept
import com.vibenou.core.people.Delivery
import com.vibenou.core.people.NoteWriter
import com.vibenou.core.people.People
import com.vibenou.core.people.Person
import com.vibenou.core.people.Picture
import com.vibenou.core.people.PromptId
import com.vibenou.core.safety.SafetyStore
import kotlin.random.Random
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ChatModel(
    private val store: () -> ChatStore,
    private val people: () -> People,
    private val safety: () -> SafetyStore,
    private val outbox: Outbox,
    private val owner: () -> String,
    private val now: () -> Long,
) : NoteWriter {
    private val mutable = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = mutable.asStateFlow()

    private val sending = Mutex()
    private val refused = mutableMapOf<String, List<Line>>()
    private var faces = mapOf<String, Person>()

    fun clear() {
        faces = emptyMap()
        refused.clear()
        mutable.value = ChatState()
    }

    suspend fun refresh(all: Boolean = true) {
        val whose = owner()
        mutable.update { it.copy(waiting = outbox.read(whose)) }
        flush()
        val since = if (all) null else mutable.value.chats.maxOfOrNull { it.room.stamp }?.ifEmpty { null }
        when (val kept = store().rooms(since)) {
            is Kept.No -> mutable.update { it.copy(loading = false, offline = kept.offline) }
            is Kept.Yes -> {
                val chats = coroutineScope {
                    kept.value.filter { !it.closed }.map { room -> async { face(room.otherId)?.let { Chat(it, room) } } }.awaitAll()
                }.filterNotNull()
                if (whose != owner()) return
                val touched = kept.value.map { it.otherId }
                mutable.update { state ->
                    val rest = if (since == null) emptyList() else state.chats.filter { it.person.id !in touched }
                    state.copy(chats = (chats + rest).sortedByDescending { it.room.lastAt }, loading = false, offline = false)
                }
                settle()
            }
        }
    }

    private suspend fun face(id: String): Person? {
        faces[id]?.let { return it }
        val person = (people().person(id) as? Kept.Yes)?.value ?: return null
        val picture = (people().picture(id, small = true) as? Kept.Yes)?.value ?: Picture.Hidden
        return person.copy(picture = if (person.isSample) person.picture else picture).also { faces = faces + (id to it) }
    }

    suspend fun open(person: Person) {
        mutable.update { it.copy(open = OpenChat(person)) }
        settle()
        val known = faces[person.id]
        if (known != null && !person.isSample) change(person.id) { it.copy(person = it.person.copy(picture = known.picture)) }
        coroutineScope {
            async { look() }
            async { if (!person.isSample) refreshFace(person.id) }
            async {
                val shown = (safety().showsPhoto(person.id) as? Kept.Yes)?.value
                change(person.id) { it.copy(photoShown = shown) }
            }
        }
    }

    private suspend fun refreshFace(id: String) {
        val picture = (people().picture(id, small = false) as? Kept.Yes)?.value ?: return
        change(id) { it.copy(person = it.person.copy(picture = picture)) }
        if (picture == Picture.Hidden) faces[id]?.let { faces = faces + (id to it.copy(picture = picture)) }
        if (picture is Picture.Here && faces[id]?.picture !is Picture.Here) faces = faces - id
    }

    fun close() = mutable.update { it.copy(open = null) }

    fun draft(text: String) = mutable.update { it.copy(open = it.open?.copy(draft = text.take(MESSAGE_LIMIT))) }

    suspend fun look() {
        val open = mutable.value.open ?: return
        val id = open.person.id
        flush()
        when (val found = store().room(id)) {
            is Kept.No -> {
                change(id) { it.copy(loading = false, offline = found.offline) }
                return
            }
            is Kept.Yes -> {
                val room = found.value
                val before = mutable.value.chats.firstOrNull { it.person.id == id }?.room
                if (room != null && !room.closed) {
                    mutable.update { state ->
                        val chat = Chat(state.chats.firstOrNull { it.person.id == id }?.person ?: open.person, room)
                        state.copy(chats = (state.chats.filter { it.person.id != id } + chat).sortedByDescending { it.room.lastAt })
                    }
                }
                if (room == null || room.closed) {
                    val gone = room?.closed == true || before != null
                    if (gone) mutable.update { state -> state.copy(chats = state.chats.filter { it.person.id != id }) }
                    change(id) { it.copy(loading = false, offline = false, turn = if (gone) Turn.Gone else it.turn) }
                    settle()
                    return
                }
                val last = mutable.value.open?.takeIf { it.person.id == id }?.lines?.lastOrNull { it.stamp.isNotEmpty() }
                if (last == null || room != before) fetch(id, last?.stamp)
                change(id) { it.copy(loading = false, offline = false) }
                settle()
                if (room.unread > 0) {
                    store().seen(id)
                    mutable.update { state ->
                        state.copy(chats = state.chats.map { if (it.person.id == id) it.copy(room = it.room.copy(unread = 0)) else it })
                    }
                }
            }
        }
    }

    private suspend fun fetch(id: String, after: String?) {
        val found = (store().lines(id, after = after) as? Kept.Yes)?.value ?: return
        change(id) {
            it.copy(
                lines = (it.lines.filter { line -> line.stamp.isNotEmpty() } + found).distinctBy(Line::id),
                hasOlder = if (after == null) found.size == PAGE else it.hasOlder,
            )
        }
        if (after != null && found.size == PAGE) fetch(id, found.last().stamp)
    }

    suspend fun older() {
        val open = mutable.value.open ?: return
        val first = open.lines.firstOrNull { it.stamp.isNotEmpty() } ?: return
        val found = (store().lines(open.person.id, before = first.stamp) as? Kept.Yes)?.value ?: return
        change(open.person.id) { it.copy(lines = (found + it.lines).distinctBy(Line::id), hasOlder = found.size == PAGE) }
    }

    suspend fun send() {
        val open = mutable.value.open ?: return
        val text = open.draft.trim()
        if (text.isEmpty() || open.turn != Turn.Mine) return
        change(open.person.id) { it.copy(draft = "") }
        write(open.person, null, text)
        look()
    }

    override suspend fun write(person: Person, prompt: PromptId?, text: String): Delivery {
        val message = Pending(newId(), person.id, text, prompt, now())
        if (faces[person.id] == null && person.isSample) faces = faces + (person.id to person)
        keep(mutable.value.waiting + message)
        settle()
        flush()
        return when {
            mutable.value.waiting.any { it.id == message.id } -> Delivery.Waiting
            refused[person.id].orEmpty().any { it.id == message.id } -> Delivery.Refused
            else -> Delivery.Sent
        }
    }

    suspend fun flush() = sending.withLock {
        var stopped = false
        while (!stopped) {
            val message = mutable.value.waiting.firstOrNull() ?: break
            val room = mutable.value.chats.firstOrNull { it.person.id == message.to }?.room
            when (val kept = store().send(message, room)) {
                is Kept.Yes -> {
                    keep(mutable.value.waiting.filter { it.id != message.id })
                    remember(message, room)
                }
                is Kept.No -> if (kept.refused) {
                    refused[message.to] = refused[message.to].orEmpty() + message.line(LineState.Refused)
                    keep(mutable.value.waiting.filter { it.id != message.id })
                } else {
                    stopped = true
                }
            }
        }
        settle()
    }

    private suspend fun remember(message: Pending, before: Room?) {
        val person = face(message.to) ?: return
        val room = (before ?: Room(message.to, "", true, 0, 0, mineFirst = true, answered = false)).copy(
            last = message.text, lastMine = true, lastAt = message.at,
            answered = before != null && (before.answered || !before.mineFirst),
        )
        change(message.to) { it.copy(lines = (it.lines + message.line(LineState.Sent)).distinctBy(Line::id)) }
        mutable.update { state ->
            state.copy(chats = listOf(Chat(person, room)) + state.chats.filter { it.person.id != message.to })
        }
    }

    suspend fun showPhoto(shown: Boolean) {
        val open = mutable.value.open ?: return
        change(open.person.id) { it.copy(photoBusy = true, photoFailed = false) }
        val done = safety().showPhoto(open.person.id, shown) is Kept.Yes
        change(open.person.id) {
            it.copy(photoBusy = false, photoFailed = !done, photoShown = if (done) shown else it.photoShown)
        }
    }

    fun without(personId: String) {
        faces = faces - personId
        refused.remove(personId)
        keep(mutable.value.waiting.filter { it.to != personId })
        mutable.update { state ->
            state.copy(chats = state.chats.filter { it.person.id != personId }, open = state.open?.takeIf { it.person.id != personId })
        }
    }

    private fun keep(waiting: List<Pending>) {
        outbox.write(owner(), waiting)
        mutable.update { it.copy(waiting = waiting) }
    }

    private fun settle() = mutable.update { state ->
        val open = state.open ?: return@update state
        val id = open.person.id
        val room = state.chats.firstOrNull { it.person.id == id }?.room
        val unsent = refused[id].orEmpty() + state.waiting.filter { it.to == id }.map { it.line(LineState.Waiting) }
        val lines = open.lines.filter { it.state == LineState.Sent && unsent.none { other -> other.id == it.id } } + unsent
        val turn = when {
            open.turn == Turn.Gone || refused[id] != null -> Turn.Gone
            room == null -> if (state.waiting.any { it.to == id }) Turn.Theirs else Turn.Mine
            room.mineFirst && !room.answered -> Turn.Theirs
            else -> Turn.Mine
        }
        state.copy(open = open.copy(lines = lines, turn = turn))
    }

    private fun change(personId: String, edit: (OpenChat) -> OpenChat) = mutable.update { state ->
        val open = state.open?.takeIf { it.person.id == personId } ?: return@update state
        state.copy(open = edit(open))
    }

    private fun Pending.line(state: LineState) = Line(id, mine = true, text, at, about, state = state)

    private fun newId() = buildString { repeat(20) { append(LETTERS[Random.nextInt(LETTERS.length)]) } }

    private companion object {
        const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    }
}
