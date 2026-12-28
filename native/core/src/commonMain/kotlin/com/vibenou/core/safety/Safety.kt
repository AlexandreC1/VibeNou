package com.vibenou.core.safety

import com.vibenou.core.chat.Line
import com.vibenou.core.me.Kept
import com.vibenou.core.people.Person

const val REPORT_LIMIT = 500
const val REPORT_LINES = 30

enum class Harm(val stored: String) {
    Threats("harassment"),
    Money("spam"),
    Fake("fake"),
    Underage("underage"),
    Improper("inappropriate"),
    Other("other"),
}

data class Blocked(val id: String, val name: String)

class Report(val id: String, val about: Person, val harm: Harm, val words: String, val lines: List<Line>)

interface SafetyStore {
    suspend fun block(person: Person, reason: String): Kept<Unit>
    suspend fun unblock(id: String): Kept<Unit>
    suspend fun blocked(): Kept<List<Blocked>>
    suspend fun left(): Kept<List<Blocked>>
    suspend fun report(report: Report): Kept<Unit>
    suspend fun showPhoto(to: String, shown: Boolean): Kept<Unit>
    suspend fun showsPhoto(to: String): Kept<Boolean>
}

class SampleSafetyStore : SafetyStore {
    private val blocked = mutableListOf<Blocked>()
    private val shown = mutableSetOf<String>()

    override suspend fun block(person: Person, reason: String): Kept<Unit> {
        if (blocked.none { it.id == person.id }) blocked += Blocked(person.id, person.name)
        return Kept.Yes(Unit)
    }

    override suspend fun unblock(id: String): Kept<Unit> {
        blocked.removeAll { it.id == id }
        return Kept.Yes(Unit)
    }

    override suspend fun blocked(): Kept<List<Blocked>> = Kept.Yes(blocked.toList())

    override suspend fun left(): Kept<List<Blocked>> = Kept.Yes(emptyList())

    override suspend fun report(report: Report): Kept<Unit> = Kept.Yes(Unit)

    override suspend fun showPhoto(to: String, shown: Boolean): Kept<Unit> {
        if (shown) this.shown += to else this.shown -= to
        return Kept.Yes(Unit)
    }

    override suspend fun showsPhoto(to: String): Kept<Boolean> = Kept.Yes(to in shown)
}
