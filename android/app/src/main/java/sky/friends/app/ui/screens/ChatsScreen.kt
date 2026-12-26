package sky.friends.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import sky.friends.app.data.SpaceKind
import sky.friends.app.ui.components.ConnectedToggleGroup
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.Conversation
import sky.friends.app.data.Profile
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.Route
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.segmentShape

class ChatsViewModel : ViewModel() {
    var conversations by mutableStateOf<List<Conversation>>(emptyList())
        private set
    var users by mutableStateOf<List<Profile>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var refreshing by mutableStateOf(false)
        private set

    val avatars: Map<String, String?> get() = users.associate { it.username to it.avatar }

    init {
        viewModelScope.launch {
            users = runCatching { Sky.api.users() }.getOrDefault(emptyList())
        }
    }

    suspend fun load() {
        runCatching { Sky.api.conversations() }.onSuccess { conversations = it }
        loading = false
    }

    fun refresh() = viewModelScope.launch {
        refreshing = true
        load()
        refreshing = false
    }
}

@Composable
fun ChatsScreen(app: AppViewModel) {
    val vm: ChatsViewModel = viewModel()
    val spacesVm: SpacesViewModel = viewModel()
    var query by rememberSaveable { mutableStateOf("") }
    var segment by rememberSaveable { mutableIntStateOf(0) }
    var addMenu by remember { mutableStateOf(false) }
    var createKind by remember { mutableStateOf<SpaceKind?>(null) }
    var joinByLink by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(Unit) { spacesVm.load() }
    LaunchedEffect(query, segment) {
        if (segment == 2) { delay(300); spacesVm.search(query) }
    }

    // как на сайте: список диалогов обновляется каждые 20 секунд
    LaunchedEffect(Unit) {
        while (true) {
            vm.load(); delay(20_000)
        }
    }

    val q = query.trim().removePrefix("@").lowercase()
    val convs = if (q.isEmpty()) vm.conversations else vm.conversations.filter { it.peer.lowercase().contains(q) }
    val known = vm.conversations.map { it.peer }.toSet()
    val people = if (q.isEmpty()) emptyList()
    else vm.users.filter { it.username.lowercase().contains(q) && it.username !in known }.take(20)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Чаты") },
                actions = {
                    Box {
                        IconButton(onClick = { addMenu = true }) { Icon(Icons.Filled.Add, "Создать") }
                        DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Новая группа") }, leadingIcon = { Icon(Icons.Filled.Groups, null) },
                                onClick = { addMenu = false; createKind = SpaceKind.Group },
                            )
                            DropdownMenuItem(
                                text = { Text("Новый канал") }, leadingIcon = { Icon(Icons.Filled.Campaign, null) },
                                onClick = { addMenu = false; createKind = SpaceKind.Channel },
                            )
                            DropdownMenuItem(
                                text = { Text("Вступить по ссылке") }, leadingIcon = { Icon(Icons.Filled.Link, null) },
                                onClick = { addMenu = false; joinByLink = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = vm.refreshing,
            onRefresh = { vm.refresh(); spacesVm.load() },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                when (segment) {
                                    1 -> "Найти группу"
                                    2 -> "Найти канал по тегу"
                                    else -> "Найти чат или человека"
                                }
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    )
                }

                item(key = "segments") {
                    ConnectedToggleGroup(
                        options = listOf("Личные", "Группы", "Каналы"),
                        selected = segment,
                        onSelect = { segment = it },
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                if (segment == 0) {
                if (vm.loading && vm.conversations.isEmpty()) {
                    item(key = "loading") { Box(Modifier.fillMaxWidth().padding(48.dp)) { CenterLoading() } }
                } else if (convs.isEmpty() && people.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(
                            Icons.Filled.Forum,
                            if (q.isEmpty()) "Пока нет переписок" else "Никого не нашли",
                            "Найди человека по нику через поиск выше и напиши первым.",
                        )
                    }
                }

                itemsIndexed(convs, key = { _, c -> "c-" + c.peer }) { index, c ->
                    Surface(
                        onClick = { app.push(Route.Chat(c.peer)) },
                        shape = segmentShape(index, convs.size),
                        color = cs.surfaceContainer,
                        modifier = Modifier.animateItem(),
                    ) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = {
                                Avatar(c.peer, vm.avatars[c.peer], 48.dp, shape = MaterialShapes.Cookie9Sided.toShape())
                            },
                            headlineContent = {
                                Text(
                                    "@${c.peer}",
                                    fontWeight = if (c.unread > 0) FontWeight.Bold else FontWeight.SemiBold,
                                )
                            },
                            supportingContent = {
                                Text(
                                    (if (c.mine) "Ты: " else "") + c.lastText,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = if (c.unread > 0) cs.onSurface else cs.onSurfaceVariant,
                                )
                            },
                            trailingContent = {
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(timeAgo(c.lastAt), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    if (c.unread > 0) Badge { Text("${c.unread}") }
                                }
                            },
                        )
                    }
                }

                if (people.isNotEmpty()) {
                    item(key = "people-header") {
                        Text(
                            "Люди", style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp),
                        )
                    }
                    itemsIndexed(people, key = { _, p -> "u-" + p.username }) { index, p ->
                        Surface(
                            onClick = { app.push(Route.Chat(p.username)) },
                            shape = segmentShape(index, people.size),
                            color = cs.surfaceContainerLow,
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                leadingContent = { Avatar(p.username, p.avatar, 44.dp) },
                                headlineContent = { Text("@${p.username}") },
                                supportingContent = {
                                    Text(p.bio?.takeIf { it.isNotBlank() } ?: "Написать сообщение", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                            )
                        }
                    }
                }
                } else {
                    spaceItems(
                        kind = if (segment == 1) SpaceKind.Group else SpaceKind.Channel,
                        vm = spacesVm,
                        query = query,
                        onOpen = { app.push(Route.SpaceChat(it)) },
                    )
                }
            }
        }
    }

    createKind?.let { kind ->
        CreateSpaceSheet(
            kind = kind,
            onCreated = { sp -> spacesVm.added(sp); app.push(Route.SpaceChat(sp)) },
            onDismiss = { createKind = null },
        )
    }
    if (joinByLink) JoinByLinkDialog(onToken = { app.pendingJoin = it }, onDismiss = { joinByLink = false })
}
