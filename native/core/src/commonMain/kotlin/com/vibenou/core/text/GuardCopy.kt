package com.vibenou.core.text

import com.vibenou.core.auth.ProofNotice
import com.vibenou.core.auth.ResetNotice
import com.vibenou.core.chat.AlertChoice

interface GuardCopy {
    val resetTitle: String
    val newPassword: String
    val changePassword: String
    fun resetNote(email: String): String
    fun reset(notice: ResetNotice): String
    val security: String
    val twoSteps: String
    val on: String
    val off: String
    val stepExplain: String
    val stepNeeds: String
    val passwordAgain: String
    val start: String
    val stepKeyTitle: String
    val stepKeyNote: String
    val openCodeApp: String
    val noCodeApp: String
    val yourKey: String
    val copyIt: String
    val copied: String
    val codeLabel: String
    val turnOn: String
    val spareTitle: String
    val spareNote: String
    val spareKept: String
    val turnOffTitle: String
    val turnOffNote: String
    val turnOff: String
    val codeTitle: String
    val codeNote: String
    val codeLost: String
    val deleteAccount: String
    val deleteTitle: String
    val deleteGoes: String
    val deleteGoesList: List<String>
    val deleteStays: String
    val deleteStaysList: List<String>
    val deleteOnPhoneStays: String
    val deleteForever: String
    val deleting: String
    val erased: String
    val alerts: String
    val alertsBlocked: String
    val alertsAllow: String
    val alertsLater: String
    val alertsAsk: String
    val alertsAskNote: String
    val alertsPhoneNote: String
    val newMessage: String
    fun newMessageFrom(name: String): String
    fun alert(choice: AlertChoice): String
    fun alertMeaning(choice: AlertChoice): String
    fun proof(notice: ProofNotice): String
}

