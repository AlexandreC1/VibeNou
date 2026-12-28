package com.vibenou.core

import com.vibenou.core.me.Kept
import com.vibenou.core.people.Delivery
import com.vibenou.core.people.Interest
import com.vibenou.core.people.Moment
import com.vibenou.core.people.NOTE_LIMIT
import com.vibenou.core.people.NoteWriter
import com.vibenou.core.people.Person
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.PromptId
import com.vibenou.core.people.SampleDirectory
import com.vibenou.core.people.TodayModel
import com.vibenou.core.people.TodayRepository
import com.vibenou.core.people.samplePeople
import com.vibenou.core.people.sharedInterests
import com.vibenou.core.text.Language
import com.vibenou.core.text.copyFor
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class Writer(var delivery: Delivery = Delivery.Sent) : NoteWriter {
    val written = mutableListOf<Triple<String, PromptId?, String>>()
    override suspend fun write(person: Person, prompt: PromptId?, text: String): Delivery {
        written += Triple(person.id, prompt, text)
        return delivery
    }
}

class TodayTest {
    private val samples = SampleDirectory()
    private val writer = Writer()
    private fun model(repository: TodayRepository = samples) = TodayModel({ repository }, { samples }, writer)

    @Test
    fun loadsPeople() = runTest {
        val model = model()
        model.load()
        assertEquals(5, model.state.value.people.size)
        assertFalse(model.state.value.loading)
    }

    @Test
    fun failureCanBeRetriedAndAnEmptyDayIsNotAFailure() = runTest {
        var answer: Kept<List<Person>> = Kept.No(offline = true)
        val model = model(object : TodayRepository {
            override suspend fun today() = answer
        })
        model.load()
        assertTrue(model.state.value.failed)
        answer = Kept.Yes(emptyList())
        model.load()
        assertFalse(model.state.value.failed)
        assertTrue(model.state.value.people.isEmpty())
    }

    @Test
    fun neverMixesSamplesIntoAMembersDay() = runTest {
        val members = object : TodayRepository {
            override suspend fun today(): Kept<List<Person>> = Kept.Yes(emptyList())
        }
        var now: TodayRepository = samples
        val leaving = object : TodayRepository {
            override suspend fun today(): Kept<List<Person>> {
                now = members
                return Kept.Yes(samplePeople)
            }
        }
        now = leaving
        val model = TodayModel({ now }, { samples }, writer)
        model.load()
        assertTrue(model.state.value.people.isEmpty())
        model.load()
        assertTrue(model.state.value.people.isEmpty())
        assertFalse(model.state.value.loading)
    }

    @Test
    fun writesOneTrimmedNote() = runTest {
        val model = model()
        val person = samplePeople.first()
        model.startWriting(person, PromptId.MakesMeLaugh)
        model.send()
        model.edit("  Bonjou  ")
        model.send()
        model.send()
        assertEquals(listOf(Triple(person.id, PromptId.MakesMeLaugh as PromptId?, "Bonjou")), writer.written)
        assertEquals(Delivery.Sent, model.state.value.writing?.delivery)
        model.stopWriting()
        assertNull(model.state.value.writing)
    }

    @Test
    fun refusedNoteKeepsText() = runTest {
        writer.delivery = Delivery.Refused
        val model = model()
        model.startWriting(samplePeople.first(), null)
        model.edit("Bonjou")
        model.send()
        assertEquals("Bonjou", model.state.value.writing?.text)
        assertFalse(model.state.value.writing!!.over)
    }

    @Test
    fun limitsLength() = runTest {
        val model = model()
        model.startWriting(samplePeople.first(), null)
        model.edit("a".repeat(NOTE_LIMIT + 50))
        assertEquals(NOTE_LIMIT, model.state.value.writing?.text?.length)
    }

    @Test
    fun myPhotoStartsHidden() {
        val model = model()
        assertEquals(PhotoChoice.Hidden, model.state.value.myPhoto)
        model.setMyPhoto(PhotoChoice.Shown)
        assertEquals(PhotoChoice.Shown, model.state.value.myPhoto)
    }

    @Test
    fun findsSharedInterests() {
        assertEquals(listOf(Interest.Konpa), sharedInterests(setOf(Interest.Konpa, Interest.Books), setOf(Interest.Motorbikes, Interest.Konpa)))
        assertEquals("Vous aimez tous les deux le café noir et la mer", copyFor(Language.French).bothLike(listOf(Interest.Coffee, Interest.Sea)))
    }

    @Test
    fun everySampleIsMarkedAndEveryPromptHasWords() {
        assertTrue(samplePeople.all { it.isSample })
        Language.entries.forEach { language ->
            val copy = copyFor(language)
            samplePeople.flatMap { it.moments }.filterIsInstance<Moment.Words>().forEach {
                assertTrue(copy.prompt(it.prompt).isNotBlank())
            }
        }
        assertEquals(Language.Kreyol, Language.of(null))
    }
}
