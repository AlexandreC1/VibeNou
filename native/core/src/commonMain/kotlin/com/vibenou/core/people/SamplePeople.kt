package com.vibenou.core.people

import com.vibenou.core.me.Kept

class SampleDirectory : TodayRepository, People {
    override suspend fun today(): Kept<List<Person>> = Kept.Yes(samplePeople)
    override suspend fun person(id: String): Kept<Person?> = Kept.Yes(samplePeople.firstOrNull { it.id == id })
    override suspend fun picture(id: String, small: Boolean): Kept<Picture> =
        Kept.Yes(samplePeople.firstOrNull { it.id == id }?.picture ?: Picture.None)
}

val samplePeople: List<Person> = listOf(
    Person(
        id = "sample-nadege",
        name = "Nadège",
        age = 29,
        livesIn = "Petyonvil",
        from = "Jakmèl",
        picture = Picture.Sample(PhotoRef.Window),
        moments = listOf(
            Moment.Words(PromptId.MakesMeLaugh, "Manman m k ap fè vwa matant mwen nan telefòn."),
            Moment.Words(PromptId.MySunday, "Kafe nwa, radyo a ba, epi pèsonn pa rele m anvan dizè."),
        ),
        interests = setOf(Interest.Coffee, Interest.Radio, Interest.Dance),
        isSample = true,
    ),
    Person(
        id = "sample-ralph",
        name = "Ralph",
        age = 33,
        livesIn = "Okap",
        from = "Okap",
        picture = Picture.Hidden,
        moments = listOf(
            Moment.Words(PromptId.MusicForever, "Yon bas konpa ki pran tan l. Mwen jwe chak vandredi, vin tande."),
            Moment.Words(PromptId.IfWeWentOut, "Nou kite machin nan, nou mache bò lanmè a, epi ou chwazi mizik la."),
        ),
        interests = setOf(Interest.Konpa, Interest.Sea),
        isSample = true,
    ),
    Person(
        id = "sample-mirlande",
        name = "Mirlande",
        age = 31,
        livesIn = "Miyami",
        from = "Pòsali",
        picture = Picture.Sample(PhotoRef.Braids),
        moments = listOf(
            Moment.Words(PromptId.TakeYouThere, "Pòsali, anba pye bwa pentire yo, anvan solèy la cho."),
            Moment.Picture(PhotoRef.PortSalut),
            Moment.Words(PromptId.ComingHome, "M al wè grann mwen anvan m louvri malèt la."),
        ),
        interests = setOf(Interest.Sea, Interest.Travel),
        isSample = true,
    ),
    Person(
        id = "sample-stanley",
        name = "Stanley",
        age = 27,
        livesIn = "Senmak",
        from = "Gonayiv",
        picture = Picture.Sample(PhotoRef.Jacket),
        moments = listOf(
            Moment.Words(PromptId.HiddenTalent, "Mwen ka repare nenpòt moto ak yon sèl kle epi anpil pasyans."),
            Moment.Picture(PhotoRef.Moto),
            Moment.Words(PromptId.LookingFor, "Yon moun ki pale dousman, epi ki pa pè silans."),
        ),
        interests = setOf(Interest.Motorbikes, Interest.Konpa),
        isSample = true,
    ),
    Person(
        id = "sample-widlyne",
        name = "Widlyne",
        age = 35,
        livesIn = "Pòtoprens",
        from = "Jeremi",
        picture = Picture.Hidden,
        moments = listOf(
            Moment.Words(PromptId.BeforeYouSeeMe, "Di m ki dènye liv ou te fini. Foto a ka tann."),
            Moment.Words(PromptId.MySunday, "Legliz, diri ak pwa, epi yon ti dòmi san alam."),
        ),
        interests = setOf(Interest.Books, Interest.Cooking),
        isSample = true,
    ),
)