internal object KreyolGuard : GuardCopy {
    override val resetTitle = "Chwazi yon nouvo modpas"
    override val newPassword = "Nouvo modpas"
    override val changePassword = "Chanje modpas la"
    override fun resetNote(email: String) = "Si gen yon kont ak $email, nou voye yon kòd ladan l. Tape kòd la, epi chwazi yon nouvo modpas."
    override fun reset(notice: ResetNotice) = when (notice) {
        ResetNotice.NeedCode -> "Mete 6 chif ki nan imèl la."
        ResetNotice.WrongCode -> "Kòd la pa bon, oswa li fini. Tcheke l, oswa mande yon lòt."
        ResetNotice.NeedPassword -> "Modpas la dwe gen omwen 8 lèt oswa chif."
        ResetNotice.SentAgain -> "Nou voye yon lòt kòd. Gade nan spam tou."
        ResetNotice.TooManyTries -> "Twòp esè. Tann yon ti moman, epi eseye ankò."
        ResetNotice.Offline -> "Pa gen koneksyon. Anyen pa chanje."
        ResetNotice.Unknown -> "Sa pa mache. Eseye ankò."
    }
    override val security = "Sekirite"
    override val twoSteps = "Koneksyon an de etap"
    override val on = "Li limen"
    override val off = "Li etenn"
    override val stepExplain = "Chak fwa ou konekte, n ap mande modpas ou ak yon kòd ki chanje chak 30 segond. Konsa, moun ki gen modpas ou pa ka antre."
    override val stepNeeds = "Ou bezwen yon app ki bay kòd, tankou Google Authenticator."
    override val passwordAgain = "Mete modpas ou ankò"
    override val start = "Kòmanse"
    override val stepKeyTitle = "Mete VibeNou nan app kòd ou a"
    override val stepKeyNote = "Louvri app la ak bouton an, oswa kopye kle a ladan l. Apre sa, ekri kòd 6 chif li ba ou a."
    override val openCodeApp = "Louvri app kòd la"
    override val noCodeApp = "Nou pa jwenn okenn app kòd sou telefòn sa a. Enstale youn, oswa kopye kle a."
    override val yourKey = "Kle ou"
    override val copyIt = "Kopye"
    override val copied = "Li kopye"
    override val codeLabel = "Kòd la"
    override val turnOn = "Limen l"
    override val spareTitle = "Sere kòd sekou sa yo"
    override val spareNote = "Si ou pèdi telefòn ou, se yo k ap fè w antre. Chak kòd mache yon sèl fwa. Ekri yo sou papye, nou p ap ka montre w yo ankò."
    override val spareKept = "Mwen sere yo"
    override val turnOffTitle = "Etenn koneksyon an de etap?"
    override val turnOffNote = "Apre sa, modpas ou ap sifi pou antre."
    override val turnOff = "Etenn li"
    override val codeTitle = "Mete kòd ou a"
    override val codeNote = "Louvri app kòd ou a, epi ekri 6 chif li montre pou VibeNou."
    override val codeLost = "Ou pèdi telefòn ou? Mete youn nan kòd sekou ou yo."
    override val deleteAccount = "Efase kont mwen"
    override val deleteTitle = "Efase kont ou?"
    override val deleteGoes = "Sa k ap disparèt"
    override val deleteGoesList = listOf(
        "Pwofil ou ak foto ou",
        "Tout mesaj ou yo, sou telefòn moun ou te ekri yo tou",
        "Imèl ou ak modpas ou",
    )
    override val deleteStays = "Sa k ap rete"
    override val deleteStaysList = listOf(
        "Mesaj ou yo disparèt touswit pou tout moun. Nou kenbe yon kopi fèmen pandan 30 jou, pou si yon moun siyale w, epi nou efase l nèt.",
        "Rapò ou te fè sou yon moun, ak mesaj ki ladan l.",
        "Si yon moun te siyale w: rapò a, non ou ak imèl ou. Nou kenbe yo pou pwoteje lòt moun.",
    )
    override val deleteOnPhoneStays = "Vèsyon tès: kont sa a sou telefòn sa a sèlman, kidonk anyen p ap rete."
    override val deleteForever = "Sa pa ka defèt."
    override val deleting = "N ap efase l…"
    override val erased = "Kont ou efase."
    override val alerts = "Notifikasyon"
    override val alertsBlocked = "VibeNou pa gen dwa avize w sou telefòn sa a."
    override val alertsAllow = "Pèmèt notifikasyon"
    override val alertsLater = "Pa kounye a"
    override val alertsAsk = "Vle konnen lè yo ekri w?"
    override val alertsAskNote = "N ap di sèlman ke ou gen yon mesaj. Ni non moun nan, ni sa l ekri p ap parèt."
    override val alertsPhoneNote = "Android toujou montre non app la, VibeNou."
    override val newMessage = "Ou gen yon nouvo mesaj"
    override fun newMessageFrom(name: String) = "$name ekri w"
    override fun alert(choice: AlertChoice) = when (choice) {
        AlertChoice.Quiet -> "Diskrè"
        AlertChoice.Name -> "Ak non moun nan"
        AlertChoice.Full -> "Ak non an ak mesaj la"
        AlertChoice.Off -> "Pa avize m"
    }
    override fun alertMeaning(choice: AlertChoice) = when (choice) {
        AlertChoice.Quiet -> "“$newMessage.” Anyen ankò."
        AlertChoice.Name -> "Moun ki bò kote w ka wè non an sou ekran an."
        AlertChoice.Full -> "Moun ki bò kote w ka li mesaj la sou ekran an."
        AlertChoice.Off -> "W ap wè mesaj yo lè ou louvri VibeNou."
    }
    override fun proof(notice: ProofNotice) = when (notice) {
        ProofNotice.WrongPassword -> "Modpas la pa bon."
        is ProofNotice.WrongCode -> when (val left = notice.left) {
            null -> "Kòd la pa bon. Tcheke l, epi eseye ankò."
            else -> "Kòd la pa bon. Ou rete $left esè."
        }
        is ProofNotice.Wait -> "Twòp esè. Tann ${notice.minutes} minit, epi eseye ankò."
        ProofNotice.Offline -> "Pa gen koneksyon. Anyen pa chanje."
        ProofNotice.Failed -> "Sa pa mache. Eseye ankò."
        ProofNotice.Unsure -> "Koneksyon an koupe. Nou poko konnen si kont lan efase. Peze ankò."
        ProofNotice.SignedOut -> "Ou pa konekte ankò sou telefòn sa a. Antre ankò."
    }
}

