package com.vibenou.app.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vibenou.core.chat.AlertChoice
import com.vibenou.core.chat.ChatState
import com.vibenou.core.me.JoinStep
import com.vibenou.core.me.MeState
import com.vibenou.core.me.MyProfile
import com.vibenou.core.people.Person
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.safety.Blocked
import com.vibenou.core.text.Language

enum class Tab(val glyph: Glyph) { Today(Glyph.People), Messages(Glyph.Chat), Me(Glyph.Person) }

@Composable
fun TabBar(current: Tab, unread: Int = 0, onPick: (Tab) -> Unit) {
    val copy = LocalCopy.current
    Column(Modifier.background(Tone.Page)) {
        Rule()
        Row(Modifier.fillMaxWidth().selectableGroup().padding(top = 6.dp, bottom = LocalEdges.current.bottom + 6.dp)) {
            Tab.entries.forEach { tab ->
                val on = tab == current
                val ink = if (on) Tone.Ink else Tone.Quiet
                Column(
                    Modifier.weight(1f)
                        .selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { onPick(tab) }
                        .heightIn(min = 50.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val news = tab == Tab.Messages && unread > 0
                    Box(if (news) Modifier.semantics { contentDescription = copy.unreadChats(unread) } else Modifier) {
                        Icon(tab.glyph, tint = ink)
                        if (news) {
                            Box(
                                Modifier.align(Alignment.TopEnd).offset(6.dp, (-3).dp).size(12.dp)
                                    .background(Tone.Ink, CircleShape).border(2.dp, Tone.Page, CircleShape),
                            )
                        }
                    }
                    val name = when (tab) {
                        Tab.Today -> copy.today
                        Tab.Messages -> copy.messages
                        Tab.Me -> copy.myProfile
                    }
                    Words(name, Type.control(13).copy(fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold), ink, Modifier.padding(top = 3.dp), 1)
                }
            }
        }
    }
}

@Composable
private fun Page(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Tone.Page).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = LocalEdges.current.top + 14.dp, bottom = 24.dp),
    ) {
        Words(title, Type.title(), modifier = Modifier.padding(bottom = 12.dp).semantics { heading() })
        content()
    }
}

