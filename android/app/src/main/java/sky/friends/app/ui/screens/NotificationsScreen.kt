package sky.friends.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ModeComment
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.SkyNotification
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.Route
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.ConnectedToggleGroup
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.segmentShape

class NotificationsViewModel : ViewModel() {
    var items by mutableStateOf<List<SkyNotification>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private var avatars by mutableStateOf<Map<String, String?>>(emptyMap())

    fun avatar(user: String): String? = avatars[user]

    fun load(refresh: Boolean = false) = viewModelScope.launch {
        if (refresh) refreshing = true
        runCatching { Sky.api.notifications() }
            .onSuccess { items = it }
            .onFailure { Sky.toast("Уведомления не загрузились") }
        if (avatars.isEmpty()) {
            runCatching { Sky.api.users() }.onSuccess { list ->
                avatars = list.associate { it.username to it.avatar }
            }
        }
        loading = false
        refreshing = false
    }

    fun markAllRead(onDone: () -> Unit) = viewModelScope.launch {
        runCatching { Sky.api.markNotificationsRead() }.onSuccess {
            val now = java.time.Instant.now().toString()
            items = items.map { if (it.readAt == null) it.copy(readAt = now) else it }
            onDone()
        }
    }
}

private data class KindStyle(val icon: ImageVector, val shape: RoundedPolygon, val verb: String)

private fun styleOf(kind: String): KindStyle = when (kind) {
    "like" -> KindStyle(Icons.Filled.Favorite, MaterialShapes.Heart, "оценил(а) твою публикацию")
    "comment" -> KindStyle(Icons.Filled.ModeComment, MaterialShapes.Cookie4Sided, "прокомментировал(а)")
    "repost" -> KindStyle(Icons.Filled.Repeat, MaterialShapes.Pentagon, "сделал(а) репост")
    "mention" -> KindStyle(Icons.Filled.AlternateEmail, MaterialShapes.Sunny, "упомянул(а) тебя")
    "follow" -> KindStyle(Icons.Filled.PersonAdd, MaterialShapes.Clover4Leaf, "подписался(-ась) на тебя")
    else -> KindStyle(Icons.Filled.NotificationsNone, MaterialShapes.Circle, "")
}

@Composable
fun NotificationsScreen(app: AppViewModel, onBack: () -> Unit) {
    val vm: NotificationsViewModel = viewModel()
    var filter by rememberSaveable { mutableStateOf(0) }
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(Unit) {
        vm.load()
        // как на сайте: открыл уведомления — они прочитаны
        kotlinx.coroutines.delay(1500)
        vm.markAllRead(app::clearNotificationBadge)
    }

    val list = when (filter) {
        1 -> vm.items.filter { it.kind == "mention" || it.kind == "comment" }
        2 -> vm.items.filter { it.kind == "follow" }
        else -> vm.items
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Уведомления") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } },
                actions = {
                    if (vm.items.any { it.readAt == null }) {
                        TextButton(onClick = { vm.markAllRead(app::clearNotificationBadge) }) { Text("Прочитать все") }
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = vm.refreshing,
            onRefresh = { vm.load(refresh = true) },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "filter") {
                    ConnectedToggleGroup(
                        options = listOf("Все", "Упоминания", "Подписки"),
                        selected = filter,
                        onSelect = { filter = it },
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                when {
                    vm.loading -> item(key = "loading") { Box(Modifier.fillMaxWidth().padding(48.dp)) { CenterLoading() } }
                    list.isEmpty() -> item(key = "empty") {
                        EmptyState(
                            Icons.Filled.NotificationsNone, "Тишина",
                            "Здесь появятся лайки, комментарии, репосты, упоминания и новые подписчики.",
                        )
                    }
                }
                itemsIndexed(list, key = { _, n -> n.id }) { index, n ->
                    val st = styleOf(n.kind)
                    val unread = n.readAt == null
                    Surface(
                        onClick = {
                            when {
                                n.kind == "follow" || n.refKind == "user" -> app.openProfile(n.actor)
                                n.refKind == "post" && n.refId != null -> app.push(Route.PostDetail(n.refId))
                                n.refKind == "video" && n.refId != null -> app.push(Route.VideoPlayer(n.refId))
                                else -> { app.stack.clear(); app.tab = sky.friends.app.ui.Tab.Memes }
                            }
                        },
                        shape = segmentShape(index, list.size),
                        color = if (unread) cs.primaryContainer.copy(alpha = 0.45f) else cs.surfaceContainer,
                        modifier = Modifier.animateItem(),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                Avatar(n.actor, vm.avatar(n.actor), 48.dp)
                                Box(
                                    Modifier.size(24.dp).align(Alignment.BottomEnd).offset(4.dp, 4.dp)
                                        .clip(st.shape.toShape()).background(cs.tertiary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(st.icon, null, Modifier.size(13.dp), tint = cs.onTertiary)
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("@${n.actor}") }
                                        append(" ")
                                        append(st.verb)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (!n.snippet.isNullOrBlank()) {
                                    Text(
                                        n.snippet, style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(timeAgo(n.createdAt), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                if (unread) {
                                    Spacer(Modifier.size(6.dp))
                                    Box(Modifier.size(8.dp).clip(MaterialShapes.Circle.toShape()).background(cs.primary))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
