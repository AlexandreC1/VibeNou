package com.vibenou.core.text

import com.vibenou.core.auth.SignInNotice
import com.vibenou.core.people.PromptId
import com.vibenou.core.people.Interest
import com.vibenou.core.people.PhotoChoice

enum class Language(val code: String, val ownName: String) {
    Kreyol("ht", "Kreyòl"),
    French("fr", "Français"),
    English("en", "English");

    companion object {
        fun of(code: String?): Language = entries.firstOrNull { it.code == code } ?: Kreyol
    }
}

interface Copy : JoinCopy, TalkCopy, GuardCopy {
    val meet: String
    val places: List<String>
    val discreet: String
    val email: String
    val password: String
    val show: String
    val hide: String
    val enter: String
    val entering: String
    val lookAround: String
    val forgot: String
    val sample: String
    val pass: String
    val write: String
    val answer: String
    val answerHint: String
    val send: String
    val sent: String
    val sentSample: String
    val written: String
    val passed: String
    val close: String
    val dayDone: String
    val dayDoneNote: String
    val today: String
    val messages: String
    val myProfile: String
    val noMessages: String
    val noMessagesNote: String
    val photoHidden: String
    val showsLater: String
    val hideMineToo: String
    val whoSeesMe: String
    val account: String
    val noAccount: String
    val back: String
    val language: String
    val signOut: String
    val signIn: String
    val loadFailed: String
    val tryAgain: String
    fun position(index: Int, total: Int): String
    fun prompt(id: PromptId): String
    fun notice(notice: SignInNotice): String
    fun bothLike(shared: List<Interest>): String
    fun interest(interest: Interest): String
    fun age(name: String, age: Int): String
    fun place(from: String, livesIn: String): String
    fun writeTo(name: String): String
    fun hides(name: String): String
    fun photoOf(name: String): String
    fun choice(choice: PhotoChoice): String
    fun choiceMeaning(choice: PhotoChoice): String
}

fun copyFor(language: Language): Copy = when (language) {
    Language.Kreyol -> KreyolCopy
    Language.French -> FrenchCopy
    Language.English -> EnglishCopy
}

