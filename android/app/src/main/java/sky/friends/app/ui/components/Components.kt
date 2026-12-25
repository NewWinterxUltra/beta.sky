package sky.friends.app.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import sky.friends.app.data.ImageLoader
import sky.friends.app.data.SupabaseConfig

/* ---------- Аватар: картинка или градиент с буквой (как avp() на сайте) ---------- */

fun avatarBrush(name: String): Brush {
    val h = ((name.lowercase().hashCode() and 0x7fffffff) % 360).toFloat()
    return Brush.linearGradient(
        listOf(Color.hsl(h, 0.62f, 0.58f), Color.hsl((h + 40f) % 360f, 0.70f, 0.42f))
    )
}

@Composable
fun Avatar(
    name: String,
    image: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
) {
    Box(
        modifier = modifier.size(size).clip(shape).background(avatarBrush(name)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.firstOrNull()?.uppercase() ?: "?",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
        )
        if (!image.isNullOrBlank()) {
            RemoteImage(image, Modifier.fillMaxSize(), maxSize = 256)
        }
    }
}

/* ---------- Картинки (data URL или https) ---------- */

@Composable
private fun rememberBitmap(src: String?, maxSize: Int): Bitmap? {
    val key = src.orEmpty()
    var bitmap by remember(key) { mutableStateOf(ImageLoader.cached(key)) }
    LaunchedEffect(key) {
        if (bitmap == null && key.isNotBlank()) bitmap = ImageLoader.load(key, maxSize)
    }
    return bitmap
}

@Composable
fun RemoteImage(
    src: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    maxSize: Int = 1280,
) {
    val bmp = rememberBitmap(src, maxSize)
    if (bmp != null) {
        val image = remember(bmp) { bmp.asImageBitmap() }
        Image(image, contentDescription, modifier, contentScale = contentScale)
    } else {
        Box(modifier)
    }
}

/** Картинка поста: сохраняет пропорции, пока грузится — показывает экспрессивный индикатор. */
@Composable
fun PostImage(src: String, modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.large) {
    val bmp = rememberBitmap(src, 1440)
    val ratio = bmp?.let { (it.width.toFloat() / it.height.coerceAtLeast(1)).coerceIn(0.66f, 1.9f) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (ratio != null) Modifier.aspectRatio(ratio) else Modifier.height(220.dp))
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            val image = remember(bmp) { bmp.asImageBitmap() }
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            LoadingIndicator(Modifier.size(48.dp))
        }
    }
}

/* ---------- Экспрессивная «пилюля» действия: форма меняется при нажатии ---------- */

@Composable
fun ExpressivePill(
    icon: ImageVector,
    label: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    iconScale: Float = 1f,
    contentDescription: String? = null,
) {
    val motion = MaterialTheme.motionScheme
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateIntAsState(if (pressed) 22 else 50, motion.fastSpatialSpec(), label = "pillCorner")
    val container by animateColorAsState(
        if (active) cs.tertiaryContainer else cs.tertiaryContainer.copy(alpha = 0f),
        motion.defaultEffectsSpec(), label = "pillContainer",
    )
    val content by animateColorAsState(
        if (active) cs.onTertiaryContainer else cs.onSurfaceVariant,
        motion.defaultEffectsSpec(), label = "pillContent",
    )
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(percent = corner.coerceIn(0, 50)),
        color = container,
        contentColor = content,
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon, contentDescription,
                Modifier.size(20.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale },
            )
            if (!label.isNullOrEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/* ---------- Сегментированные списки M3 Expressive ---------- */

fun segmentShape(index: Int, count: Int, big: Dp = 24.dp, small: Dp = 6.dp): Shape = when {
    count <= 1 -> RoundedCornerShape(big)
    index == 0 -> RoundedCornerShape(big, big, small, small)
    index == count - 1 -> RoundedCornerShape(small, small, big, big)
    else -> RoundedCornerShape(small)
}

/* ---------- Состояния ---------- */

@Composable
fun CenterLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(64.dp)) }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(88.dp).clip(MaterialShapes.Cookie9Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/* ---------- Текст с подсветкой @упоминаний и #тегов ---------- */

private val tokenRegex = Regex("(@[A-Za-z0-9_]{3,20})|(#[\\p{L}0-9_]{2,40})")

fun richText(text: String, accent: Color): AnnotatedString = buildAnnotatedString {
    var last = 0
    tokenRegex.findAll(text).forEach { m ->
        append(text.substring(last, m.range.first))
        pushStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold))
        append(m.value)
        pop()
        last = m.range.last + 1
    }
    append(text.substring(last))
}

/* ---------- Системные действия ---------- */

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(send, "Поделиться")) }
}

fun openSite(context: Context) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, SupabaseConfig.SITE.toUri())) }
}

fun Int.compact(): String = when {
    this >= 1_000_000 -> "%.1fM".format(java.util.Locale.US, this / 1_000_000f)
    this >= 10_000 -> "${this / 1000}K"
    this >= 1_000 -> "%.1fK".format(java.util.Locale.US, this / 1000f)
    else -> toString()
}
