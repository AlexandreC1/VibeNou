package com.vibenou.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vibenou.core.people.PhotoRef
import com.vibenou.core.text.Copy
import com.vibenou.core.text.Language
import com.vibenou.core.text.copyFor

object Tone {
    val Page = Color.White
    val Ink = Color(0xFF17161A)
    val Quiet = Color(0xFF5B5862)
    val Edge = Color(0xFF85818D)
    val Line = Color(0xFFE3E1E6)
    val Soft = Color(0xFFF4F3F5)
    val Alert = Color(0xFFB3261E)
}

class Look(
    val font: FontFamily,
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

@Composable
fun largeText(): Boolean = LocalDensity.current.fontScale > 1.4f

object Type {
    @Composable
    private fun style(size: Int, weight: FontWeight, line: Float, cap: Float): TextStyle {
        val scale = LocalDensity.current.fontScale
        val k = if (scale > cap) cap / scale else 1f
        return TextStyle(
            fontFamily = LocalLook.current.font,
            fontSize = (size * k).sp,
            lineHeight = (size * line * k).sp,
            fontWeight = weight,
        )
    }

    @Composable
    fun title(size: Int = 28) = style(size, FontWeight.Bold, 1.18f, 1.35f)

    @Composable
    fun said() = style(21, FontWeight.SemiBold, 1.3f, 1.6f)

    @Composable
    fun body(size: Int = 17, strong: Boolean = false) =
        style(size, if (strong) FontWeight.SemiBold else FontWeight.Normal, 1.34f, 2f)

    @Composable
    fun control(size: Int = 17, cap: Float = 1.3f) = style(size, FontWeight.SemiBold, 1.24f, cap)
}