internal object FrenchGuard : GuardCopy {
    override val resetTitle = "Choisir un nouveau mot de passe"
    override val newPassword = "Nouveau mot de passe"
    override val changePassword = "Changer le mot de passe"
    override fun resetNote(email: String) = "Si un compte existe avec $email, nous y avons envoyé un code. Tapez-le, puis choisissez un nouveau mot de passe."
    override fun reset(notice: ResetNotice) = when (notice) {
        ResetNotice.NeedCode -> "Entrez les 6 chiffres reçus par e-mail."
        ResetNotice.WrongCode -> "Ce code est faux ou n’est plus valable. Vérifiez-le ou demandez-en un autre."
        ResetNotice.NeedPassword -> "Le mot de passe doit avoir au moins 8 caractères."
        ResetNotice.SentAgain -> "Un autre code est parti. Regardez aussi dans les spams."
        ResetNotice.TooManyTries -> "Trop d’essais. Attendez un peu, puis réessayez."
        ResetNotice.Offline -> "Pas de connexion. Rien n’a changé."
        ResetNotice.Unknown -> "Ça n’a pas marché. Réessayez."
    }
    override val security = "Sécurité"
    override val twoSteps = "Connexion en deux étapes"
    override val on = "Activée"
    override val off = "Désactivée"
    override val stepExplain = "À chaque connexion, nous demanderons votre mot de passe et un code qui change toutes les 30 secondes. Votre mot de passe seul ne suffira plus pour entrer."
    override val stepNeeds = "Il vous faut une application de codes, comme Google Authenticator."
    override val passwordAgain = "Entrez de nouveau votre mot de passe"
    override val start = "Commencer"
    override val stepKeyTitle = "Ajoutez VibeNou à votre application de codes"
    override val stepKeyNote = "Ouvrez l’application avec le bouton, ou copiez-y la clé. Entrez ensuite le code à 6 chiffres qu’elle donne."
    override val openCodeApp = "Ouvrir l’application"
    override val noCodeApp = "Aucune application de codes sur ce téléphone. Installez-en une, ou copiez la clé."
    override val yourKey = "Votre clé"
    override val copyIt = "Copier"
    override val copied = "Copié"
    override val codeLabel = "Le code"
    override val turnOn = "Activer"
    override val spareTitle = "Gardez ces codes de secours"
    override val spareNote = "Ils vous feront entrer si vous perdez votre téléphone. Chaque code sert une seule fois. Écrivez-les sur papier, nous ne pourrons plus vous les montrer."
    override val spareKept = "Je les ai gardés"
    override val turnOffTitle = "Désactiver la connexion en deux étapes ?"
    override val turnOffNote = "Votre mot de passe suffira ensuite pour entrer."
    override val turnOff = "Désactiver"
    override val codeTitle = "Entrez votre code"
    override val codeNote = "Ouvrez votre application de codes et entrez les 6 chiffres affichés pour VibeNou."
    override val codeLost = "Téléphone perdu ? Entrez un de vos codes de secours."
    override val deleteAccount = "Supprimer mon compte"
    override val deleteTitle = "Supprimer votre compte ?"
    override val deleteGoes = "Ce qui disparaît"
    override val deleteGoesList = listOf(
        "Votre profil et votre photo",
        "Tous vos messages, aussi chez les personnes à qui vous avez écrit",
        "Votre e-mail et votre mot de passe",
    )
    override val deleteStays = "Ce qui reste"
    override val deleteStaysList = listOf(
        "Vos messages disparaissent tout de suite pour tout le monde. Nous en gardons une copie fermée pendant 30 jours, au cas où quelqu’un vous signale, puis elle est effacée.",
        "Les signalements que vous avez faits, avec les messages joints.",
        "Si quelqu’un vous a signalé : le signalement, votre nom et votre e-mail. Nous les gardons pour protéger les autres.",
    )
    override val deleteOnPhoneStays = "Version de test : ce compte n’existe que sur ce téléphone, donc rien ne reste."
    override val deleteForever = "C’est définitif."
    override val deleting = "Suppression…"
    override val erased = "Votre compte est supprimé."
    override val alerts = "Notifications"
    override val alertsBlocked = "VibeNou n’a pas le droit de vous prévenir sur ce téléphone."
    override val alertsAllow = "Autoriser les notifications"
    override val alertsLater = "Pas maintenant"
    override val alertsAsk = "Être prévenu quand on vous écrit ?"
    override val alertsAskNote = "Nous dirons seulement que vous avez un message. Ni le nom ni le contenu n’apparaîtront."
    override val alertsPhoneNote = "Android affiche toujours le nom de l’application, VibeNou."
    override val newMessage = "Vous avez un nouveau message"
    override fun newMessageFrom(name: String) = "$name vous a écrit"
    override fun alert(choice: AlertChoice) = when (choice) {
        AlertChoice.Quiet -> "Discrètes"
        AlertChoice.Name -> "Avec le nom"
        AlertChoice.Full -> "Avec le nom et le message"
        AlertChoice.Off -> "Aucune"
    }
    override fun alertMeaning(choice: AlertChoice) = when (choice) {
        AlertChoice.Quiet -> "« $newMessage. » Rien d’autre."
        AlertChoice.Name -> "Les gens près de vous peuvent voir le nom à l’écran."
        AlertChoice.Full -> "Les gens près de vous peuvent lire le message à l’écran."
        AlertChoice.Off -> "Vous verrez vos messages en ouvrant VibeNou."
    }
    override fun proof(notice: ProofNotice) = when (notice) {
        ProofNotice.WrongPassword -> "Mot de passe incorrect."
        is ProofNotice.WrongCode -> when (val left = notice.left) {
            null -> "Code incorrect. Vérifiez-le et réessayez."
            1 -> "Code incorrect. Il reste 1 essai."
            else -> "Code incorrect. Il reste $left essais."
        }
        is ProofNotice.Wait -> "Trop d’essais. Attendez ${notice.minutes} minutes, puis réessayez."
        ProofNotice.Offline -> "Pas de connexion. Rien n’a changé."
        ProofNotice.Failed -> "Ça n’a pas marché. Réessayez."
        ProofNotice.Unsure -> "La connexion a coupé. Nous ne savons pas encore si le compte est supprimé. Appuyez encore."
        ProofNotice.SignedOut -> "Vous n’êtes plus connecté sur ce téléphone. Connectez-vous de nouveau."
    }
}

