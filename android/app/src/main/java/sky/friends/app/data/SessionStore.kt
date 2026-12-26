package sky.friends.app.data

import android.content.Context
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/** Сессия Supabase, профиль и настройки приложения (приватные SharedPreferences). */
class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("friends_sky", Context.MODE_PRIVATE)

    @Volatile private var cachedSession: AuthSession? = read("session")
    @Volatile private var cachedProfile: Profile? = read("profile")

    var session: AuthSession?
        get() = cachedSession
        set(value) {
            cachedSession = value
            write("session", value?.let { SkyJson.encodeToString(it) })
        }

    var profile: Profile?
        get() = cachedProfile
        set(value) {
            cachedProfile = value
            write("profile", value?.let { SkyJson.encodeToString(it) })
        }

    /** "admin" или null — из таблицы account_roles. */
    var role: String?
        get() = prefs.getString("role", null)
        set(v) = prefs.edit().apply { if (v == null) remove("role") else putString("role", v) }.apply()

    var guest: Boolean
        get() = prefs.getBoolean("guest", false)
        set(v) = prefs.edit().putBoolean("guest", v).apply()

    var mustChangePassword: Boolean
        get() = prefs.getBoolean("must_change_password", false)
        set(v) = prefs.edit().putBoolean("must_change_password", v).apply()

    /** "system" | "light" | "dark" */
    var themeMode: String
        get() = prefs.getString("theme_mode", "system") ?: "system"
        set(v) = prefs.edit().putString("theme_mode", v).apply()

    var dynamicColor: Boolean
        get() = prefs.getBoolean("dynamic_color", false)
        set(v) = prefs.edit().putBoolean("dynamic_color", v).apply()

    fun clearAccount() {
        session = null
        profile = null
        role = null
        guest = false
        mustChangePassword = false
    }

    private inline fun <reified T> read(key: String): T? =
        prefs.getString(key, null)?.let { runCatching { SkyJson.decodeFromString<T>(it) }.getOrNull() }

    private fun write(key: String, value: String?) {
        prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }
}