private object KreyolCopy : Copy, JoinCopy by KreyolJoin, TalkCopy by KreyolTalk, GuardCopy by KreyolGuard {
    override val meet = "Rankontre"
    override val places = listOf("moun Jakmèl.", "moun Okap.", "moun Miyami.", "moun Monreyal.", "moun lakay.")
    override val discreet = "San tout moun pa konnen."
    override val passed = "Ou te pase"
    override val today = "Jodi a"
    override val messages = "Mesaj"
    override val myProfile = "Pwofil mwen"
    override val noMessages = "Ou poko ekri pèsonn."
    override val noMessagesNote = "Lè ou ekri yon moun, w ap jwenn mesaj la isit la."
    override val photoHidden = "Foto kache"
    override val showsLater = "Li ka montre w li lè nou fin pale."
    override val hideMineToo = "Ou ka kache pa w tou"
    override val whoSeesMe = "Kiyès ki wè foto m"
    override val account = "Kont"
    override val noAccount = "Ou pa konekte."
    override val back = "Retounen"
    override val email = "Imèl"
    override val password = "Modpas"
    override val show = "Montre"
    override val hide = "Kache"
    override val enter = "Antre"
    override val entering = "N ap louvri…"
    override val lookAround = "Gade san kont"
    override val forgot = "Ou bliye modpas ou?"
    override val sample = "Pwofil egzanp"
    override fun bothLike(shared: List<Interest>) = "Nou tou de renmen " + shared.joinToString(" ak ") { interest(it) }
    override fun interest(interest: Interest) = when (interest) {
        Interest.Konpa -> "konpa"
        Interest.Coffee -> "kafe nwa"
        Interest.Sea -> "lanmè"
        Interest.Books -> "liv"
        Interest.Radio -> "radyo"
        Interest.Dance -> "danse"
        Interest.Cooking -> "kwizin"
        Interest.Football -> "foutbòl"
        Interest.Church -> "legliz"
        Interest.Travel -> "vwayaj"
        Interest.Movies -> "fim"
        Interest.Rara -> "rara"
        Interest.Motorbikes -> "moto"
        Interest.Fashion -> "mòd"
        Interest.Tech -> "teknoloji"
        Interest.Nature -> "lanati"
    }
    override val pass = "Pase"
    override val write = "Ekri"
    override val answer = "Reponn sa a"
    override val answerHint = "Di yon bagay ki pou li sèlman"
    override val send = "Voye"
    override val sent = "Li pati."
    override val sentSample = "Sa a se yon pwofil egzanp. Mesaj la rete sou telefòn ou."
    override val written = "Ou ekri"
    override val close = "Fèmen"
    override val dayDone = "Se tout pou jodi a."
    override val dayDoneNote = "Yon ti kantite moun chak jou, pou w ka pran tan w ak chak."
    override val language = "Lang"
    override val signOut = "Dekonekte"
    override val signIn = "Konekte"
    override val loadFailed = "Nou pa rive jwenn moun jodi a."
    override val tryAgain = "Eseye ankò"
    override fun position(index: Int, total: Int) = "$index sou $total jodi a"
    override fun prompt(id: PromptId) = when (id) {
        PromptId.MakesMeLaugh -> "Sa ki toujou fè m ri"
        PromptId.MySunday -> "Dimanch mwen"
        PromptId.MusicForever -> "Mizik ki pa janm fatige m"
        PromptId.IfWeWentOut -> "Si nou ta sòti ansanm"
        PromptId.TakeYouThere -> "Kote m ta mennen w"
        PromptId.ComingHome -> "Lè m rive Ayiti"
        PromptId.HiddenTalent -> "Talan pèsonn pa konnen"
        PromptId.LookingFor -> "M ap chèche"
        PromptId.BeforeYouSeeMe -> "Anvan ou wè m"
    }
    override fun notice(notice: SignInNotice) = when (notice) {
        SignInNotice.NeedEmail -> "Mete yon imèl ki bon."
        SignInNotice.NeedPassword -> "Mete modpas ou."
        SignInNotice.WrongCredentials -> "Imèl la oswa modpas la pa bon."
        SignInNotice.TooManyTries -> "Twòp esè. Tann kèk minit, epi eseye ankò."
        SignInNotice.Disabled -> "Kont sa a fèmen."
        SignInNotice.Offline -> "Pa gen koneksyon. Tcheke entènèt ou."
        SignInNotice.Unknown -> "Sa pa mache. Eseye ankò."
        SignInNotice.ResetSent -> "Si kont lan egziste, w ap jwenn yon imèl."
        SignInNotice.Erased -> erased
    }
    override fun age(name: String, age: Int) = "$name, $age an"
    override fun place(from: String, livesIn: String) = if (from == livesIn) "Moun $from" else "Moun $from, rete $livesIn"
    override fun writeTo(name: String) = if (name.length > 9) "Ekri l" else "Ekri $name"
    override fun hides(name: String) = "$name kache foto l"
    override fun photoOf(name: String) = "Foto $name"
    override fun choice(choice: PhotoChoice) = when (choice) {
        PhotoChoice.Hidden -> "Sèlman moun mwen chwazi"
        PhotoChoice.Shown -> "Tout moun mwen parèt devan yo"
    }
    override fun choiceMeaning(choice: PhotoChoice) = when (choice) {
        PhotoChoice.Hidden -> "Moun li pawòl ou anvan. Ou montre foto w lè ou vle, yon moun alafwa."
        PhotoChoice.Shown -> "Moun VibeNou chwazi pou ou yo wè foto w touswit."
    }
}

