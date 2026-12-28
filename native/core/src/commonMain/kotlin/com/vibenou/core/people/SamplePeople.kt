package com.vibenou.core.people

class SampleTodayRepository : TodayRepository {
    override suspend fun today(): List<Person> = samplePeople
    override suspend fun myInterests(): Set<String> = setOf("konpa", "kafe nwa", "lanmè", "liv")
}

class LocalNoteSender : NoteSender {
    private val kept = mutableListOf<Note>()
    val notes: List<Note> get() = kept.toList()
    override suspend fun send(note: Note) {
        kept += note
    }
}

val samplePeople: List<Person> = listOf(
    Person(
        id = "sample-nadege",
        name = "Nadège",
        age = 29,
        livesIn = "Petyonvil",
        from = "Jakmèl",
        house = House.Mango,
        shutters = ShutterLevel.Open,
        photo = PhotoRef.Braids,
        moments = listOf(
            Moment.Words(PromptId.MakesMeLaugh, "Manman m k ap fè vwa matant mwen nan telefòn."),
            Moment.Words(PromptId.MySunday, "Kafe nwa, radyo a ba, epi pèsonn pa rele m anvan dizè."),
        ),
        interests = setOf("kafe nwa", "radyo", "danse"),
        isSample = true,
    ),
    Person(
        id = "sample-ralph",
        name = "Ralph",
        age = 33,
        livesIn = "Okap",
        from = "Okap",
        house = House.Sky,
        shutters = ShutterLevel.Half,
        photo = PhotoRef.Bass,
        moments = listOf(
            Moment.Words(PromptId.MusicForever, "Yon bas konpa ki pran tan l. Mwen jwe chak vandredi, vin tande."),
            Moment.Words(PromptId.IfWeWentOut, "Nou kite machin nan, nou mache bò lanmè a, epi ou chwazi mizik la."),
        ),
        interests = setOf("konpa", "lanmè", "bas"),
        isSample = true,
    ),
    Person(
        id = "sample-mirlande",
        name = "Mirlande",
        age = 31,
        livesIn = "Miyami",
        from = "Pòsali",
        house = House.Rose,
        shutters = ShutterLevel.Open,
        photo = PhotoRef.PortSalut,
        moments = listOf(
            Moment.Words(PromptId.TakeYouThere, "Pòsali, anba pye bwa pentire yo, anvan solèy la cho."),
            Moment.Words(PromptId.ComingHome, "M al wè grann mwen anvan m louvri malèt la."),
        ),
        interests = setOf("lanmè", "vwayaj"),
        isSample = true,
    ),
    Person(
        id = "sample-stanley",
        name = "Stanley",
        age = 27,
        livesIn = "Senmak",
        from = "Gonayiv",
        house = House.Lime,
        shutters = ShutterLevel.Half,
        photo = PhotoRef.Moto,
        moments = listOf(
            Moment.Words(PromptId.HiddenTalent, "Mwen ka repare nenpòt moto ak yon sèl kle epi anpil pasyans."),
            Moment.Words(PromptId.LookingFor, "Yon moun ki pale dousman, epi ki pa pè silans."),
        ),
        interests = setOf("moto", "konpa"),
        isSample = true,
    ),
    Person(
        id = "sample-widlyne",
        name = "Widlyne",
        age = 35,
        livesIn = "Pòtoprens",
        from = "Jeremi",
        house = House.Coral,
        shutters = ShutterLevel.Closed,
        photo = PhotoRef.Bow,
        moments = listOf(
            Moment.Words(PromptId.BeforeYouSeeMe, "Di m ki dènye liv ou te fini. Foto a ka tann."),
            Moment.Words(PromptId.MySunday, "Legliz, diri ak pwa, epi yon ti dòmi san alam."),
        ),
        interests = setOf("liv", "kwizin"),
        isSample = true,
    ),
)
