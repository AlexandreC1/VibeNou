package com.vibenou.app.ui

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
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.TodayState
import com.vibenou.core.text.Language

enum class Tab(val glyph: Glyph) { Today(Glyph.People), Messages(Glyph.Chat), Me(Glyph.Person) }

@Composable
fun TabBar(current: Tab, onPick: (Tab) -> Unit) {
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
                    Icon(tab.glyph, tint = ink)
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
fun MessagesScreen(state: TodayState) {
    val copy = LocalCopy.current
    Page(copy.messages) {
        if (state.notes.isEmpty()) {
            Words(copy.noMessages, Type.body(19, strong = true), modifier = Modifier.padding(top = 20.dp))
            Words(copy.noMessagesNote, Type.body(17), Tone.Quiet, Modifier.padding(top = 6.dp))
        }
        state.notes.asReversed().forEach { note ->
            val person = state.people.firstOrNull { it.id == note.personId } ?: return@forEach
            Rule()
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                Face(person, 56.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Words(person.name, Type.body(17, strong = true))
                    Words(note.text, Type.body(17), modifier = Modifier.padding(top = 2.dp))
                    if (person.isSample) Words(copy.sentSample, Type.body(15), Tone.Quiet, Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

@Composable
fun MeScreen(
    photo: PhotoChoice,
    language: Language,
    signedInAs: String?,
    onPhoto: (PhotoChoice) -> Unit,
    onLanguage: () -> Unit,
    onAccount: () -> Unit,
) {
    val copy = LocalCopy.current
    Page(copy.myProfile) {
        Section(copy.whoSeesMe)
        Column(Modifier.selectableGroup()) {
            PhotoChoice.entries.forEach { choice ->
                ChoiceRow(copy.choice(choice), copy.choiceMeaning(choice), choice == photo) { onPhoto(choice) }
            }
        }
        Section(copy.language)
        Row(Modifier.fillMaxWidth().press(onClick = onLanguage).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Words(language.ownName, Type.body(17), modifier = Modifier.weight(1f))
            Icon(Glyph.Down)
        }
        Section(copy.account)
        Words(signedInAs ?: copy.noAccount, Type.body(17), Tone.Quiet, Modifier.padding(top = 6.dp, bottom = 14.dp))
        SecondAction(if (signedInAs == null) copy.signIn else copy.signOut, Modifier.fillMaxWidth(), onClick = onAccount)
    }
}

@Composable
private fun Section(title: String) {
    Rule(Modifier.padding(top = 10.dp))
    Words(title, Type.body(18, strong = true), modifier = Modifier.padding(top = 18.dp, bottom = 4.dp).semantics { heading() })
    Spacer(Modifier.height(2.dp))
}
