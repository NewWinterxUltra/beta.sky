package sky.friends.app.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import sky.friends.app.Meme
import sky.friends.app.Post
import sky.friends.app.Space
import sky.friends.app.Story

/** Экраны поверх вкладок — стек, «Назад» снимает верхний */
sealed class Route {
    data class Chat(val peer: String) : Route()
    data class Group(val space: Space) : Route()
    data class User(val name: String) : Route()
    data class MemeView(val meme: Meme) : Route()
    data class Stories(val authors: List<String>, val start: Int, val all: Map<String, List<Story>>) : Route()
    data class Comments(val post: Post) : Route()
    object Wallet : Route()
    object Shop : Route()
    object Gifts : Route()
    object Giveaways : Route()
    object Saved : Route()
    object Notifs : Route()
    object Settings : Route()
    object EditProfile : Route()
}

object Nav {
    val stack = mutableStateListOf<Route>()
    fun go(r: Route) { stack.add(r) }
    fun back() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
}

@Composable
fun toaster(): (String) -> Unit { val c = LocalContext.current; return { Toast.makeText(c, it, Toast.LENGTH_SHORT).show() } }

/** Шапка экрана поверх вкладок */
@Composable
fun Bar(title: String, sub: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(cs.surfaceContainer).statusBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        MorphIcon({ Nav.back() }, size = 44.dp, container = Color.Transparent, content = cs.onSurface) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад") }
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1)
        }
        actions()
        Spacer(Modifier.width(4.dp))
    }
}

/** Экран поверх вкладок: шапка + содержимое на всю высоту */
@Composable
fun Page(title: String, sub: String? = null, actions: @Composable RowScope.() -> Unit = {}, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) { Bar(title, sub, actions); body() }
}

/** Переключатель-«таблетка» с бегунком (Expressive connected button group) */
@Composable
fun Seg(items: List<String>, sel: Int, modifier: Modifier = Modifier, onSel: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(modifier.clip(RoundedCornerShape(50)).background(cs.surfaceContainerHigh).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEachIndexed { i, t ->
            val on = i == sel
            val sc by animateFloatAsState(if (on) 1f else 0.96f, Motion.fastSpatial(), label = "seg")
            Box(Modifier.weight(1f).graphicsLayer { scaleX = sc; scaleY = sc }.clip(RoundedCornerShape(50)).background(if (on) cs.primary else Color.Transparent)
                .clickable { onSel(i) }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                Text(t, color = if (on) cs.onPrimary else cs.onSurfaceVariant, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
fun Chips(items: List<String>, sel: Int, onSel: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, t ->
            val on = i == sel
            Box(Modifier.clip(RoundedCornerShape(if (on) 12.dp else 50.dp)).background(if (on) cs.secondaryContainer else cs.surfaceContainerLow)
                .clickable { onSel(i) }.padding(horizontal = 16.dp, vertical = 9.dp)) {
                Text(t, color = if (on) cs.onSecondaryContainer else cs.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun Input(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, lines: Int = 1) {
    val cs = MaterialTheme.colorScheme
    TextField(value, onChange, placeholder = { Text(hint) }, singleLine = lines == 1, maxLines = lines, shape = RoundedCornerShape(24.dp),
        colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = cs.surfaceContainerHigh, unfocusedContainerColor = cs.surfaceContainerHigh),
        modifier = modifier.fillMaxWidth())
}

/** Нижняя шторка M3 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onDismiss: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) { body() }
    }
}

/** Выбор фото из галереи → готовая data:-ссылка (сжатая как на сайте) */
@Composable
fun rememberPhotoPicker(onPicked: (android.net.Uri) -> Unit): () -> Unit {
    val l = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onPicked(uri) }
    return { l.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

fun qr(text: String, size: Int = 640): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    for (x in 0 until size) for (y in 0 until size) b.setPixel(x, y, if (m[x, y]) 0xFF16123A.toInt() else 0xFFFFFFFF.toInt())
    return b
}

@Composable
fun Empty(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(32.dp), style = MaterialTheme.typography.bodyLarge,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
fun Pill(text: String, on: Boolean = false, onClick: () -> Unit, icon: @Composable (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.clip(RoundedCornerShape(50)).background(if (on) cs.tertiaryContainer else cs.surfaceContainerHigh).clickable(onClick = onClick)
        .padding(horizontal = 13.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { icon() }; if (text.isNotEmpty()) Spacer(Modifier.width(6.dp)) }
        if (text.isNotEmpty()) Text(text, fontWeight = FontWeight.SemiBold, color = if (on) cs.onTertiaryContainer else cs.onSurface)
    }
}

fun amt(v: Double): String = String.format(java.util.Locale("ru"), "%,.2f", v)
