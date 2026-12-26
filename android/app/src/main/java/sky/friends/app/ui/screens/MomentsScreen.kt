package sky.friends.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ModeComment
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.CommentTarget
import sky.friends.app.data.ImageLoader
import sky.friends.app.data.SupabaseConfig
import sky.friends.app.data.Video
import sky.friends.app.data.VideoProbe
import sky.friends.app.data.VideoUi
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.Route
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.CommentsSheet
import sky.friends.app.ui.components.ConfirmDialog
import sky.friends.app.ui.components.ConnectedToggleGroup
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.ExpressivePill
import sky.friends.app.ui.components.LikePill
import sky.friends.app.ui.components.PostImage
import sky.friends.app.ui.components.RemoteImage
import sky.friends.app.ui.components.SkyVideoPlayer
import sky.friends.app.ui.components.compact
import sky.friends.app.ui.components.formatDuration
import sky.friends.app.ui.components.shareText

/* ======================= ViewModel ======================= */

class VideosViewModel : ViewModel() {
    var videos by mutableStateOf<List<VideoUi>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    private var liked = emptySet<String>()
    private var saved = emptySet<String>()
    private val counted = mutableSetOf<String>()

    init { load() }

    fun load() = viewModelScope.launch {
        loading = true
        runCatching {
            val list = Sky.content.videos()
            liked = runCatching { Sky.content.videoLikedIds() }.getOrDefault(liked)
            saved = runCatching { Sky.content.savedIds("video") }.getOrDefault(saved)
            val blocked = runCatching { Sky.content.blockList().toSet() }.getOrDefault(emptySet())
            val shown = list.filter { it.author !in blocked }
            val counts = runCatching { Sky.content.videoCommentCounts(shown.map { it.id }) }.getOrDefault(emptyMap())
            videos = shown.map { VideoUi(it, it.id in liked, it.id in saved, counts[it.id] ?: 0) }
        }.onFailure { Sky.toast("Видео недоступны. Проверь соединение.") }
        loading = false
    }

    fun find(id: String): VideoUi? = videos.firstOrNull { it.video.id == id }

    suspend fun ensure(id: String): VideoUi? {
        find(id)?.let { return it }
        val v = runCatching { Sky.content.videosByIds(listOf(id)).firstOrNull() }.getOrNull() ?: return null
        val ui = VideoUi(v, v.id in liked, v.id in saved, 0)
        videos = videos + ui
        return ui
    }

    private fun update(id: String, f: (VideoUi) -> VideoUi) {
        videos = videos.map { if (it.video.id == id) f(it) else it }
    }

    private fun needLogin(): Boolean {
        if (Sky.api.signedIn) return false
        Sky.toast("Войди, чтобы ставить лайки и сохранять"); return true
    }