private object FrenchCopy : Copy, JoinCopy by FrenchJoin, TalkCopy by FrenchTalk, GuardCopy by FrenchGuard {
    override val meet = "Rencontrez"
    override val places = listOf("des gens de Jacmel.", "des gens du Cap.", "des gens de Miami.", "des gens de Montréal.", "des gens du pays.")
    override val discreet = "Sans que tout le monde le sache."
    override val passed = "Vous avez passé"
    override val today = "Aujourd’hui"
    override val messages = "Messages"
    override val myProfile = "Mon profil"
    override val noMessages = "Vous n’avez encore écrit à personne."
    override val noMessagesNote = "Quand vous écrivez à quelqu’un, le message apparaît ici."
    override val photoHidden = "Photo masquée"
    override val showsLater = "Vous pourrez la voir une fois que vous aurez parlé."
    override val hideMineToo = "Vous pouvez aussi masquer la vôtre"
    override val whoSeesMe = "Qui voit ma photo"
    override val account = "Compte"
    override val noAccount = "Vous n’êtes pas connecté."
    override val back = "Retour"
    override val email = "E-mail"
    override val password = "Mot de passe"
    override val show = "Afficher"
    override val hide = "Masquer"
    override val enter = "Entrer"
    override val entering = "On ouvre…"
    override val lookAround = "Regarder sans compte"
    override val forgot = "Mot de passe oublié ?"
    override val sample = "Profil d’exemple"
    override fun bothLike(shared: List<Interest>) = "Vous aimez tous les deux " + shared.joinToString(" et ") { interest(it) }
    override fun interest(interest: Interest) = when (interest) {
        Interest.Konpa -> "le konpa"
        Interest.Coffee -> "le café noir"
        Interest.Sea -> "la mer"
        Interest.Books -> "les livres"
        Interest.Radio -> "la radio"
        Interest.Dance -> "la danse"
        Interest.Cooking -> "la cuisine"
        Interest.Football -> "le football"
        Interest.Church -> "l’église"
        Interest.Travel -> "les voyages"
        Interest.Movies -> "le cinéma"
        Interest.Rara -> "le rara"
        Interest.Motorbikes -> "les motos"
        Interest.Fashion -> "la mode"
        Interest.Tech -> "la technologie"
        Interest.Nature -> "la nature"
    }
    override val pass = "Passer"
    override val write = "Écrire à"
    override val answer = "Répondre à ça"
    override val answerHint = "Dites quelque chose rien que pour cette personne"
    override val send = "Envoyer"
    override val sent = "C’est parti."
    override val sentSample = "C’est un profil d’exemple. Le message reste sur votre téléphone."
    override val written = "Vous avez écrit à"
    override val close = "Fermer"
    override val dayDone = "C’est tout pour aujourd’hui."
    override val dayDoneNote = "Peu de personnes chaque jour, pour prendre le temps avec chacune."
    override val language = "Langue"
    override val signOut = "Se déconnecter"
    override val signIn = "Se connecter"
    override val loadFailed = "Impossible de trouver des personnes aujourd’hui."
    override val tryAgain = "Réessayer"
    override fun position(index: Int, total: Int) = "$index sur $total aujourd’hui"
    override fun prompt(id: PromptId) = when (id) {
        PromptId.MakesMeLaugh -> "Ce qui me fait toujours rire"
        PromptId.MySunday -> "Mon dimanche"
        PromptId.MusicForever -> "La musique dont je ne me lasse pas"
        PromptId.IfWeWentOut -> "Si on sortait ensemble"
        PromptId.TakeYouThere -> "Là où je vous emmènerais"
        PromptId.ComingHome -> "Quand j’arrive en Haïti"
        PromptId.HiddenTalent -> "Un talent que personne ne connaît"
        PromptId.LookingFor -> "Je cherche"
        PromptId.BeforeYouSeeMe -> "Avant de me voir"
    }
    override fun notice(notice: SignInNotice) = when (notice) {
        SignInNotice.NeedEmail -> "Entrez une adresse e-mail valide."
        SignInNotice.NeedPassword -> "Entrez votre mot de passe."
        SignInNotice.WrongCredentials -> "E-mail ou mot de passe incorrect."
        SignInNotice.TooManyTries -> "Trop d’essais. Attendez quelques minutes."
        SignInNotice.Disabled -> "Ce compte est fermé."
        SignInNotice.Offline -> "Pas de connexion. Vérifiez votre internet."
        SignInNotice.Unknown -> "Ça n’a pas marché. Réessayez."
        SignInNotice.ResetSent -> "Si le compte existe, vous recevrez un e-mail."
        SignInNotice.Erased -> erased
    }
    override fun age(name: String, age: Int) = "$name, $age ans"
    override fun place(from: String, livesIn: String) = if (from == livesIn) "Vient de $from" else "Vient de $from, vit à $livesIn"
    override fun writeTo(name: String) = if (name.length > 7) "Écrire" else "Écrire à $name"
    override fun hides(name: String) = "$name masque sa photo"
    override fun photoOf(name: String) = "Photo de $name"
    override fun choice(choice: PhotoChoice) = when (choice) {
        PhotoChoice.Hidden -> "Seulement les personnes que je choisis"
        PhotoChoice.Shown -> "Toutes les personnes à qui on me présente"
    }
    override fun choiceMeaning(choice: PhotoChoice) = when (choice) {
        PhotoChoice.Hidden -> "On lit d’abord vos mots. Vous montrez votre photo quand vous voulez, une personne à la fois."
        PhotoChoice.Shown -> "Les personnes choisies par VibeNou voient votre photo tout de suite."
    }
}

