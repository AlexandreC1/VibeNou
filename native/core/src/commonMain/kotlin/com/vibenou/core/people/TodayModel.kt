package com.vibenou.core.people

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

const val NOTE_LIMIT = 280

data class Writing(val person: Person, val prompt: PromptId?, val text: String, val sent: Boolean) {
    val canSend: Boolean get() = !sent && text.isNotBlank()
}

data class TodayState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val people: List<Person> = emptyList(),
    val myInterests: Set<String> = emptySet(),
    val myShutters: ShutterLevel = ShutterLevel.Half,
    val writtenTo: Set<String> = emptySet(),
    val writing: Writing? = null,
)

class TodayModel(private val repository: TodayRepository, private val sender: NoteSender) {
    private val mutable = MutableStateFlow(TodayState())
    val state: StateFlow<TodayState> = mutable.asStateFlow()

    suspend fun load() {
        mutable.update { it.copy(loading = true, failed = false) }
        runCatching { repository.today() to repository.myInterests() }
            .onSuccess { (people, mine) ->
                mutable.update { it.copy(loading = false, people = people, myInterests = mine) }
            }
            .onFailure { mutable.update { it.copy(loading = false, failed = true) } }
    }

    fun setMyShutters(level: ShutterLevel) = mutable.update { it.copy(myShutters = level) }

    fun startWriting(person: Person, prompt: PromptId?) =
        mutable.update { it.copy(writing = Writing(person, prompt, "", false)) }

    fun edit(text: String) = mutable.update { state ->
        val writing = state.writing ?: return@update state
        if (writing.sent) state else state.copy(writing = writing.copy(text = text.take(NOTE_LIMIT)))
    }

    fun stopWriting() = mutable.update { it.copy(writing = null) }

    suspend fun send(): Boolean {
        val writing = mutable.value.writing?.takeIf { it.canSend } ?: return false
        val sent = runCatching {
            sender.send(Note(writing.person.id, writing.prompt, writing.text.trim()))
        }.isSuccess
        if (sent) {
            mutable.update {
                it.copy(writing = writing.copy(sent = true), writtenTo = it.writtenTo + writing.person.id)
            }
        }
        return sent
    }
}
