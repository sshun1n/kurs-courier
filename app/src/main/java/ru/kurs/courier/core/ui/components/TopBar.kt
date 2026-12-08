package ru.kurs.courier.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.kurs.courier.R
import ru.kurs.courier.core.ui.bottomLine
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.theme.Kurs

/** Шапка вложенного экрана: кнопка назад, заголовок с подписью, действия справа. */
@Composable
fun KursTopBar(
    title: String,
    caption: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = Kurs.type.monoMedium,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .bottomLine(Kurs.colors.line)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedIconButton(KursIcons.ArrowLeft, stringResource(R.string.action_back), onBack)
        Column(Modifier.weight(1f)) {
            Text(title, style = titleStyle, color = Kurs.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (caption != null) Eyebrow(caption)
        }
        actions()
    }
}
