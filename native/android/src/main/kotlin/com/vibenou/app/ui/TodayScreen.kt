package com.vibenou.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.vibenou.core.people.Interest
import com.vibenou.core.people.Moment
import com.vibenou.core.people.Person
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.Picture
import com.vibenou.core.people.PromptId
import com.vibenou.core.people.TodayState
import com.vibenou.core.people.sharedInterests
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TodayScreen(
    state: TodayState,
    pager: PagerState,
    writtenTo: Set<String>,
    onWrite: (Person, PromptId?) -> Unit,
    onOpenChat: (Person) -> Unit,
    onMore: (Person) -> Unit,
    onHideMine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val copy = LocalCopy.current
    val still = LocalLook.current.reducedMotion
    val scope = rememberCoroutineScope()
    val go: (Int) -> Unit = { page ->
        scope.launch {
            if (still) pager.scrollToPage(page) else pager.animateScrollToPage(page, animationSpec = tween(320, easing = FastOutSlowInEasing))
        }
    }
    Column(modifier.fillMaxSize().background(Tone.Page)) {
        val person = state.people.getOrNull(pager.currentPage)
        Top(person, pager.currentPage, state.people.size, onMore) { go(pager.currentPage - 1) }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            val shown = state.people.getOrNull(page)
            if (shown != null) {
                val answer: ((PromptId) -> Unit)? = if (shown.id in writtenTo) null else { prompt -> onWrite(shown, prompt) }
                Profile(shown, state.myInterests, state.myPhoto, answer, onHideMine)
            } else {
                DayDone(state, writtenTo, onOpen = go)
            }
        }
        if (person != null) {
            Rule()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SecondAction(copy.pass, Modifier.weight(0.36f).fillMaxHeight()) { go(pager.currentPage + 1) }
                if (person.id in writtenTo) {
                    MainAction(copy.openChat, Modifier.weight(0.64f).fillMaxHeight(), glyph = Glyph.Chat) { onOpenChat(person) }
                } else {
                    MainAction(
                        copy.writeTo(person.name),
                        Modifier.weight(0.64f).fillMaxHeight(),
                        glyph = Glyph.Chat,
                        label = "${copy.write} ${person.name}",
                    ) { onWrite(person, null) }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(person: Person, mine: Set<Interest>, myPhoto: PhotoChoice, onMore: () -> Unit, onBack: () -> Unit) {
    val copy = LocalCopy.current
    Column(Modifier.fillMaxSize().background(Tone.Page).padding(bottom = LocalEdges.current.bottom)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = LocalEdges.current.top).heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconAction(Glyph.Back, copy.back, onClick = onBack)
            Words(person.name, Type.control(18, cap = 1.4f), modifier = Modifier.weight(1f), maxLines = 1)
            IconAction(Glyph.More, copy.more, onClick = onMore)
        }
        Profile(person, mine, myPhoto, onAnswer = null, onHideMine = onBack)
    }
}

@Composable
private fun Top(person: Person?, page: Int, total: Int, onMore: (Person) -> Unit, onBack: () -> Unit) {
    val copy = LocalCopy.current
    Row(
        Modifier.fillMaxWidth().padding(start = if (page > 0) 6.dp else 20.dp, end = 6.dp, top = LocalEdges.current.top).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (page > 0) IconAction(Glyph.Back, copy.back, onClick = onBack)
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            if (person != null) {
                Words(copy.position(page + 1, total), Type.control(16, cap = 1.4f), maxLines = 1)
                if (person.isSample) Words(copy.sample, Type.control(13, cap = 1.5f), Tone.Quiet, maxLines = 1)
            } else {
                Words(copy.today, Type.control(16, cap = 1.4f))
            }
        }
        if (person != null) IconAction(Glyph.More, copy.more) { onMore(person) }
    }
}

