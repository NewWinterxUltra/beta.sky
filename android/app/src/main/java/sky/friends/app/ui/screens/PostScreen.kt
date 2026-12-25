package sky.friends.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.outlined.ModeComment
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.Comment
import sky.friends.app.data.PostUi
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.PostCard
import sky.friends.app.ui.components.richText
import sky.friends.app.ui.components.segmentShape
import sky.friends.app.ui.components.shareText

class PostViewModel(private val postId: String) : ViewModel() {
    private val api = Sky.api
    var post by mutableStateOf<PostUi?>(null)
        private set
    var comments by mutableStateOf<List<Comment>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var notFound by mutableStateOf(false)
        private set
    var sending by mutableStateOf(false)
        private set
    var deleted by mutableStateOf(false)
        private set

    init { load() }

    fun load() = viewModelScope.launch {
        loading = true
        runCatching {
            val p = api.post(postId)
            if (p == null) {
                notFound = true
            } else {
                val list = api.comments(postId)
                comments = list
                post = PostUi(
                    post = p,
                    liked = postId in runCatching { api.likedPostIds() }.getOrDefault(emptySet()),
                    reposted = postId in runCatching { api.repostedPostIds() }.getOrDefault(emptySet()),
                    saved = postId in runCatching { api.savedPostIds() }.getOrDefault(emptySet()),
                    comments = list.size,
                )
            }
        }.onFailure { Sky.toast("Не удалось загрузить публикацию") }
        loading = false
    }

    private fun needLogin(): Boolean {
        if (api.signedIn) return false
        Sky.toast("Войди, чтобы сделать это"); return true
    }

    fun toggleLike() {
        val cur = post ?: return
        if (needLogin()) return
        val like = !cur.liked
        post = cur.copy(liked = like, likes = (cur.likes + if (like) 1 else -1).coerceAtLeast(0))
        viewModelScope.launch {
            runCatching { api.setLike(postId, like) }
                .onSuccess { n -> post = post?.copy(likes = n) }
                .onFailure { post = cur; Sky.toast("Лайк не сохранился") }
        }
    }

    fun toggleRepost() {
        val cur = post ?: return
        if (needLogin()) return
        val on = !cur.reposted
        post = cur.copy(reposted = on, reposts = (cur.reposts + if (on) 1 else -1).coerceAtLeast(0))
        viewModelScope.launch {
            runCatching { api.setRepost(cur.post, on) }
                .onSuccess { n -> post = post?.copy(reposts = n); Sky.toast(if (on) "Репост опубликован" else "Репост убран") }
                .onFailure { post = cur; Sky.toast("Не удалось сделать репост") }
        }
    }

    fun toggleSave() {
        val cur = post ?: return
        if (needLogin()) return
        val on = !cur.saved
        post = cur.copy(saved = on)
        viewModelScope.launch {
            runCatching { api.setSaved(postId, on) }.onFailure { post = cur; Sky.toast("Не удалось сохранить") }
        }
    }

    fun delete() = viewModelScope.launch {
        runCatching { api.deletePost(postId) }
            .onSuccess { deleted = true; Sky.toast("Публикация удалена") }
            .onFailure { Sky.toast("Не удалось удалить") }
    }

    fun send(text: String, onSent: () -> Unit) {
        if (needLogin() || text.isBlank()) return
        viewModelScope.launch {
            sending = true
            runCatching { api.addComment(postId, text.trim()) }
                .onSuccess { c ->
                    comments = comments + c
                    post = post?.copy(comments = comments.size)
                    onSent()
                }
                .onFailure { Sky.toast("Комментарий не отправлен") }
            sending = false
        }
    }

    fun deleteComment(c: Comment) = viewModelScope.launch {
        runCatching { api.deleteComment(c.id) }
            .onSuccess { comments = comments - c; post = post?.copy(comments = comments.size) }
            .onFailure { Sky.toast("Не удалось удалить комментарий") }
    }
}

@Composable
fun PostScreen(app: AppViewModel, postId: String, onBack: () -> Unit) {
    val vm: PostViewModel = viewModel(key = "post-$postId") { PostViewModel(postId) }
    val context = LocalContext.current
    val me = app.me?.username
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(vm.deleted) { if (vm.deleted) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Публикация") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                },
            )
        },
        bottomBar = {
            if (!app.isGuest && vm.post != null) {
                CommentInput(sending = vm.sending, onSend = { text, clear -> vm.send(text, clear) })
            }
        },
    ) { padding ->
        when {
            vm.loading && vm.post == null -> CenterLoading(Modifier.padding(padding))
            vm.notFound -> EmptyState(
                Icons.Filled.SearchOff, "Публикация не найдена", "Возможно, её удалили.",
                Modifier.padding(padding),
            )
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                vm.post?.let { ui ->
                    item(key = "post") {
                        PostCard(
                            ui = ui,
                            me = me,
                            onLike = vm::toggleLike,
                            onComment = { },
                            onRepost = vm::toggleRepost,
                            onSave = vm::toggleSave,
                            onShare = { shareText(context, shareBody(ui.post)) },
                            onAuthor = app::openProfile,
                            onDelete = { vm.delete() },
                            modifier = Modifier.padding(bottom = 16.dp),
                        )
                    }
                }
                item(key = "header") {
                    Text(
                        "Комментарии · ${vm.comments.size}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                    )
                }
                if (vm.comments.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(Icons.Outlined.ModeComment, "Пока без комментариев", "Будь первым!")
                    }
                }
                itemsIndexed(vm.comments, key = { _, c -> c.id }) { index, c ->
                    Surface(
                        shape = segmentShape(index, vm.comments.size),
                        color = cs.surfaceContainer,
                        modifier = Modifier.fillMaxWidth().animateItem(),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                            Avatar(
                                c.author, c.authorAvatar, 36.dp,
                                Modifier.clickable { app.openProfile(c.author) },
                                shape = MaterialShapes.Cookie6Sided.toShape(),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("@${c.author}", style = MaterialTheme.typography.titleSmall)
                                    Spacer(Modifier.width(6.dp))
                                    Text(timeAgo(c.createdAt), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                Text(richText(c.text.orEmpty(), cs.primary), style = MaterialTheme.typography.bodyMedium)
                            }
                            val canDelete = me != null && (c.author == me || vm.post?.post?.author == me)
                            if (canDelete) {
                                IconButton(onClick = { vm.deleteComment(c) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Filled.Delete, "Удалить", Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentInput(sending: Boolean, onSend: (String, () -> Unit) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Написать комментарий…") },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
                maxLines = 4,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = cs.surfaceContainerHighest,
                    unfocusedContainerColor = cs.surfaceContainerHighest,
                ),
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { onSend(text) { text = "" } },
                enabled = text.isNotBlank() && !sending,
                shape = MaterialShapes.Cookie9Sided.toShape(),
                modifier = Modifier.size(52.dp),
            ) {
                if (sending) LoadingIndicator(Modifier.size(28.dp))
                else Icon(Icons.AutoMirrored.Filled.Send, "Отправить")
            }
        }
    }
}
