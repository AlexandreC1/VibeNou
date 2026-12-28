package com.vibenou.core.text

import com.vibenou.core.auth.SignInNotice
import com.vibenou.core.people.PromptId
import com.vibenou.core.people.ShutterLevel

enum class Language(val code: String, val ownName: String) {
    Kreyol("ht", "Kreyòl"),
    French("fr", "Français"),
    English("en", "English");

    companion object {
        fun of(code: String?): Language = entries.firstOrNull { it.code == code } ?: Kreyol
    }
}

interface Copy {
    val promise: String
    val email: String
    val password: String
    val show: String
    val hide: String
    val enter: String
    val entering: String
    val lookAround: String
    val forgot: String
    val sample: String
    val from: String
    val bothLike: String
    val pass: String
    val write: String
    val answer: String
    val answerHint: String
    val send: String
    val sent: String
    val sentSample: String
    val sendFailed: String
    val written: String
    val close: String
    val dayDone: String
    val dayDoneNote: String
    val startAgain: String
    val myShutters: String
    val language: String
    val signOut: String
    val signIn: String
    val loadFailed: String
    val tryAgain: String
    fun position(index: Int, total: Int): String
    fun prompt(id: PromptId): String
    fun notice(notice: SignInNotice): String
    fun shutterName(level: ShutterLevel): String
    fun shutterMeaning(level: ShutterLevel): String
    fun shutterOf(name: String, level: ShutterLevel): String
}

fun copyFor(language: Language): Copy = when (language) {
    Language.Kreyol -> KreyolCopy
    Language.French -> FrenchCopy
    Language.English -> EnglishCopy
}

private object KreyolCopy : Copy {
    override val promise = "Se ou ki deside kiyès ki wè w."
    override val email = "Imèl"
    override val password = "Modpas"
    override val show = "Montre"
    override val hide = "Kache"
    override val enter = "Antre"
    override val entering = "N ap louvri…"
    override val lookAround = "Gade san kont"
    override val forgot = "Bliye modpas"
    override val sample = "Pwofil egzanp"
    override val from = "moun"
    override val bothLike = "Nou tou de renmen"
    override val pass = "Pase"
    override val write = "Ekri"
    override val answer = "Reponn"
    override val answerHint = "Di yon bagay ki pou li sèlman"
    override val send = "Voye"
    override val sent = "Li pati."
    override val sentSample = "Sa a se yon pwofil egzanp. Mesaj la rete sou telefòn ou."
    override val sendFailed = "Mesaj la pa pati. Eseye ankò."
    override val written = "Ou ekri"
    override val close = "Fèmen"
    override val dayDone = "Se tout pou jodi a."
    override val dayDoneNote = "Yon ti kantite moun chak jou, pou w ka pran tan w ak chak."
    override val startAgain = "Gade yo ankò"
    override val myShutters = "Pèsyèn mwen"
    override val language = "Lang"
    override val signOut = "Dekonekte"
    override val signIn = "Konekte"
    override val loadFailed = "Nou pa rive jwenn moun jodi a."
    override val tryAgain = "Eseye ankò"
    override fun position(index: Int, total: Int) = "$index sou $total"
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
    }
    override fun shutterName(level: ShutterLevel) = when (level) {
        ShutterLevel.Closed -> "Fèmen"
        ShutterLevel.Half -> "Mwatye"
        ShutterLevel.Open -> "Louvri"
    }
    override fun shutterMeaning(level: ShutterLevel) = when (level) {
        ShutterLevel.Closed -> "Moun li pawòl ou. Pèsonn pa wè foto w toutotan ou pa reponn yo."
        ShutterLevel.Half -> "Moun wè koulè ak limyè, men yo pa ka rekonèt ou."
        ShutterLevel.Open -> "Tout moun VibeNou chwazi pou ou ka wè foto w."
    }
    override fun shutterOf(name: String, level: ShutterLevel) = when (level) {
        ShutterLevel.Closed -> "$name kite pèsyèn li fèmen"
        ShutterLevel.Half -> "$name louvri pèsyèn li mwatye"
        ShutterLevel.Open -> "$name louvri pèsyèn li"
    }
}

