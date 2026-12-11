package sky.friends.app.ui

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch
import sky.friends.app.Api
import sky.friends.app.Meme
import sky.friends.app.Repo
import sky.friends.app.Video

// ===================== Мемы (local.memes) =====================
object MemeStore { val list = mutableStateListOf<Meme>(); var loaded = false }

@Composable
fun MemesScreen(top: Dp, bottom: Dp) {
    val l = MemeStore.list; var loading by remember { mutableStateOf(!MemeStore.loaded) }; var add by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { try { val m = Api.memes(); l.clear(); l.addAll(m); MemeStore.loaded = true } catch (_: Exception) {}; loading = false }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = top + 4.dp, bottom = bottom + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (loading) item { Box(Modifier.padding(40.dp)) { CircularProgressIndicator() } }
            itemsIndexed(l, key = { _, m -> m.id }) { i, m ->
                val b = rememberImg(m.image, 540)
                Column(Modifier.stagger(i % 8, "m" + m.id).clip(RoundedCornerShape(if (i % 3 == 0) 28.dp else 20.dp)).background(cs.surfaceContainerLow).clickable { Nav.go(Route.MemeView(m)) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).background(cs.surfaceContainerHigh)) { if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    Column(Modifier.padding(10.dp)) {
                        Text(m.title.ifBlank { "Мем" }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("@${m.author}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1)
                            Icon(if (m.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, Modifier.size(16.dp), tint = if (m.liked) Color(0xFFE8336D) else cs.onSurfaceVariant)
                            Text(" ${m.likes}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        MorphIcon({ add = true }, Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = bottom + 8.dp), size = 64.dp, container = cs.tertiaryContainer, content = cs.onTertiaryContainer) { Icon(Icons.Rounded.Add, "Добавить мем") }
    }
    if (add) AddMemeSheet { add = false }
}

@Composable
private fun AddMemeSheet(onDone: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val toast = toaster()
    var img by remember { mutableStateOf("") }; var title by remember { mutableStateOf("") }; var origin by remember { mutableStateOf("") }; var meaning by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberPhotoPicker { u -> scope.launch { try { img = Api.photo(ctx, u, 1080) } catch (e: Exception) { toast(e.message ?: "Ошибка") } } }
    Sheet(onDone) {
        Text("Новый мем", style = MaterialTheme.typography.headlineSmall); Spacer(Modifier.height(10.dp))
        val b = rememberImg(img, 540)
        Box(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { pick() }, contentAlignment = Alignment.Center) {
            if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text("Выбрать картинку")
        }
        Spacer(Modifier.height(8.dp)); Input(title, { title = it }, "Название")
        Spacer(Modifier.height(8.dp)); Input(origin, { origin = it }, "Откуда пошёл")
        Spacer(Modifier.height(8.dp)); Input(meaning, { meaning = it }, "Что значит", lines = 3)
        Spacer(Modifier.height(12.dp))
        MorphButton({ if (img.isEmpty() || title.isBlank() || busy) { toast("Нужны картинка и название"); return@MorphButton }; busy = true
            scope.launch { try { Api.addMeme(title.trim(), img, origin.trim(), meaning.trim()); MemeStore.loaded = false; MemeStore.list.clear(); MemeStore.list.addAll(Api.memes()); onDone() } catch (e: Exception) { toast(e.message ?: "Ошибка"); busy = false } }
        }, Modifier.fillMaxWidth()) { Text(if (busy) "Публикуем…" else "Опубликовать") }
    }
}

@Composable
fun MemePage(m0: Meme) {
    var m by remember { mutableStateOf(m0) }; val scope = rememberCoroutineScope(); val cs = MaterialTheme.colorScheme
    Page(m.title.ifBlank { "Мем" }, "@${m.author}") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
            val b = rememberImg(m.image, 1080)
            val ratio = if (b != null && b.height > 0) (b.width.toFloat() / b.height).coerceIn(0.6f, 2f) else 1f
            Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(28.dp)).background(cs.surfaceContainerHigh)) { if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("${m.likes}", m.liked, onClick = { val on = !m.liked; val was = m; m = m.copy(liked = on, likes = m.likes + if (on) 1 else -1)
                    MemeStore.list.indexOfFirst { it.id == m.id }.let { if (it >= 0) MemeStore.list[it] = m }
                    scope.launch { try { Api.likeMeme(m.id, on) } catch (_: Exception) { m = was } } }) {
                    Icon(if (m.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, tint = if (m.liked) Color(0xFFE8336D) else cs.onSurfaceVariant)
                }
                if (m.tag.isNotBlank()) Pill("#${m.tag}", onClick = {})
            }
            listOf("Откуда пошёл" to m.origin, "Что значит" to m.meaning, "Лор" to m.lore).filter { it.second.isNotBlank() }.forEachIndexed { i, (t, v) ->
                Column(Modifier.stagger(i).fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainerLow).padding(16.dp)) {
                    Text(t, style = MaterialTheme.typography.labelLarge, color = cs.primary); Text(v, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

// ===================== net.moments: вертикальные видео =====================
object VideoStore { val list = mutableStateListOf<Video>(); var loaded = false }

@OptIn(UnstableApi::class)
@Composable
fun VideosScreen(bottom: Dp) {
    val ctx = LocalContext.current; val l = VideoStore.list; var loading by remember { mutableStateOf(!VideoStore.loaded) }
    LaunchedEffect(Unit) { try { val v = Api.videos(); l.clear(); l.addAll(v); VideoStore.loaded = true } catch (_: Exception) {}; loading = false }
    val player = remember { ExoPlayer.Builder(ctx).build().apply { repeatMode = Player.REPEAT_MODE_ONE } }
    DisposableEffect(Unit) { onDispose { player.release() } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (loading) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        else if (l.isEmpty()) Text("Видео пока нет", color = Color.White, modifier = Modifier.align(Alignment.Center))
        else {
            val pager = rememberPagerState { l.size }
            LaunchedEffect(pager.currentPage) {
                val v = l.getOrNull(pager.currentPage) ?: return@LaunchedEffect
                player.setMediaItem(MediaItem.fromUri(Uri.parse(v.url))); player.prepare(); player.play()
                Api.countView(v.id)
            }
            VerticalPager(pager, Modifier.fillMaxSize(), key = { l[it].id }) { i ->
                val v = l[i]; var paused by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
                Box(Modifier.fillMaxSize().pointerInput(v.id) { detectTapGestures(
                    onTap = { if (pager.currentPage == i) { paused = !paused; if (paused) player.pause() else player.play() } },
                    onDoubleTap = { if (!v.liked) { l[i] = v.copy(liked = true, likes = v.likes + 1); scope.launch { try { Api.likeVideo(v.id, true) } catch (_: Exception) {} } } }) }) {
                    val th = rememberImg(v.thumb, 720)
                    if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    if (pager.currentPage == i) AndroidView({ c -> PlayerView(c).apply { useController = false; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM; setShutterBackgroundColor(android.graphics.Color.TRANSPARENT) } },
                        update = { it.player = player }, modifier = Modifier.fillMaxSize(), onRelease = { it.player = null })
                    if (paused) Icon(Icons.Rounded.PlayArrow, null, tint = Color.White.copy(alpha = .8f), modifier = Modifier.align(Alignment.Center).size(84.dp))
                    Box(Modifier.fillMaxWidth().height(260.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .75f)))))
                    Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 90.dp, bottom = bottom + 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { Nav.go(Route.User(v.author)) }) {
                            Avatar(v.author, v.avatar.ifEmpty { Repo.avatarOf(v.author) }, 38.dp); Spacer(Modifier.width(8.dp))
                            Text("@${v.author}", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        if (v.title.isNotBlank()) Text(v.title, color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                        if (v.desc.isNotBlank()) Text(v.desc, color = Color.White.copy(alpha = .85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Column(Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = bottom + 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val sc by animateFloatAsState(if (v.liked) 1.15f else 1f, Motion.fastSpatial(), label = "vl")
                        MorphIcon({ val on = !v.liked; l[i] = v.copy(liked = on, likes = v.likes + if (on) 1 else -1); scope.launch { try { Api.likeVideo(v.id, on) } catch (_: Exception) { l[i] = v } } },
                            size = 56.dp, container = Color.White.copy(alpha = .18f), content = if (v.liked) Color(0xFFFF4D7A) else Color.White, modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc }) {
                            Icon(if (v.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Лайк")
                        }
                        Text("${v.likes}", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp)); Text("👁 ${v.views}", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
