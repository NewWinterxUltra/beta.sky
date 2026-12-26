package sky.friends.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** Тот же проект Supabase, что и у сайта (публичный publishable-ключ, доступ режется RLS). */
object SupabaseConfig {
    const val URL = "https://ivvklbhmmzenpsowwhyk.supabase.co"
    const val KEY = "sb_publishable_GddmUPNM1xlB9o5VNj62Sg_jBX1z5V6"
    const val SITE = "https://newwinterxultra.github.io/beta.sky/"
}

val SkyJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    encodeDefaults = true
    isLenient = true
}

class ApiException(val code: Int, val body: String) : Exception("HTTP $code: ${body.take(300)}") {
    /** Текст ошибки сервера (например, из `raise exception` в SQL-функции). */
    val serverMessage: String?
        get() = runCatching {
            SkyJson.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()

    /** Код ошибки из JSON-ответа (PostgREST `code`, GoTrue `error_code`, edge function `error`). */
    val errorCode: String?
        get() = runCatching {
            val o = SkyJson.parseToJsonElement(body).jsonObject
            (o["error"] ?: o["error_code"] ?: o["code"])?.jsonPrimitive?.contentOrNull
        }.getOrNull()
}

class HttpResult(val code: Int, val body: String, val headers: Headers) {
    val ok: Boolean get() = code in 200..299
    fun orThrow(): HttpResult = if (ok) this else throw ApiException(code, body)
}

/** URL-кодирование значения фильтра PostgREST. */
fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

/** Значение для фильтра `in.(...)`. */
fun inList(values: Collection<String>): String =
    enc("(" + values.joinToString(",") { "\"" + it.replace("\"", "") + "\"" } + ")")

/**
 * Небольшой клиент к REST API Supabase: PostgREST, GoTrue и Edge Functions.
 * Сам обновляет access token по refresh token.
 */
class SupabaseClient(private val store: SessionStore) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val refreshLock = Mutex()
    private val base = SupabaseConfig.URL

    private fun nowSec() = System.currentTimeMillis() / 1000
    private fun body(json: JsonElement) = json.toString().toRequestBody(jsonType)

    /* ---------- низкий уровень ---------- */

    private suspend fun call(builder: Request.Builder, token: String?): HttpResult =
        withContext(Dispatchers.IO) {
            builder.header("apikey", SupabaseConfig.KEY)
                .header("Authorization", "Bearer ${token ?: SupabaseConfig.KEY}")
            http.newCall(builder.build()).execute().use { r ->
                HttpResult(r.code, r.body?.string().orEmpty(), r.headers)
            }
        }

    suspend fun accessToken(): String? {
        val s = store.session ?: return null
        if (s.expiresAt - 60 > nowSec()) return s.accessToken
        return refreshLock.withLock {
            val cur = store.session
            when {
                cur == null -> null
                cur.expiresAt - 60 > nowSec() -> cur.accessToken
                else -> runCatching { refresh(cur.refreshToken) }.getOrNull()?.accessToken
            }
        }
    }

    /** Запрос от имени пользователя (или анонимно, если сессии нет); один повтор после 401. */
    private suspend fun authed(builder: Request.Builder): HttpResult {
        val res = call(builder, accessToken())
        if (res.code == 401) {
            val s = store.session ?: return res
            val fresh = runCatching { refreshLock.withLock { refresh(s.refreshToken) } }.getOrNull()
            if (fresh != null) return call(builder, fresh.accessToken)
        }
        return res
    }

    /* ---------- PostgREST ---------- */

    suspend fun get(path: String): String =
        authed(Request.Builder().url("$base/rest/v1/$path").get()).orThrow().body

    suspend fun count(path: String): Int {
        val res = authed(
            Request.Builder().url("$base/rest/v1/$path").head().header("Prefer", "count=exact")
        ).orThrow()
        return res.headers["content-range"]?.substringAfter('/')?.toIntOrNull() ?: 0
    }

    suspend fun insert(table: String, json: JsonElement, returning: Boolean = false): String =
        authed(
            Request.Builder().url("$base/rest/v1/$table").post(body(json))
                .header("Prefer", if (returning) "return=representation" else "return=minimal")
        ).orThrow().body

    suspend fun update(path: String, json: JsonElement) {
        authed(
            Request.Builder().url("$base/rest/v1/$path").patch(body(json)).header("Prefer", "return=minimal")
        ).orThrow()
    }

    suspend fun delete(path: String) {
        authed(
            Request.Builder().url("$base/rest/v1/$path").delete().header("Prefer", "return=minimal")
        ).orThrow()
    }

    /** Вызов SQL-функции: POST /rest/v1/rpc/<name>. */
    suspend fun rpc(name: String, json: JsonElement): String =
        authed(Request.Builder().url("$base/rest/v1/rpc/$name").post(body(json))).orThrow().body

    /* ---------- Edge Functions ---------- */

    /** Без сессии пользователя (вход/регистрация). */
    suspend fun invokeFunction(name: String, json: JsonElement): HttpResult =
        call(Request.Builder().url("$base/functions/v1/$name").post(body(json)), null)

    /** С токеном пользователя (модерация, блокировки). */
    suspend fun invokeFunctionAuthed(name: String, json: JsonElement): HttpResult =
        authed(Request.Builder().url("$base/functions/v1/$name").post(body(json)))

    /* ---------- Storage ---------- */

    /** Загружает файл в bucket `media` и возвращает публичную ссылку (как toStorage() на сайте). */
    suspend fun upload(path: String, content: RequestBody): String {
        authed(
            Request.Builder().url("$base/storage/v1/object/media/$path").post(content)
                .header("x-upsert", "false")
                .header("cache-control", "3600")
        ).orThrow()
        return "$base/storage/v1/object/public/media/$path"
    }

    /* ---------- GoTrue ---------- */

    suspend fun refresh(refreshToken: String): AuthSession {
        val res = call(
            Request.Builder().url("$base/auth/v1/token?grant_type=refresh_token")
                .post(body(buildJsonObject { put("refresh_token", refreshToken) })),
            null,
        )
        if (!res.ok) throw ApiException(res.code, res.body)
        val s = SkyJson.decodeFromString<AuthSession>(res.body).normalized()
        store.session = s
        return s
    }

    suspend fun verifyOtp(email: String, token: String, type: String): AuthSession {
        val res = call(
            Request.Builder().url("$base/auth/v1/verify").post(body(buildJsonObject {
                put("type", type); put("email", email); put("token", token)
            })),
            null,
        ).orThrow()
        return SkyJson.decodeFromString<AuthSession>(res.body).normalized()
    }

    suspend fun sendEmailOtp(email: String) {
        call(
            Request.Builder().url("$base/auth/v1/otp").post(body(buildJsonObject {
                put("email", email); put("create_user", false)
            })),
            null,
        ).orThrow()
    }

    suspend fun recoverPassword(email: String) {
        call(
            Request.Builder().url("$base/auth/v1/recover").post(body(buildJsonObject { put("email", email) })),
            null,
        ).orThrow()
    }

    suspend fun getUser(token: String): AuthUser {
        val res = call(Request.Builder().url("$base/auth/v1/user").get(), token).orThrow()
        return SkyJson.decodeFromString(res.body)
    }

    suspend fun updatePassword(password: String) {
        authed(
            Request.Builder().url("$base/auth/v1/user").put(body(buildJsonObject { put("password", password) }))
        ).orThrow()
    }

    suspend fun logout(token: String?) {
        if (token == null) return
        runCatching {
            call(Request.Builder().url("$base/auth/v1/logout?scope=local").post(body(buildJsonObject { })), token)
        }
    }
}
