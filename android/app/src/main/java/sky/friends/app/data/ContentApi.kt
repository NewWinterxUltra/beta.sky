package sky.friends.app.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Куда пишутся комментарии: у постов, видео и мемов разные таблицы. */
enum class CommentTarget(val table: String, val key: String) {
    Post("comments", "post_id"),
    Video("video_comments", "video_id"),
    Meme("meme_comments", "meme_id"),
}

/** Тело запроса, которое читает файл по Uri потоком (видео не грузим в память целиком). */
class UriRequestBody(private val context: Context, private val uri: Uri, private val mime: String) : RequestBody() {
    override fun contentType(): MediaType? = mime.toMediaTypeOrNull()
    override fun contentLength(): Long =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)

    override fun writeTo(sink: BufferedSink) {
        context.contentResolver.openInputStream(uri)?.use { input -> sink.writeAll(input.source()) }
            ?: throw java.io.IOException("Не удалось открыть файл")
    }
}

data class VideoProbe(val durationSec: Int, val width: Int, val height: Int, val thumb: String?)

/** Видео, мемы, опросы, просмотры, теги, новости, сохранённое, истории, блокировки. */
class ContentApi(private val c: SupabaseClient, private val store: SessionStore) {

    private val me: String? get() = if (store.session != null) store.profile?.username else null
    private fun requireMe(): String = me ?: throw AuthError("Войди в аккаунт, чтобы сделать это")
    private inline fun <reified T> decode(s: String): T = SkyJson.decodeFromString(s)

    /* ================= Комментарии (общие) ================= */

    suspend fun comments(target: CommentTarget, id: String): List<Comment> =
        decode(c.get("${target.table}?select=*&${target.key}=eq.${enc(id)}&order=created_at.asc"))

    suspend fun addComment(target: CommentTarget, id: String, text: String): Comment {
        val m = requireMe()
        val json = c.insert(target.table, buildJsonArray {
            addJsonObject {
                put(target.key, id)
                put("author_username", m)
                put("author_avatar", store.profile?.avatar ?: "")
                put("text", text)
            }
        }, returning = true)
        return decode<List<Comment>>(json).first()
    }

    suspend fun deleteComment(target: CommentTarget, commentId: String) =
        c.delete("${target.table}?id=eq.${enc(commentId)}")

    private suspend fun countBy(table: String, key: String, ids: List<String>): Map<String, Int> {
        if (ids.isEmpty()) return emptyMap()
        val rows: List<Map<String, kotlinx.serialization.json.JsonElement>> =
            decode(c.get("$table?select=$key&$key=in.${inList(ids)}"))
        return rows.mapNotNull { r -> r[key]?.let { (it as? JsonPrimitive)?.content } }.groupingBy { it }.eachCount()
    }

    /* ================= net.moments (видео) ================= */

    suspend fun videos(): List<Video> = decode(c.get("videos?select=*&order=created_at.desc&limit=60"))

    suspend fun userVideos(username: String): List<Video> =
        decode(c.get("videos?select=*&author_username=eq.${enc(username)}&order=created_at.desc&limit=60"))

    suspend fun videosByIds(ids: List<String>): List<Video> =
        if (ids.isEmpty()) emptyList() else decode(c.get("videos?select=*&id=in.${inList(ids)}"))

    suspend fun videoLikedIds(): Set<String> {
        val m = me ?: return emptySet()
        return decode<List<VideoIdRow>>(c.get("video_likes?select=video_id&username=eq.${enc(m)}"))
            .mapNotNull { it.videoId }.toSet()
    }

    suspend fun videoCommentCounts(ids: List<String>) = countBy("video_comments", "video_id", ids)

    suspend fun setVideoLike(id: String, like: Boolean): Int {
        val m = requireMe()
        if (like) {
            try {
                c.insert("video_likes", buildJsonArray { addJsonObject { put("video_id", id); put("username", m) } })
            } catch (e: ApiException) {
                if (e.code != 409) throw e
            }
        } else {
            c.delete("video_likes?video_id=eq.${enc(id)}&username=eq.${enc(m)}")
        }
        return c.count("video_likes?select=video_id&video_id=eq.${enc(id)}")
    }

    suspend fun countVideoView(id: String) {
        runCatching { c.rpc("anonet_increment_video_views", buildJsonObject { put("p_video_id", id) }) }
    }

