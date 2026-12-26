package sky.friends.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class AuthError(message: String) : Exception(message)

/** Шаг, на котором нужен 6-значный код из письма. */
data class OtpStep(
    val email: String,
    /** "email" — вход, "invite" — подтверждение регистрации, "recovery" — сброс пароля */
    val type: String,
    val username: String,
    val password: String?,
    val mustChangePassword: Boolean,
) {
    val maskedEmail: String get() = email.replace(Regex("^(.{2})[^@]*(@.*)$"), "$1••••$2")
}

sealed interface StartupState {
    data object SignedOut : StartupState
    data object Guest : StartupState
    data class SignedIn(val profile: Profile) : StartupState
}

/**
 * Повторяет схему входа сайта:
 * edge function `anonet-auth` (ник + пароль) → одноразовый код на подтверждённую почту → сессия.
 */
class AuthRepository(private val client: SupabaseClient, private val store: SessionStore) {

    private val nickRegex = Regex("^[A-Za-z0-9_]{3,20}$")

    suspend fun restore(): StartupState {
        if (store.guest) return StartupState.Guest
        val session = store.session
        val profile = store.profile
        if (session == null || profile == null) {
            store.clearAccount(); return StartupState.SignedOut
        }
        if (session.expiresAt - 60 < System.currentTimeMillis() / 1000) {
            try {
                client.refresh(session.refreshToken)
            } catch (e: ApiException) {
                if (e.code in 400..499) {
                    store.clearAccount(); return StartupState.SignedOut
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // нет сети — пускаем с сохранённой сессией, токен обновится позже
            }
        }
        val fresh = runCatching { loadOwnProfile(profile.username) }.getOrNull()
        if (fresh != null) store.profile = fresh
        loadRole()
        return StartupState.SignedIn(fresh ?: profile)
    }

    fun continueAsGuest() {
        store.clearAccount()
        store.guest = true
    }

    suspend fun logout() {
        client.logout(store.session?.accessToken)
        store.clearAccount()
    }

    /** Возвращает шаг с кодом из письма (вход всегда двухфакторный, как на сайте). */
    suspend fun start(register: Boolean, rawUsername: String, password: String, rawEmail: String?): OtpStep {
        val username = rawUsername.trim().removePrefix("@")
        val email = rawEmail?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (username.isEmpty() || password.isEmpty()) throw AuthError("Введи ник и пароль")
        if (!nickRegex.matches(username)) throw AuthError("Ник: 3–20 символов, латиница, цифры, _")
        if (register && password.length < 8) throw AuthError("Пароль должен быть не короче 8 символов")
        if (register && (email == null || !isEmail(email))) throw AuthError("Укажи корректный email — он обязателен для регистрации")

        store.clearAccount()
        val res = try {
            client.invokeFunction("anonet-auth", buildJsonObject {
                put("action", if (register) "register" else "login")
                put("username", username)
                put("password", password)
                if (email != null) put("email", email) else put("email", JsonNull)
            })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AuthError("Не удалось выполнить вход. Проверь соединение и попробуй снова.")
        }
        if (res.code == 429) throw AuthError("Слишком много попыток входа. Подожди 60 секунд и попробуй снова.")

        val obj: JsonObject? = runCatching { SkyJson.parseToJsonElement(res.body).jsonObject }.getOrNull()
        fun flag(name: String) = obj?.get(name)?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() } == true

        if (flag("invited") && email != null) {
            return OtpStep(email, "invite", username, password, mustChangePassword = false)
        }
        val sessionEl = obj?.get("session")
        if (!res.ok || sessionEl == null || sessionEl is JsonNull) {
            val code = obj?.get("error")?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
            throw AuthError(errorText(code, username))
        }
        val session = SkyJson.decodeFromJsonElement<AuthSession>(sessionEl).normalized()

        if (flag("email_required")) {
            client.logout(session.accessToken)
            throw AuthError(
                "Этому аккаунту нужно один раз привязать почту. Сделай это на сайте Friends.Sky, " +
                    "а затем войди в приложении."
            )
        }
        val user = session.user ?: runCatching { client.getUser(session.accessToken) }.getOrNull()
        val otpEmail = user?.email?.trim()?.lowercase()
        if (otpEmail.isNullOrEmpty() || otpEmail.endsWith("@accounts.anonet.invalid") || user?.emailConfirmedAt == null) {
            client.logout(session.accessToken)
            throw AuthError("Для входа нужна подтверждённая почта.")
        }
        client.logout(session.accessToken)
        try {
            client.sendEmailOtp(otpEmail)
        } catch (e: ApiException) {
            throw AuthError(
                if (e.body.contains("rate", ignoreCase = true)) "Код уже отправлялся недавно. Подожди минуту и попробуй снова."
                else "Не удалось отправить код на почту."
            )
        }
        return OtpStep(otpEmail, "email", username, null, flag("must_change_password"))
    }

