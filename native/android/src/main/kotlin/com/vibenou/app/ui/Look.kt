package com.vibenou.app.ui

import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.vibenou.core.people.PhotoRef
import com.vibenou.core.text.Copy
import com.vibenou.core.text.Language
import com.vibenou.core.text.copyFor

private val Dark = Color(0xFF160B07)

private val LocalNight = staticCompositionLocalOf { false }

@Composable
fun Night(content: @Composable () -> Unit) = CompositionLocalProvider(LocalNight provides true, content = content)

@Composable
fun Day(content: @Composable () -> Unit) = CompositionLocalProvider(LocalNight provides false, content = content)

object Tone {
    val Shade = Dark
    val Paper = Color.White
    val Pen = Color(0xFF2C1A12)
    val Kraft = Color(0xFFE8D9CC)
    val Fold = Color(0xFFDBC8B8)
    val Crease = Color(0xFFBFA692)
    val Page: Color @Composable get() = if (LocalNight.current) Dark else Paper
    val Ink: Color @Composable get() = if (LocalNight.current) Color.White else Pen
    val Quiet: Color @Composable get() = if (LocalNight.current) Color(0xFFD8C6BA) else Color(0xFF6A5247)
    val Edge: Color @Composable get() = if (LocalNight.current) Color(0xFFA08A7C) else Color(0xFF8C7468)
    val Line: Color @Composable get() = if (LocalNight.current) Color(0xFF45332A) else Color(0xFFDDCDC2)
    val Soft: Color @Composable get() = if (LocalNight.current) Color(0xFF2E1D15) else Color(0xFFF4EBE4)
    val Alert: Color @Composable get() = if (LocalNight.current) Color(0xFFFFB4A8) else Color(0xFFB3261E)
    val Fill: Color @Composable get() = if (LocalNight.current) Color(0xFFF3B77E) else Pen
    val OnFill: Color @Composable get() = if (LocalNight.current) Pen else Color.White
}

class Look(
    val font: FontFamily,
    val pen: FontFamily,
    val photo: @Composable (PhotoRef) -> Painter,
    val street: @Composable () -> Painter,
    val decode: (ByteArray) -> ImageBitmap?,
    val offset: (Long) -> Int,
    val now: () -> Long,
    val wholeDay: Boolean = false,
    val reducedMotion: Boolean = false,
)

val LocalLook = staticCompositionLocalOf<Look> { error("Look") }
val LocalCopy = staticCompositionLocalOf<Copy> { copyFor(Language.Kreyol) }
val LocalBars = staticCompositionLocalOf<(Boolean, Boolean) -> Unit> { { _, _ -> } }

@Composable
fun Bars(lightTop: Boolean = false, lightBottom: Boolean = false) {
    val set = LocalBars.current
    SideEffect { set(lightTop, lightBottom) }
}

@Composable
fun largeText(): Boolean = LocalDensity.current.fontScale > 1.4f

object Type {
    @Composable
    private fun style(size: Float, weight: FontWeight, line: Float, cap: Float, family: FontFamily = LocalLook.current.font): TextStyle {
        val scale = LocalDensity.current.fontScale
        val k = if (scale > cap) cap / scale else 1f
        return TextStyle(
            fontFamily = family,
            fontSize = (size * k).sp,
            lineHeight = (size * line * k).sp,
            fontWeight = weight,
        )
    }

    @Composable
    fun title(size: Int = 28) = style(size * 1.04f, FontWeight.Bold, 1.18f, 1.35f)

    @Composable
    fun said() = style(21f, FontWeight.Normal, 1.38f, 1.6f)

    @Composable
    fun body(size: Int = 17, strong: Boolean = false) =
        style(size * 1.06f, if (strong) FontWeight.Bold else FontWeight.Normal, 1.32f, 2f)

    @Composable
    fun control(size: Int = 17, cap: Float = 1.3f) = style(size * 1.06f, FontWeight.Bold, 1.24f, cap)

    @Composable
    fun pen(size: Int = 25, line: Float = 1.8f, cap: Float = 1.4f) =
        style(size.toFloat(), FontWeight.Normal, line, cap, LocalLook.current.pen)
            .copy(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.None))
}

fun haitiToday(): String = LocalDate.now(ZoneId.of("America/Port-au-Prince")).toString()
