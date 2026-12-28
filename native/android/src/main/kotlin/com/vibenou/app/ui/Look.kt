package com.vibenou.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vibenou.core.people.House
import com.vibenou.core.people.PhotoRef
import com.vibenou.core.text.Copy
import com.vibenou.core.text.Language
import com.vibenou.core.text.copyFor

object Paint {
    val Night = Color(0xFF2A0F2E)
    val NightDeep = Color(0xFF1C0820)
    val NightSoft = Color(0xFF40203F)
    val Shell = Color(0xFFFFF1E4)
    val Coral = Color(0xFFF2553A)
    val Mango = Color(0xFFFFB322)
    val Plum = Color(0xFF3B1640)
}

data class HousePaint(val wall: Color, val shutter: Color, val trim: Color)

val House.paint: HousePaint
    get() = when (this) {
        House.Mango -> HousePaint(Color(0xFFFFB629), Color(0xFF12766F), Color(0xFFFFE9BD))
        House.Sky -> HousePaint(Color(0xFF8FCDEB), Color(0xFFE8482D), Color(0xFFF4FBFF))
        House.Rose -> HousePaint(Color(0xFFF9BACB), Color(0xFF2456A6), Color(0xFFFFF1F4))
        House.Lime -> HousePaint(Color(0xFFCBE48F), Color(0xFFB3261E), Color(0xFFFBFFE9))
        House.Coral -> HousePaint(Color(0xFFFF8566), Color(0xFFFFCB45), Color(0xFFFFEBD9))
    }

fun Color.lighter(amount: Float) = lerp(this, Color.White, amount)
fun Color.darker(amount: Float) = lerp(this, Color.Black, amount)

class Look(
    val display: FontFamily,
    val body: FontFamily,
    val photo: @Composable (PhotoRef) -> Painter,
    val veil: @Composable (PhotoRef) -> Painter,
    val hillside: @Composable () -> Painter,
    val reducedMotion: Boolean = false,
)

val LocalLook = staticCompositionLocalOf<Look> { error("Look") }
val LocalCopy = staticCompositionLocalOf<Copy> { copyFor(Language.Kreyol) }

object Type {
    @Composable
    private fun calm(cap: Float): Float {
        val scale = LocalDensity.current.fontScale
        return if (scale > cap) cap / scale else 1f
    }

    @Composable
    fun display(size: Int, line: Int = (size * 1.04f).toInt()): TextStyle {
        val k = calm(if (size > 40) 1.15f else 1.4f)
        return TextStyle(
            fontFamily = LocalLook.current.display,
            fontSize = (size * k).sp,
            lineHeight = (line * k).sp,
            letterSpacing = (-0.012f * size * k).sp,
        )
    }

    @Composable
    fun label(size: Int = 18, cap: Float = 1.3f): TextStyle {
        val k = calm(cap)
        return body(size, strong = true).copy(fontSize = (size * k).sp, lineHeight = (size * 1.36f * k).sp)
    }

    @Composable
    fun body(size: Int = 17, strong: Boolean = false) = TextStyle(
        fontFamily = LocalLook.current.body,
        fontSize = size.sp,
        lineHeight = (size * 1.36f).sp,
        fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal,
    )
}
