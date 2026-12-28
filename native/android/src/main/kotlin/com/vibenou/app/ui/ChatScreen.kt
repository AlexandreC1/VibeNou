package com.vibenou.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibenou.core.chat.Line
import com.vibenou.core.chat.LineState
import com.vibenou.core.chat.OpenChat
import com.vibenou.core.chat.Turn
import com.vibenou.core.chat.clockOf
import com.vibenou.core.people.Person
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.Picture

@Composable
fun ChatScreen(
    chat: OpenChat,
    myPhoto: PhotoChoice,
    iHavePhoto: Boolean,
    onDraft: (String) -> Unit,
    onSend: () -> Unit,
    onOlder: () -> Unit,
    onShowPhoto: (Boolean) -> Unit,
    onProfile: () -> Unit,
    onMore: () -> Unit,
    onBack: () -> Unit,
) {
    val copy = LocalCopy.current
    val edges = LocalEdges.current
    val person = chat.person
    Bars(lightTop = person.picture.isVisible)
    Column(Modifier.fillMaxSize().background(Tone.Page).padding(bottom = maxOf(edges.bottom, edges.keyboard))) {
        ChatTop(person, small = edges.keyboard > 0.dp || largeText(), onProfile, onMore, onBack)
        if (chat.turn != Turn.Gone && iHavePhoto && myPhoto == PhotoChoice.Hidden && chat.photoShown != null) {
            PhotoLine(chat, onShowPhoto)
        }
        Lines(chat, onOlder, Modifier.weight(1f))
        when (chat.turn) {
            Turn.Mine -> Compose(chat, onDraft, onSend)
            Turn.Theirs -> Closing(if (person.isSample) copy.sentSample else copy.writeAgain(person.name))
            Turn.Gone -> Closing(copy.gone)
        }
    }
}

@Composable
private fun ChatTop(person: Person, small: Boolean, onProfile: () -> Unit, onMore: () -> Unit, onBack: () -> Unit) {
    val copy = LocalCopy.current
    val top = LocalEdges.current.top
    val seen = person.picture.isVisible
    val shade = Tone.Shade
    val name: @Composable (Modifier) -> Unit = { place ->
        Column(place.press(onClick = onProfile).heightIn(min = 48.dp).semantics { contentDescription = copy.seeProfile }, verticalArrangement = Arrangement.Center) {
            if (small) Words(person.name, Type.control(19, cap = 1.4f), modifier = Modifier.semantics { heading() }, maxLines = 1)
            else BasicText(person.name, Modifier.semantics { heading() }, Type.pen(36, line = 1.55f).copy(color = Tone.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (person.isSample) Words(copy.sample, Type.control(13, cap = 1.5f), maxLines = 1)
        }
    }
    val body: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().height(top + if (small) 66.dp else 142.dp).background(if (seen) shade else Tone.Kraft)) {
            if (seen) {
                Portrait(person.picture, null, Modifier.fillMaxSize())
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0f to shade.copy(alpha = 0.62f), 0.36f to shade.copy(alpha = 0.58f), 0.7f to shade.copy(alpha = 0.62f), 1f to shade.copy(alpha = 0.86f)),
                    ),
                )
            } else if (person.picture == Picture.Hidden && !small) {
                Envelope(Modifier.fillMaxSize(), Glyph.Lock, 40.dp, 0.62f)
            }
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = top + 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(Glyph.Back, copy.back, onClick = onBack)
                if (small) name(Modifier.weight(1f).padding(start = 6.dp)) else Spacer(Modifier.weight(1f))
                IconAction(Glyph.More, copy.more, onClick = onMore)
            }
            if (!small) name(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 10.dp))
        }
    }
    if (seen) Night(body) else body()
}

