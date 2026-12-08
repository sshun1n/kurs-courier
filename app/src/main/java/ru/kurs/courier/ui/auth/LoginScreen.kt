package ru.kurs.courier.ui.auth

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.kurs.courier.R
import ru.kurs.courier.core.ui.bottomLine
import ru.kurs.courier.core.ui.components.ButtonTone
import ru.kurs.courier.core.ui.components.Eyebrow
import ru.kurs.courier.core.ui.components.GlitchLogo
import ru.kurs.courier.core.ui.components.KursButton
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.theme.Kurs

/** Экран входа: логотип, табельный номер и PIN; перед сменой спрашивает геопозицию и уведомления. */
@Composable
fun LoginScreen(viewModel: LoginViewModel, onStarted: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = Kurs.colors
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.start()
    }
    LaunchedEffect(state.isSignedIn) { if (state.isSignedIn) onStarted() }
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            GlitchLogo(stringResource(R.string.logo_lines), Kurs.type.logo)
            Text(
                text = buildAnnotatedString {
                    append(stringResource(R.string.login_tagline).uppercase())
                    append("\n")
                    withStyle(SpanStyle(color = colors.accent)) { append(stringResource(R.string.login_staff_only).uppercase()) }
                },
                style = Kurs.type.body.copy(letterSpacing = 0.03.em),
                color = colors.text,
            )
            NumberField(state.personnelNumber, viewModel::onNumberChange)
            PinField(state.pin, viewModel::onPinChange)
            state.error?.let { LoginErrorText(it) }
        }
        Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            KursButton(
                text = stringResource(if (state.isLoading) R.string.login_checking else R.string.login_start),
                onClick = { permissions.launch(SHIFT_PERMISSIONS) },
                modifier = Modifier.fillMaxWidth(),
                tone = ButtonTone.Accent,
                trailingIcon = KursIcons.ArrowRight,
                enabled = state.canStart,
                height = 54.dp,
            )
            Text(
                text = stringResource(R.string.login_permissions_hint),
                style = Kurs.type.bodySmall,
                color = colors.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.login_footer),
                style = Kurs.type.mono.copy(fontSize = Kurs.type.label.fontSize),
                color = colors.textDim,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Поле табельного номера с линией снизу, которая зеленеет при фокусе. */
@Composable
private fun NumberField(value: String, onChange: (String) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Eyebrow(stringResource(R.string.login_number))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = Kurs.type.monoLarge.copy(color = Kurs.colors.text, letterSpacing = 0.2.em),
            cursorBrush = SolidColor(Kurs.colors.accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            interactionSource = interaction,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .bottomLine(if (focused) Kurs.colors.accent else Kurs.colors.lineStrong)
                .padding(top = 12.dp),
        )
    }
}

/** PIN из четырёх клеток; текущая клетка мигает зелёным курсором. */
@Composable
private fun PinField(value: String, onChange: (String) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val blink = rememberInfiniteTransition(label = "pinCursor")
    val cursorAlpha by blink.animateFloat(1f, 0f, infiniteRepeatable(tween(BLINK_MS), RepeatMode.Reverse), label = "pinCursorAlpha")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Eyebrow(stringResource(R.string.login_pin))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            interactionSource = interaction,
            decorationBox = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(LoginViewModel.PIN_LENGTH) { index ->
                        val isCurrent = focused && index == value.length
                        Box(
                            Modifier
                                .weight(1f)
                                .height(50.dp)
                                .border(1.dp, if (isCurrent) Kurs.colors.accent else Kurs.colors.lineStrong),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                index < value.length -> Box(Modifier.size(10.dp).background(Kurs.colors.text))
                                isCurrent -> Box(Modifier.width(2.dp).height(22.dp).graphicsLayer { alpha = cursorAlpha }.background(Kurs.colors.accent))
                            }
                        }
                    }
                }
            },
        )
    }
}

/** Почему не удалось войти, красным под полями. */
@Composable
private fun LoginErrorText(error: LoginError) {
    val text = when (error) {
        LoginError.InvalidCredentials -> stringResource(R.string.login_error_credentials)
        LoginError.TooManyAttempts -> stringResource(R.string.login_error_attempts)
        is LoginError.Network -> stringResource(R.string.login_error_network)
    }
    Text(text, style = Kurs.type.bodySmall, color = Kurs.colors.danger)
}

/** Разрешения для смены: геопозиция для маршрута от курьера, уведомления о новых заказах (Android 13+). */
private val SHIFT_PERMISSIONS: Array<String> = buildList {
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

private const val BLINK_MS = 500
