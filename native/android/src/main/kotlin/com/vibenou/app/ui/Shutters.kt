package com.vibenou.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

class ArchShape(private val rise: Dp, private val foot: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { rise.toPx() }
        val f = with(density) { foot.toPx() }
        return Outline.Generic(archPath(Rect(0f, 0f, size.width, size.height), r, f))
    }
}

fun archPath(box: Rect, rise: Float, foot: Float): Path = Path().apply {
    moveTo(box.left, box.top + rise)
    cubicTo(
        box.left + box.width * 0.2f, box.top - rise * 0.06f,
        box.right - box.width * 0.2f, box.top - rise * 0.06f,
        box.right, box.top + rise,
    )
    lineTo(box.right, box.bottom - foot)
    quadraticBezierTo(box.right, box.bottom, box.right - foot, box.bottom)
    lineTo(box.left + foot, box.bottom)
    quadraticBezierTo(box.left, box.bottom, box.left, box.bottom - foot)
    close()
}

@Composable
fun ShutteredWindow(
    painter: Painter,
    color: Color,
    trim: Color,
    swing: () -> Float,
    tilt: () -> Float,
    modifier: Modifier = Modifier,
    shape: Shape = ArchShape(34.dp, 4.dp),
    frame: Dp = 9.dp,
    alignment: Alignment = Alignment.Center,
    pan: () -> Float = { 0f },
    small: Boolean = false,
) {
    Box(modifier.background(trim, shape).padding(frame).clip(shape)) {
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = alignment,
            modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.04f
                    scaleY = 1.04f
                    translationY = pan()
                }
                .drawWithContent {
                    drawContent()
                    val d = 26.dp.toPx()
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent), 0f, d * 1.6f),
                    )
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent), 0f, d),
                    )
                },
        )
        Leaf(color, left = true, small, swing, tilt, Modifier.fillMaxWidth(0.5f).fillMaxHeight().align(Alignment.CenterStart))
        Leaf(color, left = false, small, swing, tilt, Modifier.fillMaxWidth(0.5f).fillMaxHeight().align(Alignment.CenterEnd))
    }
}

@Composable
private fun Leaf(color: Color, left: Boolean, small: Boolean, swing: () -> Float, tilt: () -> Float, modifier: Modifier) {
    Canvas(
        modifier.graphicsLayer {
            val s = swing()
            transformOrigin = TransformOrigin(if (left) 0f else 1f, 0.5f)
            cameraDistance = 44f
            rotationY = (if (left) -1f else 1f) * 79f * s
        },
    ) { leaf(color, left, small, tilt()) }
}

fun DrawScope.leaf(color: Color, left: Boolean, small: Boolean, tilt: Float) {
    val stile = if (small) 3.dp.toPx() else (size.width * 0.105f).coerceIn(9.dp.toPx(), 20.dp.toPx())
    val step = if (small) 9.dp.toPx() else 27.dp.toPx()
    val rail = stile * 1.25f
    val middle = size.height * 0.56f
    slats(color, Rect(stile, rail, size.width - stile, middle - rail / 2), step, tilt)
    slats(color, Rect(stile, middle + rail / 2, size.width - stile, size.height - rail), step, tilt)

    val wood = Brush.horizontalGradient(
        0f to color.lighter(0.12f), 0.5f to color, 1f to color.darker(0.12f),
        startX = 0f, endX = stile,
    )
    drawRect(wood, Offset.Zero, Size(stile, size.height))
    val farWood = Brush.horizontalGradient(
        0f to color.lighter(0.12f), 0.5f to color, 1f to color.darker(0.12f),
        startX = size.width - stile, endX = size.width,
    )
    drawRect(farWood, Offset(size.width - stile, 0f), Size(stile, size.height))
    fun rail(y: Float) {
        drawRect(
            Brush.verticalGradient(listOf(color.lighter(0.14f), color, color.darker(0.1f)), y, y + rail),
            Offset(stile, y), Size(size.width - 2 * stile, rail),
        )
        drawRect(
            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent), y + rail, y + rail + 7.dp.toPx()),
            Offset(stile, y + rail), Size(size.width - 2 * stile, 7.dp.toPx()),
        )
    }
    rail(0f)
    rail(middle - rail / 2)
    rail(size.height - rail)

    val hair = 1.dp.toPx()
    drawRect(Color.Black.copy(alpha = 0.22f), Offset(stile - hair, rail), Size(hair, size.height - 2 * rail))
    drawRect(Color.Black.copy(alpha = 0.22f), Offset(size.width - stile, rail), Size(hair, size.height - 2 * rail))
    val seam = if (left) size.width - hair * 1.5f else 0f
    drawRect(Color.Black.copy(alpha = 0.45f), Offset(seam, 0f), Size(hair * 1.5f, size.height))

    if (left && !small) {
        val knob = Size(5.dp.toPx(), 22.dp.toPx())
        val at = Offset(size.width - stile / 2 - knob.width / 2, middle - knob.height / 2)
        drawRoundRect(Color.Black.copy(alpha = 0.3f), at + Offset(1.dp.toPx(), 2.dp.toPx()), knob, CornerRadius(knob.width))
        drawRoundRect(color.lighter(0.55f), at, knob, CornerRadius(knob.width))
    }
}

private fun DrawScope.slats(color: Color, box: Rect, step: Float, tilt: Float) {
    if (box.height <= 0f) return
    val count = (box.height / step).roundToInt().coerceAtLeast(2)
    val pitch = box.height / count
    val blade = pitch * (1f - 0.64f * tilt)
    val lit = 0.10f + 0.16f * tilt
    for (i in 0 until count) {
        val top = box.top + i * pitch
        val shade = step * 0.33f * tilt
        if (shade > 0.5f) {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), top + blade, top + blade + shade,
                ),
                Offset(box.left, top + blade), Size(box.width, shade),
            )
        }
        drawRect(
            Brush.verticalGradient(
                0f to color.lighter(lit), 0.45f to color, 1f to color.darker(0.26f),
                startY = top, endY = top + blade,
            ),
            Offset(box.left, top), Size(box.width, blade + 0.5f),
        )
        drawRect(color.lighter(0.42f), Offset(box.left, top), Size(box.width, step * 0.045f))
    }
}
