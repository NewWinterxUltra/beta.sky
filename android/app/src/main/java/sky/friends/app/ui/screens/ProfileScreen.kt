package sky.friends.app.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import sky.friends.app.data.timeAgo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.ImageLoader
import sky.friends.app.data.Post
import sky.friends.app.data.PostUi
import sky.friends.app.data.Profile
import sky.friends.app.data.ProfileStats
import sky.friends.app.data.SupabaseConfig
import sky.friends.app.data.fullDate
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.Route
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.ConnectedToggleGroup
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.PostCard
import sky.friends.app.ui.components.compact
import sky.friends.app.ui.components.openSite
import sky.friends.app.ui.components.shareText

/* ======================= ViewModel ======================= */

class ProfileViewModel(val username: String) : ViewModel() {
    private val api = Sky.api
    var profile by mutableStateOf<Profile?>(null)
        private set
    var stats by mutableStateOf<ProfileStats?>(null)
        private set
    var posts by mutableStateOf<List<PostUi>>(emptyList())
        private set
    var following by mutableStateOf(false)
        private set
    var videos by mutableStateOf<List<sky.friends.app.data.Video>>(emptyList())
        private set
    var gifts by mutableStateOf<List<sky.friends.app.data.Gift>>(emptyList())
        private set
    var badge by mutableStateOf<String?>(null)
        private set
    var blocked by mutableStateOf(false)
        private set
    var loading by mutableStateOf(true)
        private set
    var followBusy by mutableStateOf(false)
        private set

    init { load() }

    fun load() = viewModelScope.launch {
        loading = true
        runCatching {
            profile = api.profile(username)
            stats = runCatching { api.stats(username) }.getOrNull()
            val likes = runCatching { api.likedPostIds() }.getOrDefault(emptySet())
            val reposts = runCatching { api.repostedPostIds() }.getOrDefault(emptySet())
            val saves = runCatching { api.savedPostIds() }.getOrDefault(emptySet())
            val rows = api.userPosts(username)
            val counts = runCatching { api.commentCounts(rows.map { it.id }) }.getOrDefault(emptyMap())
            posts = rows.map { PostUi(it, it.id in likes, it.id in reposts, it.id in saves, counts[it.id] ?: 0) }
            if (api.signedIn && username != api.me) following = username in api.following()
        }.onFailure { Sky.toast("Профиль не загрузился") }
        loading = false
        videos = runCatching { Sky.content.userVideos(username) }.getOrDefault(emptyList())
        gifts = Sky.wallet.userGifts(username)
        badge = runCatching {
            val st = Sky.wallet.style(username)
            st?.badge?.let { code -> Sky.wallet.items().firstOrNull { it.code == code }?.emoji }
        }.getOrNull()
        if (api.signedIn && username != api.me) {
            blocked = username in runCatching { Sky.content.blockList() }.getOrDefault(emptyList())
        }
    }

    fun toggleBlock() = viewModelScope.launch {
        val on = !blocked
        runCatching { Sky.content.setBlocked(username, on) }
            .onSuccess { blocked = on; Sky.toast(if (on) "@$username заблокирован" else "@$username разблокирован") }
            .onFailure { Sky.toast("Не удалось изменить блокировку") }
    }

    fun sellGift(g: sky.friends.app.data.Gift) = viewModelScope.launch {
        runCatching { Sky.wallet.sellGift(g.id) }
            .onSuccess { v -> gifts = gifts - g; Sky.toast("Подарок обменян на ${tokens(v)}") }
            .onFailure { Sky.toast(it.message ?: "Не удалось обменять") }
    }

