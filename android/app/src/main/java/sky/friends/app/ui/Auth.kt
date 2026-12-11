package sky.friends.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import sky.friends.app.Net

private enum class Mode { LOGIN, REGISTER, REG_CODE, RECOVER, REC_CODE }

private val NICK = Regex("^[A-Za-z0-9_]{3,20}$")
private val MAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

@Composable
fun LoginScreen(onDone: () -> Unit) {
    var mode by remember { mutableStateOf(Mode.LOGIN) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme

    fun go(block: suspend () -> Unit) {
        if (busy) return
        busy = true; err = ""
        scope.launch { try { block() } catch (e: Exception) { err = e.message ?: "Ошибка" }; busy = false }
    }
    fun submit() {
        when (mode) {
            Mode.LOGIN -> {
                if (user.isEmpty() || pass.isEmpty()) { err = "Введи ник и пароль"; return }
                go { Net.login(user, pass); onDone() }
            }
            Mode.REGISTER -> {
                if (!NICK.matches(user)) { err = "Ник: 3–20 символов — латиница, цифры, _"; return }
                if (!MAIL.matches(email.trim())) { err = "Укажи настоящий email — на него придёт код"; return }
                if (pass.length < 8) { err = "Пароль должен быть не короче 8 символов"; return }
                go {
                    if (Net.register(user, pass, email.trim().lowercase())) onDone()
                    else { info = "Мы отправили код на ${mask(email)}. Введи 6 цифр из последнего письма."; code = ""; mode = Mode.REG_CODE }
                }
            }
            Mode.REG_CODE -> {
                val c = code.filter { it.isDigit() }
                if (c.length != 6) { err = "Код — это 6 цифр из письма"; return }
                go { Net.confirmRegistration(user, pass, email.trim().lowercase(), c); onDone() }
            }
            Mode.RECOVER -> {
                if (!MAIL.matches(email.trim())) { err = "Укажи email, привязанный к аккаунту"; return }
                go { Net.sendRecovery(email.trim().lowercase()); info = "Код отправлен на ${mask(email)}. Введи его и придумай новый пароль."; code = ""; pass = ""; mode = Mode.REC_CODE }
            }
            Mode.REC_CODE -> {
                val c = code.filter { it.isDigit() }
                if (c.length !in 6..8) { err = "Введи код из письма (6–8 цифр)"; return }
                if (pass.length < 8) { err = "Новый пароль — не короче 8 символов"; return }
                go { Net.finishRecovery(email.trim().lowercase(), c, pass); onDone() }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(cs.primaryContainer, cs.surface, cs.tertiaryContainer.copy(alpha = .6f))))) {
        Box(Modifier.size(320.dp).graphicsLayer { translationX = -120f; translationY = -80f }.clip(CircleShape).background(cs.primary.copy(alpha = .14f)))
        Box(Modifier.size(260.dp).align(Alignment.BottomEnd).graphicsLayer { translationX = 90f; translationY = 60f }.clip(CircleShape).background(cs.tertiary.copy(alpha = .14f)))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center) {
            Spacer(Modifier.height(40.dp))
            Text("Friends.Sky", style = MaterialTheme.typography.displaySmall, color = cs.primary, modifier = Modifier.stagger(0))
            Spacer(Modifier.height(6.dp))
            Text("Твоя сеть. Твои правила.", style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant, modifier = Modifier.stagger(1))
            Spacer(Modifier.height(24.dp))
            Column(Modifier.stagger(2).clip(RoundedCornerShape(32.dp)).background(cs.surfaceContainerLowest.copy(alpha = .88f)).padding(20.dp)) {
                if (mode == Mode.LOGIN || mode == Mode.REGISTER) {
                    // переключатель «Вход / Регистрация» с бегунком
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(cs.surfaceContainerHigh).padding(4.dp)) {
                        listOf(Mode.LOGIN to "Вход", Mode.REGISTER to "Регистрация").forEach { (m, t) ->
                            val on = mode == m
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (on) cs.primary else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { mode = m; err = "" }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text(t, color = if (on) cs.onPrimary else cs.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                AnimatedContent(mode, transitionSpec = {
                    (fadeIn(Motion.effects()) + slideInVertically(Motion.spatial()) { it / 6 } + scaleIn(Motion.spatial(), .96f)) togetherWith fadeOut(Motion.effects()) using SizeTransform(clip = false)
                }, label = "mode") { m ->
                    Column {
                        when (m) {
                            Mode.LOGIN -> {
                                Field(user, { user = it.trim().removePrefix("@") }, "Ник", prefix = "@", type = KeyboardType.Ascii)
                                Field(pass, { pass = it }, "Пароль", password = true, last = true) { submit() }
                            }
                            Mode.REGISTER -> {
                                Field(user, { user = it.trim().removePrefix("@") }, "Ник (латиница, цифры, _)", prefix = "@", type = KeyboardType.Ascii)
                                Field(email, { email = it.trim() }, "Email — придёт код", type = KeyboardType.Email)
                                Field(pass, { pass = it }, "Пароль (от 8 символов)", password = true, last = true) { submit() }
                            }
                            Mode.REG_CODE, Mode.REC_CODE -> {
                                Text(if (m == Mode.REG_CODE) "Подтверди почту" else "Новый пароль", style = MaterialTheme.typography.titleLarge)
                                Text(info, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
                                Field(code, { code = it.filter { c -> c.isDigit() }.take(8) }, "Код из письма", type = KeyboardType.NumberPassword, last = m == Mode.REG_CODE) { submit() }
                                if (m == Mode.REC_CODE) Field(pass, { pass = it }, "Новый пароль (от 8 символов)", password = true, last = true) { submit() }
                            }
                            Mode.RECOVER -> {
                                Text("Восстановление пароля", style = MaterialTheme.typography.titleLarge)
                                Text("Введи email, привязанный к аккаунту — пришлём код.", color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
                                Field(email, { email = it.trim() }, "Email", type = KeyboardType.Email, last = true) { submit() }
                            }
                        }
                    }
                }
                AnimatedVisibility(err.isNotEmpty()) { Text(err, color = cs.error, modifier = Modifier.padding(top = 4.dp, start = 4.dp, bottom = 4.dp)) }
                Spacer(Modifier.height(12.dp))
                MorphButton(onClick = { submit() }, modifier = Modifier.fillMaxWidth()) {
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = LocalContentColor.current, strokeWidth = 3.dp)
                    else Text(when (mode) { Mode.LOGIN -> "Войти"; Mode.REGISTER -> "Создать аккаунт"; Mode.REG_CODE -> "Подтвердить"; Mode.RECOVER -> "Получить код"; Mode.REC_CODE -> "Сохранить пароль" })
                }
                Spacer(Modifier.height(6.dp))
                val link = when (mode) { Mode.LOGIN -> "Забыл пароль?"; Mode.REGISTER -> ""; else -> "← Назад ко входу" }
                if (link.isNotEmpty()) Text(link, color = cs.primary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).clickable { err = ""; mode = if (mode == Mode.LOGIN) Mode.RECOVER else Mode.LOGIN }.padding(12.dp))
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

private fun mask(e: String) = e.trim().replace(Regex("^(.{2})[^@]*(@.*)$"), "$1••••$2")

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, prefix: String? = null, password: Boolean = false,
                  type: KeyboardType = KeyboardType.Text, last: Boolean = false, onGo: () -> Unit = {}) {
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(20.dp),
        prefix = prefix?.let { p -> { Text(p) } },
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else type, imeAction = if (last) ImeAction.Done else ImeAction.Next),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onGo() }),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
}
