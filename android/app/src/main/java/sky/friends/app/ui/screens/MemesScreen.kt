package sky.friends.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ModeComment
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.CommentTarget
import sky.friends.app.data.ImageLoader
import sky.friends.app.data.Meme
import sky.friends.app.data.MemeUi
import sky.friends.app.data.SupabaseConfig
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.CommentsSheet
import sky.friends.app.ui.components.ConfirmDialog
import sky.friends.app.ui.components.ConnectedToggleGroup
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.ExpressivePill
import sky.friends.app.ui.components.LikePill
import sky.friends.app.ui.components.PostImage
import sky.friends.app.ui.components.compact
import sky.friends.app.ui.components.shareText

/* ======================= ViewModel ======================= */

private val memeFilters = listOf("all" to "Все", "top" to "Топ недели", "лор" to "#лор", "кринж" to "#кринж", "классика" to "#классика")

class MemesViewModel : ViewModel() {
    var filter by mutableStateOf("all")
        private set
    var memes by mutableStateOf<List<MemeUi>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    private var liked = emptySet<String>()
    private var reposted = emptySet<String>()
    private var saved = emptySet<String>()

    init { load() }

    fun selectFilter(f: String) {
        if (f == filter) return
        filter = f
        load()
    }

    fun load() = viewModelScope.launch {
        loading = true
        runCatching {
            val list = Sky.content.memes(filter)
            liked = runCatching { Sky.content.memeLikedIds() }.getOrDefault(liked)
            reposted = runCatching { Sky.content.memeRepostedIds() }.getOrDefault(reposted)
            saved = runCatching { Sky.content.savedIds("meme") }.getOrDefault(saved)
            val counts = runCatching { Sky.content.memeCommentCounts(list.map { it.id }) }.getOrDefault(emptyMap())
            memes = list.map { MemeUi(it, it.id in liked, it.id in reposted, it.id in saved, counts[it.id] ?: 0) }
        }.onFailure { Sky.toast("Мемы недоступны. Проверь соединение.") }
        loading = false
    }

    private fun update(id: String, f: (MemeUi) -> MemeUi) {
        memes = memes.map { if (it.meme.id == id) f(it) else it }
    }

    private fun needLogin(): Boolean {
        if (Sky.api.signedIn) return false
        Sky.toast("Войди, чтобы ставить лайки и делать репосты"); return true
    }

