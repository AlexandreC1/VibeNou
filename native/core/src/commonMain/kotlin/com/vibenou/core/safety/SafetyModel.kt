package com.vibenou.core.safety

import com.vibenou.core.chat.ChatStore
import com.vibenou.core.chat.Line
import com.vibenou.core.chat.newId
import com.vibenou.core.me.Kept
import com.vibenou.core.people.Person
import com.vibenou.core.people.Picture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SafetyStep { Menu, Block, Report, Reported }

data class SafetyCase(
    val person: Person,
    val step: SafetyStep = SafetyStep.Menu,
    val hasChat: Boolean = false,
    val harm: Harm? = null,
    val words: String = "",
    val withChat: Boolean = true,
    val alsoBlock: Boolean = true,
    val busy: Boolean = false,
    val needsHarm: Boolean = false,
    val failed: Boolean = false,
    val offline: Boolean = false,
    val gone: Boolean = false,
)

data class SafetyState(val case: SafetyCase? = null, val blocked: List<Blocked> = emptyList(), val left: List<Blocked> = emptyList(), val unblockFailed: Boolean = false)

class SafetyModel(
    private val store: () -> SafetyStore,
    private val chats: () -> ChatStore,
    private val onBlocked: (String) -> Unit,
) {
    private val mutable = MutableStateFlow(SafetyState())
    val state: StateFlow<SafetyState> = mutable.asStateFlow()
    private var reportId = ""

    suspend fun load() {
        val kept = store().blocked()
        if (kept is Kept.Yes) mutable.update { it.copy(blocked = kept.value) }
        val left = store().left()
        if (left is Kept.Yes) mutable.update { it.copy(left = left.value) }
    }

    fun clear() {
        mutable.value = SafetyState()
    }

    fun start(person: Person, hasChat: Boolean) {
        reportId = newId()
        mutable.update { it.copy(case = SafetyCase(person, hasChat = hasChat)) }
    }

    fun start(gone: Blocked) {
        start(Person(gone.id, gone.name, 0, "", "", Picture.None, emptyList(), emptySet(), isSample = false), hasChat = true)
        change { it.copy(step = SafetyStep.Report, alsoBlock = false, gone = true) }
    }

    fun stop() = mutable.update { it.copy(case = null) }
    fun go(step: SafetyStep) = change { it.copy(step = step) }
    fun harm(harm: Harm) = change { it.copy(harm = harm, needsHarm = false) }
    fun words(words: String) = change { it.copy(words = words.take(REPORT_LIMIT)) }
    fun withChat(on: Boolean) = change { it.copy(withChat = on) }
    fun alsoBlock(on: Boolean) = change { it.copy(alsoBlock = on) }

    suspend fun block() {
        val case = mutable.value.case?.takeIf { !it.busy } ?: return
        change { it.copy(busy = true, failed = false) }
        if (!settle(store().block(case.person, "block"))) return
        done(case.person)
        stop()
    }

    suspend fun report() {
        val case = mutable.value.case?.takeIf { !it.busy } ?: return
        val harm = case.harm
        if (harm == null) {
            change { it.copy(needsHarm = true) }
            return
        }
        change { it.copy(busy = true, failed = false) }
        var lines = emptyList<Line>()
        if (case.gone && case.withChat) {
            lines = listOf(Line("", mine = false, text = "", at = 0))
        } else if (case.hasChat && case.withChat) {
            when (val kept = chats().lines(case.person.id)) {
                is Kept.Yes -> lines = kept.value
                is Kept.No -> {
                    settle(kept)
                    return
                }
            }
        }
        if (!settle(store().report(Report(reportId, case.person, harm, case.words, lines)))) return
        if (case.alsoBlock) {
            if (!settle(store().block(case.person, harm.stored))) return
            done(case.person)
        }
        change { it.copy(busy = false, step = SafetyStep.Reported) }
    }

    suspend fun unblock(id: String): Boolean {
        mutable.update { it.copy(unblockFailed = false) }
        val done = store().unblock(id) is Kept.Yes
        mutable.update { state ->
            if (done) state.copy(blocked = state.blocked.filter { it.id != id }) else state.copy(unblockFailed = true)
        }
        return done
    }

    private fun done(person: Person) {
        mutable.update { state ->
            state.copy(blocked = state.blocked.filter { it.id != person.id } + Blocked(person.id, person.name))
        }
        onBlocked(person.id)
    }

    private fun settle(kept: Kept<Unit>): Boolean {
        if (kept is Kept.Yes) return true
        change { it.copy(busy = false, failed = true, offline = (kept as Kept.No).offline) }
        return false
    }

    private fun change(edit: (SafetyCase) -> SafetyCase) = mutable.update { it.copy(case = it.case?.let(edit)) }
}
