package com.vibenou.core.text

import com.vibenou.core.safety.Harm

interface TalkCopy {
    val more: String
    val seeProfile: String
    val openChat: String
    val noPhoto: String
    val emptyDay: String
    val emptyDayNote: String
    val changeSeeking: String
    val confirmFirst: String
    val profileFirst: String
    val profileFirstNote: String
    val message: String
    val gone: String
    val waitingLine: String
    val refusedLine: String
    val willLeave: String
    val offlineNow: String
    val older: String
    val yesterday: String
    val you: String
    val showIt: String
    val hideIt: String
    val photoChangeFailed: String
    val cancel: String
    val blockNote: String
    val blockIt: String
    val reportTitle: String
    val reportWords: String
    val reportChat: String
    val reportChatNote: String
    val alsoBlock: String
    val sendReport: String
    val pickHarm: String
    val reported: String
    val reportedSample: String
    val danger: String
    val moneyWarning: String
    val blockedPeople: String
    val leftPeople: String
    val leftNote: String
    val reportLeft: String
    val unblock: String
    val unblockFailed: String
    val unread: String
    val reportOffline: String
    val reload: String
    fun confirmFirstNote(email: String): String
    fun writeAgain(name: String): String
    fun firstSent(name: String): String
    fun firstHint(name: String): String
    fun hiddenFrom(name: String): String
    fun shownTo(name: String): String
    fun block(name: String): String
    fun report(name: String): String
    fun reportedNote(name: String): String
    fun waiting(count: Int): String
    fun unreadChats(count: Int): String
    fun harm(harm: Harm): String
    fun date(day: Int, month: Int): String
}

internal object KreyolTalk : TalkCopy {
    override val more = "Plis chwa"
    override val seeProfile = "Gade pwofil la"
    override val openChat = "Gade mesaj la"
    override val noPhoto = "Poko gen foto"
    override val emptyDay = "Pa gen moun nouvo jodi a."
    override val emptyDayNote = "Nou montre w moun tout bon sèlman, ki vle rankontre yon moun tankou w. Gen jou ki vid. Tounen demen."
    override val changeSeeking = "Chanje moun m vle rankontre"
    override val confirmFirst = "Konfime imèl ou pou w wè moun."
    override val profileFirst = "Fè pwofil ou pou w wè moun."
    override val profileFirstNote = "Nou bezwen konnen kiyès ou ye ak kiyès ou vle rankontre. Sa pran kèk minit."
    override val message = "Mesaj ou"
    override val gone = "Moun sa a pa disponib ankò."
    override val waitingLine = "Ap tann koneksyon"
    override val refusedLine = "Li pa pati"
    override val willLeave = "L ap pati lè koneksyon an tounen."
    override val offlineNow = "Pa gen koneksyon. Sa w wè a ka pa ajou."
    override val older = "Montre mesaj ki pi ansyen"
    override val yesterday = "Yè"
    override val you = "Ou"
    override val showIt = "Montre l"
    override val hideIt = "Kache l"
    override val photoChangeFailed = "Sa pa mache. Eseye ankò."
    override val cancel = "Kite sa"
    override val blockNote = "Nou p ap wè youn lòt ankò, ni nou p ap ka ekri. Mesaj nou yo ap disparèt pou toulède. Nou p ap di l se ou ki bloke l."
    override val blockIt = "Bloke"
    override val reportTitle = "Sa k pase?"
    override val reportWords = "Rakonte nou plis, si ou vle"
    override val reportChat = "Voye dènye mesaj nou yo tou"
    override val reportChatNote = "Se sèlman moun k ap verifye rapò a k ap li yo."
    override val alsoBlock = "Bloke moun sa a tou"
    override val sendReport = "Voye rapò a"
    override val pickHarm = "Chwazi sa k pase a."
    override val reported = "Mèsi. Rapò a rive."
    override val reportedSample = "Sa a se yon pwofil egzanp, kidonk rapò a pa pati."
    override val danger = "Si ou an danje kounye a, rele lapolis."
    override val moneyWarning = "Pa janm voye lajan bay yon moun ou poko rankontre."
    override val blockedPeople = "Moun ou bloke"
    override val leftPeople = "Moun ki efase kont yo"
    override val leftNote = "Ou ka siyale yo pandan 30 jou."
    override val reportLeft = "Siyale"
    override val unblock = "Debloke"
    override val unblockFailed = "Moun nan toujou bloke. Eseye ankò."
    override val unread = "Ou poko li l"
    override val reportOffline = "Pa gen koneksyon. Eseye ankò lè l tounen."
    override val reload = "N ap chèche moun pou ou…"
    override fun confirmFirstNote(email: String) =
        "Nou voye yon lyen bay $email. Toutotan ou pa konfime l, pèsonn pa wè w, epi ou pa ka wè moun ni ekri. Ou ka fini pwofil ou pandan w ap tann."
    override fun writeAgain(name: String) = "W ap ka ekri ankò lè $name reponn."
    override fun firstSent(name: String) = "Premye mesaj ou a rive. ${writeAgain(name)}"
    override fun firstHint(name: String) = "Se premye mesaj ou bay $name. ${writeAgain(name)}"
    override fun hiddenFrom(name: String) = "$name pa wè foto ou."
    override fun shownTo(name: String) = "$name ka wè foto ou."
    override fun block(name: String) = "Bloke $name"
    override fun report(name: String) = "Siyale $name"
    override fun reportedNote(name: String) = "$name p ap konnen se ou."
    override fun waiting(count: Int) = if (count == 1) "1 mesaj ap tann koneksyon." else "$count mesaj ap tann koneksyon."
    override fun unreadChats(count: Int) = "$count moun ekri w"
    override fun harm(harm: Harm) = when (harm) {
        Harm.Threats -> "Li joure m oswa li menase m"
        Harm.Money -> "Li mande m lajan oswa l ap vann bagay"
        Harm.Fake -> "Se yon fo pwofil"
        Harm.Underage -> "Li sanble li poko gen 18 an"
        Harm.Improper -> "Foto oswa pawòl ki pa korèk"
        Harm.Other -> "Yon lòt bagay"
    }
    private val months = listOf("janvye", "fevriye", "mas", "avril", "me", "jen", "jiyè", "out", "septanm", "oktòb", "novanm", "desanm")
    override fun date(day: Int, month: Int) = "$day ${months[month - 1]}"
}

