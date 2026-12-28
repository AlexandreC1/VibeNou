package com.vibenou.core.text

import com.vibenou.core.me.Gender
import com.vibenou.core.me.JoinNotice
import com.vibenou.core.me.JoinStep
import com.vibenou.core.me.Seeking

interface JoinCopy {
    val createAccount: String
    val next: String
    val save: String
    val saving: String
    val passwordRule: String
    val name: String
    val nameNote: String
    val birthNote: String
    val birthShape: String
    val mailCode: String
    val mailCodeNote: String
    val from: String
    val livesIn: String
    val livesInNote: String
    val iAm: String
    val myNameIs: String
    val iHave: String
    val iComeFrom: String
    val iLiveIn: String
    val iLike: String
    val seeking: String
    val notShown: String
    val addPhoto: String
    val changePhoto: String
    val photoNote: String
    val photoFailed: String
    val makeProfile: String
    val confirmEmail: String
    val noProfile: String
    val saveFailed: String
    val myPhoto: String
    val change: String
    val confirmed: String
    val sendAgain: String
    val later: String
    val onPhoneOnly: String
    val answerLabel: String
    fun years(age: Int): String
    fun step(index: Int, total: Int): String
    fun title(step: JoinStep): String
    fun part(step: JoinStep): String
    fun note(step: JoinStep, email: String): String
    fun gender(gender: Gender): String
    fun seeking(seeking: Seeking): String
    fun notice(notice: JoinNotice): String
}

internal object KreyolJoin : JoinCopy {
    override val createAccount = "Kreye yon kont"
    override val next = "Kontinye"
    override val save = "Anrejistre"
    override val saving = "N ap anrejistre…"
    override val passwordRule = "Omwen 8 lèt oswa chif."
    override val name = "Non ou"
    override val nameNote = "Se non sa a moun ap wè. Ou ka mete yon ti non."
    override val birthNote = "Moun ap wè laj ou sèlman, pa dat la."
    override val birthShape = "JJMMAAAA"
    override val mailCode = "Kòd ki nan imèl la"
    override val mailCodeNote = "6 chif. Li bon pandan 10 minit."
    override val from = "Kote ou soti"
    override val livesIn = "Kote ou rete kounye a"
    override val livesInNote = "Yon vil oswa yon komin sifi. Pa mete adrès ou."
    override val iAm = "Mwen se"
    override val myNameIs = "Mwen rele"
    override val iHave = "Mwen fèt"
    override fun years(age: Int) = "$age an"
    override val iComeFrom = "Mwen soti"
    override val iLiveIn = "Mwen rete"
    override val iLike = "Mwen renmen"
    override val seeking = "Mwen vle rankontre"
    override val notShown = "Repons sa yo pa parèt sou pwofil ou."
    override val addPhoto = "Chwazi yon foto"
    override val changePhoto = "Chanje foto a"
    override val photoNote = "Foto a vin piti sou telefòn ou anvan li pati, pou l pa manje done ou."
    override val photoFailed = "Nou pa rive louvri foto sa a. Eseye yon lòt."
    override val makeProfile = "Fè pwofil ou"
    override val confirmEmail = "Konfime imèl ou"
    override val noProfile = "Ou poko gen pwofil. Moun p ap wè w toutotan ou pa fè l."
    override val saveFailed = "Chanjman an pa anrejistre. Eseye ankò."
    override val myPhoto = "Foto ou"
    override val change = "Chanje"
    override fun part(step: JoinStep) = when (step) {
        JoinStep.Photo -> "Foto"
        JoinStep.Words -> "Sa m di sou mwen"
        JoinStep.Interests -> "Sa m renmen"
        JoinStep.Seeking -> "Moun m vle rankontre"
        JoinStep.About, JoinStep.Account, JoinStep.Confirm -> "Non, laj ak kote"
    }
    override val confirmed = "Konfime"
    override val sendAgain = "Voye yon lòt kòd"
    override val later = "M ap fè sa pita"
    override val onPhoneOnly = "Vèsyon tès: kont sa a ak pwofil la rete sou telefòn ou. Anyen pa pati sou entènèt."
    override val answerLabel = "Repons ou"
    override fun step(index: Int, total: Int) = "Etap $index sou $total"
    override fun title(step: JoinStep) = when (step) {
        JoinStep.Account -> "Kreye yon kont"
        JoinStep.About -> "Kiyès ou ye?"
        JoinStep.Seeking -> "Kiyès ou ta renmen rankontre?"
        JoinStep.Interests -> "Kisa ou renmen?"
        JoinStep.Words -> "Di yon bagay sou ou"
        JoinStep.Photo -> "Foto ou"
        JoinStep.Confirm -> "Gade imèl ou"
    }
    override fun note(step: JoinStep, email: String) = when (step) {
        JoinStep.Account -> "Moun pa janm wè imèl ou."
        JoinStep.About -> ""
        JoinStep.Seeking -> notShown
        JoinStep.Interests -> "Chwazi sa ou vle. Se konsa n ap montre moun ki sanble ak ou."
        JoinStep.Words -> "Yon ti fraz ase. Se sa moun ap reponn."
        JoinStep.Photo -> "Se ou ki deside kiyès ki wè l."
        JoinStep.Confirm -> "Nou voye yon kòd bay $email."
    }
    override fun gender(gender: Gender) = when (gender) {
        Gender.Woman -> "Yon fi"
        Gender.Man -> "Yon gason"
    }
    override fun seeking(seeking: Seeking) = when (seeking) {
        Seeking.Women -> "Fi"
        Seeking.Men -> "Gason"
        Seeking.Everyone -> "Tou de"
    }
    override fun notice(notice: JoinNotice) = when (notice) {
        JoinNotice.NeedEmail -> "Mete yon imèl ki bon."
        JoinNotice.NeedPassword, JoinNotice.WeakPassword -> "Modpas la dwe gen omwen 8 lèt oswa chif."
        JoinNotice.EmailTaken -> "Gen yon kont ki gen imèl sa a deja. Tounen pou w konekte."
        JoinNotice.TooManyTries -> "Twòp esè. Tann kèk minit, epi eseye ankò."
        JoinNotice.Suspended -> "Kont sa a sispann apre yon rapò. Ou pa ka sèvi ak VibeNou avè l."
        JoinNotice.NeedName -> "Mete non ou."
        JoinNotice.NeedBirth -> "Mete jou, mwa ak ane ou fèt."
        JoinNotice.TooYoung -> "Fòk ou gen 18 an pou w sèvi ak VibeNou."
        JoinNotice.NeedPlace -> "Mete kote ou rete kounye a."
        JoinNotice.NeedChoice -> "Reponn de kesyon yo."
        JoinNotice.NeedCode -> "Mete 6 chif ki nan imèl la."
        JoinNotice.WrongCode -> "Kòd la pa bon, oswa li fini. Tcheke l, oswa mande yon lòt."
        JoinNotice.SentAgain -> "Nou voye l ankò. Gade nan spam tou."
        JoinNotice.Offline -> "Pa gen koneksyon. Anyen pa pèdi, eseye ankò."
        JoinNotice.Unknown -> "Sa pa mache. Anyen pa pèdi, eseye ankò."
    }
}

