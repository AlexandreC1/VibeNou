package com.vibenou.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.vibenou.core.chat.Line
import com.vibenou.core.people.Person
import com.vibenou.core.people.Picture
import kotlinx.coroutines.delay

const val HAND_LIMIT = 90

@Composable
fun handles(text: String): Boolean = text.length <= HAND_LIMIT && LocalDensity.current.fontScale < 1.7f

fun DrawScope.rules(laid: TextLayoutResult, color: Color, least: Int = 0) {
    val step = laid.getLineBottom(0) - laid.getLineTop(0)
    for (line in 0 until maxOf(laid.lineCount, least)) {
        val y = laid.firstBaseline + line * step + 6.dp.toPx()
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1.2.dp.toPx())
    }
}

@Composable
fun Hand(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 25,
    color: Color = Tone.Ink,
    ruled: Boolean = true,
    written: Float = 1f,
) {
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    val line = Tone.Line
    BasicText(
        text,
        modifier.fillMaxWidth().drawWithContent {
            val done = laid
            if (done != null && ruled) rules(done, line)
            if (done == null || written >= 1f) {
                drawContent()
            } else {
                val at = written * done.lineCount
                for (row in 0 until done.lineCount) {
                    val part = (at - row).coerceIn(0f, 1f)
                    if (part > 0f) {
                        clipRect(-8f, done.getLineTop(row), done.getLineRight(row) * part + 2f, done.getLineBottom(row) + 4f) {
                            this@drawWithContent.drawContent()
                        }
                    }
                }
            }
        },
        Type.pen(size).copy(color = color),
        onTextLayout = { laid = it },
    )
}

@Composable
fun Quoted(text: String, modifier: Modifier = Modifier, written: Float = 1f) {
    if (handles(text)) Hand(text, modifier, written = written) else Words(text, Type.said(), modifier = modifier.padding(top = 6.dp))
}

@Composable
fun rememberWriting(key: Any, letters: Int, active: Boolean): Float {
    val still = LocalLook.current.reducedMotion
    var before by rememberSaveable(key) { mutableStateOf(false) }
    val at = remember(key) { Animatable(if (still || before) 1f else 0f) }
    LaunchedEffect(key, active) {
        if (!active || at.value >= 1f) return@LaunchedEffect
        delay(260)
        at.animateTo(1f, tween((letters * 26).coerceIn(500, 2000), easing = LinearEasing))
        before = true
    }
    return at.value
}

@OptIn(ExperimentalTextApi::class)
@Composable
fun Signature(name: String, age: Int, modifier: Modifier = Modifier, size: Int = 50, color: Color = Tone.Ink) {
    val copy = LocalCopy.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val pen = Type.pen(size, line = 1.5f, cap = 1.2f)
    val number = Type.body((size * 0.52f).toInt()).copy(fontWeight = FontWeight.Normal)
    val capped = number.copy(fontSize = pen.fontSize * 0.55f, lineHeight = pen.fontSize * 0.7f)
    BoxWithConstraints(modifier.fillMaxWidth().clearAndSetSemantics { heading(); contentDescription = copy.age(name, age) }) {
        val full = with(density) { maxWidth.toPx() }
        val tail = measurer.measure(AnnotatedString(age.toString()), capped, softWrap = false).size.width + with(density) { 14.dp.toPx() }
        val wide = measurer.measure(AnnotatedString(name), pen, softWrap = false).size.width
        val fit = ((full - tail) / wide).coerceIn(0.42f, 1f)
        Row {
            BasicText(
                name, Modifier.weight(1f, fill = false).alignByBaseline(),
                pen.copy(color = color, fontSize = pen.fontSize * fit, lineHeight = pen.lineHeight * fit),
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            )
            BasicText(age.toString(), Modifier.padding(start = 14.dp).alignByBaseline(), capped.copy(color = color), maxLines = 1, softWrap = false)
        }
    }
}

fun Modifier.circled(on: Boolean): Modifier = composed {
    val ink = Tone.Ink
    val still = LocalLook.current.reducedMotion
    val round by animateFloatAsState(if (on) 1f else 0f, tween(if (still) 0 else 340))
    drawWithCache {
        val w = size.width
        val h = size.height
        val whole = Path().apply {
            moveTo(w * 0.30f, h * 0.10f)
            cubicTo(w * 0.72f, -h * 0.08f, w * 1.04f, h * 0.18f, w * 0.985f, h * 0.54f)
            cubicTo(w * 0.94f, h * 0.96f, w * 0.60f, h * 1.03f, w * 0.36f, h * 0.97f)
            cubicTo(w * 0.06f, h * 0.91f, -w * 0.02f, h * 0.66f, w * 0.02f, h * 0.42f)
            cubicTo(w * 0.06f, h * 0.12f, w * 0.30f, h * 0.02f, w * 0.56f, h * 0.05f)
        }
        val measure = PathMeasure().apply { setPath(whole, false) }
        val drawn = Path()
        val stroke = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        onDrawBehind {
            if (round > 0f) {
                drawn.reset()
                measure.getSegment(0f, measure.length * round, drawn, true)
                drawPath(drawn, ink, style = stroke)
            }
        }
    }
}