internal object FrenchTalk : TalkCopy {
    override val more = "Plus d’options"
    override val seeProfile = "Voir le profil"
    override val openChat = "Voir le message"
    override val noPhoto = "Pas encore de photo"
    override val emptyDay = "Personne de nouveau aujourd’hui."
    override val emptyDayNote = "Nous ne montrons que de vraies personnes, qui veulent rencontrer quelqu’un comme vous. Certains jours sont vides. Revenez demain."
    override val changeSeeking = "Changer qui je veux rencontrer"
    override val confirmFirst = "Confirmez votre e-mail pour voir des gens."
    override val profileFirst = "Créez votre profil pour voir des gens."
    override val profileFirstNote = "Il nous faut savoir qui vous êtes et qui vous voulez rencontrer. Cela prend quelques minutes."
    override val message = "Votre message"
    override val gone = "Cette personne n’est plus disponible."
    override val waitingLine = "En attente de connexion"
    override val refusedLine = "Pas envoyé"
    override val willLeave = "Il partira au retour de la connexion."
    override val offlineNow = "Pas de connexion. Ce que vous voyez n’est peut-être pas à jour."
    override val older = "Voir les messages plus anciens"
    override val yesterday = "Hier"
    override val you = "Vous"
    override val showIt = "La montrer"
    override val hideIt = "La cacher"
    override val photoChangeFailed = "Ça n’a pas marché. Réessayez."
    override val cancel = "Annuler"
    override val blockNote = "Vous ne vous verrez plus et ne pourrez plus vous écrire. Vos messages disparaîtront pour vous deux. Nous ne lui dirons pas que c’est vous."
    override val blockIt = "Bloquer"
    override val reportTitle = "Que s’est-il passé ?"
    override val reportWords = "Dites-nous en plus, si vous voulez"
    override val reportChat = "Joindre vos derniers messages"
    override val reportChatNote = "Seule la personne qui vérifie le signalement les lira."
    override val alsoBlock = "Bloquer aussi cette personne"
    override val sendReport = "Envoyer le signalement"
    override val pickHarm = "Choisissez ce qui s’est passé."
    override val reported = "Merci. Le signalement est arrivé."
    override val reportedSample = "Ceci est un profil d’exemple, donc rien n’a été envoyé."
    override val danger = "Si vous êtes en danger maintenant, appelez la police."
    override val moneyWarning = "N’envoyez jamais d’argent à quelqu’un que vous n’avez pas encore rencontré."
    override val blockedPeople = "Personnes bloquées"
    override val leftPeople = "Personnes qui ont supprimé leur compte"
    override val leftNote = "Vous pouvez les signaler pendant 30 jours."
    override val reportLeft = "Signaler"
    override val unblock = "Débloquer"
    override val unblockFailed = "Cette personne est toujours bloquée. Réessayez."
    override val unread = "Non lu"
    override val reportOffline = "Pas de connexion. Réessayez quand elle revient."
    override val reload = "On cherche des gens pour vous…"
    override fun confirmFirstNote(email: String) =
        "Nous avons envoyé un lien à $email. D’ici là, personne ne vous voit, et vous ne pouvez ni voir des gens ni écrire. Vous pouvez finir votre profil en attendant."
    override fun writeAgain(name: String) = "Vous pourrez réécrire quand $name aura répondu."
    override fun firstSent(name: String) = "Votre premier message est arrivé. ${writeAgain(name)}"
    override fun firstHint(name: String) = "C’est votre premier message à $name. ${writeAgain(name)}"
    override fun hiddenFrom(name: String) = "$name ne voit pas votre photo."
    override fun shownTo(name: String) = "$name peut voir votre photo."
    override fun block(name: String) = "Bloquer $name"
    override fun report(name: String) = "Signaler $name"
    override fun reportedNote(name: String) = "$name ne saura pas que c’est vous."
    override fun waiting(count: Int) = if (count == 1) "1 message attend la connexion." else "$count messages attendent la connexion."
    override fun unreadChats(count: Int) = "$count conversations non lues"
    override fun harm(harm: Harm) = when (harm) {
        Harm.Threats -> "Insultes ou menaces"
        Harm.Money -> "Demande d’argent ou vente"
        Harm.Fake -> "Faux profil"
        Harm.Underage -> "Semble avoir moins de 18 ans"
        Harm.Improper -> "Photo ou propos déplacés"
        Harm.Other -> "Autre chose"
    }
    private val months = listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre")
    override fun date(day: Int, month: Int) = "$day ${months[month - 1]}"
}