internal object EnglishGuard : GuardCopy {
    override val resetTitle = "Choose a new password"
    override val newPassword = "New password"
    override val changePassword = "Change password"
    override fun resetNote(email: String) = "If there is an account for $email, we sent a code there. Type it, then choose a new password."
    override fun reset(notice: ResetNotice) = when (notice) {
        ResetNotice.NeedCode -> "Enter the 6 digits from the email."
        ResetNotice.WrongCode -> "That code is wrong or has run out. Check it, or ask for another."
        ResetNotice.NeedPassword -> "The password needs at least 8 characters."
        ResetNotice.SentAgain -> "Another code is on its way. Check spam too."
        ResetNotice.TooManyTries -> "Too many tries. Wait a little, then try again."
        ResetNotice.Offline -> "No connection. Nothing has changed."
        ResetNotice.Unknown -> "That didn’t work. Try again."
    }
    override val security = "Security"
    override val twoSteps = "2-step sign-in"
    override val on = "On"
    override val off = "Off"
    override val stepExplain = "Each time you sign in, we’ll ask for your password and a code that changes every 30 seconds. Your password alone won’t be enough to get in."
    override val stepNeeds = "You need an app that gives codes, like Google Authenticator."
    override val passwordAgain = "Enter your password again"
    override val start = "Start"
    override val stepKeyTitle = "Add VibeNou to your code app"
    override val stepKeyNote = "Open the app with the button, or copy the key into it. Then enter the 6-digit code it gives you."
    override val openCodeApp = "Open the code app"
    override val noCodeApp = "We found no code app on this phone. Install one, or copy the key."
    override val yourKey = "Your key"
    override val copyIt = "Copy"
    override val copied = "Copied"
    override val codeLabel = "The code"
    override val turnOn = "Turn on"
    override val spareTitle = "Keep these spare codes"
    override val spareNote = "They’ll let you in if you lose your phone. Each one works once. Write them on paper, because we can’t show them again."
    override val spareKept = "I kept them"
    override val turnOffTitle = "Turn off 2-step sign-in?"
    override val turnOffNote = "After that, your password will be enough to get in."
    override val turnOff = "Turn off"
    override val codeTitle = "Enter your code"
    override val codeNote = "Open your code app and enter the 6 digits it shows for VibeNou."
    override val codeLost = "Lost your phone? Enter one of your spare codes."
    override val deleteAccount = "Delete my account"
    override val deleteTitle = "Delete your account?"
    override val deleteGoes = "What disappears"
    override val deleteGoesList = listOf(
        "Your profile and your photo",
        "All your messages, also for the people you wrote to",
        "Your email and your password",
    )
    override val deleteStays = "What stays"
    override val deleteStaysList = listOf(
        "Your messages disappear for everyone right away. We keep a locked copy for 30 days in case someone reports you, then erase it.",
        "Reports you made about someone, with the messages in them.",
        "If someone reported you: the report, your name and your email. We keep them to protect other people.",
    )
    override val deleteOnPhoneStays = "Test version: this account is only on this phone, so nothing stays."
    override val deleteForever = "This can’t be undone."
    override val deleting = "Deleting…"
    override val erased = "Your account is deleted."
    override val alerts = "Notifications"
    override val alertsBlocked = "VibeNou isn’t allowed to notify you on this phone."
    override val alertsAllow = "Allow notifications"
    override val alertsLater = "Not now"
    override val alertsAsk = "Want to know when someone writes?"
    override val alertsAskNote = "We’ll only say that you have a message. No name and no words will show."
    override val alertsPhoneNote = "Android always shows the app’s name, VibeNou."
    override val newMessage = "You have a new message"
    override fun newMessageFrom(name: String) = "$name wrote to you"
    override fun alert(choice: AlertChoice) = when (choice) {
        AlertChoice.Quiet -> "Discreet"
        AlertChoice.Name -> "With the name"
        AlertChoice.Full -> "With the name and message"
        AlertChoice.Off -> "None"
    }
    override fun alertMeaning(choice: AlertChoice) = when (choice) {
        AlertChoice.Quiet -> "“$newMessage.” Nothing else."
        AlertChoice.Name -> "People near you can see the name on your screen."
        AlertChoice.Full -> "People near you can read the message on your screen."
        AlertChoice.Off -> "You’ll see your messages when you open VibeNou."
    }
    override fun proof(notice: ProofNotice) = when (notice) {
        ProofNotice.WrongPassword -> "That password isn’t right."
        is ProofNotice.WrongCode -> when (val left = notice.left) {
            null -> "That code isn’t right. Check it and try again."
            1 -> "That code isn’t right. 1 try left."
            else -> "That code isn’t right. $left tries left."
        }
        is ProofNotice.Wait -> "Too many tries. Wait ${notice.minutes} minutes, then try again."
        ProofNotice.Offline -> "No connection. Nothing changed."
        ProofNotice.Failed -> "That didn’t work. Try again."
        ProofNotice.Unsure -> "The connection dropped. We don’t know yet if the account is deleted. Press again."
        ProofNotice.SignedOut -> "You are no longer signed in on this phone. Sign in again."
    }
}
