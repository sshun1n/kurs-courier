package ru.kurs.courier.ui.shift

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ru.kurs.courier.R
import ru.kurs.courier.core.format.Formats
import ru.kurs.courier.core.ui.bottomLine
import ru.kurs.courier.core.ui.components.ButtonTone
import ru.kurs.courier.core.ui.components.Eyebrow
import ru.kurs.courier.core.ui.components.KursButton
import ru.kurs.courier.core.ui.components.PixelTitle
import ru.kurs.courier.core.ui.crosshairCorners
import ru.kurs.courier.core.ui.rememberElapsedSince
import ru.kurs.courier.core.ui.startLine
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.core.ui.theme.KursDimens
import ru.kurs.courier.core.ui.topLine
import ru.kurs.courier.domain.model.Courier

/** Вкладка «Смена»: кто на смене, сколько идёт, итоги и связь с сервером. */
@Composable
fun ShiftScreen(viewModel: ShiftViewModel, onShiftClosed: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = Kurs.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = KursDimens.screenPadding, end = KursDimens.screenPadding, bottom = KursDimens.tabBarHeight + 24.dp),
    ) {
        PixelTitle(stringResource(R.string.shift_title), stringResource(R.string.shift_number, state.courier?.personnelNumber ?: DASH))
        state.courier?.let { CourierRow(it) }
        ShiftTimer(state)
        Stats(state)
        SyncInfo(state)
        Spacer(Modifier.height(20.dp))
        CloseShiftButton { viewModel.endShift(onShiftClosed) }
    }
}

/** Аватар с инициалами, имя и машина. */
@Composable
private fun CourierRow(courier: Courier) {
    val colors = Kurs.colors
    Row(
        Modifier.fillMaxWidth().bottomLine(colors.line).padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).border(1.dp, colors.text), contentAlignment = Alignment.Center) {
            Text(courier.initials, style = Kurs.type.pinLarge, color = colors.text)
        }
        Column {
            Text(courier.fullName, style = Kurs.type.title, color = colors.text)
            Text("${courier.vehicle} · ${courier.plate}", style = Kurs.type.mono, color = colors.textMuted)
        }
    }
}

/** Пиксельный таймер смены. */
@Composable
private fun ShiftTimer(state: ShiftUiState) {
    val elapsed = rememberElapsedSince(state.shift.startedAt)
    Column(Modifier.fillMaxWidth().bottomLine(Kurs.colors.line).padding(vertical = 18.dp)) {
        Eyebrow(stringResource(R.string.shift_on_duty))
        Text(Formats.stopwatch(elapsed), style = Kurs.type.timer, color = Kurs.colors.text)
    }
}

/** Четыре показателя смены в сетке с крестиками. */
@Composable
private fun Stats(state: ShiftUiState) {
    val cells = listOf(
        stringResource(R.string.shift_delivered) to "${state.deliveredCount} / ${state.totalCount}",
        stringResource(R.string.shift_distance) to stringResource(R.string.unit_km, Formats.kilometers(state.shift.distanceDrivenMeters)),
        stringResource(R.string.shift_on_time) to stringResource(R.string.unit_percent, state.onTimePercent),
        stringResource(R.string.shift_cash) to stringResource(R.string.unit_rub, Formats.rubles(state.shift.cashCollectedRub)),
    )
    Column(Modifier.padding(top = 18.dp).topLine(Kurs.colors.line)) {
        cells.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEachIndexed { index, (label, value) ->
                    StatCell(label, value, isSecond = index == 1, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Ячейка показателя. */
@Composable
private fun StatCell(label: String, value: String, isSecond: Boolean, modifier: Modifier) {
    Column(
        modifier
            .crosshairCorners(Kurs.colors.text)
            .bottomLine(Kurs.colors.line)
            .then(if (isSecond) Modifier.startLine(Kurs.colors.line) else Modifier)
            .padding(start = if (isSecond) 14.dp else 0.dp, top = 14.dp, bottom = 14.dp, end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Eyebrow(label)
        Text(value, style = Kurs.type.monoLarge, color = Kurs.colors.text)
    }
}

/** Состояние связи с сервером заказов. */
@Composable
private fun SyncInfo(state: ShiftUiState) {
    val lastContact = state.server.lastContact
    val sinceSync = rememberElapsedSince(lastContact)
    Column(Modifier.padding(top = 18.dp)) {
        InfoRow(
            stringResource(R.string.shift_server),
            stringResource(if (state.server.isOnline) R.string.shift_server_online else R.string.shift_server_offline),
            highlighted = state.server.isOnline,
        )
        InfoRow(
            stringResource(R.string.shift_last_sync),
            if (lastContact == null) DASH else stringResource(R.string.shift_seconds_ago, sinceSync.seconds),
        )
        InfoRow(
            stringResource(R.string.shift_location),
            stringResource(
                when {
                    state.shift.liveLocation == null -> R.string.shift_location_off
                    state.shift.isLiveInCity -> R.string.shift_location_live
                    else -> R.string.shift_location_outside
                },
            ),
        )
        InfoRow(stringResource(R.string.shift_data_source), stringResource(R.string.shift_data_source_value))
    }
}

/** Строка «подпись — значение». */
@Composable
private fun InfoRow(label: String, value: String, highlighted: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().bottomLine(Kurs.colors.line).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = Kurs.type.bodySmall, color = Kurs.colors.textMuted)
        Text(value, style = Kurs.type.mono, color = if (highlighted) Kurs.colors.accent else Kurs.colors.text)
    }
}

/** Закрытие смены в два нажатия, чтобы не закрыть случайно. */
@Composable
private fun CloseShiftButton(onConfirmed: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(CONFIRM_WINDOW_MS)
            armed = false
        }
    }
    KursButton(
        text = stringResource(if (armed) R.string.shift_close_confirm else R.string.shift_close),
        onClick = { if (armed) onConfirmed() else armed = true },
        modifier = Modifier.fillMaxWidth(),
        tone = if (armed) ButtonTone.Accent else ButtonTone.Danger,
    )
}

private const val CONFIRM_WINDOW_MS = 3_000L
private const val DASH = "—"
