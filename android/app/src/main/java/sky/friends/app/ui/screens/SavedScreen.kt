package sky.friends.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.Meme
import sky.friends.app.data.MemeUi
import sky.friends.app.data.Post
import sky.friends.app.data.PostUi
import sky.friends.app.data.SupabaseConfig
import sky.friends.app.data.Video
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.Route
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.ConnectedToggleGroup
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.PostCard
import sky.friends.app.ui.components.RemoteImage
import sky.friends.app.ui.components.formatDuration
import sky.friends.app.ui.components.shareText

@Composable
fun SavedScreen(app: AppViewModel, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var posts by remember { mutableStateOf<List<Post>>(emptyList()) }
    var videos by remember { mutableStateOf<List<Video>>(emptyList()) }
    var memes by remember { mutableStateOf<List<Meme>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        runCatching {
            val rows = Sky.content.savedAll()
            fun ids(kind: String) = rows.filter { it.kind == kind }.map { it.itemId }
            val p = Sky.content.postsByIds(ids("post")).associateBy { it.id }
            val v = Sky.content.videosByIds(ids("video")).associateBy { it.id }
            val m = Sky.content.memesByIds(ids("meme")).associateBy { it.id }
            posts = ids("post").mapNotNull { p[it] }
            videos = ids("video").mapNotNull { v[it] }
            memes = ids("meme").mapNotNull { m[it] }
        }.onFailure { Sky.toast("Сохранённое не загрузилось") }
        loading = false
    }

    fun unsave(kind: String, id: String) {
        scope.launch {
            runCatching { Sky.content.setSaved(kind, id, false) }
                .onSuccess {
                    when (kind) {
                        "post" -> posts = posts.filterNot { it.id == id }
                        "video" -> videos = videos.filterNot { it.id == id }
                        else -> memes = memes.filterNot { it.id == id }
                    }
                    Sky.toast("Убрано из сохранённых")
                }
                .onFailure { Sky.toast("Не удалось") }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Сохранённые")
                        Text(
                            "Видео, посты и мемы, которые ты отложил на потом",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "tabs") {
                ConnectedToggleGroup(
                    options = listOf("Посты · ${posts.size}", "Видео · ${videos.size}", "Мемы · ${memes.size}"),
                    selected = tab, onSelect = { tab = it },
                )
            }
            if (loading) {
                item(key = "loading") { Box(Modifier.fillMaxWidth().height(300.dp)) { CenterLoading() } }
            } else {
                when (tab) {
                    0 -> if (posts.isEmpty()) item(key = "e0") { EmptySaved() } else items(posts, key = { it.id }) { p ->
                        PostCard(
                            ui = PostUi(p, liked = false, reposted = false, saved = true, comments = 0),
                            me = app.me?.username,
                            onLike = { app.push(Route.PostDetail(p.id)) },
                            onComment = { app.push(Route.PostDetail(p.id)) },
                            onRepost = { app.push(Route.PostDetail(p.id)) },
                            onSave = { unsave("post", p.id) },
                            onShare = { shareText(context, shareBody(p)) },
                            onAuthor = app::openProfile,
                            onDelete = { },
                            onOpen = { app.push(Route.PostDetail(p.id)) },
                        )
                    }
                    1 -> if (videos.isEmpty()) item(key = "e1") { EmptySaved() } else items(videos, key = { it.id }) { v ->
                        SavedVideoRow(v, onOpen = { app.push(Route.VideoPlayer(v.id)) }, onUnsave = { unsave("video", v.id) })
                    }
                    else -> if (memes.isEmpty()) item(key = "e2") { EmptySaved() } else items(memes, key = { it.id }) { m ->
                        MemeCard(
                            ui = MemeUi(m, liked = false, reposted = false, saved = true, comments = 0),
                            me = app.me?.username,
                            onLike = { app.stack.clear(); app.tab = sky.friends.app.ui.Tab.Memes },
                            onComment = { app.stack.clear(); app.tab = sky.friends.app.ui.Tab.Memes },
                            onRepost = { app.stack.clear(); app.tab = sky.friends.app.ui.Tab.Memes },
                            onSave = { unsave("meme", m.id) },
                            onShare = { shareText(context, "@${m.author} в local.memes: ${m.title}\n\n${SupabaseConfig.SITE}") },
                            onAuthor = app::openProfile,
                            onDelete = { },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySaved() {
    EmptyState(Icons.Filled.Bookmarks, "Пока пусто", "Нажимай на закладку у постов, видео и мемов — они появятся здесь.")
}

@Composable
private fun SavedVideoRow(v: Video, onOpen: () -> Unit, onUnsave: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onOpen, shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(120.dp).aspectRatio(16f / 9f).clip(MaterialTheme.shapes.medium).background(Color.Black)) {
                RemoteImage(v.thumb, Modifier.fillMaxSize(), maxSize = 480)
                Icon(
                    Icons.Filled.PlayArrow, null, Modifier.align(Alignment.Center).size(32.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape()).background(Color.Black.copy(alpha = 0.4f)),
                    tint = Color.White,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(v.title?.takeIf { it.isNotBlank() } ?: "Без названия", style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "@${v.author} · ${timeAgo(v.createdAt)}" + if (v.duration > 0) " · ${formatDuration(v.duration)}" else "",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
            }
            IconButton(onClick = onUnsave) { Icon(Icons.Filled.Bookmarks, "Убрать", tint = cs.primary) }
        }
    }
}
