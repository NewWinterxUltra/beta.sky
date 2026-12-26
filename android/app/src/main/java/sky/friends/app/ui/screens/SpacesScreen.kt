package sky.friends.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.ChannelAdmin
import sky.friends.app.data.ChatChannel
import sky.friends.app.data.ImageLoader
import sky.friends.app.data.InvitePreview
import sky.friends.app.data.Space
import sky.friends.app.data.SpaceKind
import sky.friends.app.data.SpaceMessage
import sky.friends.app.data.clockTime
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.Route
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.ConfirmDialog
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.PostImage
import sky.friends.app.ui.components.richText
import sky.friends.app.ui.components.segmentShape
import sky.friends.app.ui.components.shareText

/* ======================= Список групп и каналов ======================= */

class SpacesViewModel : ViewModel() {
    var spaces by mutableStateOf<List<Space>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var found by mutableStateOf<List<ChatChannel>>(emptyList())
        private set

    fun load() = viewModelScope.launch {
        runCatching { Sky.spaces.mySpaces() }.onSuccess { spaces = it }
        loading = false
    }

    fun search(q: String) = viewModelScope.launch {
        found = if (q.trim().length < 2) emptyList() else runCatching { Sky.spaces.searchChannels(q) }.getOrDefault(emptyList())
    }

    fun added(s: Space) {
        spaces = listOf(s) + spaces.filterNot { it.id == s.id }
    }

    fun removed(id: String) {
        spaces = spaces.filterNot { it.id == id }
    }
}

fun channelToSpace(c: ChatChannel) = Space(SpaceKind.Channel, c.id, c.name, c.owner, c.avatarUrl, c.handle, c.description)

/** Блок списка групп или каналов внутри LazyColumn экрана «Чаты». */
fun LazyListScope.spaceItems(
    kind: SpaceKind,
    vm: SpacesViewModel,
    query: String,
    onOpen: (Space) -> Unit,
) {
    val q = query.trim().removePrefix("@").lowercase()
    val mine = vm.spaces.filter { it.kind == kind && (q.isEmpty() || it.name.lowercase().contains(q) || (it.handle ?: "").contains(q)) }
    if (vm.loading && vm.spaces.isEmpty()) {
        item(key = "sp-loading") { Box(Modifier.fillMaxWidth().padding(48.dp)) { CenterLoading() } }
        return
    }
    if (mine.isEmpty() && (kind == SpaceKind.Group || vm.found.isEmpty())) {
        item(key = "sp-empty") {
            if (kind == SpaceKind.Group) {
                EmptyState(Icons.Filled.Groups, "Групп пока нет", "Создай группу кнопкой «+» вверху или вступи по пригласительной ссылке.")
            } else {
                EmptyState(Icons.Filled.Campaign, "Нет подписок на каналы", "Найди канал по тегу через поиск или создай свой.")
            }
        }
    }
    itemsIndexed(mine, key = { _, s -> "sp-" + s.id }) { index, s ->
        SpaceRow(s, segmentShape(index, mine.size), onClick = { onOpen(s) })
    }
    if (kind == SpaceKind.Channel) {
        val known = vm.spaces.map { it.id }.toSet()
        val extra = vm.found.filter { it.id !in known }
        if (extra.isNotEmpty()) {
            item(key = "found-h") {
                Text("Найденные каналы", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp))
            }
            itemsIndexed(extra, key = { _, c -> "fc-" + c.id }) { index, c ->
                SpaceRow(channelToSpace(c), segmentShape(index, extra.size), onClick = { onOpen(channelToSpace(c)) })
            }
        }
    }
}

