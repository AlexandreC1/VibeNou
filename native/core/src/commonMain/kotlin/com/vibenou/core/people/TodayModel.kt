package com.vibenou.core.people

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

const val NOTE_LIMIT = 280

data class Writing(
    val person: Person,
    val prompt: PromptId?,
    val text: String = "",
    val sent: Boolean = false,
    val failed: Boolean = false,
) {
    val canSend: Boolean get() = !sent && text.isNotBlank()
}

data class TodayState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val people: List<Person> = emptyList(),
    val myInterests: Set<Interest> = emptySet(),
    val myPhoto: PhotoChoice = PhotoChoice.Hidden,
    val notes: List<Note> = emptyList(),
    val writing: Writing? = null,
) {
    val writtenTo: Set<String> get() = notes.mapTo(mutableSetOf()) { it.personId }
}

class TodayModel(private val repository: TodayRepository, private val sender: NoteSender) {
    private val mutable = MutableStateFlow(TodayState())
    val state: StateFlow<TodayState> = mutable.asStateFlow()

    suspend fun load() {
        mutable.update { it.copy(loading = true, failed = false) }
        runCatching { repository.today() }
            .onSuccess { people -> mutable.update { it.copy(loading = false, people = people) } }
            .onFailure { mutable.update { it.copy(loading = false, failed = true) } }
    }

    fun setMyPhoto(choice: PhotoChoice) = mutable.update { it.copy(myPhoto = choice) }

    fun setMyInterests(interests: Set<Interest>) = mutable.update { it.copy(myInterests = interests) }

    fun startWriting(person: Person, prompt: PromptId?) =
        mutable.update { it.copy(writing = Writing(person, prompt)) }

    fun edit(text: String) = mutable.update { state ->
        val writing = state.writing ?: return@update state
        if (writing.sent) state else state.copy(writing = writing.copy(text = text.take(NOTE_LIMIT), failed = false))
    }

    fun stopWriting() = mutable.update { it.copy(writing = null) }

    suspend fun send(): Boolean {
        val writing = mutable.value.writing?.takeIf { it.canSend } ?: return false
        val note = Note(writing.person.id, writing.prompt, writing.text.trim())
        val sent = runCatching { sender.send(note) }.isSuccess
        mutable.update {
            it.copy(
                writing = writing.copy(sent = sent, failed = !sent),
                notes = if (sent) it.notes + note else it.notes,
            )
        }
        return sent
    }
}
