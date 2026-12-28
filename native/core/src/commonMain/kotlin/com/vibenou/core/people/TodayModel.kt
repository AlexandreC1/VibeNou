package com.vibenou.core.people

import com.vibenou.core.me.Kept
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

const val NOTE_LIMIT = 280

data class Writing(
    val person: Person,
    val prompt: PromptId?,
    val text: String = "",
    val busy: Boolean = false,
    val delivery: Delivery? = null,
) {
    val over: Boolean get() = delivery == Delivery.Sent || delivery == Delivery.Waiting
    val canSend: Boolean get() = !over && !busy && text.isNotBlank()
}

data class TodayState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val people: List<Person> = emptyList(),
    val myInterests: Set<Interest> = emptySet(),
    val myPhoto: PhotoChoice = PhotoChoice.Hidden,
    val writing: Writing? = null,
)

class TodayModel(
    private val repository: () -> TodayRepository,
    private val people: () -> People,
    private val writer: NoteWriter,
) {
    private val mutable = MutableStateFlow(TodayState())
    val state: StateFlow<TodayState> = mutable.asStateFlow()

    suspend fun load() {
        mutable.update { it.copy(loading = true, failed = false) }
        val source = repository()
        val kept = source.today()
        if (repository() !== source) return
        when (kept) {
            is Kept.No -> mutable.update { it.copy(loading = false, failed = true) }
            is Kept.Yes -> {
                mutable.update { it.copy(loading = false, people = kept.value) }
                fetchPictures(kept.value)
            }
        }
    }

    private suspend fun fetchPictures(from: List<Person>) = coroutineScope {
        from.filter { it.picture == Picture.Waiting }.map { person ->
            async {
                val picture = (people().picture(person.id, small = false) as? Kept.Yes)?.value ?: return@async
                mutable.update { state ->
                    state.copy(people = state.people.map { if (it.id == person.id) it.copy(picture = picture) else it })
                }
            }
        }.awaitAll()
    }

    fun clear() = mutable.update { TodayState(myPhoto = it.myPhoto, myInterests = it.myInterests) }

    fun without(personId: String) = mutable.update { state ->
        state.copy(people = state.people.filter { it.id != personId }, writing = state.writing?.takeIf { it.person.id != personId })
    }

    fun setMyPhoto(choice: PhotoChoice) = mutable.update { it.copy(myPhoto = choice) }

    fun setMyInterests(interests: Set<Interest>) = mutable.update { it.copy(myInterests = interests) }

    fun startWriting(person: Person, prompt: PromptId?) =
        mutable.update { it.copy(writing = Writing(person, prompt)) }

    fun edit(text: String) = mutable.update { state ->
        val writing = state.writing ?: return@update state
        if (writing.over) state else state.copy(writing = writing.copy(text = text.take(NOTE_LIMIT), delivery = null))
    }

    fun stopWriting() = mutable.update { it.copy(writing = null) }

    suspend fun send() {
        val writing = mutable.value.writing?.takeIf { it.canSend } ?: return
        mutable.update { it.copy(writing = writing.copy(busy = true)) }
        val delivery = writer.write(writing.person, writing.prompt, writing.text.trim())
        mutable.update { state ->
            val now = state.writing?.takeIf { it.person.id == writing.person.id } ?: return@update state
            state.copy(writing = now.copy(busy = false, delivery = delivery))
        }
    }
}