internal object EnglishTalk : TalkCopy {
    override val more = "More options"
    override val seeProfile = "See profile"
    override val openChat = "See the message"
    override val noPhoto = "No photo yet"
    override val emptyDay = "Nobody new today."
    override val emptyDayNote = "We only show you real people who want to meet someone like you. Some days are empty. Come back tomorrow."
    override val changeSeeking = "Change who I want to meet"
    override val confirmFirst = "Confirm your email to see people."
    override val profileFirst = "Make your profile to see people."
    override val profileFirstNote = "We need to know who you are and who you want to meet. It takes a few minutes."
    override val message = "Your message"
    override val gone = "This person is no longer available."
    override val waitingLine = "Waiting for connection"
    override val refusedLine = "Not sent"
    override val willLeave = "It will go when the connection is back."
    override val offlineNow = "No connection. What you see may be out of date."
    override val older = "Show older messages"
    override val yesterday = "Yesterday"
    override val you = "You"
    override val showIt = "Show it"
    override val hideIt = "Hide it"
    override val photoChangeFailed = "That didn’t work. Try again."
    override val cancel = "Cancel"
    override val blockNote = "You won’t see each other or be able to write anymore. Your messages will disappear for both of you. We won’t say it was you."
    override val blockIt = "Block"
    override val reportTitle = "What happened?"
    override val reportWords = "Tell us more, if you want"
    override val reportChat = "Send your latest messages too"
    override val reportChatNote = "Only the person who checks the report will read them."
    override val alsoBlock = "Block this person too"
    override val sendReport = "Send the report"
    override val pickHarm = "Pick what happened."
    override val reported = "Thank you. The report arrived."
    override val reportedSample = "This is an example profile, so nothing was sent."
    override val danger = "If you’re in danger right now, call the police."
    override val moneyWarning = "Never send money to someone you haven’t met yet."
    override val blockedPeople = "People you blocked"
    override val leftPeople = "People who deleted their account"
    override val leftNote = "You can report them for 30 days."
    override val reportLeft = "Report"
    override val unblock = "Unblock"
    override val unblockFailed = "This person is still blocked. Try again."
    override val unread = "Unread"
    override val reportOffline = "No connection. Try again when it’s back."
    override val reload = "Finding people for you…"
    override fun confirmFirstNote(email: String) =
        "We sent a link to $email. Until then nobody sees you, and you can’t see people or write. You can finish your profile while you wait."
    override fun writeAgain(name: String) = "You can write again when $name answers."
    override fun firstSent(name: String) = "Your first message arrived. ${writeAgain(name)}"
    override fun firstHint(name: String) = "This is your first message to $name. ${writeAgain(name)}"
    override fun hiddenFrom(name: String) = "$name can’t see your photo."
    override fun shownTo(name: String) = "$name can see your photo."
    override fun block(name: String) = "Block $name"
    override fun report(name: String) = "Report $name"
    override fun reportedNote(name: String) = "$name won’t know it was you."
    override fun waiting(count: Int) = if (count == 1) "1 message is waiting for a connection." else "$count messages are waiting for a connection."
    override fun unreadChats(count: Int) = "$count unread chats"
    override fun harm(harm: Harm) = when (harm) {
        Harm.Threats -> "Insults or threats"
        Harm.Money -> "Asking for money or selling"
        Harm.Fake -> "Fake profile"
        Harm.Underage -> "Seems to be under 18"
        Harm.Improper -> "Inappropriate photo or words"
        Harm.Other -> "Something else"
    }
    private val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    override fun date(day: Int, month: Int) = "${months[month - 1]} $day"
}
