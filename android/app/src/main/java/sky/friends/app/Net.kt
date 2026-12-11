package sky.friends.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ApiError(msg: String, val code: Int = 0) : Exception(msg)

/** Supabase: та же база, что и у сайта. Вход — через функцию anonet-auth. */
object Net {
    const val URL = "https://ivvklbhmmzenpsowwhyk.supabase.co"
    const val KEY = "sb_publishable_GddmUPNM1xlB9o5VNj62Sg_jBX1z5V6"
    private val JSON = "application/json".toMediaType()
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS).build()

    private lateinit var prefs: android.content.SharedPreferences
    private val lock = Mutex()

    fun init(ctx: Context) { prefs = ctx.getSharedPreferences("sky", Context.MODE_PRIVATE) }

    val me: String get() = prefs.getString("user", "") ?: ""
    val loggedIn: Boolean get() = me.isNotEmpty() && (prefs.getString("rt", "") ?: "").isNotEmpty()
    private var access: String
        get() = prefs.getString("at", "") ?: ""
        set(v) { prefs.edit().putString("at", v).apply() }
    private val expiresAt: Long get() = prefs.getLong("exp", 0)

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun saveSession(user: String, s: JSONObject) {
        val exp = if (s.has("expires_at")) s.optLong("expires_at") * 1000 else System.currentTimeMillis() + s.optLong("expires_in", 3600) * 1000
        prefs.edit().putString("user", user).putString("at", s.getString("access_token"))
            .putString("rt", s.getString("refresh_token")).putLong("exp", exp).apply()
    }

    fun logout() { prefs.edit().remove("user").remove("at").remove("rt").remove("exp").apply() }

    private fun exec(req: Request): String {
        http.newCall(req).execute().use { r ->
            val body = r.body?.string() ?: ""
            if (!r.isSuccessful) {
                val msg = try { val o = JSONObject(body); o.optString("message").ifEmpty { o.optString("error_description").ifEmpty { o.optString("error") } } } catch (e: Exception) { "" }
                throw ApiError(msg.ifEmpty { "Ошибка сервера (${r.code})" }, r.code)
            }
            return body
        }
    }

    suspend fun login(user: String, pass: String): Unit = withContext(Dispatchers.IO) {
        val body = JSONObject().put("action", "login").put("username", user).put("password", pass).put("email", JSONObject.NULL)
        val req = Request.Builder().url("$URL/functions/v1/anonet-auth")
            .header("apikey", KEY).header("Authorization", "Bearer $KEY")
            .post(body.toString().toRequestBody(JSON)).build()
        val r = http.newCall(req).execute()
        val txt = r.body?.string() ?: ""
        val o = try { JSONObject(txt) } catch (e: Exception) { JSONObject() }
        if (r.code == 429) throw ApiError("Слишком много попыток. Подожди минуту и попробуй снова.")
        val s = o.optJSONObject("session")
        if (!r.isSuccessful || s == null) {
            val code = o.optString("error")
            throw ApiError(when (code) {
                "invalid_credentials" -> "Неверный ник или пароль"
                "account_banned" -> "Аккаунт заблокирован администратором"
                "email_unverified" -> "Сначала подтверди email по письму из Friends.Sky"
                "legacy_password_reset_required" -> "Старый пароль нужно сбросить — сделай это на сайте"
                "" -> "Не удалось войти (${r.code})"
                else -> "Не удалось войти: $code"
            })
        }
        saveSession(user, s)
    }

    /** Действующий токен; обновляет его заранее, за минуту до истечения. */
    suspend fun token(): String = lock.withLock {
        if (access.isNotEmpty() && System.currentTimeMillis() < expiresAt - 60_000) return access
        val rt = prefs.getString("rt", "") ?: ""
        if (rt.isEmpty()) throw ApiError("Нужно войти", 401)
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url("$URL/auth/v1/token?grant_type=refresh_token").header("apikey", KEY)
                .post(JSONObject().put("refresh_token", rt).toString().toRequestBody(JSON)).build()
            val r = http.newCall(req).execute()
            val txt = r.body?.string() ?: ""
            if (r.code == 400 || r.code == 401) { logout(); throw ApiError("Сессия истекла — войди снова", 401) }
            if (!r.isSuccessful) throw ApiError("Нет связи с сервером", r.code)
            saveSession(me, JSONObject(txt))
        }
        access
    }

    private suspend fun authed(path: String): Request.Builder =
        Request.Builder().url("$URL$path").header("apikey", KEY).header("Authorization", "Bearer ${token()}")

    suspend fun get(path: String): JSONArray = withContext(Dispatchers.IO) {
        val t = exec(authed("/rest/v1/$path").header("Accept", "application/json").get().build())
        if (t.isBlank()) JSONArray() else JSONArray(t)
    }

    suspend fun insert(table: String, row: JSONObject): JSONObject? = withContext(Dispatchers.IO) {
        val t = exec(authed("/rest/v1/$table").header("Prefer", "return=representation")
            .post(row.toString().toRequestBody(JSON)).build())
        try { JSONArray(t).optJSONObject(0) } catch (e: Exception) { null }
    }

    suspend fun patch(path: String, row: JSONObject) = withContext(Dispatchers.IO) {
        exec(authed("/rest/v1/$path").header("Prefer", "return=minimal")
            .patch(row.toString().toRequestBody(JSON)).build())
    }

    suspend fun delete(path: String) = withContext(Dispatchers.IO) {
        exec(authed("/rest/v1/$path").header("Prefer", "return=minimal").delete().build())
    }

    suspend fun rpc(fn: String, args: JSONObject = JSONObject()): String = withContext(Dispatchers.IO) {
        exec(authed("/rest/v1/rpc/$fn").post(args.toString().toRequestBody(JSON)).build())
    }

    /** Сигнал собеседнику — тот же канал anon-sig-<ник>, что слушает сайт. */
    suspend fun signal(to: String, payload: JSONObject): Boolean = withContext(Dispatchers.IO) {
        try {
            payload.put("from", me).put("to", to)
            val msg = JSONObject().put("topic", "anon-sig-$to").put("event", "m").put("payload", payload).put("private", false)
            exec(authed("/realtime/v1/api/broadcast").post(JSONObject().put("messages", JSONArray().put(msg)).toString().toRequestBody(JSON)).build())
            true
        } catch (e: Exception) { false }
    }
}
