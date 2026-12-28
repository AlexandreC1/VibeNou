package com.vibenou.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextDecoration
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
            if (still) pager.scrollToPage(page) else pager.animateScrollToPage(page, animationSpec = tween(380, easing = FastOutSlowInEasing))
        }
    }
    val person = state.people.getOrNull(pager.currentPage)
    var past by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(Tone.Page)) {
        Box(Modifier.weight(1f)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val shown = state.people.getOrNull(page)
                val here = page == pager.currentPage
                if (shown != null) {
                    val answer: ((PromptId) -> Unit)? = if (shown.id in writtenTo) null else { prompt -> onWrite(shown, prompt) }
                    Profile(shown, state.myInterests, state.myPhoto, answer, onHideMine, active = here, onPast = { past = it })
                } else {
                    DayDone(state, writtenTo, onOpen = go)
                }
            }
            if (person != null) {
                val light = person.picture.isVisible && !past
                Bars(lightTop = light)
                PageTop(light, past) {
                    if (pager.currentPage > 0) IconAction(Glyph.Back, copy.back) { go(pager.currentPage - 1) } else Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                        Words(copy.position(pager.currentPage + 1, state.people.size), Type.control(16, cap = 1.4f), maxLines = 1)
                        if (person.isSample) Words(copy.sample, Type.control(13, cap = 1.5f), maxLines = 1)
                    }
                    IconAction(Glyph.More, copy.more) { onMore(person) }
                }
            } else {
                Night {
                    Box(Modifier.padding(start = 6.dp, top = LocalEdges.current.top + 4.dp)) {
                        IconAction(Glyph.Back, copy.back) { go(pager.currentPage - 1) }
                    }
                }
            }
        }
        if (person != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
fun PageTop(light: Boolean, solid: Boolean, content: @Composable RowScope.() -> Unit) {
    val row: @Composable () -> Unit = {
        Column(if (solid) Modifier.background(Tone.Page) else Modifier) {
            Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = LocalEdges.current.top).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
            if (solid) Rule()
        }
    }
    if (light) Night(row) else row()
}

@Composable
fun ProfileScreen(person: Person, mine: Set<Interest>, myPhoto: PhotoChoice, onMore: () -> Unit, onBack: () -> Unit) {
    val copy = LocalCopy.current
    var past by remember { mutableStateOf(false) }
    val light = person.picture.isVisible && !past
    Bars(lightTop = light)
    Box(Modifier.fillMaxSize().background(Tone.Page).padding(bottom = LocalEdges.current.bottom)) {
        Profile(person, mine, myPhoto, onAnswer = null, onHideMine = onBack, onPast = { past = it })
        PageTop(light, past) {
            IconAction(Glyph.Back, copy.back, onClick = onBack)
            Words(if (past) person.name else "", Type.control(18, cap = 1.4f), modifier = Modifier.weight(1f), maxLines = 1)
            IconAction(Glyph.More, copy.more, onClick = onMore)
        }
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
    active: Boolean = true,
    onPast: (Boolean) -> Unit = {},
) {
    val copy = LocalCopy.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val both = sharedInterests(mine, person.interests)
        val large = largeText()
        val words = if (large) 330.dp else 188.dp
        val least = if (person.picture.isVisible) 200.dp else if (large) 310.dp else 260.dp
        val height = (maxHeight - words).coerceIn(least, maxWidth * 1.5f)
        val scroll = rememberScrollState(scrolled)
        val edge = with(LocalDensity.current) { (height - LocalEdges.current.top - 56.dp).toPx() }
        val past by remember(edge) { derivedStateOf { scroll.value > edge } }
        LaunchedEffect(past, active) { if (active) onPast(past) }
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Cover(person.picture, copy.photoOf(person.name), height) {
                Signature(person.name, person.age)
                Words(copy.place(person.from, person.livesIn), Type.body(18, strong = true))
                if (both.isNotEmpty()) Words(copy.bothLike(both), Type.body(17), modifier = Modifier.padding(top = 1.dp))
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp)) {
                if (!person.picture.isVisible) NoPhoto(person, myPhoto, onHideMine)
                var first = true
                person.moments.forEach { moment ->
                    when (moment) {
                        is Moment.Words -> {
                            val writing = if (first) rememberWriting(person.id, moment.answer.length, active) else 1f
                            Said(moment, writing, onAnswer?.let { answer -> { answer(moment.prompt) } })
                            first = false
                        }
                        is Moment.Picture -> Photo(
                            moment.photo, copy.photoOf(person.name),
                            Modifier.padding(top = 6.dp, bottom = 20.dp).fillMaxWidth().height(280.dp).clip(RoundedCornerShape(6.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoPhoto(person: Person, mine: PhotoChoice, onHideMine: () -> Unit) {
    val copy = LocalCopy.current
    val hidden = person.picture == Picture.Hidden
    Words(if (hidden) copy.hides(person.name) else copy.noPhoto, Type.body(18, strong = true))
    if (hidden) Words(copy.showsLater, Type.body(17), Tone.Quiet, Modifier.padding(top = 2.dp))
    if (hidden && mine == PhotoChoice.Shown) LinkAction(copy.hideMineToo, onClick = onHideMine)
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun Said(moment: Moment.Words, writing: Float, onAnswer: (() -> Unit)?) {
    val copy = LocalCopy.current
    Words(copy.prompt(moment.prompt), Type.body(16, strong = true), Tone.Quiet)
    Quoted(moment.answer, written = writing)
    if (onAnswer != null) Row(
        Modifier.press(onClick = onAnswer).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Glyph.Chat, size = 19.dp)
        Spacer(Modifier.width(8.dp))
        Words(copy.answer, Type.body(16, strong = true).copy(textDecoration = TextDecoration.Underline))
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
fun DayDone(state: TodayState, writtenTo: Set<String>, onOpen: (Int) -> Unit) {
    val copy = LocalCopy.current
    Scene(copy.dayDone, copy.dayDoneNote, byHand = true) {
        Spacer(Modifier.height(14.dp))
        state.people.forEachIndexed { index, person ->
            Row(
                Modifier.fillMaxWidth().press { onOpen(index) }.padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Face(person, 60.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Words(copy.age(person.name, person.age), Type.body(18, strong = true))
                    val wrote = person.id in writtenTo
                    Words(if (wrote) "${copy.written} ${person.name}" else copy.passed, Type.body(16), if (wrote) Tone.Ink else Tone.Quiet)
                }
                if (person.id in writtenTo) Icon(Glyph.Chat, size = 20.dp)
            }
        }
    }
}