@Composable
private fun SpaceRow(s: Space, shape: androidx.compose.ui.graphics.Shape, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = shape, color = cs.surfaceContainer) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = {
                Avatar(
                    s.name, s.avatar, 48.dp,
                    shape = if (s.kind == SpaceKind.Group) MaterialShapes.Clover4Leaf.toShape() else MaterialShapes.Sunny.toShape(),
                )
            },
            headlineContent = { Text((if (s.kind == SpaceKind.Group) "\uD83D\uDC65 " else "\uD83D\uDCE2 ") + s.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = {
                Text(
                    if (s.kind == SpaceKind.Channel) "@${s.handle ?: ""} · канал" else "Группа · владелец @${s.owner}",
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}

/* ======================= Создание группы / канала ======================= */

@Composable
fun CreateSpaceSheet(kind: SpaceKind, onCreated: (Space) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { avatar = ImageLoader.toDataUrl(context, uri, maxSide = 320, quality = 80) }
    }
    val isChannel = kind == SpaceKind.Channel

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (isChannel) "Новый канал" else "Новая группа", style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
            if (busy) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            Box {
                Avatar(
                    name.ifBlank { if (isChannel) "К" else "Г" }, avatar, 96.dp,
                    shape = if (isChannel) MaterialShapes.Sunny.toShape() else MaterialShapes.Clover4Leaf.toShape(),
                )
                FilledIconButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.align(Alignment.BottomEnd).size(36.dp),
                ) { Icon(Icons.Filled.AddPhotoAlternate, "Аватар", Modifier.size(18.dp)) }
            }
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(48) }, label = { Text("Название") },
                singleLine = true, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
            )
            if (isChannel) {
                OutlinedTextField(
                    value = handle, onValueChange = { v -> handle = v.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(32) },
                    label = { Text("Тег канала (латиница, от 4 символов)") }, prefix = { Text("@") },
                    singleLine = true, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = description, onValueChange = { description = it.take(300) }, label = { Text("Описание") },
                minLines = 2, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = !busy && name.trim().length >= 2 && (!isChannel || handle.length >= 4),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    scope.launch {
                        busy = true
                        runCatching {
                            if (isChannel) Sky.spaces.createChannel(name.trim(), handle, description.trim(), avatar)
                            else Sky.spaces.createGroup(name.trim(), description.trim(), avatar)
                        }.onSuccess {
                            Sky.toast(if (isChannel) "Канал создан" else "Группа создана")
                            onCreated(it)
                            sheetState.hide()
                            onDismiss()
                        }.onFailure {
                            Sky.toast(it.message?.takeIf { m -> m.length < 90 } ?: "Не удалось создать")
                        }
                        busy = false
                    }
                },
            ) { Text("Создать") }
        }
    }
}

/* ======================= Вступление по ссылке ======================= */

/** Достаёт токен из ссылки «…#join=TOKEN» или принимает голый токен. */
fun parseJoinToken(text: String): String? {
    val t = text.trim()
    if (t.isEmpty()) return null
    val m = Regex("join=([A-Za-z0-9_-]+)").find(t)
    return m?.groupValues?.get(1) ?: t.takeIf { Regex("^[A-Za-z0-9_-]{6,}$").matches(it) }
}