    suspend fun deleteVideo(id: String) {
        val m = requireMe()
        runCatching { c.delete("video_likes?video_id=eq.${enc(id)}") }
        c.delete("videos?id=eq.${enc(id)}&author_username=eq.${enc(m)}")
    }

    /** Длительность, размер и кадр-обложка (JPEG data URL, ширина 360 — как на сайте). */
    suspend fun probeVideo(context: Context, uri: Uri): VideoProbe = withContext(Dispatchers.IO) {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            val dur = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000
            var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
            val frame = r.getFrameAtTime(minOf(1_000_000L, dur * 500_000L), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            val thumb = frame?.let { f ->
                val scale = 360f / f.width.coerceAtLeast(1)
                val small = Bitmap.createScaledBitmap(f, 360, (f.height * scale).roundToInt().coerceAtLeast(1), true)
                val out = ByteArrayOutputStream()
                small.compress(Bitmap.CompressFormat.JPEG, 62, out)
                "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }
            VideoProbe(dur.toInt(), w, h, thumb)
        } catch (e: Exception) {
            VideoProbe(0, 0, 0, null)
        } finally {
            runCatching { r.release() }
        }
    }

    /** Загрузка файла в Storage: путь <auth uid>/<kind>/<время>-<случайное>.<ext>, как toStorage(). */
    suspend fun uploadFile(context: Context, uri: Uri, kind: String): String {
        val uid = store.session?.user?.id ?: throw AuthError("Войди в аккаунт")
        val mime = context.contentResolver.getType(uri) ?: "video/mp4"
        val ext = (MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "mp4")
            .filter { it.isLetterOrDigit() }.take(5).ifEmpty { "mp4" }
        val rnd = (1..6).map { "abcdefghijklmnopqrstuvwxyz0123456789".random() }.joinToString("")
        val path = "$uid/$kind/${System.currentTimeMillis()}-$rnd.$ext"
        return c.upload(path, UriRequestBody(context, uri, mime))
    }

    suspend fun createVideo(title: String, description: String, url: String, thumb: String?, duration: Int, long: Boolean): Video {
        val m = requireMe()
        fun row(withOrientation: Boolean) = buildJsonArray {
            addJsonObject {
                put("author_username", m)
                put("author_avatar", store.profile?.avatar ?: "")
                put("title", title)
                put("description", description)
                put("url", url)
                put("thumb", thumb ?: "")
                put("duration", duration)
                if (withOrientation) put("orientation", if (long) "long" else "short")
                put("likes", 0)
                put("views", 0)
            }
        }
        val json = try {
            c.insert("videos", row(true), returning = true)
        } catch (e: ApiException) {
            if (e.body.contains("orientation", true) || e.body.contains("column", true)) c.insert("videos", row(false), returning = true)
            else throw e
        }
        return decode<List<Video>>(json).first()
    }

    suspend fun createStory(kind: String, image: String, url: String, caption: String) {
        val m = requireMe()
        c.insert("stories", buildJsonArray {
            addJsonObject {
                put("author_username", m)
                put("author_avatar", store.profile?.avatar ?: "")
                put("kind", kind)
                put("image", image)
                put("url", url)
                put("caption", caption)
            }
        })
    }

    /* ================= local.memes ================= */

    /** filter: "all", "top" (лучшее за неделю) или тег: "лор", "кринж", "классика". */
    suspend fun memes(filter: String): List<Meme> {
        val q = StringBuilder("memes?select=*")
        when (filter) {
            "top" -> q.append("&created_at=gte.${enc(Instant.now().minus(7, ChronoUnit.DAYS).toString())}")
                .append("&order=likes.desc,reposts.desc,created_at.desc")
            "all" -> q.append("&order=created_at.desc")
            else -> q.append("&tag=eq.${enc(filter)}&order=created_at.desc")
        }
        q.append("&limit=50")
        return decode(c.get(q.toString()))
    }

    suspend fun memesByIds(ids: List<String>): List<Meme> =
        if (ids.isEmpty()) emptyList() else decode(c.get("memes?select=*&id=in.${inList(ids)}"))

    suspend fun memeLikedIds(): Set<String> {
        val m = me ?: return emptySet()
        return decode<List<MemeIdRow>>(c.get("meme_likes?select=meme_id&username=eq.${enc(m)}")).mapNotNull { it.memeId }.toSet()
    }

    suspend fun memeRepostedIds(): Set<String> {
        val m = me ?: return emptySet()
        return decode<List<MemeIdRow>>(c.get("meme_reposts?select=meme_id&username=eq.${enc(m)}")).mapNotNull { it.memeId }.toSet()
    }

    suspend fun memeCommentCounts(ids: List<String>) = countBy("meme_comments", "meme_id", ids)

    private suspend fun memeCounters(id: String): Meme? =
        decode<List<Meme>>(c.get("memes?select=id,likes,reposts&id=eq.${enc(id)}&limit=1")).firstOrNull()

    suspend fun setMemeLike(id: String, like: Boolean): Int? {
        val m = requireMe()
        if (like) {
            try {
                c.insert("meme_likes", buildJsonArray { addJsonObject { put("meme_id", id); put("username", m) } })
            } catch (e: ApiException) {
                if (e.code != 409) throw e
            }
        } else {
            c.delete("meme_likes?meme_id=eq.${enc(id)}&username=eq.${enc(m)}")
        }
        return runCatching { memeCounters(id)?.likes }.getOrNull()
    }

    /** Репост мема: отметка + пост «😄 Заголовок» с картинкой в ленте, как на сайте. */
    suspend fun setMemeRepost(meme: Meme, on: Boolean): Int? {
        val m = requireMe()
        val content = "\uD83D\uDE04 " + meme.title
        if (on) {
            c.insert("meme_reposts", buildJsonArray { addJsonObject { put("meme_id", meme.id); put("username", m) } })
            c.insert("posts", buildJsonArray {
                addJsonObject {
                    put("author_username", m)
                    put("author_avatar", store.profile?.avatar ?: "")
                    put("content", content)
                    put("image", meme.image)
                    put("repost_from", meme.author)
                    put("likes", 0)
                    put("reposts", 0)
                }
            })
        } else {
            c.delete("meme_reposts?meme_id=eq.${enc(meme.id)}&username=eq.${enc(m)}")
            val q = StringBuilder("posts?select=id&author_username=eq.${enc(m)}&repost_from=eq.${enc(meme.author)}")
            q.append("&content=eq.${enc(content)}")
            if (meme.image.length < 1500) q.append("&image=eq.${enc(meme.image)}")
            q.append("&order=created_at.desc&limit=1")
            decode<List<IdRow>>(c.get(q.toString())).firstOrNull()?.id?.let { pid ->
                val p = enc(pid)
                runCatching { c.delete("comments?post_id=eq.$p") }
                runCatching { c.delete("post_likes?post_id=eq.$p") }
                runCatching { c.delete("post_reposts?post_id=eq.$p") }
                c.delete("posts?id=eq.$p&author_username=eq.${enc(m)}")
            }
        }
        return runCatching { memeCounters(meme.id)?.reposts }.getOrNull()
    }

    suspend fun createMeme(title: String, image: String, origin: String, meaning: String, lore: String, tag: String): Meme {
        val m = requireMe()
        val json = c.insert("memes", buildJsonArray {
            addJsonObject {
                put("author_username", m)
                put("author_avatar", store.profile?.avatar ?: "")
                put("title", title)
                put("image", image)
                put("origin", origin)
                put("meaning", meaning)
                put("lore", lore)
                put("tag", tag)
            }
        }, returning = true)
        return decode<List<Meme>>(json).first()
    }

    suspend fun deleteMeme(id: String) = c.delete("memes?id=eq.${enc(id)}")

    /* ================= Сохранённое ================= */

    suspend fun savedIds(kind: String): Set<String> {
        val m = me ?: return emptySet()
        return decode<List<SavedRow>>(c.get("saved_items?select=kind,item_id&username=eq.${enc(m)}&kind=eq.${enc(kind)}"))
            .mapNotNull { it.itemId }.toSet()
    }

    suspend fun setSaved(kind: String, id: String, on: Boolean) {
        val m = requireMe()
        if (on) {
            try {
                c.insert("saved_items", buildJsonArray {
                    addJsonObject { put("username", m); put("kind", kind); put("item_id", id) }
                })
            } catch (e: ApiException) {
                if (e.code != 409) throw e
            }
        } else {
            c.delete("saved_items?username=eq.${enc(m)}&kind=eq.${enc(kind)}&item_id=eq.${enc(id)}")
        }
    }

    suspend fun savedAll(): List<SavedFullRow> {
        val m = requireMe()
        return decode(c.get("saved_items?select=kind,item_id,created_at&username=eq.${enc(m)}&order=created_at.desc&limit=200"))
    }

    suspend fun postsByIds(ids: List<String>): List<Post> =
        if (ids.isEmpty()) emptyList() else decode(c.get("posts?select=*&id=in.${inList(ids)}"))

    /* ================= Опросы ================= */

    suspend fun pollsForPosts(postIds: List<String>): Map<String, PollUi> {
        if (postIds.isEmpty()) return emptyMap()
        val polls: List<Poll> = decode(c.get("polls?select=*&post_id=in.${inList(postIds)}"))
        if (polls.isEmpty()) return emptyMap()
        val my = me?.let { m ->
            runCatching {
                decode<List<PollVoteRow>>(
                    c.get("poll_votes?select=poll_id,option_idx&username=eq.${enc(m)}&poll_id=in.${inList(polls.map { it.id })}")
                ).associate { it.pollId to it.optionIdx }
            }.getOrDefault(emptyMap())
        } ?: emptyMap()
        return polls.filter { it.postId != null }.associate { it.postId!! to PollUi(it, my[it.id]) }
    }

    suspend fun vote(pollId: String, option: Int, previous: Int?) {
        val m = requireMe()
        if (previous != null) c.delete("poll_votes?poll_id=eq.${enc(pollId)}&username=eq.${enc(m)}")
        c.insert("poll_votes", buildJsonObject { put("poll_id", pollId); put("username", m); put("option_idx", option) })
    }

    suspend fun createPoll(postId: String, question: String, options: List<String>) {
        val m = requireMe()
        c.insert("polls", buildJsonObject {
            put("post_id", postId)
            put("question", question)
            putJsonArray("options") { options.forEach { add(JsonPrimitive(it)) } }
            put("created_by", m)
        })
    }

    /* ================= Просмотры, теги, жалобы ================= */

    suspend fun registerPostViews(ids: List<String>) {
        if (me == null || ids.isEmpty()) return
        runCatching {
            c.rpc("anonet_register_views", buildJsonObject {
                put("p_kind", "post")
                putJsonArray("p_ids") { ids.take(50).forEach { add(JsonPrimitive(it)) } }
            })
        }
    }

    suspend fun viewCounts(ids: List<String>): Map<String, Long> {
        if (ids.isEmpty()) return emptyMap()
        return runCatching {
            decode<List<CountRow>>(c.rpc("anonet_view_counts", buildJsonObject {
                putJsonArray("p_ids") { ids.take(200).forEach { add(JsonPrimitive(it)) } }
            })).associate { it.itemId to it.n }
        }.getOrDefault(emptyMap())
    }

    suspend fun trendingTags(): List<TagRow> =
        runCatching { decode<List<TagRow>>(c.rpc("anonet_trending_tags", buildJsonObject { })) }.getOrDefault(emptyList())

    /** reason: spam | abuse | nsfw | other */
    suspend fun report(postId: String, reason: String) {
        val m = requireMe()
        try {
            c.insert("reports", buildJsonObject { put("reporter", m); put("post_id", postId); put("reason", reason) })
        } catch (e: ApiException) {
            if (e.code == 409) throw AuthError("Ты уже жаловался на эту публикацию")
            throw e
        }
    }

    /* ================= Новости (BBC Русская служба) ================= */

    suspend fun news(offset: Int, limit: Int = 20): List<NewsItem> =
        decode(c.get("news_items?select=id,title,summary,link,source,published_at&order=published_at.desc,id.desc&offset=$offset&limit=$limit"))

    /* ================= Блокировки (edge function) ================= */

    suspend fun blockList(): List<String> {
        if (me == null) return emptyList()
        val r = c.invokeFunctionAuthed("anonet-auth", buildJsonObject { put("action", "user_block_list") })
        if (!r.ok) return emptyList()
        return runCatching { SkyJson.decodeFromString<BlockList>(r.body).blocked }.getOrDefault(emptyList())
    }

    suspend fun setBlocked(username: String, blocked: Boolean) {
        requireMe()
        val r = c.invokeFunctionAuthed("anonet-auth", buildJsonObject {
            put("action", "user_block_toggle"); put("target_username", username); put("blocked", blocked)
        })
        val ok = runCatching {
            SkyJson.parseToJsonElement(r.body).jsonObject["ok"]?.jsonPrimitive?.booleanOrNull
        }.getOrNull() == true
        if (!r.ok || !ok) throw AuthError("Не удалось изменить блокировку")
    }
}