    fun toggleFollow() {
        if (!api.signedIn) { Sky.toast("Войди, чтобы подписываться"); return }
        val on = !following
        following = on
        stats = stats?.let { it.copy(followers = (it.followers + if (on) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            followBusy = true
            runCatching { api.setFollow(username, on) }
                .onFailure {
                    following = !on
                    stats = stats?.let { it.copy(followers = (it.followers + if (on) -1 else 1).coerceAtLeast(0)) }
                    Sky.toast("Не удалось изменить подписку")
                }
            followBusy = false
        }
    }

    private fun update(id: String, f: (PostUi) -> PostUi) {
        posts = posts.map { if (it.post.id == id) f(it) else it }
    }

    fun toggleLike(id: String) {
        if (!api.signedIn) { Sky.toast("Войди, чтобы ставить лайки"); return }
        val cur = posts.firstOrNull { it.post.id == id } ?: return
        val like = !cur.liked
        update(id) { it.copy(liked = like, likes = (it.likes + if (like) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            runCatching { api.setLike(id, like) }
                .onSuccess { n -> update(id) { it.copy(likes = n) } }
                .onFailure { update(id) { cur }; Sky.toast("Лайк не сохранился") }
        }
    }

    fun toggleRepost(post: Post) {
        if (!api.signedIn) { Sky.toast("Войди, чтобы делать репосты"); return }
        val cur = posts.firstOrNull { it.post.id == post.id } ?: return
        if (!cur.reposted && post.author == api.me && post.repostFrom.isNullOrBlank()) {
            Sky.toast("Свою публикацию репостить не нужно"); return
        }
        val on = !cur.reposted
        update(post.id) { it.copy(reposted = on, reposts = (it.reposts + if (on) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            runCatching { api.setRepost(post, on) }
                .onSuccess { n -> update(post.id) { it.copy(reposts = n) } }
                .onFailure { update(post.id) { cur }; Sky.toast("Не удалось сделать репост") }
        }
    }

    fun toggleSave(id: String) {
        if (!api.signedIn) { Sky.toast("Войди, чтобы сохранять"); return }
        val cur = posts.firstOrNull { it.post.id == id } ?: return
        update(id) { it.copy(saved = !cur.saved) }
        viewModelScope.launch {
            runCatching { api.setSaved(id, !cur.saved) }.onFailure { update(id) { cur } }
        }
    }

    fun delete(id: String) = viewModelScope.launch {
        runCatching { api.deletePost(id) }
            .onSuccess {
                posts = posts.filterNot { it.post.id == id }
                stats = stats?.let { it.copy(posts = (it.posts - 1).coerceAtLeast(0)) }
                Sky.toast("Публикация удалена")
            }
            .onFailure { Sky.toast("Не удалось удалить") }
    }

    fun profileChanged(p: Profile) {
        profile = (profile ?: p).copy(bio = p.bio, avatar = p.avatar)
    }
}

/* ======================= UI ======================= */

/** [username] == null — свой профиль (вкладка «Профиль»). */
@Composable
fun ProfileScreen(app: AppViewModel, username: String?, onBack: (() -> Unit)?) {
    val target = username ?: app.me?.username ?: return
    val isMe = target == app.me?.username
    val vm: ProfileViewModel = viewModel(key = "profile-$target") { ProfileViewModel(target) }
    val context = LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showEdit by rememberSaveable { mutableStateOf(false) }
    var contentTab by rememberSaveable { mutableIntStateOf(0) }
    var giftInfo by remember { mutableStateOf<sky.friends.app.data.Gift?>(null) }
    var transferTo by remember { mutableStateOf<sky.friends.app.data.Wallet?>(null) }
    var giveGift by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val profile = if (isMe) app.me ?: vm.profile else vm.profile

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Box {
                // обложка
                Box(
                    Modifier.fillMaxWidth().height(170.dp)
                        .background(Brush.linearGradient(listOf(cs.primary, cs.tertiary)))
                )
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        FilledTonalIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                    }
                    Spacer(Modifier.weight(1f))
                    FilledTonalIconButton(onClick = {
                        shareText(context, "@$target в Friends.Sky — ${SupabaseConfig.SITE}")
                    }) { Icon(Icons.Filled.Share, "Поделиться") }
                    if (isMe) {
                        Spacer(Modifier.width(8.dp))
                        FilledTonalIconButton(onClick = { showSettings = true }) { Icon(Icons.Filled.Settings, "Настройки") }
                    }
                }
                Box(Modifier.padding(start = 20.dp, top = 112.dp)) {
                    MorphingAvatar(target, profile?.avatar)
                }
            }
        }

        item(key = "info") {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("@$target", style = MaterialTheme.typography.headlineMedium)
                    vm.badge?.let { Spacer(Modifier.width(6.dp)); Text(it, style = MaterialTheme.typography.headlineSmall) }
                }
                profile?.bio?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyLarge)
                }
                profile?.createdAt?.let {
                    Text("В Friends.Sky с ${fullDate(it)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }

        item(key = "stats") {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("постов", vm.stats?.posts, Modifier.weight(1f))
                StatCard("подписчиков", vm.stats?.followers, Modifier.weight(1f))
                StatCard("подписок", vm.stats?.following, Modifier.weight(1f))
            }
        }

        if (vm.gifts.isNotEmpty()) {
            item(key = "gifts") {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Подарки", style = MaterialTheme.typography.titleMedium)
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(vm.gifts, key = { "gift-" + it.id }) { g ->
                            Surface(
                                onClick = { giftInfo = g },
                                shape = MaterialShapes.Cookie9Sided.toShape(),
                                color = cs.secondaryContainer,
                                modifier = Modifier.size(60.dp),
                            ) { Box(contentAlignment = Alignment.Center) { Text(g.emoji ?: "\uD83C\uDF81", style = MaterialTheme.typography.headlineSmall) } }
                        }
                    }
                }
            }
        }