    fun toggleLike(id: String) {
        if (needLogin()) return
        val cur = memes.firstOrNull { it.meme.id == id } ?: return
        val on = !cur.liked
        liked = if (on) liked + id else liked - id
        update(id) { it.copy(liked = on, likes = (it.likes + if (on) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            runCatching { Sky.content.setMemeLike(id, on) }
                .onSuccess { n -> if (n != null) update(id) { it.copy(likes = n) } }
                .onFailure { liked = if (on) liked - id else liked + id; update(id) { cur }; Sky.toast("Лайк не сохранился") }
        }
    }

    fun toggleRepost(id: String) {
        if (needLogin()) return
        val cur = memes.firstOrNull { it.meme.id == id } ?: return
        val on = !cur.reposted
        reposted = if (on) reposted + id else reposted - id
        update(id) { it.copy(reposted = on, reposts = (it.reposts + if (on) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            runCatching { Sky.content.setMemeRepost(cur.meme, on) }
                .onSuccess { n ->
                    if (n != null) update(id) { it.copy(reposts = n) }
                    Sky.toast(if (on) "Мем репостнут в ленту" else "Репост убран")
                }
                .onFailure { reposted = if (on) reposted - id else reposted + id; update(id) { cur }; Sky.toast("Не удалось сделать репост") }
        }
    }

    fun toggleSave(id: String) {
        if (needLogin()) return
        val cur = memes.firstOrNull { it.meme.id == id } ?: return
        val on = !cur.saved
        saved = if (on) saved + id else saved - id
        update(id) { it.copy(saved = on) }
        viewModelScope.launch {
            runCatching { Sky.content.setSaved("meme", id, on) }
                .onFailure { saved = if (on) saved - id else saved + id; update(id) { cur } }
        }
    }

    fun commentsChanged(id: String, n: Int) = update(id) { it.copy(comments = n) }

    fun delete(id: String) = viewModelScope.launch {
        runCatching { Sky.content.deleteMeme(id) }
            .onSuccess { memes = memes.filterNot { it.meme.id == id }; Sky.toast("Мем удалён") }
            .onFailure { Sky.toast("Не удалось удалить") }
    }

    fun added(m: Meme) {
        memes = listOf(MemeUi(m, false, false, false, 0)) + memes
    }
}

/* ======================= UI ======================= */

@Composable
fun MemesScreen(app: AppViewModel) {
    val vm: MemesViewModel = viewModel()
    val context = LocalContext.current
    var create by remember { mutableStateOf(false) }
    var commentsFor by remember { mutableStateOf<MemeUi?>(null) }
    var deleteFor by remember { mutableStateOf<String?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("local.memes")
                        Text(
                            "Мемы с картинкой, историей, смыслом и лором",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = { IconButton(onClick = { vm.load() }) { Icon(Icons.Filled.Refresh, "Обновить") } },
            )
        },
        floatingActionButton = {
            if (!app.isGuest) {
                FloatingActionButton(onClick = { create = true }, shape = MaterialShapes.Sunny.toShape()) {
                    Icon(Icons.Filled.Add, "Новый мем")
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "filters") {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(memeFilters) { (code, label) ->
                        val selected = vm.filter == code
                        FilterChip(
                            selected = selected,
                            onClick = { vm.selectFilter(code) },
                            label = { Text(label) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Filled.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                            } else null,
                        )
                    }
                }
            }
            when {
                vm.loading && vm.memes.isEmpty() -> item(key = "loading") { Box(Modifier.fillMaxWidth().height(320.dp)) { CenterLoading() } }
                vm.memes.isEmpty() -> item(key = "empty") {
                    EmptyState(Icons.Filled.EmojiEmotions, "Мемов пока нет", "Создай первый — с историей и лором!")
                }
                else -> items(vm.memes, key = { it.meme.id }) { ui ->
                    MemeCard(
                        ui = ui,
                        me = app.me?.username,
                        onLike = { vm.toggleLike(ui.meme.id) },
                        onComment = { commentsFor = ui },
                        onRepost = { vm.toggleRepost(ui.meme.id) },
                        onSave = { vm.toggleSave(ui.meme.id) },
                        onShare = {
                            shareText(context, "@${ui.meme.author} в local.memes: ${ui.meme.title}\n\n${SupabaseConfig.SITE}")
                        },
                        onAuthor = app::openProfile,
                        onDelete = { deleteFor = ui.meme.id },
                        modifier = Modifier.padding(horizontal = 12.dp).animateItem(),
                    )
                }
            }
        }
    }

    if (create) CreateMemeSheet(onCreated = vm::added, onDismiss = { create = false })
    commentsFor?.let { ui ->
        CommentsSheet(
            target = CommentTarget.Meme, itemId = ui.meme.id, itemOwner = ui.meme.author, me = app.me?.username,
            onAuthor = { commentsFor = null; app.openProfile(it) },
            onCountChanged = { vm.commentsChanged(ui.meme.id, it) },
            onDismiss = { commentsFor = null },
        )
    }
    deleteFor?.let { id ->
        ConfirmDialog("Удалить мем?", "Мем исчезнет из local.memes.", "Удалить", onConfirm = { vm.delete(id) }, onDismiss = { deleteFor = null })
    }
}

@Composable
fun MemeCard(
    ui: MemeUi,
    me: String?,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onRepost: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onAuthor: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val m = ui.meme
    val cs = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val hasLore = listOf(m.origin, m.meaning, m.lore).any { !it.isNullOrBlank() }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(m.author, m.authorAvatar, 40.dp, Modifier.clickable { onAuthor(m.author) }, shape = MaterialShapes.Sunny.toShape())
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).clickable { onAuthor(m.author) }) {
                    Text("@${m.author}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        timeAgo(m.createdAt) + (m.tag?.takeIf { it.isNotBlank() }?.let { " · #$it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    )
                }
                if (me != null && me == m.author) {
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Удалить", tint = cs.onSurfaceVariant) }
                }
            }
            Text(m.title, style = MaterialTheme.typography.headlineSmall)
            if (m.image.isNotBlank()) PostImage(m.image)

            if (hasLore) {
                Surface(
                    onClick = { expanded = !expanded },
                    shape = MaterialTheme.shapes.large,
                    color = cs.secondaryContainer,
                    contentColor = cs.onSecondaryContainer,
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("История, смысл и лор", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
                        }
                        AnimatedVisibility(expanded) {
                            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                LoreBlock("Откуда", m.origin)
                                LoreBlock("Смысл", m.meaning)
                                LoreBlock("Лор", m.lore)
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                LikePill(ui.liked, ui.likes, onLike)
                ExpressivePill(Icons.Outlined.ModeComment, ui.comments.compact(), onComment)
                ExpressivePill(Icons.Filled.Repeat, ui.reposts.compact(), onRepost, active = ui.reposted)
                Spacer(Modifier.weight(1f))
                ExpressivePill(if (ui.saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null, onSave, active = ui.saved)
                ExpressivePill(Icons.Filled.Share, null, onShare)
            }
        }
    }
}

@Composable
private fun LoreBlock(title: String, text: String?) {
    if (text.isNullOrBlank()) return
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

private val memeTags = listOf("" to "Без тега", "лор" to "лор", "кринж" to "кринж", "классика" to "классика")

@Composable
private fun CreateMemeSheet(onCreated: (Meme) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var image by remember { mutableStateOf<String?>(null) }
    var origin by remember { mutableStateOf("") }
    var meaning by remember { mutableStateOf("") }
    var lore by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            image = ImageLoader.toDataUrl(context, uri, maxSide = 1100, quality = 75)
            busy = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Новый мем", style = MaterialTheme.typography.titleLarge)
            if (busy) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            OutlinedTextField(
                value = title, onValueChange = { title = it.take(80) }, label = { Text("Название (обязательно)") },
                singleLine = true, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
            )
            val img = image
            if (img != null) {
                Box {
                    PostImage(img)
                    TextButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.align(Alignment.BottomEnd),
                    ) { Text("Заменить") }
                }
            } else {
                Surface(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Картинка мема (обязательно)", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            Text("Тег", style = MaterialTheme.typography.labelLarge)
            ConnectedToggleGroup(options = memeTags.map { it.second }, selected = tag, onSelect = { tag = it })
            OutlinedTextField(
                value = origin, onValueChange = { origin = it.take(3000) }, label = { Text("Откуда мем") },
                minLines = 2, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = meaning, onValueChange = { meaning = it.take(3000) }, label = { Text("Смысл") },
                minLines = 2, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = lore, onValueChange = { lore = it.take(3000) }, label = { Text("Лор") },
                minLines = 2, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = !busy && title.isNotBlank() && image != null,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    val pic = image
                    if (pic != null) scope.launch {
                        busy = true
                        runCatching {
                            Sky.content.createMeme(title.trim(), pic, origin.trim(), meaning.trim(), lore.trim(), memeTags[tag].first)
                        }.onSuccess {
                            onCreated(it)
                            Sky.toast("Мем опубликован \uD83D\uDE04")
                            sheetState.hide()
                            onDismiss()
                        }.onFailure { Sky.toast("Не удалось опубликовать мем") }
                        busy = false
                    }
                },
            ) { Text("Опубликовать") }
        }
    }
}
