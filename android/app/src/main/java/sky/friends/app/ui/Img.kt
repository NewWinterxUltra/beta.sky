package sky.friends.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import sky.friends.app.Net

/** Картинки сайта хранятся прямо в базе (data:image/…;base64) или ссылками — грузим и кешируем оба вида */
object Img {
    private val cache = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private fun key(src: String, max: Int) = "${src.length}:${src.hashCode()}:${src.takeLast(24)}:$max"

    fun cached(src: String, max: Int): Bitmap? = cache.get(key(src, max))

    suspend fun load(src: String, max: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (src.isBlank()) return@withContext null
        cache.get(key(src, max))?.let { return@withContext it }
        try {
            val bytes: ByteArray = if (src.startsWith("data:")) {
                Base64.decode(src.substringAfter(","), Base64.DEFAULT)
            } else {
                val url = if (src.startsWith("http")) src else "${Net.URL}/storage/v1/object/public/$src"
                Net.http.newCall(Request.Builder().url(url).build()).execute().use { it.body?.bytes() } ?: return@withContext null
            }
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            var s = 1
            while (o.outWidth / (s * 2) >= max && o.outHeight / (s * 2) >= max) s *= 2
            val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s }) ?: return@withContext null
            cache.put(key(src, max), b); b
        } catch (e: Exception) { null }
    }
}

@Composable
fun rememberImg(src: String?, max: Int = 720): ImageBitmap? {
    val s = src ?: ""
    var bmp by remember(s, max) { mutableStateOf(Img.cached(s, max)?.asImageBitmap()) }
    LaunchedEffect(s, max) { if (bmp == null && s.isNotBlank()) bmp = Img.load(s, max)?.asImageBitmap() }
    return bmp
}

private val avColors = listOf(
    listOf(Color(0xFF6C5CE7), Color(0xFF00D9FF)), listOf(Color(0xFFFF2E88), Color(0xFFFFA502)),
    listOf(Color(0xFF2ED573), Color(0xFF1E90FF)), listOf(Color(0xFF8B7BFF), Color(0xFFFF6FB5)),
)

@Composable
fun Avatar(name: String, src: String?, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val img = rememberImg(src, (size.value * 3).toInt())
    Box(modifier.size(size).clip(CircleShape).background(Brush.linearGradient(avColors[(name.hashCode() and 0x7fffffff) % avColors.size])), contentAlignment = Alignment.Center) {
        if (img != null) Image(img, null, Modifier.size(size), contentScale = ContentScale.Crop)
        else Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp, style = MaterialTheme.typography.titleMedium)
    }
}