internal object FrenchJoin : JoinCopy {
    override val createAccount = "Créer un compte"
    override val next = "Continuer"
    override val save = "Enregistrer"
    override val saving = "On enregistre…"
    override val passwordRule = "Au moins 8 lettres ou chiffres."
    override val name = "Votre prénom"
    override val nameNote = "C’est le nom que les autres verront. Un surnom convient aussi."
    override val birthNote = "On ne verra que votre âge, pas la date."
    override val birthShape = "JJMMAAAA"
    override val mailCode = "Code reçu par e-mail"
    override val mailCodeNote = "6 chiffres, valables 10 minutes."
    override val from = "D’où vous venez"
    override val livesIn = "Où vous vivez maintenant"
    override val livesInNote = "Une ville ou une commune suffit. Ne mettez pas votre adresse."
    override val iAm = "Je suis"
    override val myNameIs = "Je m’appelle"
    override val iHave = "Je suis né(e) le"
    override fun years(age: Int) = "$age ans"
    override val iComeFrom = "Je viens de"
    override val iLiveIn = "J’habite à"
    override val iLike = "J’aime"
    override val seeking = "Je veux rencontrer"
    override val notShown = "Ces réponses n’apparaissent pas sur votre profil."
    override val addPhoto = "Choisir une photo"
    override val changePhoto = "Changer la photo"
    override val photoNote = "La photo est réduite sur votre téléphone avant l’envoi, pour économiser vos données."
    override val photoFailed = "Impossible d’ouvrir cette photo. Essayez-en une autre."
    override val makeProfile = "Créer votre profil"
    override val confirmEmail = "Confirmer votre e-mail"
    override val noProfile = "Vous n’avez pas encore de profil. Personne ne vous verra avant."
    override val saveFailed = "Le changement n’est pas enregistré. Réessayez."
    override val myPhoto = "Votre photo"
    override val change = "Modifier"
    override fun part(step: JoinStep) = when (step) {
        JoinStep.Photo -> "Photo"
        JoinStep.Words -> "Ce que je dis de moi"
        JoinStep.Interests -> "Ce que j’aime"
        JoinStep.Seeking -> "Qui je veux rencontrer"
        JoinStep.About, JoinStep.Account, JoinStep.Confirm -> "Nom, âge et lieu"
    }
    override val confirmed = "Confirmer"
    override val sendAgain = "Envoyer un autre code"
    override val later = "Je le ferai plus tard"
    override val onPhoneOnly = "Version de test : ce compte et ce profil restent sur votre téléphone. Rien n’est envoyé sur internet."
    override val answerLabel = "Votre réponse"
    override fun step(index: Int, total: Int) = "Étape $index sur $total"
    override fun title(step: JoinStep) = when (step) {
        JoinStep.Account -> "Créer un compte"
        JoinStep.About -> "Qui êtes-vous ?"
        JoinStep.Seeking -> "Qui aimeriez-vous rencontrer ?"
        JoinStep.Interests -> "Qu’est-ce que vous aimez ?"
        JoinStep.Words -> "Dites quelque chose sur vous"
        JoinStep.Photo -> "Votre photo"
        JoinStep.Confirm -> "Regardez vos e-mails"
    }
    override fun note(step: JoinStep, email: String) = when (step) {
        JoinStep.Account -> "Personne ne voit jamais votre e-mail."
        JoinStep.About -> ""
        JoinStep.Seeking -> notShown
        JoinStep.Interests -> "Choisissez ce que vous voulez. C’est ainsi qu’on vous présente des gens qui vous ressemblent."
        JoinStep.Words -> "Une petite phrase suffit. C’est à elle qu’on répondra."
        JoinStep.Photo -> "C’est vous qui décidez qui la voit."
        JoinStep.Confirm -> "Nous avons envoyé un code à $email."
    }
    override fun gender(gender: Gender) = when (gender) {
        Gender.Woman -> "Une femme"
        Gender.Man -> "Un homme"
    }
    override fun seeking(seeking: Seeking) = when (seeking) {
        Seeking.Women -> "Des femmes"
        Seeking.Men -> "Des hommes"
        Seeking.Everyone -> "Les deux"
    }
    override fun notice(notice: JoinNotice) = when (notice) {
        JoinNotice.NeedEmail -> "Entrez une adresse e-mail valide."
        JoinNotice.NeedPassword, JoinNotice.WeakPassword -> "Le mot de passe doit avoir au moins 8 lettres ou chiffres."
        JoinNotice.EmailTaken -> "Un compte existe déjà avec cet e-mail. Revenez en arrière pour vous connecter."
        JoinNotice.TooManyTries -> "Trop d’essais. Attendez quelques minutes."
        JoinNotice.Suspended -> "Ce compte est suspendu après un signalement. Il ne peut plus servir sur VibeNou."
        JoinNotice.NeedName -> "Entrez votre prénom."
        JoinNotice.NeedBirth -> "Entrez le jour, le mois et l’année de votre naissance."
        JoinNotice.TooYoung -> "Il faut avoir 18 ans pour utiliser VibeNou."
        JoinNotice.NeedPlace -> "Dites où vous vivez maintenant."
        JoinNotice.NeedChoice -> "Répondez aux deux questions."
        JoinNotice.NeedCode -> "Entrez les 6 chiffres reçus par e-mail."
        JoinNotice.WrongCode -> "Ce code est faux ou n’est plus valable. Vérifiez-le ou demandez-en un autre."
        JoinNotice.SentAgain -> "C’est renvoyé. Regardez aussi dans les spams."
        JoinNotice.Offline -> "Pas de connexion. Rien n’est perdu, réessayez."
        JoinNotice.Unknown -> "Ça n’a pas marché. Rien n’est perdu, réessayez."
    }
}

