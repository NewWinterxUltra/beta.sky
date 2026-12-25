package sky.friends.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.AuthError
import sky.friends.app.data.OtpStep
import sky.friends.app.data.Profile
import sky.friends.app.ui.components.ConnectedToggleGroup

class AuthViewModel : ViewModel() {
    var register by mutableStateOf(false)
    var username by mutableStateOf("")
    var password by mutableStateOf("")
    var email by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    var otp by mutableStateOf<OtpStep?>(null)
        private set
    var otpError by mutableStateOf<String?>(null)

    var recoveryOpen by mutableStateOf(false)
    var recoveryStep by mutableStateOf<OtpStep?>(null)
        private set
    var recoveryError by mutableStateOf<String?>(null)

    private suspend fun guarded(onError: (String) -> Unit, block: suspend () -> Unit) {
        busy = true
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthError) {
            onError(e.message ?: "Ошибка")
        } catch (e: Exception) {
            onError("Не удалось выполнить запрос. Проверь соединение и попробуй снова.")
        } finally {
            busy = false
        }
    }

    fun submit() = viewModelScope.launch {
        error = null
        guarded({ error = it }) { otp = Sky.auth.start(register, username, password, email) }
    }

    fun confirm(code: String, onDone: (Profile) -> Unit) = viewModelScope.launch {
        val step = otp ?: return@launch
        otpError = null
        guarded({ otpError = it }) {
            val profile = Sky.auth.confirm(step, code)
            otp = null
            password = ""
            onDone(profile)
        }
    }

    fun cancelOtp() {
        otp = null
        otpError = null
        error = "Вход не завершён: введи код из письма."
    }

    fun startRecovery(mail: String) = viewModelScope.launch {
        recoveryError = null
        guarded({ recoveryError = it }) { recoveryStep = Sky.auth.startRecovery(mail) }
    }

    fun finishRecovery(code: String, newPassword: String) = viewModelScope.launch {
        val step = recoveryStep ?: return@launch
        recoveryError = null
        guarded({ recoveryError = it }) {
            Sky.auth.finishRecovery(step, code, newPassword)
            closeRecovery()
            error = "Пароль изменён. Теперь войди с новым паролем."
        }
    }

    fun closeRecovery() {
        recoveryOpen = false
        recoveryStep = null
        recoveryError = null
    }
}

