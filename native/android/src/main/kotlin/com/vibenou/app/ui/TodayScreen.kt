package com.vibenou.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.vibenou.core.people.Moment
import com.vibenou.core.people.Person
import com.vibenou.core.people.PromptId
import com.vibenou.core.people.ShutterLevel
import com.vibenou.core.people.TodayState
import com.vibenou.core.people.sharedInterests
import kotlinx.coroutines.launch

val ShutterLevel.swing: Float get() = if (this == ShutterLevel.Open) 1f else 0f
val ShutterLevel.tilt: Float
    get() = when (this) {
        ShutterLevel.Closed -> 0f
        ShutterLevel.Half -> 0.82f
        ShutterLevel.Open -> 1f
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TodayScreen(
    state: TodayState,
    pager: PagerState,
    onWrite: (Person, PromptId?) -> Unit,
    onMine: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    HorizontalPager(pager, Modifier.fillMaxSize().background(Paint.Night)) { page ->
        val person = state.people.getOrNull(page)
        val next: () -> Unit = {
            scope.launch { pager.animateScrollToPage(page + 1, animationSpec = tween(460, easing = FastOutSlowInEasing)) }
        }
        if (person != null) {
            Facade(
                person = person,
                index = page + 1,
                total = state.people.size,
                mine = state.myInterests,
                written = person.id in state.writtenTo,
                settled = pager.currentPage == page,
                onPass = next,
                onWrite = { onWrite(person, it) },
                onMine = onMine,
            )
        } else {
            DayDone(state, onAgain = { scope.launch { pager.animateScrollToPage(0) } })
        }
    }
}

@Composable
fun Facade(
    person: Person,
    index: Int,
    total: Int,
    mine: Set<String>,
    written: Boolean,
    settled: Boolean,
    onPass: () -> Unit,
    onWrite: (PromptId?) -> Unit,
    onMine: () -> Unit,
    startSettled: Boolean = false,
    scrolled: Int = 0,
) {
    val copy = LocalCopy.current
    val look = LocalLook.current
    val edges = LocalEdges.current
    val paint = person.house.paint
    val ink = Paint.Night
    val still = startSettled || look.reducedMotion
    val swing = remember(person.id) { Animatable(if (still) person.shutters.swing else 0f) }
    val tilt = remember(person.id) { Animatable(if (still) person.shutters.tilt else 0f) }
    LaunchedEffect(settled) {
        if (settled && !still) {
            launch { tilt.animateTo(person.shutters.tilt, tween(520, delayMillis = 90, easing = FastOutSlowInEasing)) }
            launch { swing.animateTo(person.shutters.swing, tween(760, delayMillis = 200, easing = FastOutSlowInEasing)) }
        }
    }
    val scroll = rememberScrollState(scrolled)

    BoxWithConstraints(Modifier.fillMaxSize().background(paint.wall)) {
        val viewport = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = edges.top + 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoMark(ink, Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            val status = copy.position(index, total)
            Words(if (person.isSample) "${copy.sample}, $status" else status, Type.label(15), ink, Modifier.weight(1f), maxLines = 1)
            MyShutters(ink, paint.wall, copy.myShutters, onMine)
        }
            ShutteredWindow(
                painter = if (person.shutters == ShutterLevel.Open) look.photo(person.photo) else look.veil(person.photo),
                color = paint.shutter,
                trim = paint.trim,
                swing = { swing.value },
                tilt = { tilt.value },
                pan = { scroll.value * 0.06f },
                modifier = Modifier.padding(horizontal = 22.dp).fillMaxWidth().height(viewport * 0.53f)
                    .semantics { contentDescription = copy.shutterOf(person.name, person.shutters) },
            )
            Box(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(14.dp)
                    .background(paint.trim, androidx.compose.foundation.shape.RoundedCornerShape(3.dp)),
            )
            BasicText(
                buildAnnotatedString {
                    append(person.name)
                    append(' ')
                    withStyle(SpanStyle(color = ink.copy(alpha = 0.62f))) { append(person.age.toString()) }
                },
                Modifier.padding(start = 22.dp, end = 22.dp, top = 14.dp).semantics { heading() },
                Type.display(62, 66).copy(color = ink),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val place = if (person.livesIn == person.from) person.livesIn else "${person.livesIn}, ${copy.from} ${person.from}"
            Words(place, Type.body(19, strong = true), ink, Modifier.padding(horizontal = 24.dp))
            val both = sharedInterests(mine, person.interests)
            if (both.isNotEmpty()) {
                Words("${copy.bothLike} ${both.joinToString(", ")}", Type.body(17), ink, Modifier.padding(horizontal = 24.dp, vertical = 2.dp))
            }
            Spacer(Modifier.height(24.dp))
            person.moments.forEachIndexed { i, moment ->
                when (moment) {
                    is Moment.Words -> Said(moment, onColor = i % 2 == 1, paint = paint) { onWrite(moment.prompt) }
                    is Moment.Picture -> Unit
                }
            }
            Box(Modifier.fillMaxWidth().background(bandOf(paint)).height(edges.bottom + 110.dp))
        }

        Box(Modifier.fillMaxWidth().height(edges.top).background(paint.wall))
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(edges.bottom + 86.dp)
                .graphicsLayer { alpha = 1f - (scroll.value / 90.dp.toPx()).coerceIn(0f, 1f) }
                .background(paint.wall),
        )

        MeetingActions(
            left = copy.pass,
            right = if (written) "${copy.written} ${person.name}" else "${copy.write} ${person.name}",
            leftGround = paint.trim,
            leftInk = ink,
            rightGround = ink,
            rightInk = Paint.Shell,
            meet = paint.shutter,
            onLeft = onPass,
            onRight = { onWrite(null) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = edges.bottom + 14.dp),
        )
    }
}

