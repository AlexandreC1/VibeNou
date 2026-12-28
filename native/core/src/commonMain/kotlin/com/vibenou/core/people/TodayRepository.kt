package com.vibenou.core.people

interface TodayRepository {
    suspend fun today(): List<Person>
    suspend fun myInterests(): Set<String>
}

interface NoteSender {
    suspend fun send(note: Note)
}

data class Note(val personId: String, val prompt: PromptId?, val text: String)
