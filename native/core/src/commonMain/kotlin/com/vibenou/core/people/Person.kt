package com.vibenou.core.people

enum class PhotoChoice { Hidden, Shown }

enum class PhotoRef { Window, Braids, Jacket, Moto, PortSalut }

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

enum class Interest {
    Konpa, Coffee, Sea, Books, Radio, Dance, Cooking, Football, Church, Travel, Movies, Rara, Motorbikes, Fashion, Tech, Nature
}

sealed interface Moment {
    data class Words(val prompt: PromptId, val answer: String) : Moment
    data class Picture(val photo: PhotoRef) : Moment
}

sealed interface Picture {
    data class Sample(val photo: PhotoRef) : Picture
    data class Here(val bytes: ByteArray) : Picture {
        override fun equals(other: Any?) = other is Here && other.bytes.contentEquals(bytes)
        override fun hashCode() = bytes.contentHashCode()
    }
    data object Hidden : Picture
    data object None : Picture
    data object Waiting : Picture
}

data class Person(
    val id: String,
    val name: String,
    val age: Int,
    val livesIn: String,
    val from: String,
    val picture: Picture,
    val moments: List<Moment>,
    val interests: Set<Interest>,
    val isSample: Boolean,
)

fun sharedInterests(mine: Set<Interest>, theirs: Set<Interest>, limit: Int = 2): List<Interest> =
    theirs.filter { it in mine }.take(limit)