private fun bandOf(paint: HousePaint): Color =
    if (paint.shutter.luminance() > 0.4f) paint.shutter else paint.shutter.darker(0.14f)

@Composable
private fun Said(moment: Moment.Words, onColor: Boolean, paint: HousePaint, onAnswer: () -> Unit) {
    val copy = LocalCopy.current
    val ground = if (onColor) bandOf(paint) else paint.wall
    val ink = if (ground.luminance() > 0.3f) Paint.Night else Paint.Shell
    Column(
        Modifier.fillMaxWidth().background(ground)
            .padding(start = 24.dp, end = 24.dp, top = if (onColor) 40.dp else 0.dp, bottom = 26.dp),
    ) {
        Words(copy.prompt(moment.prompt), Type.body(17, strong = true), ink)
        Spacer(Modifier.height(8.dp))
        Words(moment.answer, Type.display(35, 39), ink)
        Row(
            Modifier.padding(top = 10.dp).press(onClick = onAnswer).heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoMark(ink, Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Words(copy.answer, Type.body(18, strong = true), ink)
        }
    }
}

@Composable
private fun MyShutters(ink: Color, ground: Color, label: String, onClick: () -> Unit) {
    Box(
        Modifier.press(onClick = onClick).size(48.dp).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(25.dp, 28.dp)) {
            val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
            drawRoundRect(ink, cornerRadius = r)
            val gap = 2.2.dp.toPx()
            val leafWidth = (size.width - 3 * 2.6.dp.toPx()) / 2
            for (leaf in 0..1) {
                val x = 2.6.dp.toPx() + leaf * (leafWidth + 2.6.dp.toPx())
                for (i in 0 until 4) {
                    val y = 4.dp.toPx() + i * 5.5.dp.toPx()
                    drawRect(ground, androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Size(leafWidth, gap))
                }
            }
        }
    }
}

@Composable
fun DayDone(state: TodayState, onAgain: () -> Unit) {
    val copy = LocalCopy.current
    val edges = LocalEdges.current
    Column(Modifier.fillMaxSize().background(Paint.Night)) {
        Row(Modifier.fillMaxWidth().weight(1f)) {
            state.people.forEach { person ->
                val paint = person.house.paint
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .background(paint.wall)
                        .padding(start = 9.dp, end = 9.dp, top = edges.top + 34.dp, bottom = 34.dp),
                ) {
                    ShutteredWindow(
                        painter = LocalLook.current.veil(person.photo),
                        color = paint.shutter,
                        trim = paint.trim,
                        swing = { 0f },
                        tilt = { if (person.id in state.writtenTo) 1f else 0f },
                        shape = ArchShape(8.dp, 1.dp),
                        frame = 3.dp,
                        small = true,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
            }
        }
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = edges.bottom + 20.dp)) {
            Words(copy.dayDone, Type.display(56, 58), Paint.Shell, Modifier.semantics { heading() })
            Spacer(Modifier.height(16.dp))
            Words(copy.dayDoneNote, Type.body(19), Paint.Shell)
            val names = state.people.filter { it.id in state.writtenTo }.joinToString(", ") { it.name }
            if (names.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Words("${copy.written} $names", Type.body(19, strong = true), Paint.Mango)
            }
            Spacer(Modifier.height(32.dp))
            SolidAction(copy.startAgain, Paint.Mango, Paint.Night, Modifier.fillMaxWidth(), onClick = onAgain)
        }
    }
}