@Composable
fun PenLine(progress: Float, modifier: Modifier = Modifier) {
    val ink = Tone.Ink
    val rest = Tone.Line
    val still = LocalLook.current.reducedMotion
    val at by animateFloatAsState(progress, tween(if (still) 0 else 420))
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val mid = size.height / 2
        drawLine(rest, Offset(0f, mid), Offset(size.width, mid), 1.2.dp.toPx())
        val end = size.width * at
        val wave = 13.dp.toPx()
        val tall = 4.dp.toPx()
        val line = Path().apply {
            moveTo(0f, mid)
            var x = 0f
            var up = true
            while (x < end) {
                val next = minOf(x + wave, end)
                quadraticBezierTo((x + next) / 2, if (up) mid - tall else mid + tall, next, mid)
                x = next
                up = !up
            }
        }
        drawPath(line, ink, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun Envelope(modifier: Modifier, seal: Glyph?, sealSize: Dp = 52.dp, flap: Float = 0.5f, foot: Float = 1f) {
    BoxWithConstraints(modifier.clipToBounds().background(Tone.Kraft)) {
        val tip = maxHeight * flap
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val line = 1.4.dp.toPx()
            drawLine(Tone.Crease, Offset(0f, h * foot), Offset(w * 0.42f, h * flap * 0.86f), line)
            drawLine(Tone.Crease, Offset(w, h * foot), Offset(w * 0.58f, h * flap * 0.86f), line)
            val cover = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.46f, h * flap * 0.94f)
                quadraticBezierTo(w * 0.5f, h * flap * 1.02f, w * 0.54f, h * flap * 0.94f)
                lineTo(w, 0f)
                close()
            }
            drawPath(cover, Tone.Fold)
            drawPath(cover, Tone.Crease, style = Stroke(line))
        }
        if (seal != null) {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = tip - sealSize * 0.62f).size(sealSize).background(Tone.Pen, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(seal, tint = Color.White, size = sealSize * 0.46f) }
        }
    }
}

private val dusk = ColorMatrix(
    floatArrayOf(
        0.232f, 0.456f, 0.085f, 0f, 14f,
        0.176f, 0.346f, 0.065f, 0f, 6f,
        0.120f, 0.236f, 0.044f, 0f, 2f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

@Composable
fun Dusk(modifier: Modifier) {
    val shade = Tone.Shade
    Image(
        LocalLook.current.street(), null,
        modifier.drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0.35f to Color.Transparent, 1f to shade))
        },
        alignment = BiasAlignment(-0.2f, 0f),
        contentScale = ContentScale.Crop,
        colorFilter = ColorFilter.colorMatrix(dusk),
    )
}

@Composable
fun Cover(picture: Picture, label: String?, height: Dp, modifier: Modifier = Modifier, controls: Boolean = true, words: @Composable () -> Unit) {
    val shade = Tone.Shade
    val top = LocalEdges.current.top
    val below = largeText()
    if (!picture.isVisible) {
        val sealed = picture == Picture.Hidden
        Box(modifier.fillMaxWidth().heightIn(min = height).background(if (sealed) Tone.Kraft else Tone.Soft)) {
            if (sealed) Envelope(Modifier.fillMaxWidth().height(height), Glyph.Lock, flap = 0.44f, foot = 0.6f)
            else Icon(Glyph.Person, Modifier.align(Alignment.Center).padding(bottom = 60.dp), Tone.Quiet, 72.dp)
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = maxOf(height * 0.6f, height * 0.44f + 44.dp), bottom = 14.dp)) { words() }
        }
        return
    }
    Night {
        Column(modifier.fillMaxWidth().background(Tone.Shade)) {
            Box(Modifier.fillMaxWidth().height(height)) {
                Portrait(picture, label, Modifier.fillMaxSize())
                val hood = top + if (controls) 118.dp else 30.dp
                Box(
                    Modifier.fillMaxWidth().height(hood).background(
                        Brush.verticalGradient(0f to shade.copy(alpha = 0.66f), (top + if (controls) 50.dp else 0.dp) / hood to shade.copy(alpha = 0.58f), 1f to Color.Transparent),
                    ),
                )
                if (!below) {
                    Column(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth().drawBehind {
                            val rise = 84.dp.toPx() / size.height
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.Transparent, rise * 0.8f to shade.copy(alpha = 0.5f),
                                    (rise + (1f - rise) * 0.5f) to shade.copy(alpha = 0.68f), 1f to shade.copy(alpha = 0.9f),
                                ),
                            )
                        }.padding(start = 20.dp, end = 20.dp, top = 84.dp, bottom = 14.dp),
                    ) { words() }
                }
            }
            if (below) Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp)) { words() }
        }
    }
}

@Composable
fun Scene(title: String, note: String, byHand: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Bars(lightTop = true, lightBottom = true)
    Night {
        BoxWithConstraints(modifier.fillMaxSize().background(Tone.Page)) {
            val high = maxHeight
            Dusk(Modifier.fillMaxWidth().height(high * 0.62f))
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(top = maxOf(LocalEdges.current.top + 40.dp, high * (if (largeText()) 0.16f else 0.4f)), bottom = 20.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(0f to Color.Transparent, 0.28f to Tone.Shade.copy(alpha = 0.72f), 0.6f to Tone.Shade, 1f to Tone.Shade))
                        .padding(start = 20.dp, end = 20.dp, top = 40.dp),
                ) {
                    val head = Modifier.semantics { heading() }
                    if (byHand && title.length <= 30) Hand(title, head, size = 34, ruled = false) else Words(title, Type.title(28), modifier = head)
                    if (note.isNotEmpty()) Words(note, Type.body(18), modifier = Modifier.padding(top = 8.dp))
                    content()
                }
            }
        }
    }
}