internal object EnglishJoin : JoinCopy {
    override val createAccount = "Create an account"
    override val next = "Continue"
    override val save = "Save"
    override val saving = "Saving…"
    override val passwordRule = "At least 8 letters or numbers."
    override val name = "Your first name"
    override val nameNote = "This is the name people will see. A nickname works too."
    override val birthNote = "People only see your age, never the date."
    override val birthShape = "DDMMYYYY"
    override val mailCode = "Code from the email"
    override val mailCodeNote = "6 digits. It works for 10 minutes."
    override val from = "Where you’re from"
    override val livesIn = "Where you live now"
    override val livesInNote = "A town or commune is enough. Don’t enter your address."
    override val iAm = "I am"
    override val myNameIs = "My name is"
    override val iHave = "I was born on"
    override fun years(age: Int) = "$age"
    override val iComeFrom = "I’m from"
    override val iLiveIn = "I live in"
    override val iLike = "I like"
    override val seeking = "I want to meet"
    override val notShown = "These answers don’t appear on your profile."
    override val addPhoto = "Choose a photo"
    override val changePhoto = "Change the photo"
    override val photoNote = "The photo is made smaller on your phone before it’s sent, to save your data."
    override val photoFailed = "We couldn’t open that photo. Try another one."
    override val makeProfile = "Make your profile"
    override val confirmEmail = "Confirm your email"
    override val noProfile = "You don’t have a profile yet. Nobody sees you until you make one."
    override val saveFailed = "The change wasn’t saved. Try again."
    override val myPhoto = "Your photo"
    override val change = "Edit"
    override fun part(step: JoinStep) = when (step) {
        JoinStep.Photo -> "Photo"
        JoinStep.Words -> "What I say about myself"
        JoinStep.Interests -> "What I like"
        JoinStep.Seeking -> "Who I want to meet"
        JoinStep.About, JoinStep.Account, JoinStep.Confirm -> "Name, age and place"
    }
    override val confirmed = "Confirm"
    override val sendAgain = "Send another code"
    override val later = "I’ll do it later"
    override val onPhoneOnly = "Test version: this account and profile stay on your phone. Nothing is sent over the internet."
    override val answerLabel = "Your answer"
    override fun step(index: Int, total: Int) = "Step $index of $total"
    override fun title(step: JoinStep) = when (step) {
        JoinStep.Account -> "Create an account"
        JoinStep.About -> "Who are you?"
        JoinStep.Seeking -> "Who would you like to meet?"
        JoinStep.Interests -> "What do you like?"
        JoinStep.Words -> "Say something about yourself"
        JoinStep.Photo -> "Your photo"
        JoinStep.Confirm -> "Check your email"
    }
    override fun note(step: JoinStep, email: String) = when (step) {
        JoinStep.Account -> "Nobody ever sees your email."
        JoinStep.About -> ""
        JoinStep.Seeking -> notShown
        JoinStep.Interests -> "Pick as many as you want. It’s how we introduce you to people like you."
        JoinStep.Words -> "One short sentence is enough. It’s what people will reply to."
        JoinStep.Photo -> "You decide who sees it."
        JoinStep.Confirm -> "We sent a code to $email."
    }
    override fun gender(gender: Gender) = when (gender) {
        Gender.Woman -> "A woman"
        Gender.Man -> "A man"
    }
    override fun seeking(seeking: Seeking) = when (seeking) {
        Seeking.Women -> "Women"
        Seeking.Men -> "Men"
        Seeking.Everyone -> "Both"
    }
    override fun notice(notice: JoinNotice) = when (notice) {
        JoinNotice.NeedEmail -> "Enter a valid email address."
        JoinNotice.NeedPassword, JoinNotice.WeakPassword -> "The password needs at least 8 letters or numbers."
        JoinNotice.EmailTaken -> "There’s already an account with this email. Go back to sign in."
        JoinNotice.TooManyTries -> "Too many tries. Wait a few minutes."
        JoinNotice.Suspended -> "This account is suspended after a report. It can’t be used on VibeNou."
        JoinNotice.NeedName -> "Enter your first name."
        JoinNotice.NeedBirth -> "Enter the day, month and year you were born."
        JoinNotice.TooYoung -> "You need to be 18 to use VibeNou."
        JoinNotice.NeedPlace -> "Enter where you live now."
        JoinNotice.NeedChoice -> "Answer both questions."
        JoinNotice.NeedCode -> "Enter the 6 digits from the email."
        JoinNotice.WrongCode -> "That code is wrong or has run out. Check it, or ask for another."
        JoinNotice.SentAgain -> "Sent again. Check your spam folder too."
        JoinNotice.Offline -> "No connection. Nothing is lost, try again."
        JoinNotice.Unknown -> "That didn’t work. Nothing is lost, try again."
    }
}
