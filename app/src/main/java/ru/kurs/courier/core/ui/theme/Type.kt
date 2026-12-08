package ru.kurs.courier.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import ru.kurs.courier.R

/** Три шрифта дизайна: пиксельный для заголовков и номеров, гротеск для интерфейса, моноширинный для цифр. */
object KursFonts {

    val pixel = FontFamily(
        Font(R.font.handjet, FontWeight.Normal),
        Font(R.font.handjet, FontWeight.Medium),
        Font(R.font.handjet, FontWeight.SemiBold),
    )

    val ui = FontFamily(
        Font(R.font.onest, FontWeight.Normal),
        Font(R.font.onest, FontWeight.Medium),
        Font(R.font.onest, FontWeight.SemiBold),
    )

    val mono = FontFamily(
        Font(R.font.jetbrains_mono, FontWeight.Normal),
        Font(R.font.jetbrains_mono, FontWeight.Medium),
    )
}

/** Шкала текста. Верхний регистр задаётся в тексте, а не в стиле. */
@Immutable
data class KursType(
    val logo: TextStyle = TextStyle(fontFamily = KursFonts.pixel, fontWeight = FontWeight.Medium, fontSize = 136.sp, lineHeight = 108.sp, letterSpacing = 0.06.em),
    val display: TextStyle = TextStyle(fontFamily = KursFonts.pixel, fontWeight = FontWeight.Medium, fontSize = 60.sp, lineHeight = 54.sp, letterSpacing = 0.03.em),
    val timer: TextStyle = TextStyle(fontFamily = KursFonts.pixel, fontWeight = FontWeight.Normal, fontSize = 68.sp, lineHeight = 68.sp, letterSpacing = 0.04.em),
    val pin: TextStyle = TextStyle(fontFamily = KursFonts.pixel, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 18.sp),
    val pinLarge: TextStyle = TextStyle(fontFamily = KursFonts.pixel, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 28.sp),
    val heading: TextStyle = TextStyle(fontFamily = KursFonts.ui, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 26.sp),
    val title: TextStyle = TextStyle(fontFamily = KursFonts.ui, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp),
    val body: TextStyle = TextStyle(fontFamily = KursFonts.ui, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    val bodySmall: TextStyle = TextStyle(fontFamily = KursFonts.ui, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    val label: TextStyle = TextStyle(fontFamily = KursFonts.ui, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 0.14.em),
    val button: TextStyle = TextStyle(fontFamily = KursFonts.ui, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.1.em),
    val mono: TextStyle = TextStyle(fontFamily = KursFonts.mono, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    val monoMedium: TextStyle = TextStyle(fontFamily = KursFonts.mono, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
    val monoLarge: TextStyle = TextStyle(fontFamily = KursFonts.mono, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 24.sp),
)