@Composable
fun Profile(
    person: Person,
    mine: Set<Interest>,
    myPhoto: PhotoChoice,
    onAnswer: ((PromptId) -> Unit)?,
    onHideMine: () -> Unit,
    scrolled: Int = 0,
) {
    val copy = LocalCopy.current
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val both = sharedInterests(mine, person.interests)
        val words = (if (both.isEmpty()) 206.dp else 236.dp) * scale
        val room: Dp = (maxHeight - words).coerceIn(184.dp, maxWidth / 0.94f)
        val plain = minOf(room, maxWidth / 1.5f)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(scrolled))) {
            if (person.picture.isVisible) {
                Portrait(person.picture, copy.photoOf(person.name), Modifier.fillMaxWidth().height(room))
            } else {
                NoPhoto(person, plain, myPhoto, onHideMine)
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp)) {
                Words(copy.age(person.name, person.age), Type.title(), modifier = Modifier.semantics { heading() })
                Fact(Glyph.Place, copy.place(person.from, person.livesIn), Modifier.padding(top = 8.dp))
                if (both.isNotEmpty()) Fact(Glyph.Heart, copy.bothLike(both), Modifier.padding(top = 6.dp))
                person.moments.forEach { moment ->
                    when (moment) {
                        is Moment.Words -> Said(moment, onAnswer?.let { answer -> { answer(moment.prompt) } })
                        is Moment.Picture -> Photo(
                            moment.photo, copy.photoOf(person.name),
                            Modifier.padding(top = 14.dp).fillMaxWidth().height(250.dp).clip(RoundedCornerShape(14.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoPhoto(person: Person, least: Dp, mine: PhotoChoice, onHideMine: () -> Unit) {
    val copy = LocalCopy.current
    val hidden = person.picture == Picture.Hidden
    Column(
        Modifier.fillMaxWidth().background(Tone.Soft).heightIn(min = least).padding(horizontal = 32.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(if (hidden) Glyph.Lock else Glyph.Person, size = 28.dp)
        Words(if (hidden) copy.hides(person.name) else copy.noPhoto, Type.body(19, strong = true).copy(textAlign = TextAlign.Center), modifier = Modifier.padding(top = 10.dp))
        if (hidden) Words(copy.showsLater, Type.body(16).copy(textAlign = TextAlign.Center), Tone.Quiet, Modifier.padding(top = 4.dp))
        if (hidden && mine == PhotoChoice.Shown) LinkAction(copy.hideMineToo, onClick = onHideMine)
    }
}

@Composable
private fun Fact(glyph: Glyph, text: String, modifier: Modifier) {
    Row(modifier) {
        Icon(glyph, Modifier.padding(top = 2.dp), Tone.Quiet, 20.dp)
        Spacer(Modifier.width(8.dp))
        Words(text, Type.body(17))
    }
}

@Composable
private fun Said(moment: Moment.Words, onAnswer: (() -> Unit)?) {
    val copy = LocalCopy.current
    Rule(Modifier.padding(top = 16.dp))
    Words(copy.prompt(moment.prompt), Type.body(15, strong = true), Tone.Quiet, Modifier.padding(top = 14.dp))
    Words(moment.answer, Type.said(), modifier = Modifier.padding(top = 4.dp))
    if (onAnswer != null) Row(
        Modifier.press(onClick = onAnswer).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Glyph.Chat, size = 19.dp)
        Spacer(Modifier.width(8.dp))
        Words(copy.answer, Type.body(16, strong = true).copy(textDecoration = TextDecoration.Underline))
    }
}

@Composable
fun DayDone(state: TodayState, writtenTo: Set<String>, onOpen: (Int) -> Unit) {
    val copy = LocalCopy.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Words(copy.dayDone, Type.title(30), modifier = Modifier.padding(top = 12.dp).semantics { heading() })
        Words(copy.dayDoneNote, Type.body(17), Tone.Quiet, Modifier.padding(top = 8.dp, bottom = 14.dp))
        state.people.forEachIndexed { index, person ->
            Rule()
            Row(
                Modifier.fillMaxWidth().press { onOpen(index) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Face(person, 56.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Words(copy.age(person.name, person.age), Type.body(17, strong = true))
                    val wrote = person.id in writtenTo
                    Words(if (wrote) "${copy.written} ${person.name}" else copy.passed, Type.body(16), if (wrote) Tone.Ink else Tone.Quiet)
                }
                if (person.id in writtenTo) Icon(Glyph.Chat, size = 20.dp)
            }
        }
        Rule()
        Spacer(Modifier.height(20.dp))
    }
}
