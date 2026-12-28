package com.vibenou.core.people

import com.vibenou.core.me.Kept

interface TodayRepository {
    suspend fun today(): Kept<List<Person>>
}

interface People {
    suspend fun person(id: String): Kept<Person?>
    suspend fun picture(id: String, small: Boolean): Kept<Picture>
}

enum class Delivery { Sent, Waiting, Refused }

interface NoteWriter {
    suspend fun write(person: Person, prompt: PromptId?, text: String): Delivery
}