@Composable
private fun PhotoLine(chat: OpenChat, onShowPhoto: (Boolean) -> Unit) {
    val copy = LocalCopy.current
    val shown = chat.photoShown == true
    val large = largeText()
    val change = if (shown) copy.hideIt else copy.showIt
    Column(Modifier.fillMaxWidth().background(Tone.Soft).padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (shown) Glyph.Person else Glyph.Lock, size = 18.dp)
            Spacer(Modifier.width(10.dp))
            Words(
                if (shown) copy.shownTo(chat.person.name) else copy.hiddenFrom(chat.person.name),
                Type.body(15), modifier = Modifier.weight(1f).padding(vertical = 6.dp),
            )
            if (!large) {
                Spacer(Modifier.width(12.dp))
                LinkAction(change, enabled = !chat.photoBusy) { onShowPhoto(!shown) }
            }
        }
        if (large) LinkAction(change, enabled = !chat.photoBusy) { onShowPhoto(!shown) }
        if (chat.photoFailed) {
            Trouble(copy.photoChangeFailed, Modifier.padding(bottom = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Composable
private fun Lines(chat: OpenChat, onOlder: () -> Unit, modifier: Modifier) {
    val copy = LocalCopy.current
    val list = rememberLazyListState()
    val lines = chat.lines.asReversed()
    LaunchedEffect(lines.firstOrNull()?.id) { if (lines.isNotEmpty()) list.scrollToItem(0) }
    LazyColumn(
        modifier.fillMaxWidth(), list,
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    ) {
        if (chat.offline) {
            item(key = "offline") {
                Words(copy.offlineNow, Type.body(15), Tone.Quiet, Modifier.fillMaxWidth().padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        itemsIndexed(lines, key = { _, line -> line.id }) { index, line ->
            Bubble(line, newer = lines.getOrNull(index - 1), older = lines.getOrNull(index + 1))
        }
        if (chat.hasOlder) {
            item(key = "older") { LinkAction(copy.older, onClick = onOlder) }
        }
        if (lines.isEmpty() && !chat.loading) {
            item(key = "empty") { Words(copy.firstHint(chat.person.name), Type.body(16), Tone.Quiet) }
        }
    }
}

@Composable
private fun Bubble(line: Line, newer: Line?, older: Line?) {
    val copy = LocalCopy.current
    val offset = LocalLook.current.offset
    val day = clockOf(line.at, offset(line.at)).day
    val newDay = older == null || clockOf(older.at, offset(older.at)).day != day
    val lastOfGroup = newer == null || newer.mine != line.mine || newer.at - line.at > 5 * 60_000 || newer.state != line.state
    Column(Modifier.fillMaxWidth().padding(top = if (older?.mine == line.mine && !newDay) 4.dp else 12.dp)) {
        if (newDay) {
            Words(
                dayName(line.at), Type.control(14, cap = 1.5f).copy(textAlign = TextAlign.Center), Tone.Quiet,
                Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
            )
        }
        Column(
            Modifier.align(if (line.mine) Alignment.End else Alignment.Start),
            horizontalAlignment = if (line.mine) Alignment.End else Alignment.Start,
        ) {
            val waiting = line.state != LineState.Sent
            val shape = RoundedCornerShape(
                topStart = 22.dp, topEnd = 22.dp,
                bottomStart = if (line.mine) 22.dp else 4.dp, bottomEnd = if (line.mine) 4.dp else 22.dp,
            )
            val ink = if (line.mine && !waiting) Color.White else Tone.Ink
            val about = line.about
            if (about != null && handles(line.text)) {
                Words(copy.prompt(about), Type.body(15, strong = true), Tone.Quiet, Modifier.align(Alignment.Start))
                SelectionContainer { Hand(line.text, size = 23) }
            } else {
                Column(
                    Modifier.widthIn(max = 296.dp)
                        .background(if (waiting) Tone.Page else if (line.mine) Tone.Ink else Tone.Soft, shape)
                        .then(if (waiting) Modifier.border(1.5.dp, Tone.Edge, shape) else Modifier)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                ) {
                    about?.let {
                        Words(copy.prompt(it), Type.body(14, strong = true), if (ink == Color.White) Tone.Kraft else Tone.Quiet, Modifier.padding(bottom = 3.dp))
                    }
                    SelectionContainer { Words(line.text, Type.body(17), ink) }
                }
            }
            val under = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)
            when {
                line.state == LineState.Refused -> Words(copy.refusedLine, Type.body(14, strong = true), Tone.Alert, under)
                line.state == LineState.Waiting && lastOfGroup -> Words(copy.waitingLine, Type.body(14), Tone.Quiet, under)
                lastOfGroup -> Words(hourName(line.at), Type.body(13), Tone.Quiet, under)
            }
        }
    }
}

@Composable
private fun Compose(chat: OpenChat, onDraft: (String) -> Unit, onSend: () -> Unit) {
    val copy = LocalCopy.current
    val ready = chat.draft.isNotBlank()
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
        BasicTextField(
            value = chat.draft,
            onValueChange = onDraft,
            textStyle = Type.body(17).copy(color = Tone.Ink),
            cursorBrush = SolidColor(Tone.Ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            maxLines = 5,
            modifier = Modifier.weight(1f).semantics { contentDescription = copy.message },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().border(1.5.dp, Tone.Edge, RoundedCornerShape(26.dp))
                        .heightIn(min = 52.dp).padding(horizontal = 18.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (chat.draft.isEmpty()) Words(copy.message, Type.body(17), Tone.Quiet, maxLines = 1)
                    inner()
                }
            },
        )
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.press(ready, onSend).size(52.dp).background(if (ready) Tone.Ink else Tone.Edge, CircleShape)
                .semantics { contentDescription = copy.send },
            contentAlignment = Alignment.Center,
        ) { Icon(Glyph.Send, tint = Color.White, size = 22.dp) }
    }
}

@Composable
private fun Closing(text: String) {
    Words(
        text, Type.body(16), Tone.Quiet,
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
fun dayName(at: Long): String {
    val copy = LocalCopy.current
    val look = LocalLook.current
    val then = clockOf(at, look.offset(at))
    val now = look.now()
    return when (clockOf(now, look.offset(now)).day - then.day) {
        0L -> copy.today
        1L -> copy.yesterday
        else -> copy.date(then.dayOfMonth, then.month)
    }
}

@Composable
fun hourName(at: Long): String {
    val look = LocalLook.current
    val clock = clockOf(at, look.offset(at))
    val minute = clock.minute.toString().padStart(2, '0')
    if (look.wholeDay) return "${clock.hour.toString().padStart(2, '0')}:$minute"
    return "${(clock.hour + 11) % 12 + 1}:$minute ${if (clock.hour < 12) "AM" else "PM"}"
}

@Composable
fun ChatRow(person: Person, last: String, at: Long, unread: Boolean, onOpen: () -> Unit) {
    val copy = LocalCopy.current
    val look = LocalLook.current
    val now = look.now()
    val today = clockOf(now, look.offset(now)).day == clockOf(at, look.offset(at)).day
    Row(Modifier.fillMaxWidth().press(onClick = onOpen).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Face(person, 68.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(person.name, Modifier.weight(1f), Type.pen(23, line = 1.5f).copy(color = Tone.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Words(if (today) hourName(at) else dayName(at), Type.control(14, cap = 1.5f), if (unread) Tone.Ink else Tone.Quiet, maxLines = 1)
            }
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Words(last, Type.body(16, strong = unread), if (unread) Tone.Ink else Tone.Quiet, Modifier.weight(1f), maxLines = 2)
                if (unread) {
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(10.dp).background(Tone.Ink, CircleShape).semantics { contentDescription = copy.unread })
                }
            }
            if (person.isSample) Words(copy.sample, Type.body(14), Tone.Quiet, Modifier.padding(top = 3.dp))
        }
    }
}
