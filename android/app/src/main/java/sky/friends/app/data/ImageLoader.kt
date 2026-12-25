package sky.friends.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Картинки на сайте хранятся либо как data URL (base64 JPEG прямо в колонке),
 * либо как публичная ссылка на Supabase Storage. Поддерживаем оба варианта.
 */
object ImageLoader {

    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val http = OkHttpClient()

    private fun keyOf(src: String) =
        if (src.startsWith("data:")) "d:${src.length}:${src.hashCode()}" else src

    fun cached(src: String?): Bitmap? =
        src?.takeIf { it.isNotBlank() }?.let { cache.get(keyOf(it)) }

    suspend fun load(src: String, maxSize: Int = 1280): Bitmap? = withContext(Dispatchers.IO) {
        cache.get(keyOf(src))?.let { return@withContext it }
        val bytes: ByteArray = runCatching {
            if (src.startsWith("data:")) {
                Base64.decode(src.substringAfter("base64,", ""), Base64.DEFAULT)
            } else {
                http.newCall(Request.Builder().url(src).build()).execute().use { r ->
                    if (r.isSuccessful) r.body?.bytes() else null
                }
            }
        }.getOrNull() ?: return@withContext null
        val bmp = runCatching { decodeSampled(bytes, maxSize) }.getOrNull() ?: return@withContext null
        cache.put(keyOf(src), bmp)
        bmp
    }

    private fun decodeSampled(bytes: ByteArray, maxSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxSize || bounds.outHeight / (sample * 2) >= maxSize) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /**
     * Сжимает выбранное фото в JPEG data URL — так же, как делает сайт
     * (посты: 1100px / 0.75, сообщения: 760px / 0.7).
     */
    suspend fun toDataUrl(context: Context, uri: Uri, maxSide: Int, quality: Int): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val w = info.size.width
                        val h = info.size.height
                        val scale = minOf(1f, maxSide.toFloat() / max(w, h))
                        decoder.setTargetSize(max(1, (w * scale).roundToInt()), max(1, (h * scale).roundToInt()))
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@runCatching null
                    val raw = decodeSampled(bytes, maxSide) ?: return@runCatching null
                    val scale = minOf(1f, maxSide.toFloat() / max(raw.width, raw.height))
                    if (scale < 1f) Bitmap.createScaledBitmap(
                        raw, (raw.width * scale).roundToInt(), (raw.height * scale).roundToInt(), true
                    ) else raw
                }
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }.getOrNull()
        }
}