private object FrenchCopy : Copy {
    override val promise = "C’est vous qui décidez qui vous voit."
    override val email = "E-mail"
    override val password = "Mot de passe"
    override val show = "Afficher"
    override val hide = "Masquer"
    override val enter = "Entrer"
    override val entering = "On ouvre…"
    override val lookAround = "Regarder sans compte"
    override val forgot = "Mot de passe oublié"
    override val sample = "Profil d’exemple"
    override val from = "de"
    override val bothLike = "Vous aimez tous les deux"
    override val pass = "Passer"
    override val write = "Écrire à"
    override val answer = "Répondre"
    override val answerHint = "Dites quelque chose rien que pour cette personne"
    override val send = "Envoyer"
    override val sent = "C’est parti."
    override val sentSample = "C’est un profil d’exemple. Le message reste sur votre téléphone."
    override val sendFailed = "Le message n’est pas parti. Réessayez."
    override val written = "Vous avez écrit à"
    override val close = "Fermer"
    override val dayDone = "C’est tout pour aujourd’hui."
    override val dayDoneNote = "Peu de personnes chaque jour, pour prendre le temps avec chacune."
    override val startAgain = "Les revoir"
    override val myShutters = "Mes persiennes"
    override val language = "Langue"
    override val signOut = "Se déconnecter"
    override val signIn = "Se connecter"
    override val loadFailed = "Impossible de trouver des personnes aujourd’hui."
    override val tryAgain = "Réessayer"
    override fun position(index: Int, total: Int) = "$index sur $total"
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
    }
    override fun shutterName(level: ShutterLevel) = when (level) {
        ShutterLevel.Closed -> "Fermées"
        ShutterLevel.Half -> "À demi"
        ShutterLevel.Open -> "Ouvertes"
    }
    override fun shutterMeaning(level: ShutterLevel) = when (level) {
        ShutterLevel.Closed -> "On lit vos mots. Personne ne voit votre photo tant que vous ne répondez pas."
        ShutterLevel.Half -> "On voit des couleurs et de la lumière, sans pouvoir vous reconnaître."
        ShutterLevel.Open -> "Les personnes que VibeNou vous propose voient votre photo."
    }
    override fun shutterOf(name: String, level: ShutterLevel) = when (level) {
        ShutterLevel.Closed -> "$name garde ses persiennes fermées"
        ShutterLevel.Half -> "$name a entrouvert ses persiennes"
        ShutterLevel.Open -> "$name a ouvert ses persiennes"
    }
}

private object EnglishCopy : Copy {
    override val promise = "You decide who gets to see you."
    override val email = "Email"
    override val password = "Password"
    override val show = "Show"
    override val hide = "Hide"
    override val enter = "Come in"
    override val entering = "Opening…"
    override val lookAround = "Look without an account"
    override val forgot = "Forgot password"
    override val sample = "Sample profile"
    override val from = "from"
    override val bothLike = "You both like"
    override val pass = "Pass"
    override val write = "Write to"
    override val answer = "Answer"
    override val answerHint = "Say something meant only for them"
    override val send = "Send"
    override val sent = "It’s on its way."
    override val sentSample = "This is a sample profile. The message stays on your phone."
    override val sendFailed = "It didn’t send. Try again."
    override val written = "You wrote to"
    override val close = "Close"
    override val dayDone = "That’s everyone for today."
    override val dayDoneNote = "A few people each day, so you can take your time with each one."
    override val startAgain = "See them again"
    override val myShutters = "My shutters"
    override val language = "Language"
    override val signOut = "Sign out"
    override val signIn = "Sign in"
    override val loadFailed = "We couldn’t find anyone today."
    override val tryAgain = "Try again"
    override fun position(index: Int, total: Int) = "$index of $total"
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
    }
    override fun shutterName(level: ShutterLevel) = when (level) {
        ShutterLevel.Closed -> "Closed"
        ShutterLevel.Half -> "Halfway"
        ShutterLevel.Open -> "Open"
    }
    override fun shutterMeaning(level: ShutterLevel) = when (level) {
        ShutterLevel.Closed -> "People read your words. Nobody sees your photo until you answer them."
        ShutterLevel.Half -> "People see colour and light, but can’t recognise you."
        ShutterLevel.Open -> "The people VibeNou picks for you can see your photo."
    }
    override fun shutterOf(name: String, level: ShutterLevel) = when (level) {
        ShutterLevel.Closed -> "$name keeps the shutters closed"
        ShutterLevel.Half -> "$name has the shutters half open"
        ShutterLevel.Open -> "$name has the shutters open"
    }
}
