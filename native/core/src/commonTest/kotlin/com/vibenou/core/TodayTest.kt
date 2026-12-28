package com.vibenou.core

import com.vibenou.core.people.Interest
import com.vibenou.core.people.LocalNoteSender
import com.vibenou.core.people.Moment
import com.vibenou.core.people.NOTE_LIMIT
import com.vibenou.core.people.Note
import com.vibenou.core.people.NoteSender
import com.vibenou.core.people.Person
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.PromptId
import com.vibenou.core.people.SampleTodayRepository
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

class TodayTest {
    @Test
    fun loadsPeople() = runTest {
        val model = TodayModel(SampleTodayRepository(), LocalNoteSender())
        model.load()
        assertEquals(5, model.state.value.people.size)
        assertFalse(model.state.value.loading)
    }

    @Test
    fun failureCanBeRetried() = runTest {
        var broken = true
        val repository = object : TodayRepository {
            override suspend fun today(): List<Person> = if (broken) error("down") else samplePeople
        }
        val model = TodayModel(repository, LocalNoteSender())
        model.load()
        assertTrue(model.state.value.failed)
        broken = false
        model.load()
        assertFalse(model.state.value.failed)
        assertEquals(5, model.state.value.people.size)
    }

    @Test
    fun sendsOneTrimmedNote() = runTest {
        val sender = LocalNoteSender()
        val model = TodayModel(SampleTodayRepository(), sender)
        val person = samplePeople.first()
        model.startWriting(person, PromptId.MakesMeLaugh)
        assertFalse(model.send())
        model.edit("  Bonjou  ")
        assertTrue(model.send())
        assertFalse(model.send())
        assertEquals(listOf(Note(person.id, PromptId.MakesMeLaugh, "Bonjou")), sender.notes)
        assertTrue(person.id in model.state.value.writtenTo)
        model.stopWriting()
        assertNull(model.state.value.writing)
    }

    @Test
    fun failedSendKeepsText() = runTest {
        val model = TodayModel(SampleTodayRepository(), object : NoteSender {
            override suspend fun send(note: Note) = error("offline")
        })
        model.startWriting(samplePeople.first(), null)
        model.edit("Bonjou")
        assertFalse(model.send())
        assertEquals("Bonjou", model.state.value.writing?.text)
        assertFalse(model.state.value.writing!!.sent)
        assertTrue(model.state.value.writing!!.failed)
    }

    @Test
    fun limitsLength() = runTest {
        val model = TodayModel(SampleTodayRepository(), LocalNoteSender())
        model.startWriting(samplePeople.first(), null)
        model.edit("a".repeat(NOTE_LIMIT + 50))
        assertEquals(NOTE_LIMIT, model.state.value.writing?.text?.length)
    }

    @Test
    fun myPhotoStartsHidden() {
        val model = TodayModel(SampleTodayRepository(), LocalNoteSender())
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
