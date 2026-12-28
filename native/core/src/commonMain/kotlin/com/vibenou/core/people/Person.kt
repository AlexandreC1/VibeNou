package com.vibenou.core.people

enum class ShutterLevel { Closed, Half, Open }

enum class House { Mango, Lime, Sky, Rose, Coral }

enum class PhotoRef { Braids, Moto, Jacket, PortSalut, Bass, Bow }

enum class PromptId {
    MakesMeLaugh,
    MySunday,
    MusicForever,
    IfWeWentOut,
    TakeYouThere,
    ComingHome,
    HiddenTalent,
    LookingFor,
    BeforeYouSeeMe,
}

sealed interface Moment {
    data class Words(val prompt: PromptId, val answer: String) : Moment
    data class Picture(val photo: PhotoRef) : Moment
}

data class Person(
    val id: String,
    val name: String,
    val age: Int,
    val livesIn: String,
    val from: String,
    val house: House,
    val shutters: ShutterLevel,
    val photo: PhotoRef,
    val moments: List<Moment>,
    val interests: Set<String>,
    val isSample: Boolean,
)

fun sharedInterests(mine: Set<String>, theirs: Set<String>, limit: Int = 2): List<String> =
    theirs.filter { it in mine }.take(limit)