@Composable
fun AuthScreen(onSignedIn: (Profile) -> Unit, onGuest: () -> Unit) {
    val vm: AuthViewModel = viewModel()
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    Column(
        Modifier
            .fillMaxSize()
            .background(cs.surface)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HeroShapes()
        Spacer(Modifier.height(20.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = cs.onSurface)) { append("Friends") }
                withStyle(SpanStyle(color = cs.primary)) { append(".Sky") }
            },
            style = MaterialTheme.typography.displaySmall,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Твоя сеть. Твои правила. Твоя анонимность.",
            style = MaterialTheme.typography.bodyLarge,
            color = cs.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))

        ConnectedToggleGroup(
            options = listOf("Вход", "Регистрация"),
            selected = if (vm.register) 1 else 0,
            onSelect = { vm.register = it == 1; vm.error = null },
        )
        Spacer(Modifier.height(16.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = vm.username,
                onValueChange = { vm.username = it.trim() },
                label = { Text("Ник") },
                leadingIcon = { Icon(Icons.Filled.AlternateEmail, null) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedVisibility(
                visible = vm.register,
                enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                OutlinedTextField(
                    value = vm.email,
                    onValueChange = { vm.email = it.trim() },
                    label = { Text("Email (обязательно)") },
                    leadingIcon = { Icon(Icons.Filled.Email, null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = vm.password,
                onValueChange = { vm.password = it },
                label = { Text(if (vm.register) "Пароль (минимум 8 символов)" else "Пароль") },
                leadingIcon = { Icon(Icons.Filled.Lock, null) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        vm.error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = cs.error, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(20.dp))

        Button(
            onClick = { vm.submit() },
            enabled = !vm.busy,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            if (vm.busy && vm.otp == null && !vm.recoveryOpen) {
                LoadingIndicator(Modifier.size(28.dp), color = cs.onPrimary)
            } else {
                Text(if (vm.register) "Создать аккаунт" else "Войти", style = MaterialTheme.typography.titleMedium)
            }
        }
        TextButton(onClick = { vm.recoveryOpen = true }) { Text("Забыли пароль? Получить код на email") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onGuest, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Visibility, null)
            Spacer(Modifier.size(8.dp))
            Text("Смотреть как гость")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Гостевой режим — только просмотр. Для публикаций и сообщений создай аккаунт.",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )
    }

    vm.otp?.let { step ->
        CodeDialog(
            title = if (step.type == "invite") "Код из письма-приглашения" else "Проверь почту",
            text = "Мы отправили код на ${step.maskedEmail}. Введи 6 цифр, чтобы завершить ${if (step.type == "invite") "регистрацию" else "вход"}.",
            error = vm.otpError,
            busy = vm.busy,
            onConfirm = { vm.confirm(it, onSignedIn) },
            onDismiss = vm::cancelOtp,
        )
    }

    if (vm.recoveryOpen) RecoveryDialog(vm)
}

/** Анимированная композиция из форм MaterialShapes. */
@Composable
private fun HeroShapes() {
    val cs = MaterialTheme.colorScheme
    val t = rememberInfiniteTransition(label = "hero")
    val rotation by t.animateFloat(
        0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "rot",
    )
    val bob by t.animateFloat(
        -6f, 6f, infiniteRepeatable(tween(2_600), RepeatMode.Reverse), label = "bob",
    )
    Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(150.dp).graphicsLayer { rotationZ = rotation }
                .clip(MaterialShapes.Cookie12Sided.toShape()).background(cs.primaryContainer)
        )
        Box(
            Modifier.size(64.dp).align(Alignment.TopEnd).offset(y = bob.dp)
                .graphicsLayer { rotationZ = -rotation * 1.5f }
                .clip(MaterialShapes.Sunny.toShape()).background(cs.tertiaryContainer)
        )
        Box(
            Modifier.size(48.dp).align(Alignment.BottomStart).offset(y = (-bob).dp)
                .clip(MaterialShapes.Clover4Leaf.toShape()).background(cs.secondaryContainer)
        )
        Box(
            Modifier.size(72.dp).clip(MaterialShapes.Flower.toShape()).background(cs.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text("✦", style = MaterialTheme.typography.headlineMedium, color = cs.onPrimary)
        }
    }
}

@Composable
private fun CodeDialog(
    title: String,
    text: String,
    error: String?,
    busy: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text)
                OutlinedTextField(
                    value = code,
                    onValueChange = { v -> code = v.filter { it.isDigit() }.take(8) },
                    placeholder = { Text("123456") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = { error?.let { Text(it) } },
                    textStyle = MaterialTheme.typography.headlineSmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(code) }, enabled = !busy && code.length >= 6) {
                if (busy) LoadingIndicator(Modifier.size(24.dp)) else Text("Подтвердить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun RecoveryDialog(vm: AuthViewModel) {
    var mail by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    val step = vm.recoveryStep
    AlertDialog(
        onDismissRequest = vm::closeRecovery,
        title = { Text(if (step == null) "Восстановление пароля" else "Код восстановления") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (step == null) {
                    Text("Введи email, привязанный к аккаунту Friends.Sky.")
                    OutlinedTextField(
                        value = mail, onValueChange = { mail = it.trim() },
                        label = { Text("Email") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    )
                } else {
                    Text("Введи код из письма, отправленного на ${step.email}, и новый пароль.")
                    OutlinedTextField(
                        value = code, onValueChange = { v -> code = v.filter { it.isDigit() }.take(8) },
                        label = { Text("Код") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    OutlinedTextField(
                        value = newPassword, onValueChange = { newPassword = it },
                        label = { Text("Новый пароль (от 8 символов)") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                }
                vm.recoveryError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(
                enabled = !vm.busy,
                onClick = { if (step == null) vm.startRecovery(mail) else vm.finishRecovery(code, newPassword) },
            ) {
                if (vm.busy) LoadingIndicator(Modifier.size(24.dp))
                else Text(if (step == null) "Получить код" else "Сохранить пароль")
            }
        },
        dismissButton = { TextButton(onClick = vm::closeRecovery) { Text("Отмена") } },
    )
}