    /** Проверяет код и завершает вход/регистрацию. */
    suspend fun confirm(step: OtpStep, rawCode: String): Profile {
        val code = rawCode.filter { !it.isWhitespace() }
        if (!Regex("^\\d{6}$").matches(code)) throw AuthError("Код должен состоять из 6 цифр.")
        val session = try {
            client.verifyOtp(step.email, code, step.type)
        } catch (e: ApiException) {
            throw AuthError("Неверный или просроченный код. Запроси новый и попробуй ещё раз.")
        }
        store.session = session
        if (step.type == "invite" && step.password != null) {
            runCatching { client.updatePassword(step.password) }
        }
        val profile = runCatching { loadOwnProfile(step.username) }.getOrNull()
        if (profile == null) {
            store.clearAccount()
            throw AuthError("Почта подтверждена, но профиль не найден. Обратись к администратору.")
        }
        store.profile = profile
        store.guest = false
        store.mustChangePassword = step.mustChangePassword
        loadRole()
        return profile
    }

    /* ---------- сброс пароля ---------- */

    suspend fun startRecovery(rawEmail: String): OtpStep {
        val email = rawEmail.trim().lowercase()
        if (!isEmail(email)) throw AuthError("Укажи корректный email")
        try {
            client.recoverPassword(email)
        } catch (e: ApiException) {
            throw AuthError("Не удалось отправить письмо. Проверь email.")
        }
        return OtpStep(email, "recovery", "", null, false)
    }

    suspend fun finishRecovery(step: OtpStep, rawCode: String, newPassword: String) {
        val code = rawCode.filter { !it.isWhitespace() }
        if (!Regex("^\\d{6,8}$").matches(code)) throw AuthError("Введи код из письма (6–8 цифр).")
        if (newPassword.length < 8) throw AuthError("Пароль должен быть не короче 8 символов.")
        val session = try {
            client.verifyOtp(step.email, code, "recovery")
        } catch (e: ApiException) {
            throw AuthError("Неверный или просроченный код. Запроси новый.")
        }
        store.session = session
        try {
            client.updatePassword(newPassword)
        } catch (e: ApiException) {
            throw AuthError("Не удалось сохранить новый пароль.")
        } finally {
            client.logout(session.accessToken)
            store.clearAccount()
        }
    }

    suspend fun changePassword(newPassword: String) {
        if (newPassword.length < 8) throw AuthError("Пароль должен быть не короче 8 символов.")
        client.updatePassword(newPassword)
        store.mustChangePassword = false
    }

    private suspend fun loadOwnProfile(username: String): Profile? {
        val json = client.get(
            "users?select=id,username,bio,avatar,created_at&username=ilike.${enc(username)}&limit=1"
        )
        return SkyJson.decodeFromString<List<Profile>>(json).firstOrNull()
    }

    @kotlinx.serialization.Serializable
    private data class RoleRow(val role: String? = null)

    private suspend fun loadRole() {
        val uid = store.session?.user?.id ?: return
        runCatching {
            val rows = SkyJson.decodeFromString<List<RoleRow>>(
                client.get("account_roles?select=role&auth_user_id=eq.${enc(uid)}&limit=1")
            )
            store.role = rows.firstOrNull()?.role
        }
    }

    private fun isEmail(s: String) = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(s)

    private fun errorText(code: String?, username: String): String = when (code) {
        "username_unavailable" -> "Этот ник уже занят"
        "admin_setup_required" -> "Администратор создаётся отдельно с подтверждением реального email"
        "admin_email_unverified" -> "Для администратора нужен подтверждённый настоящий email"
        "admin_email_required" -> "Укажи настоящий email администратора"
        "email_required" -> "Для регистрации обязательно укажи email"
        "email_unverified" -> "Сначала подтверди email по письму из Friends.Sky"
        "email_in_use_or_invite_failed" -> "Этот email уже используется или письмо не удалось отправить"
        "admin_invite_failed" -> "Не удалось отправить приглашение"
        "server_not_configured" -> "Авторизация ещё не настроена на сервере"
        "account_link_failed" -> "Не удалось безопасно привязать старый аккаунт"
        "legacy_password_reset_required" -> "Старый пароль слишком короткий. Нужен сброс пароля через администратора"
        "password_too_short" -> "Пароль должен быть не короче 8 символов"
        "rate_limited" -> "Письмо уже отправлялось. Используй последнее письмо; повторный код можно запросить через час"
        "registration_failed" -> "Не удалось создать аккаунт"
        "account_banned" -> "Аккаунт заблокирован администратором"
        "invalid_credentials" ->
            if (username.equals("newwinterxultra", true)) "Старый пароль больше не действует. Нажми «Забыли пароль?»"
            else "Неверный ник или пароль"
        else -> "Сервер авторизации недоступен"
    }
}
