package ru.kurs.courier.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val LocalKursColors = staticCompositionLocalOf { KursColors() }
private val LocalKursType = staticCompositionLocalOf { KursType() }

/** Тема приложения: только тёмная, как в дизайне. */
@Composable
fun KursTheme(content: @Composable () -> Unit) {
    val colors = remember { KursColors() }
    val type = remember { KursType() }
    val scheme = remember(colors) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.background,
            onBackground = colors.text,
            surface = colors.surface,
            onSurface = colors.text,
            error = colors.danger,
        )
    }
    CompositionLocalProvider(LocalKursColors provides colors, LocalKursType provides type) {
        MaterialTheme(colorScheme = scheme, typography = Typography(bodyMedium = type.body), content = content)
    }
}

/** Доступ к токенам темы из composable-функций. */
object Kurs {

    /** Цвета текущей темы. */
    val colors: KursColors
        @Composable @ReadOnlyComposable get() = LocalKursColors.current

    /** Текстовые стили текущей темы. */
    val type: KursType
        @Composable @ReadOnlyComposable get() = LocalKursType.current
}

/** Размеры, общие для нескольких экранов. */
object KursDimens {
    val screenPadding = 16.dp
    val tabBarHeight = 64.dp
    val buttonHeight = 46.dp
    val rowGap = 12.dp
}