@Composable
fun JoinByLinkDialog(onToken: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Вступить по ссылке") },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                label = { Text("Пригласительная ссылка") },
            )
        },
        confirmButton = {
            Button(onClick = { parseJoinToken(text)?.let { onDismiss(); onToken(it) } ?: Sky.toast("Это не похоже на ссылку-приглашение") }) {
                Text("Дальше")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
fun JoinGroupDialog(app: AppViewModel, token: String) {
    var preview by remember { mutableStateOf<InvitePreview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(token) {
        preview = Sky.spaces.invitePreview(token)
        loading = false
        if (preview == null) {
            Sky.toast("Приглашение недействительно или ссылку сбросили")
            app.pendingJoin = null
        }
    }
    val p = preview
    if (loading) {
        AlertDialog(onDismissRequest = { app.pendingJoin = null }, confirmButton = {}, text = {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
        })
        return
    }
    if (p == null) return
    fun open() {
        app.pendingJoin = null
        app.push(Route.SpaceChat(Space(SpaceKind.Group, p.groupId, p.name, "", p.avatarUrl)))
    }
    if (p.isMember) {
        LaunchedEffect(p.groupId) { open() }
        return
    }
    AlertDialog(
        onDismissRequest = { app.pendingJoin = null },
        icon = { Avatar(p.name, p.avatarUrl, 64.dp, shape = MaterialShapes.Clover4Leaf.toShape()) },
        title = { Text("Вступить в группу?") },
        text = { Text("«${p.name}» · участников: ${p.members}") },
        confirmButton = {
            Button(enabled = !busy, onClick = {
                scope.launch {
                    busy = true
                    runCatching { Sky.spaces.join(token) }
                        .onSuccess { Sky.toast("Ты в группе «${p.name}»"); open() }
                        .onFailure { Sky.toast("Не удалось вступить в группу") }
                    busy = false
                }
            }) { Text("Вступить") }
        },
        dismissButton = { TextButton(onClick = { app.pendingJoin = null }) { Text("Отмена") } },
    )
}

/* ======================= Чат группы / канала ======================= */

class SpaceChatViewModel(val space: Space) : ViewModel() {
    var messages by mutableStateOf<List<SpaceMessage>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var sending by mutableStateOf(false)
        private set
    var isMember by mutableStateOf(space.kind == SpaceKind.Group)
        private set
    var admin by mutableStateOf<ChannelAdmin?>(null)
        private set
    var membersCount by mutableStateOf<Int?>(null)
        private set
    var avatars by mutableStateOf<Map<String, String?>>(emptyMap())
        private set

    private val me get() = Sky.api.me
    val isOwner: Boolean get() = space.owner.isNotEmpty() && space.owner == me
    val canPost: Boolean
        get() = space.kind == SpaceKind.Group || isOwner || admin?.canPost == true
    val canDeleteOthers: Boolean
        get() = space.kind == SpaceKind.Channel && (isOwner || admin?.canDelete == true)

    init {
        viewModelScope.launch {
            if (space.kind == SpaceKind.Channel) {
                isMember = runCatching { Sky.spaces.isChannelMember(space.id) }.getOrDefault(false)
                admin = Sky.spaces.myChannelAdmin(space.id)
                membersCount = runCatching { Sky.spaces.subscribers(space.id) }.getOrNull()
            } else {
                membersCount = runCatching { Sky.spaces.members(space).size }.getOrNull()
            }
            avatars = runCatching { Sky.api.users().associate { it.username to it.avatar } }.getOrDefault(emptyMap())
        }
    }

    suspend fun poll() {
        runCatching { Sky.spaces.messages(space) }.onSuccess { messages = it }
        loading = false
    }

    fun send(text: String, image: String?, onSent: () -> Unit) {
        if (text.isBlank() && image == null) return
        viewModelScope.launch {
            sending = true
            runCatching { Sky.spaces.send(space, text.trim(), image) }
                .onSuccess { messages = messages + it; onSent() }
                .onFailure { Sky.toast("Сообщение не отправлено") }
            sending = false
        }
    }

    fun delete(m: SpaceMessage) = viewModelScope.launch {
        runCatching { Sky.spaces.deleteMessage(space, m.id) }
            .onSuccess { messages = messages - m }
            .onFailure { Sky.toast("Не удалось удалить") }
    }

    fun edit(m: SpaceMessage, text: String) = viewModelScope.launch {
        runCatching { Sky.spaces.editMessage(space, m.id, text) }
            .onSuccess { messages = messages.map { if (it.id == m.id) it.copy(text = text, editedAt = "now") else it } }
            .onFailure { Sky.toast("Не удалось изменить") }
    }

    fun subscribe() = viewModelScope.launch {
        runCatching { Sky.spaces.subscribe(space.id) }
            .onSuccess { isMember = true; membersCount = membersCount?.plus(1); Sky.toast("Ты подписан на канал") }
            .onFailure { Sky.toast("Не удалось подписаться") }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpaceChatScreen(app: AppViewModel, space: Space, onBack: () -> Unit) {
    val vm: SpaceChatViewModel = viewModel(key = "space-${space.id}") { SpaceChatViewModel(space) }
    val spacesVm: SpacesViewModel = viewModel()
    val me = app.me?.username
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var menu by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showMembers by remember { mutableStateOf(false) }
    var showAdmins by remember { mutableStateOf(false) }
    var actionFor by remember { mutableStateOf<SpaceMessage?>(null) }
    var editFor by remember { mutableStateOf<SpaceMessage?>(null) }
    val cs = MaterialTheme.colorScheme
    val isGroup = space.kind == SpaceKind.Group

    LaunchedEffect(space.id) {
        while (true) { vm.poll(); delay(4_000) }
    }
    LaunchedEffect(vm.messages.size) { if (vm.messages.isNotEmpty()) listState.animateScrollToItem(0) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val data = ImageLoader.toDataUrl(context, uri, maxSide = 760, quality = 70)
            if (data != null) vm.send("", data) {} else Sky.toast("Не удалось открыть фото")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(
                            space.name, space.avatar, 40.dp,
                            shape = if (isGroup) MaterialShapes.Clover4Leaf.toShape() else MaterialShapes.Sunny.toShape(),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(space.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                (if (isGroup) "Группа" else "Канал @${space.handle ?: ""}") + (vm.membersCount?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Меню") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (isGroup) "Участники" else "Подписчики") },
                                leadingIcon = { Icon(Icons.Filled.People, null) },
                                onClick = { menu = false; showMembers = true },
                            )
                            if (isGroup) {
                                DropdownMenuItem(
                                    text = { Text("Пригласительная ссылка") },
                                    leadingIcon = { Icon(Icons.Filled.Link, null) },
                                    onClick = {
                                        menu = false
                                        scope.launch {
                                            runCatching { Sky.spaces.inviteLink(space.id, false) }
                                                .onSuccess { shareText(context, "Вступай в группу «${space.name}» в Friends.Sky:\n$it") }
                                                .onFailure { Sky.toast(it.message ?: "Не удалось получить ссылку") }
                                        }
                                    },
                                )
                            }
                            if (!isGroup && vm.isOwner) {
                                DropdownMenuItem(
                                    text = { Text("Администраторы") },
                                    leadingIcon = { Icon(Icons.Filled.AdminPanelSettings, null) },
                                    onClick = { menu = false; showAdmins = true },
                                )
                            }
                            if (!isGroup) {
                                DropdownMenuItem(
                                    text = { Text("Поделиться каналом") },
                                    leadingIcon = { Icon(Icons.Filled.Link, null) },
                                    onClick = { menu = false; shareText(context, "Канал @${space.handle} в Friends.Sky: ${sky.friends.app.data.SupabaseConfig.SITE}") },
                                )
                            }
                            if (vm.isMember && !vm.isOwner) {
                                DropdownMenuItem(
                                    text = { Text(if (isGroup) "Покинуть группу" else "Отписаться") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, null) },
                                    onClick = { menu = false; confirmLeave = true },
                                )
                            }
                            if (vm.isOwner) {
                                DropdownMenuItem(
                                    text = { Text(if (isGroup) "Удалить группу" else "Удалить канал") },
                                    leadingIcon = { Icon(Icons.Filled.Delete, null) },
                                    onClick = { menu = false; confirmDelete = true },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            when {
                !vm.isMember && !isGroup -> Surface(color = cs.surfaceContainer) {
                    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), contentAlignment = Alignment.Center) {
                        Button(onClick = { vm.subscribe() }, modifier = Modifier.fillMaxWidth()) { Text("Подписаться на канал") }
                    }
                }
                vm.canPost -> SpaceInput(
                    sending = vm.sending,
                    onPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onSend = { text, clear -> vm.send(text, null, clear) },
                )
                else -> Surface(color = cs.surfaceContainer) {
                    Text(
                        "Публиковать в канале могут только владелец и администраторы",
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    )
                }
            }
        },
    ) { padding ->
        when {
            vm.loading && vm.messages.isEmpty() -> CenterLoading(Modifier.padding(padding))
            vm.messages.isEmpty() -> EmptyState(
                if (isGroup) Icons.Filled.Groups else Icons.Filled.Campaign,
                if (isGroup) "В группе пока тихо" else "В канале пока нет публикаций",
                if (vm.canPost) "Напиши первое сообщение!" else "Загляни позже.",
                Modifier.padding(padding),
            )
            else -> LazyColumn(
                state = listState,
                reverseLayout = true,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(vm.messages.asReversed(), key = { it.id }) { m ->
                    val mine = m.sender == me
                    val channelPost = !isGroup
                    Row(
                        Modifier.fillMaxWidth().animateItem(),
                        horizontalArrangement = if (mine && !channelPost) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        if (!mine && isGroup) {
                            Avatar(m.sender, vm.avatars[m.sender], 32.dp, shape = MaterialShapes.Cookie6Sided.toShape())
                            Spacer(Modifier.width(6.dp))
                        }
                        Surface(
                            color = if (mine && !channelPost) cs.primary else cs.surfaceContainerHigh,
                            contentColor = if (mine && !channelPost) cs.onPrimary else cs.onSurface,
                            shape = if (channelPost) MaterialTheme.shapes.large
                            else if (mine) RoundedCornerShape(24.dp, 24.dp, 6.dp, 24.dp) else RoundedCornerShape(24.dp, 24.dp, 24.dp, 6.dp),
                            modifier = Modifier
                                .then(if (channelPost) Modifier.fillMaxWidth() else Modifier.widthIn(max = 300.dp))
                                .combinedClickable(onClick = {}, onLongClick = {
                                    if (mine || vm.canDeleteOthers) actionFor = m
                                }),
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                if (isGroup && !mine) {
                                    Text("@${m.sender}", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                                }
                                if (!m.image.isNullOrBlank()) PostImage(m.image, Modifier.padding(bottom = 6.dp), shape = MaterialTheme.shapes.medium)
                                val text = m.text.orEmpty()
                                if (text.isNotBlank()) {
                                    Text(richText(text, if (mine && !channelPost) cs.inversePrimary else cs.primary), style = MaterialTheme.typography.bodyLarge)
                                }
                                Text(
                                    clockTime(m.createdAt) + if (m.editedAt != null) " · изменено" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.align(Alignment.End),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    actionFor?.let { m ->
        AlertDialog(
            onDismissRequest = { actionFor = null },
            title = { Text("Сообщение") },
            text = { Text(m.text?.take(200).orEmpty().ifBlank { "\uD83D\uDDBC Фото" }) },
            confirmButton = {
                Row {
                    if (m.sender == me && !m.text.isNullOrBlank()) {
                        TextButton(onClick = { actionFor = null; editFor = m }) {
                            Icon(Icons.Filled.Edit, null); Spacer(Modifier.width(4.dp)); Text("Изменить")
                        }
                    }
                    TextButton(onClick = { actionFor = null; vm.delete(m) }) {
                        Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(4.dp)); Text("Удалить")
                    }
                }
            },
            dismissButton = { TextButton(onClick = { actionFor = null }) { Text("Отмена") } },
        )
    }
    editFor?.let { m ->
        var text by remember(m.id) { mutableStateOf(m.text.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editFor = null },
            title = { Text("Изменить сообщение") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, minLines = 2) },
            confirmButton = {
                Button(enabled = text.isNotBlank(), onClick = { editFor = null; vm.edit(m, text.trim()) }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { editFor = null }) { Text("Отмена") } },
        )
    }
    if (confirmLeave) {
        ConfirmDialog(
            if (isGroup) "Покинуть группу?" else "Отписаться от канала?", "Вернуться можно по ссылке или через поиск.", "Да",
            onConfirm = {
                scope.launch {
                    runCatching { Sky.spaces.leave(space) }
                        .onSuccess { spacesVm.removed(space.id); onBack() }
                        .onFailure { Sky.toast("Не удалось") }
                }
            },
            onDismiss = { confirmLeave = false },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            if (isGroup) "Удалить группу?" else "Удалить канал?", "Все сообщения будут удалены без возможности восстановления.", "Удалить",
            onConfirm = {
                scope.launch {
                    runCatching { Sky.spaces.deleteSpace(space) }
                        .onSuccess { spacesVm.removed(space.id); Sky.toast("Удалено"); onBack() }
                        .onFailure { Sky.toast("Не удалось удалить") }
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (showMembers) MembersSheet(space, onOpen = { showMembers = false; app.openProfile(it) }, onDismiss = { showMembers = false })
    if (showAdmins) ChannelAdminsSheet(space, onDismiss = { showAdmins = false })
}

@Composable
private fun SpaceInput(sending: Boolean, onPhoto: () -> Unit, onSend: (String, () -> Unit) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPhoto) { Icon(Icons.Filled.AddPhotoAlternate, "Фото", tint = cs.primary) }
            TextField(
                value = text, onValueChange = { text = it }, placeholder = { Text("Сообщение") },
                modifier = Modifier.weight(1f), shape = CircleShape, maxLines = 5,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = cs.surfaceContainerHighest, unfocusedContainerColor = cs.surfaceContainerHighest,
                ),
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { onSend(text) { text = "" } },
                enabled = text.isNotBlank() && !sending,
                shape = MaterialShapes.Cookie9Sided.toShape(),
                modifier = Modifier.size(52.dp),
            ) {
                if (sending) LoadingIndicator(Modifier.size(28.dp)) else Icon(Icons.AutoMirrored.Filled.Send, "Отправить")
            }
        }
    }
}

@Composable
private fun MembersSheet(space: Space, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    var members by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(space.id) { members = runCatching { Sky.spaces.members(space) }.getOrDefault(emptyList()) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                if (space.kind == SpaceKind.Group) "Участники" else "Подписчики",
                style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            val list = members
            if (list == null) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            } else {
                LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
                    items(list) { u ->
                        ListItem(
                            modifier = Modifier.clickable { onOpen(u) },
                            leadingContent = { Avatar(u, null, 40.dp) },
                            headlineContent = { Text("@$u" + if (u == space.owner) " · владелец" else "") },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelAdminsSheet(space: Space, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var admins by remember { mutableStateOf<List<ChannelAdmin>>(emptyList()) }
    var username by remember { mutableStateOf("") }
    LaunchedEffect(space.id) { admins = runCatching { Sky.spaces.channelAdmins(space.id) }.getOrDefault(emptyList()) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Администраторы канала", style = MaterialTheme.typography.titleLarge)
            Text(
                "Администраторы могут публиковать в канале.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            admins.forEach { a ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(a.username, null, 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("@${a.username}", Modifier.weight(1f))
                    TextButton(onClick = {
                        scope.launch {
                            runCatching { Sky.spaces.removeChannelAdmin(space.id, a.username) }
                                .onSuccess { admins = admins - a }
                                .onFailure { Sky.toast("Не удалось") }
                        }
                    }) { Text("Убрать") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = username, onValueChange = { username = it.trim().removePrefix("@") },
                    label = { Text("Ник нового админа") }, singleLine = true, modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(enabled = username.length >= 3, onClick = {
                    val u = username
                    scope.launch {
                        runCatching { Sky.spaces.addChannelAdmin(space.id, u) }
                            .onSuccess {
                                admins = runCatching { Sky.spaces.channelAdmins(space.id) }.getOrDefault(admins)
                                username = ""
                            }
                            .onFailure { Sky.toast("Не удалось добавить. Проверь ник.") }
                    }
                }) { Text("Добавить") }
            }
        }
    }
}