@Composable
fun MessagesScreen(state: ChatState, askAlerts: Boolean = false, onAllow: () -> Unit = {}, onLater: () -> Unit = {}, onOpen: (Person) -> Unit) {
    val copy = LocalCopy.current
    Page(copy.messages) {
        if (state.offline) Words(copy.offlineNow, Type.body(16), Tone.Quiet, Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
        if (state.waiting.isNotEmpty()) Words(copy.waiting(state.waiting.size), Type.body(16, strong = true), modifier = Modifier.padding(bottom = 12.dp))
        if (state.chats.isEmpty() && state.waiting.isEmpty() && !state.loading && !state.offline) {
            Words(copy.noMessages, Type.body(19, strong = true), modifier = Modifier.padding(top = 20.dp))
            Words(copy.noMessagesNote, Type.body(17), Tone.Quiet, Modifier.padding(top = 6.dp))
        }
        if (askAlerts && state.chats.isNotEmpty()) AskAlerts(onAllow, onLater)
        state.chats.forEach { (person, room) ->
            val last = if (room.lastMine) "${copy.you}: ${room.last}" else room.last
            ChatRow(person, last, room.lastAt, room.unread > 0) { onOpen(person) }
        }
    }
}

@Composable
fun MeScreen(
    me: MeState,
    photo: PhotoChoice,
    language: Language,
    onPart: (JoinStep) -> Unit,
    onMake: () -> Unit,
    onConfirm: () -> Unit,
    onPhoto: (PhotoChoice) -> Unit,
    onLanguage: () -> Unit,
    onReload: () -> Unit,
    onAccount: () -> Unit,
    blocked: List<Blocked> = emptyList(),
    unblockFailed: Boolean = false,
    onUnblock: (String) -> Unit = {},
    alerts: AlertChoice? = null,
    alertsAllowed: Boolean = true,
    onAlerts: () -> Unit = {},
    onAllow: () -> Unit = {},
    stepOn: Boolean? = null,
    onStep: () -> Unit = {},
    onErase: (() -> Unit)? = null,
) {
    val copy = LocalCopy.current
    val profile = me.profile
    Page(copy.myProfile) {
        if (me.email != null && me.unreachable) {
            Words(copy.loadFailed, Type.body(17), modifier = Modifier.padding(bottom = 10.dp))
            SecondAction(copy.tryAgain, Modifier.fillMaxWidth(), onClick = onReload)
        } else if (me.email != null && !me.loading) {
            if (profile == null) {
                Words(copy.noProfile, Type.body(17), modifier = Modifier.padding(bottom = 14.dp))
                MainAction(copy.makeProfile, Modifier.fillMaxWidth(), onClick = onMake)
            } else {
                Card(profile, me.photo, onPart)
            }
            if (me.unconfirmed) {
                Spacer(Modifier.height(10.dp))
                Words(copy.confirmFirstNote(me.email.orEmpty()), Type.body(16), modifier = Modifier.padding(bottom = 12.dp))
                MainAction(copy.confirmEmail, Modifier.fillMaxWidth(), onClick = onConfirm)
            }
            Spacer(Modifier.height(10.dp))
        }
        Section(copy.whoSeesMe)
        Column(Modifier.selectableGroup()) {
            PhotoChoice.entries.forEach { choice ->
                ChoiceRow(copy.choice(choice), copy.choiceMeaning(choice), choice == photo) { onPhoto(choice) }
            }
        }
        if (me.saveFailed) {
            Trouble(copy.saveFailed, Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (blocked.isNotEmpty()) {
            Section(copy.blockedPeople)
            blocked.forEach { one ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Words(one.name, Type.body(17), modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    LinkAction(copy.unblock) { onUnblock(one.id) }
                }
            }
            if (unblockFailed) Trouble(copy.unblockFailed, Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (alerts != null) {
            Section(copy.alerts)
            if (alertsAllowed) {
                PickRow(copy.alert(alerts), onAlerts)
            } else {
                Words(copy.alertsBlocked, Type.body(17), Tone.Quiet, Modifier.padding(top = 6.dp, bottom = 14.dp))
                SecondAction(copy.alertsAllow, Modifier.fillMaxWidth(), onClick = onAllow)
                Spacer(Modifier.height(8.dp))
            }
        }
        if (stepOn != null) {
            Section(copy.security)
            Row(Modifier.fillMaxWidth().press(onClick = onStep).heightIn(min = 56.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Words(copy.twoSteps, Type.body(17, strong = true))
                    Words(if (stepOn) copy.on else copy.off, Type.body(16), Tone.Quiet, Modifier.padding(top = 2.dp))
                }
                Spacer(Modifier.width(12.dp))
                Words(copy.change, Type.body(16, strong = true).copy(textDecoration = TextDecoration.Underline))
            }
        }
        Section(copy.language)
        PickRow(language.ownName, onLanguage)
        Section(copy.account)
        Words(me.email ?: copy.noAccount, Type.body(17), Tone.Quiet, Modifier.padding(top = 6.dp, bottom = 14.dp))
        SecondAction(if (me.email == null) copy.signIn else copy.signOut, Modifier.fillMaxWidth(), onClick = onAccount)
        if (onErase != null) LinkAction(copy.deleteAccount, Modifier.padding(top = 10.dp), onClick = onErase)
    }
}

@Composable
private fun PickRow(text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().press(onClick = onClick).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Words(text, Type.body(17), modifier = Modifier.weight(1f))
        Icon(Glyph.Down)
    }
}

@Composable
private fun Card(profile: MyProfile, photo: ByteArray?, onPart: (JoinStep) -> Unit) {
    val copy = LocalCopy.current
    Row(Modifier.padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        MyPicture(photo, Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Words(copy.age(profile.name, profile.age ?: 0), Type.title(24))
            val place = if (profile.from.isBlank()) profile.livesIn else copy.place(profile.from, profile.livesIn)
            Words(place, Type.body(16), Tone.Quiet, Modifier.padding(top = 2.dp))
        }
    }
    val parts = listOf(JoinStep.Photo, JoinStep.About, JoinStep.Words, JoinStep.Interests, JoinStep.Seeking)
    parts.forEach { part ->
        Rule()
        Row(
            Modifier.fillMaxWidth().press { onPart(part) }.heightIn(min = 56.dp).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Words(copy.part(part), Type.body(17, strong = true))
                val summary = when (part) {
                    JoinStep.Words -> profile.words.values.firstOrNull()
                    JoinStep.Interests -> profile.interests.joinToString(", ") { copy.interest(it) }.ifEmpty { null }
                    JoinStep.Seeking -> profile.seeking?.let { copy.seeking(it) }
                    else -> null
                }
                if (summary != null) Words(summary, Type.body(16), Tone.Quiet, Modifier.padding(top = 2.dp), maxLines = 2)
            }
            Spacer(Modifier.width(12.dp))
            Words(copy.change, Type.body(16, strong = true).copy(textDecoration = TextDecoration.Underline))
        }
    }
}

@Composable
fun MyPicture(photo: ByteArray?, modifier: Modifier) {
    val copy = LocalCopy.current
    val picture = decoded(photo)
    if (picture != null) {
        Image(picture, copy.myPhoto, modifier, BiasAlignment(0f, -0.4f), ContentScale.Crop)
    } else {
        Box(modifier.background(Tone.Soft), contentAlignment = Alignment.Center) {
            Icon(Glyph.Person, tint = Tone.Quiet, size = 34.dp)
        }
    }
}

@Composable
private fun Section(title: String) {
    Rule(Modifier.padding(top = 10.dp))
    Words(title, Type.body(18, strong = true), modifier = Modifier.padding(top = 18.dp, bottom = 4.dp).semantics { heading() })
    Spacer(Modifier.height(2.dp))
}