    fun toggleLike(id: String) {
        if (needLogin()) return
        val cur = find(id) ?: return
        val like = !cur.liked
        liked = if (like) liked + id else liked - id
        update(id) { it.copy(liked = like, likes = (it.likes + if (like) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            runCatching { Sky.content.setVideoLike(id, like) }
                .onSuccess { n -> update(id) { it.copy(likes = n) } }
                .onFailure { liked = if (like) liked - id else liked + id; update(id) { cur }; Sky.toast("Лайк не сохранился") }
        }
    }

    fun toggleSave(id: String) {
        if (needLogin()) return
        val cur = find(id) ?: return
        val on = !cur.saved
        saved = if (on) saved + id else saved - id
        update(id) { it.copy(saved = on) }
        viewModelScope.launch {
            runCatching { Sky.content.setSaved("video", id, on) }
                .onSuccess { Sky.toast(if (on) "Сохранено" else "Убрано из сохранённых") }
                .onFailure { saved = if (on) saved - id else saved + id; update(id) { cur } }
        }
    }

    fun viewed(id: String) {
        if (!counted.add(id)) return
        viewModelScope.launch { Sky.content.countVideoView(id) }
    }

    fun commentsChanged(id: String, n: Int) = update(id) { it.copy(comments = n) }

    fun delete(id: String) = viewModelScope.launch {
        runCatching { Sky.content.deleteVideo(id) }
            .onSuccess { videos = videos.filterNot { it.video.id == id }; Sky.toast("Видео удалено") }
            .onFailure { Sky.toast("Не удалось удалить") }
    }

    fun added(v: Video) {
        videos = listOf(VideoUi(v, false, false, 0)) + videos
    }
}

fun shareVideo(v: Video): String =
    "@${v.author} в Friends.Sky: ${v.title?.takeIf { it.isNotBlank() } ?: "\uD83C\uDFAC Видео"}\n\n${SupabaseConfig.SITE}"

/* ======================= Экран net.moments ======================= */

@Composable
fun MomentsScreen(app: AppViewModel) {
    val vm: VideosViewModel = viewModel()
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var upload by remember { mutableStateOf(false) }
    var commentsFor by remember { mutableStateOf<VideoUi?>(null) }
    val context = LocalContext.current

    val shorts = vm.videos.filter { !it.video.isLong }
    val longs = vm.videos.filter { it.video.isLong }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("net.moments") },
                actions = { IconButton(onClick = { vm.load() }) { Icon(Icons.Filled.Refresh, "Обновить") } },
            )
        },
        floatingActionButton = {
            if (!app.isGuest) {
                FloatingActionButton(onClick = { upload = true }, shape = MaterialShapes.Cookie9Sided.toShape()) {
                    Icon(Icons.Filled.Add, "Загрузить видео")
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ConnectedToggleGroup(
                options = listOf("Короткие", "Длинные", "Сетка"),
                selected = mode,
                onSelect = { mode = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    vm.loading && vm.videos.isEmpty() -> CenterLoading()
                    mode == 0 && shorts.isEmpty() -> EmptyState(Icons.Filled.Movie, "Пока нет коротких видео", "Загрузи первое — кнопка справа внизу.")
                    mode == 1 && longs.isEmpty() -> EmptyState(Icons.Filled.VideoLibrary, "Пока нет длинных видео", "Здесь появятся ролики длиннее 75 секунд.")
                    mode == 2 && vm.videos.isEmpty() -> EmptyState(Icons.Filled.Movie, "Видео пока нет", "Загрузи первое!")
                    mode == 0 -> ShortsPager(
                        shorts, app, vm,
                        onComments = { commentsFor = it },
                        onShare = { shareText(context, shareVideo(it.video)) },
                    )
                    mode == 1 -> LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(longs, key = { it.video.id }) { ui ->
                            LongVideoCard(ui, onOpen = { app.push(Route.VideoPlayer(ui.video.id)) }, onAuthor = app::openProfile)
                        }
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(vm.videos, key = { it.video.id }) { ui ->
                            Box(
                                Modifier.aspectRatio(9f / 16f).clip(MaterialTheme.shapes.medium)
                                    .background(Color.Black).clickable { app.push(Route.VideoPlayer(ui.video.id)) },
                            ) {
                                RemoteImage(ui.video.thumb, Modifier.fillMaxSize(), maxSize = 480)
                                Row(
                                    Modifier.align(Alignment.BottomStart).padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(14.dp), tint = Color.White)
                                    Text(ui.video.views.compact(), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (upload) UploadSheet(initialMode = UploadMode.Short, onDone = { }, onDismiss = { upload = false })
    commentsFor?.let { ui ->
        CommentsSheet(
            target = CommentTarget.Video, itemId = ui.video.id, itemOwner = ui.video.author, me = app.me?.username,
            onAuthor = { commentsFor = null; app.openProfile(it) },
            onCountChanged = { vm.commentsChanged(ui.video.id, it) },
            onDismiss = { commentsFor = null },
        )
    }
}

@Composable
private fun ShortsPager(
    shorts: List<VideoUi>,
    app: AppViewModel,
    vm: VideosViewModel,
    onComments: (VideoUi) -> Unit,
    onShare: (VideoUi) -> Unit,
) {
    val pager = rememberPagerState { shorts.size }
    VerticalPager(state = pager, modifier = Modifier.fillMaxSize(), key = { shorts[it].video.id }) { page ->
        val ui = shorts[page]
        var paused by remember { mutableStateOf(false) }
        val active = pager.currentPage == page
        Box(
            Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp)
                .clip(MaterialTheme.shapes.extraLarge).background(Color.Black)
        ) {
            SkyVideoPlayer(
                url = ui.video.url,
                playing = active && !paused,
                modifier = Modifier.fillMaxSize().clickable { paused = !paused },
                onStarted = { vm.viewed(ui.video.id) },
            )
            AnimatedVisibility(
                visible = paused, modifier = Modifier.align(Alignment.Center),
                enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                Box(
                    Modifier.size(88.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.PlayArrow, "Играть", Modifier.size(48.dp), tint = Color.White) }
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(220.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
            )
            Column(
                Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 88.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { app.openProfile(ui.video.author) }) {
                    Avatar(ui.video.author, ui.video.authorAvatar, 36.dp, shape = MaterialShapes.Cookie9Sided.toShape())
                    Spacer(Modifier.width(8.dp))
                    Text("@${ui.video.author}", color = Color.White, style = MaterialTheme.typography.titleSmall)
                }
                ui.video.title?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = Color.White, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                ui.video.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(
                Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ShortAction(if (ui.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, ui.likes.compact(), ui.liked) { vm.toggleLike(ui.video.id) }
                ShortAction(Icons.Outlined.ModeComment, ui.comments.compact(), false) { onComments(ui) }
                ShortAction(if (ui.saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, "", ui.saved) { vm.toggleSave(ui.video.id) }
                ShortAction(Icons.Filled.Share, "", false) { onShare(ui) }
            }
        }
    }
}

@Composable
private fun ShortAction(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = MaterialShapes.Cookie9Sided.toShape(),
            color = if (active) cs.tertiaryContainer else Color.Black.copy(alpha = 0.4f),
            contentColor = if (active) cs.onTertiaryContainer else Color.White,
            modifier = Modifier.size(52.dp),
        ) { Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(26.dp)) } }
        if (label.isNotEmpty()) Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun LongVideoCard(ui: VideoUi, onOpen: () -> Unit, onAuthor: (String) -> Unit) {
    val v = ui.video
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onOpen, shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerLow) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
                RemoteImage(v.thumb, Modifier.fillMaxSize(), maxSize = 960)
                Box(
                    Modifier.align(Alignment.Center).size(64.dp).clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.PlayArrow, null, Modifier.size(36.dp), tint = Color.White) }
                if (v.duration > 0) {
                    Text(
                        formatDuration(v.duration), color = Color.White, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.6f), MaterialTheme.shapes.small)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                Avatar(v.author, v.authorAvatar, 40.dp, Modifier.clickable { onAuthor(v.author) }, shape = MaterialShapes.Cookie9Sided.toShape())
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(v.title?.takeIf { it.isNotBlank() } ?: "Без названия", style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "@${v.author} · ${v.views.compact()} просмотров · ${timeAgo(v.createdAt)}",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/* ======================= Плеер одного видео ======================= */

@Composable
fun VideoPlayerScreen(app: AppViewModel, videoId: String, onBack: () -> Unit) {
    val vm: VideosViewModel = viewModel()
    var ui by remember { mutableStateOf(vm.find(videoId)) }
    var loading by remember { mutableStateOf(ui == null) }
    var comments by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(videoId) {
        if (ui == null) { ui = vm.ensure(videoId); loading = false }
    }
    // актуальные лайки/сохранения из общего списка
    val current = vm.find(videoId) ?: ui

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Видео") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } },
                actions = {
                    if (current != null && current.video.author == app.me?.username) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Удалить") }
                    }
                },
            )
        },
    ) { padding ->
        when {
            loading -> CenterLoading(Modifier.padding(padding))
            current == null -> EmptyState(Icons.Filled.Movie, "Видео не найдено", "Возможно, его удалили.", Modifier.padding(padding))
            else -> {
                val v = current.video
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
                    SkyVideoPlayer(
                        url = v.url, playing = true, loop = !v.isLong, controls = true, fill = false,
                        modifier = Modifier.fillMaxWidth().then(
                            if (v.isLong) Modifier.aspectRatio(16f / 9f) else Modifier.heightIn(max = 560.dp).aspectRatio(9f / 16f)
                        ),
                        onStarted = { vm.viewed(v.id) },
                    )
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(v.title?.takeIf { it.isNotBlank() } ?: "Без названия", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${v.views.compact()} просмотров · ${timeAgo(v.createdAt)}" + if (v.duration > 0) " · ${formatDuration(v.duration)}" else "",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { app.openProfile(v.author) }) {
                            Avatar(v.author, v.authorAvatar, 40.dp, shape = MaterialShapes.Cookie9Sided.toShape())
                            Spacer(Modifier.width(10.dp))
                            Text("@${v.author}", style = MaterialTheme.typography.titleSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            LikePill(current.liked, current.likes) { vm.toggleLike(v.id) }
                            ExpressivePill(Icons.Outlined.ModeComment, current.comments.compact(), { comments = true })
                            ExpressivePill(
                                if (current.saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null,
                                { vm.toggleSave(v.id) }, active = current.saved,
                            )
                            ExpressivePill(Icons.Filled.Share, null, { shareText(context, shareVideo(v)) })
                        }
                        v.description?.takeIf { it.isNotBlank() }?.let {
                            Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainer) {
                                Text(it, Modifier.fillMaxWidth().padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        FilledTonalButton(onClick = { comments = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.ModeComment, null); Spacer(Modifier.width(8.dp)); Text("Комментарии · ${current.comments}")
                        }
                    }
                }
                if (comments) {
                    CommentsSheet(
                        target = CommentTarget.Video, itemId = v.id, itemOwner = v.author, me = app.me?.username,
                        onAuthor = { comments = false; app.openProfile(it) },
                        onCountChanged = { vm.commentsChanged(v.id, it) },
                        onDismiss = { comments = false },
                    )
                }
                if (confirmDelete) {
                    ConfirmDialog(
                        "Удалить видео?", "Видео исчезнет из net.moments.", "Удалить",
                        onConfirm = { vm.delete(v.id); onBack() }, onDismiss = { confirmDelete = false },
                    )
                }
            }
        }
    }
}

/* ======================= Загрузка видео и историй ======================= */

enum class UploadMode(val label: String) { Short("Короткое"), Long("Длинное"), Story("История") }

@Composable
fun UploadSheet(initialMode: UploadMode, onDone: () -> Unit, onDismiss: () -> Unit) {
    val videos: VideosViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember { mutableStateOf(initialMode) }
    var uri by remember { mutableStateOf<Uri?>(null) }
    var isImage by remember { mutableStateOf(false) }
    var imageData by remember { mutableStateOf<String?>(null) }
    var probe by remember { mutableStateOf<VideoProbe?>(null) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        if (picked == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            uri = picked
            val mime = context.contentResolver.getType(picked).orEmpty()
            isImage = mime.startsWith("image/")
            if (isImage) {
                probe = null
                imageData = ImageLoader.toDataUrl(context, picked, maxSide = 1100, quality = 75)
            } else {
                imageData = null
                probe = Sky.content.probeVideo(context, picked)
                if (mode == UploadMode.Short && (probe?.durationSec ?: 0) > 75) mode = UploadMode.Long
            }
            busy = false
        }
    }

    fun pick() {
        val type = if (mode == UploadMode.Story) ActivityResultContracts.PickVisualMedia.ImageAndVideo
        else ActivityResultContracts.PickVisualMedia.VideoOnly
        picker.launch(PickVisualMediaRequest(type))
    }

    fun publish() {
        val source = uri ?: return
        scope.launch {
            busy = true
            runCatching {
                if (mode == UploadMode.Story) {
                    if (isImage) {
                        Sky.content.createStory("image", imageData ?: throw IllegalStateException(), "", description.trim())
                    } else {
                        val url = Sky.content.uploadFile(context, source, "s")
                        Sky.content.createStory("video", probe?.thumb ?: "", url, description.trim())
                    }
                } else {
                    if (isImage) throw IllegalStateException("Нужен видеофайл")
                    val url = Sky.content.uploadFile(context, source, "v")
                    val name = title.trim().ifEmpty { if (mode == UploadMode.Long) "Длинное видео" else "Без названия" }
                    val v = Sky.content.createVideo(name, description.trim(), url, probe?.thumb, probe?.durationSec ?: 0, mode == UploadMode.Long)
                    videos.added(v)
                }
            }.onSuccess {
                Sky.toast(if (mode == UploadMode.Story) "История опубликована" else "Видео опубликовано \uD83C\uDFAC")
                onDone()
                sheetState.hide()
                onDismiss()
            }.onFailure {
                Sky.toast(it.message?.takeIf { m -> m.length < 100 } ?: "Не удалось загрузить. Проверь соединение.")
            }
            busy = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Загрузка", style = MaterialTheme.typography.titleLarge)
            ConnectedToggleGroup(
                options = UploadMode.entries.map { it.label },
                selected = mode.ordinal,
                onSelect = { mode = UploadMode.entries[it]; if (mode != UploadMode.Story && isImage) { uri = null; imageData = null } },
            )
            if (busy) LinearWavyProgressIndicator(Modifier.fillMaxWidth())

            val preview = imageData ?: probe?.thumb
            Surface(
                onClick = { pick() },
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (uri != null && preview != null) {
                    PostImage(preview)
                } else {
                    Column(
                        Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.VideoLibrary, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            if (uri != null) "Файл выбран" else if (mode == UploadMode.Story) "Выбрать фото или видео" else "Выбрать видео",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
            probe?.takeIf { it.durationSec > 0 }?.let {
                Text("Длительность: ${formatDuration(it.durationSec.toDouble())}", style = MaterialTheme.typography.bodySmall)
            }
            if (mode != UploadMode.Story) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it.take(120) }, label = { Text("Название") },
                    singleLine = true, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = description, onValueChange = { description = it.take(2000) },
                label = { Text(if (mode == UploadMode.Story) "Подпись" else "Описание") },
                minLines = 2, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = ::publish,
                enabled = !busy && uri != null && (mode == UploadMode.Story || !isImage),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Опубликовать") }
        }
    }
}