        item(key = "actions") {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isMe) {
                    Button(onClick = { showEdit = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Edit, null); Spacer(Modifier.width(8.dp)); Text("Редактировать")
                    }
                    FilledTonalButton(onClick = { showSettings = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Settings, null); Spacer(Modifier.width(8.dp)); Text("Настройки")
                    }
                } else {
                    ToggleButton(
                        checked = vm.following,
                        onCheckedChange = { vm.toggleFollow() },
                        enabled = !vm.followBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(if (vm.following) Icons.Filled.Check else Icons.Filled.PersonAdd, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (vm.following) "Ты подписан" else "Подписаться")
                    }
                    if (!app.isGuest) {
                        FilledTonalButton(onClick = { app.push(Route.Chat(target)) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.AutoMirrored.Filled.Chat, null); Spacer(Modifier.width(8.dp)); Text("Написать")
                        }
                    }
                }
            }
        }

        if (!isMe && !app.isGuest) {
            item(key = "more-actions") {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { giveGift = true }, modifier = Modifier.weight(1f)) { Text("\uD83C\uDF81 Подарить") }
                    OutlinedButton(onClick = {
                        scope.launch {
                            runCatching { Sky.wallet.myWallets().firstOrNull() }.getOrNull()
                                ?.let { transferTo = it } ?: Sky.toast("Кошелёк недоступен")
                        }
                    }, modifier = Modifier.weight(1f)) { Text("Перевести") }
                    OutlinedButton(onClick = { if (vm.blocked) vm.toggleBlock() else confirmBlock = true }, modifier = Modifier.weight(1f)) {
                        Text(if (vm.blocked) "Разблок." else "Блок.")
                    }
                }
            }
        }

        if (isMe) {
            item(key = "sections") {
                val sections = buildList<Triple<String, String, Route>> {
                    add(Triple("Сохранённые", "Видео, посты и мемы на потом", Route.Saved))
                    add(Triple("Кошелёк SkyToken", "Баланс, переводы и розыгрыши", Route.Wallet))
                    add(Triple("Магазин", "Рамки, значки, цвета ника и подарки", Route.Shop))
                    add(Triple("Уведомления", "Лайки, комментарии, подписки", Route.Notifications))
                    if (app.isAdmin) add(Triple("Админ-панель", "Жалобы, модерация, сводка", Route.Admin))
                }
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    sections.forEachIndexed { i, (title, sub, route) ->
                        Surface(onClick = { app.push(route) }, shape = sky.friends.app.ui.components.segmentShape(i, sections.size), color = cs.surfaceContainer) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                leadingContent = {
                                    Icon(
                                        when (route) {
                                            Route.Saved -> Icons.Filled.Bookmarks
                                            Route.Wallet -> Icons.Filled.AccountBalanceWallet
                                            Route.Shop -> Icons.Filled.ShoppingBag
                                            Route.Notifications -> Icons.Filled.Notifications
                                            else -> Icons.Filled.Shield
                                        }, null, tint = cs.primary,
                                    )
                                },
                                headlineContent = { Text(title) },
                                supportingContent = { Text(sub) },
                                trailingContent = {
                                    if (route == Route.Notifications && app.unreadNotifications > 0) {
                                        androidx.compose.material3.Badge { Text("${app.unreadNotifications}") }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        item(key = "posts-title") {
            ConnectedToggleGroup(
                options = listOf("Публикации", "Видео · ${vm.videos.size}"),
                selected = contentTab, onSelect = { contentTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        if (contentTab == 1) {
            if (vm.videos.isEmpty()) item(key = "v-empty") {
                EmptyState(Icons.Filled.ViewAgenda, "Пока нет видео", if (isMe) "Загрузи первое в net.moments!" else "Здесь появятся видео @$target.")
            } else items(vm.videos, key = { "v-" + it.id }) { v ->
                Surface(
                    onClick = { app.push(Route.VideoPlayer(v.id)) },
                    shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerLow,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(width = 120.dp, height = 68.dp).clip(MaterialTheme.shapes.medium).background(Color.Black)) {
                            sky.friends.app.ui.components.RemoteImage(v.thumb, Modifier.fillMaxSize(), maxSize = 480)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(v.title?.takeIf { it.isNotBlank() } ?: "Без названия", style = MaterialTheme.typography.titleSmall, maxLines = 2)
                            Text("${v.views} просмотров", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        } else when {
            vm.loading && vm.posts.isEmpty() -> item(key = "loading") { Box(Modifier.fillMaxWidth().height(200.dp)) { CenterLoading() } }
            vm.posts.isEmpty() -> item(key = "empty") {
                EmptyState(Icons.Filled.ViewAgenda, "Пока нет публикаций", if (isMe) "Расскажи о чём-нибудь в ленте!" else "Здесь появятся посты @$target.")
            }
            else -> items(vm.posts, key = { it.post.id }) { ui ->
                PostCard(
                    ui = ui,
                    me = app.me?.username,
                    onLike = { vm.toggleLike(ui.post.id) },
                    onComment = { app.push(Route.PostDetail(ui.post.id)) },
                    onRepost = { vm.toggleRepost(ui.post) },
                    onSave = { vm.toggleSave(ui.post.id) },
                    onShare = { shareText(context, shareBody(ui.post)) },
                    onAuthor = { if (it != target) app.openProfile(it) },
                    onDelete = { vm.delete(ui.post.id) },
                    onOpen = { app.push(Route.PostDetail(ui.post.id)) },
                    modifier = Modifier.padding(horizontal = 12.dp).animateItem(),
                )
            }
        }
    }

    if (showSettings) SettingsSheet(app, onDismiss = { showSettings = false })
    giftInfo?.let { g ->
        AlertDialog(
            onDismissRequest = { giftInfo = null },
            icon = { Text(g.emoji ?: "\uD83C\uDF81", style = MaterialTheme.typography.displaySmall) },
            title = { Text(g.name) },
            text = {
                Text(
                    listOfNotNull(
                        if (g.from != null) "От @${g.from}" else "Анонимный подарок",
                        g.message?.takeIf { it.isNotBlank() }?.let { "«$it»" },
                        timeAgo(g.createdAt),
                    ).joinToString("\n")
                )
            },
            confirmButton = {
                val sell = g.sell
                if (isMe && sell != null) {
                    Button(onClick = { giftInfo = null; vm.sellGift(g) }) { Text("Обменять на ${tokens(sell)}") }
                } else {
                    TextButton(onClick = { giftInfo = null }) { Text("Закрыть") }
                }
            },
            dismissButton = { if (isMe && g.sell != null) TextButton(onClick = { giftInfo = null }) { Text("Оставить") } },
        )
    }
    transferTo?.let { w -> TransferSheet(w, onDone = {}, onDismiss = { transferTo = null }, initialTo = target) }
    if (giveGift) GiveGiftDialog(target, onShop = { giveGift = false; app.push(Route.Shop) }, onDismiss = { giveGift = false })
    if (confirmBlock) {
        sky.friends.app.ui.components.ConfirmDialog(
            "Заблокировать @$target?", "Его публикации пропадут из ленты, а он не сможет писать тебе.", "Заблокировать",
            onConfirm = { vm.toggleBlock() }, onDismiss = { confirmBlock = false },
        )
    }
    if (showEdit && isMe) {
        EditProfileSheet(
            app = app,
            onSaved = { vm.profileChanged(it) },
            onDismiss = { showEdit = false },
        )
    }
}

/** Аватар на «вращающемся печенье» — фирменный приём M3 Expressive. */
@Composable
private fun MorphingAvatar(name: String, image: String?) {
    val cs = MaterialTheme.colorScheme
    val rotation by rememberInfiniteTransition(label = "avatar").animateFloat(
        0f, 360f, infiniteRepeatable(tween(20_000, easing = LinearEasing)), label = "rotation",
    )
    Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(124.dp).graphicsLayer { rotationZ = rotation }
                .clip(MaterialShapes.Cookie12Sided.toShape())
                .background(Brush.sweepGradient(listOf(cs.primaryContainer, cs.tertiaryContainer, cs.primaryContainer)))
        )
        Avatar(name, image, 100.dp, Modifier.border(4.dp, cs.surface, CircleShape))
    }
}

@Composable
private fun StatCard(label: String, value: Int?, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value?.compact() ?: "—", style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/* ---------- Настройки ---------- */

@Composable
private fun SettingsSheet(app: AppViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var confirmLogout by remember { mutableStateOf(false) }
    val modes = listOf("system", "light", "dark")

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Настройки", style = MaterialTheme.typography.titleLarge)
            Text("Тема", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ConnectedToggleGroup(
                options = listOf("Система", "Светлая", "Тёмная"),
                selected = modes.indexOf(app.themeMode).coerceAtLeast(0),
                onSelect = { app.setTheme(modes[it]) },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = { Icon(Icons.Filled.Palette, null) },
                        headlineContent = { Text("Цвета из обоев") },
                        supportingContent = { Text("Material You вместо фирменной палитры") },
                        trailingContent = { Switch(checked = app.dynamicColor, onCheckedChange = app::setDynamic) },
                    )
                }
            }
            Surface(
                onClick = { openSite(context) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) },
                    headlineContent = { Text("Веб-версия") },
                    supportingContent = { Text("Звонки и всё остальное — на сайте Friends.Sky") },
                )
            }
            Surface(
                onClick = { confirmLogout = true },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                        headlineColor = MaterialTheme.colorScheme.onErrorContainer,
                        leadingIconColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Logout, null) },
                    headlineContent = { Text("Выйти из аккаунта") },
                )
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Выйти из Friends.Sky?") },
            text = { Text("Данные аккаунта останутся в сети.") },
            confirmButton = {
                Button(onClick = { confirmLogout = false; onDismiss(); app.logout() }) { Text("Выйти") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Отмена") } },
        )
    }
}

/* ---------- Редактирование профиля ---------- */

@Composable
private fun EditProfileSheet(app: AppViewModel, onSaved: (Profile) -> Unit, onDismiss: () -> Unit) {
    val me = app.me ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bio by rememberSaveable { mutableStateOf(me.bio.orEmpty()) }
    var avatar by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            avatar = ImageLoader.toDataUrl(context, uri, maxSide = 320, quality = 80)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Профиль", style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
            Box {
                Avatar(me.username, avatar ?: me.avatar, 112.dp, shape = MaterialShapes.Cookie12Sided.toShape())
                FilledTonalIconButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.align(Alignment.BottomEnd).offset(6.dp, 6.dp),
                ) { Icon(Icons.Filled.PhotoCamera, "Сменить аватар") }
            }
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(300) },
                label = { Text("О себе") },
                minLines = 2,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Новый пароль (необязательно)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            if (password.isNotEmpty()) Sky.auth.changePassword(password)
                            val updated = Sky.api.updateProfile(
                                bio = bio.trim().takeIf { it != me.bio.orEmpty() },
                                avatar = avatar,
                            )
                            app.profileUpdated(updated)
                            onSaved(updated)
                            Sky.toast("Профиль обновлён")
                            sheetState.hide()
                            onDismiss()
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Sky.toast(e.message?.takeIf { it.length < 120 } ?: "Не удалось сохранить профиль")
                        } finally {
                            busy = false
                        }
                    }
                },
            ) {
                if (busy) LoadingIndicator(Modifier.size(28.dp)) else Text("Сохранить")
            }
        }
    }
}