private object EnglishCopy : Copy, JoinCopy by EnglishJoin, TalkCopy by EnglishTalk, GuardCopy by EnglishGuard {
    override val meet = "Meet people"
    override val places = listOf("from Jacmel.", "from Cap-Haïtien.", "from Miami.", "from Montréal.", "from back home.")
    override val discreet = "Without everyone knowing."
    override val passed = "You passed"
    override val today = "Today"
    override val messages = "Messages"
    override val myProfile = "My profile"
    override val noMessages = "You haven’t written to anyone yet."
    override val noMessagesNote = "When you write to someone, the message shows up here."
    override val photoHidden = "Photo hidden"
    override val showsLater = "They can show it to you once you’ve talked."
    override val hideMineToo = "You can hide yours too"
    override val whoSeesMe = "Who sees my photo"
    override val account = "Account"
    override val noAccount = "You’re not signed in."
    override val back = "Back"
    override val email = "Email"
    override val password = "Password"
    override val show = "Show"
    override val hide = "Hide"
    override val enter = "Sign in"
    override val entering = "Opening…"
    override val lookAround = "Look without an account"
    override val forgot = "Forgot your password?"
    override val sample = "Sample profile"
    override fun bothLike(shared: List<Interest>) = "You both like " + shared.joinToString(" and ") { interest(it) }
    override fun interest(interest: Interest) = when (interest) {
        Interest.Konpa -> "konpa"
        Interest.Coffee -> "black coffee"
        Interest.Sea -> "the sea"
        Interest.Books -> "books"
        Interest.Radio -> "radio"
        Interest.Dance -> "dancing"
        Interest.Cooking -> "cooking"
        Interest.Football -> "football"
        Interest.Church -> "church"
        Interest.Travel -> "travel"
        Interest.Movies -> "movies"
        Interest.Rara -> "rara"
        Interest.Motorbikes -> "motorbikes"
        Interest.Fashion -> "fashion"
        Interest.Tech -> "tech"
        Interest.Nature -> "nature"
    }
    override val pass = "Pass"
    override val write = "Write to"
    override val answer = "Reply to this"
    override val answerHint = "Say something meant only for them"
    override val send = "Send"
    override val sent = "It’s on its way."
    override val sentSample = "This is a sample profile. The message stays on your phone."
    override val written = "You wrote to"
    override val close = "Close"
    override val dayDone = "That’s everyone for today."
    override val dayDoneNote = "A few people each day, so you can take your time with each one."
    override val language = "Language"
    override val signOut = "Sign out"
    override val signIn = "Sign in"
    override val loadFailed = "We couldn’t find anyone today."
    override val tryAgain = "Try again"
    override fun position(index: Int, total: Int) = "$index of $total today"
    override fun prompt(id: PromptId) = when (id) {
        PromptId.MakesMeLaugh -> "What always makes me laugh"
        PromptId.MySunday -> "My Sunday"
        PromptId.MusicForever -> "Music I never tire of"
        PromptId.IfWeWentOut -> "If we went out"
        PromptId.TakeYouThere -> "Where I would take you"
        PromptId.ComingHome -> "When I land in Haiti"
        PromptId.HiddenTalent -> "A talent nobody knows about"
        PromptId.LookingFor -> "I am looking for"
        PromptId.BeforeYouSeeMe -> "Before you see me"
    }
    override fun notice(notice: SignInNotice) = when (notice) {
        SignInNotice.NeedEmail -> "Enter a valid email address."
        SignInNotice.NeedPassword -> "Enter your password."
        SignInNotice.WrongCredentials -> "That email or password isn’t right."
        SignInNotice.TooManyTries -> "Too many tries. Wait a few minutes."
        SignInNotice.Disabled -> "This account is closed."
        SignInNotice.Offline -> "No connection. Check your internet."
        SignInNotice.Unknown -> "That didn’t work. Try again."
        SignInNotice.ResetSent -> "If the account exists, an email is on its way."
        SignInNotice.Erased -> erased
    }
    override fun age(name: String, age: Int) = "$name, $age"
    override fun place(from: String, livesIn: String) = if (from == livesIn) "From $from" else "From $from, lives in $livesIn"
    override fun writeTo(name: String) = if (name.length > 9) "Write" else "Write to $name"
    override fun hides(name: String) = "$name’s photo is hidden"
    override fun photoOf(name: String) = "Photo of $name"
    override fun choice(choice: PhotoChoice) = when (choice) {
        PhotoChoice.Hidden -> "Only people I choose"
        PhotoChoice.Shown -> "Everyone I’m introduced to"
    }
    override fun choiceMeaning(choice: PhotoChoice) = when (choice) {
        PhotoChoice.Hidden -> "People read your words first. You show your photo when you want, one person at a time."
        PhotoChoice.Shown -> "The people VibeNou picks for you see your photo right away."
    }
}