/** Подарить подарок из запаса (покупаются в магазине). */
@Composable
private fun GiveGiftDialog(to: String, onShop: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var stock by remember { mutableStateOf<List<sky.friends.app.data.StockGift>?>(null) }
    var message by remember { mutableStateOf("") }
    var anon by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { stock = runCatching { Sky.wallet.myGiftStock() }.getOrDefault(emptyList()) }
    val list = stock
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Подарок для @$to") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    list == null -> LoadingIndicator()
                    list.isEmpty() -> Text("В запасе нет подарков. Купи подарок в магазине — потом его можно подарить.")
                    else -> {
                        OutlinedTextField(value = message, onValueChange = { message = it.take(120) }, label = { Text("Пожелание") })
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(checked = anon, onCheckedChange = { anon = it })
                            Text("Анонимно")
                        }
                        list.forEach { g ->
                            Surface(
                                onClick = {
                                    scope.launch {
                                        runCatching { Sky.wallet.giveGift(g.id, to, message, anon) }
                                            .onSuccess { Sky.toast("Подарок отправлен \uD83C\uDF81"); onDismiss() }
                                            .onFailure { Sky.toast(it.message ?: "Не удалось подарить") }
                                    }
                                },
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(g.emoji ?: "\uD83C\uDF81", style = MaterialTheme.typography.headlineSmall)
                                    Spacer(Modifier.width(10.dp))
                                    Text(g.name, Modifier.weight(1f))
                                    Text("Подарить", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onShop) { Text("В магазин") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
    )
}
