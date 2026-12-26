package sky.friends.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.components.ConfirmDialog
import sky.friends.app.ui.components.ConnectedToggleGroup
import sky.friends.app.ui.components.ReportDialog
import sky.friends.app.ui.components.segmentShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.AuthError
import sky.friends.app.data.FeedFilter
import sky.friends.app.data.NewsItem
import sky.friends.app.data.PollUi
import sky.friends.app.data.TagRow
import sky.friends.app.data.Post
import sky.friends.app.data.PostUi
import sky.friends.app.data.SkyApi
import sky.friends.app.data.StoryGroup
import sky.friends.app.data.SupabaseConfig
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.Route
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.PostCard
import sky.friends.app.ui.components.shareText

/* ======================= ViewModel ======================= */

class FeedViewModel : ViewModel() {
    private val api = Sky.api

    var filter by mutableStateOf(FeedFilter.All)
        private set
    var query by mutableStateOf("")
        private set
    var posts by mutableStateOf<List<PostUi>>(emptyList())
        private set
    var stories by mutableStateOf<List<StoryGroup>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var endReached by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    var polls by mutableStateOf<Map<String, PollUi>>(emptyMap())
        private set
    var views by mutableStateOf<Map<String, Long>>(emptyMap())
        private set
    var tags by mutableStateOf<List<TagRow>>(emptyList())
        private set

    /** 0 — публикации, 1 — новости BBC */
    var section by mutableStateOf(0)
        private set
    var news by mutableStateOf<List<NewsItem>>(emptyList())
        private set
    var newsLoading by mutableStateOf(false)
        private set
    var newsEnd by mutableStateOf(false)
        private set

    private var blocked = emptySet<String>()
    private var page = 0
    private var likes = emptySet<String>()
    private var reposts = emptySet<String>()
    private var saves = emptySet<String>()
    private var following = emptyList<String>()
    private var job: Job? = null

    init { reload(initial = true) }

    fun selectFilter(f: FeedFilter) {
        if (f == filter) return
        if ((f == FeedFilter.Following || f == FeedFilter.Mine) && !api.signedIn) {
            Sky.toast("Войди, чтобы видеть эту ленту"); return
        }
        filter = f
        reload(initial = true)
    }

    fun search(q: String) {
        query = q
        reload(initial = true)
    }

    fun reload(initial: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            if (initial) loading = true else refreshing = true
            error = null
            try {
                if (api.signedIn) {
                    likes = runCatching { api.likedPostIds() }.getOrDefault(likes)
                    reposts = runCatching { api.repostedPostIds() }.getOrDefault(reposts)
                    saves = runCatching { api.savedPostIds() }.getOrDefault(saves)
                    following = runCatching { api.following() }.getOrDefault(following)
                    blocked = runCatching { Sky.content.blockList().toSet() }.getOrDefault(blocked)
                }
                tags = Sky.content.trendingTags()
                stories = runCatching { api.stories() }.getOrDefault(stories)
                page = 0
                endReached = false
                posts = loadPage()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Лента не загрузилась. Проверь соединение."
            } finally {
                loading = false
                refreshing = false
            }
        }
    }

    fun loadMore() {
        if (loading || refreshing || loadingMore || endReached || error != null) return
        job = viewModelScope.launch {
            loadingMore = true
            try {
                val next = loadPage()
                posts = (posts + next).distinctBy { it.post.id }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Sky.toast("Не удалось загрузить ещё")
            } finally {
                loadingMore = false
            }
        }
    }

    private suspend fun loadPage(): List<PostUi> {
        if (filter == FeedFilter.Following && following.isEmpty()) {
            endReached = true; return emptyList()
        }
        val all = api.feed(filter, page, following, query.takeIf { it.isNotBlank() })
        endReached = all.size < SkyApi.PAGE
        page++
        val rows = all.filter { it.author !in blocked }
        val ids = rows.map { it.id }
        val counts = runCatching { api.commentCounts(ids) }.getOrDefault(emptyMap())
        polls = polls + runCatching { Sky.content.pollsForPosts(ids) }.getOrDefault(emptyMap())
        views = views + Sky.content.viewCounts(ids)
        viewModelScope.launch { Sky.content.registerPostViews(ids) }
        return rows.map { toUi(it, counts[it.id] ?: 0) }
    }

    private fun toUi(p: Post, comments: Int) =
        PostUi(p, p.id in likes, p.id in reposts, p.id in saves, comments)

    private fun update(id: String, f: (PostUi) -> PostUi) {
        posts = posts.map { if (it.post.id == id) f(it) else it }
    }

    private fun needLogin(): Boolean {
        if (api.signedIn) return false
        Sky.toast("Войди или зарегистрируйся, чтобы ставить лайки и писать")
        return true
    }

    fun toggleLike(id: String) {
        if (needLogin()) return
        val cur = posts.firstOrNull { it.post.id == id } ?: return
        val like = !cur.liked
        likes = if (like) likes + id else likes - id
        update(id) { it.copy(liked = like, likes = (it.likes + if (like) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            runCatching { api.setLike(id, like) }
                .onSuccess { n -> update(id) { it.copy(likes = n) } }
                .onFailure {
                    likes = if (like) likes - id else likes + id
                    update(id) { it.copy(liked = !like, likes = cur.likes) }
                    Sky.toast("Лайк не сохранился")
                }
        }
    }

    fun toggleRepost(id: String) {
        if (needLogin()) return
        val cur = posts.firstOrNull { it.post.id == id } ?: return
        if (!cur.reposted && cur.post.author == api.me && cur.post.repostFrom.isNullOrBlank()) {
            Sky.toast("Свою публикацию репостить не нужно"); return
        }
        val on = !cur.reposted
        reposts = if (on) reposts + id else reposts - id
        update(id) { it.copy(reposted = on, reposts = (it.reposts + if (on) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            runCatching { api.setRepost(cur.post, on) }
                .onSuccess { n ->
                    update(id) { it.copy(reposts = n) }
                    Sky.toast(if (on) "Репост опубликован" else "Репост убран")
                    reload()
                }
                .onFailure {
                    reposts = if (on) reposts - id else reposts + id
                    update(id) { it.copy(reposted = !on, reposts = cur.reposts) }
                    Sky.toast("Не удалось сделать репост")
                }
        }
    }

    fun toggleSave(id: String) {
        if (needLogin()) return
        val cur = posts.firstOrNull { it.post.id == id } ?: return
        val on = !cur.saved
        saves = if (on) saves + id else saves - id
        update(id) { it.copy(saved = on) }
        viewModelScope.launch {
            runCatching { api.setSaved(id, on) }
                .onSuccess { Sky.toast(if (on) "Сохранено" else "Убрано из сохранённых") }
                .onFailure {
                    saves = if (on) saves - id else saves + id
                    update(id) { it.copy(saved = !on) }
                    Sky.toast("Не удалось сохранить")
                }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            runCatching { api.deletePost(id) }
                .onSuccess { posts = posts.filterNot { it.post.id == id }; Sky.toast("Публикация удалена") }
                .onFailure { Sky.toast("Не удалось удалить") }
        }
    }

    fun vote(postId: String, option: Int) {
        if (needLogin()) return
        val cur = polls[postId] ?: return
        if (cur.my == option) return
        val counts = cur.poll.counts.toMutableList()
        while (counts.size < cur.poll.options.size) counts.add(0)
        cur.my?.let { counts[it] = (counts[it] - 1).coerceAtLeast(0) }
        counts[option] = counts[option] + 1
        polls = polls + (postId to PollUi(cur.poll.copy(counts = counts), option))
        viewModelScope.launch {
            runCatching { Sky.content.vote(cur.poll.id, option, cur.my) }
                .onFailure { polls = polls + (postId to cur); Sky.toast("Голос не засчитался") }
        }
    }

    fun report(postId: String, reason: String) = viewModelScope.launch {
        runCatching { Sky.content.report(postId, reason) }
            .onSuccess { Sky.toast("Жалоба отправлена модераторам") }
            .onFailure { Sky.toast(it.message?.takeIf { m -> m.length < 90 } ?: "Не удалось отправить жалобу") }
    }

    fun block(username: String) = viewModelScope.launch {
        runCatching { Sky.content.setBlocked(username, true) }
            .onSuccess {
                blocked = blocked + username
                posts = posts.filterNot { it.post.author == username }
                Sky.toast("@$username заблокирован")
            }
            .onFailure { Sky.toast("Не удалось заблокировать") }
    }

    fun boost(postId: String) = viewModelScope.launch {
        runCatching {
            val w = Sky.wallet.myWallets().firstOrNull() ?: throw AuthError("Нет кошелька")
            Sky.wallet.boost(w.id, postId)
        }
            .onSuccess { Sky.toast("Пост поднят на 24 часа \uD83D\uDE80") }
            .onFailure { Sky.toast(it.message ?: "Не удалось поднять пост") }
    }

    fun selectSection(s: Int) {
        section = s
        if (s == 1 && news.isEmpty()) loadNews(reset = true)
    }

    fun loadNews(reset: Boolean = false) {
        if (newsLoading || (!reset && newsEnd)) return
        viewModelScope.launch {
            newsLoading = true
            runCatching { Sky.content.news(if (reset) 0 else news.size) }
                .onSuccess { rows ->
                    news = if (reset) rows else (news + rows).distinctBy { it.id }
                    newsEnd = rows.size < 20
                }
                .onFailure { Sky.toast("Не удалось загрузить новости") }
            newsLoading = false
        }
    }

    /** Новый пост из ComposeSheet. */
    fun published(post: Post, poll: PollUi? = null) {
        posts = listOf(toUi(post, 0)) + posts
        if (poll != null) polls = polls + (post.id to poll)
    }

    fun storiesChanged() = viewModelScope.launch {
        stories = runCatching { api.stories() }.getOrDefault(stories)
    }
}

/* ======================= UI ======================= */

@Composable
fun FeedScreen(app: AppViewModel) {
    val vm: FeedViewModel = viewModel()
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val listState = rememberLazyListState()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var openStory by remember { mutableStateOf<Int?>(null) }
    var addStory by remember { mutableStateOf(false) }
    var reportFor by remember { mutableStateOf<String?>(null) }
    var blockFor by remember { mutableStateOf<String?>(null) }
    val cs = MaterialTheme.colorScheme

    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(shouldLoadMore, vm.section) {
        if (shouldLoadMore) { if (vm.section == 0) vm.loadMore() else vm.loadNews() }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        buildAnnotatedString {
                            append("Friends")
                            withStyle(SpanStyle(color = cs.primary)) { append(".Sky") }
                        },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
                actions = {
                    IconButton(onClick = {
                        if (searchOpen && vm.query.isNotEmpty()) vm.search("")
                        searchOpen = !searchOpen
                    }) {
                        Icon(if (searchOpen) Icons.Filled.Close else Icons.Filled.Search, "Поиск")
                    }
                    if (!app.isGuest) {
                        IconButton(onClick = { app.push(Route.Notifications) }) {
                            BadgedBox(badge = {
                                if (app.unreadNotifications > 0) Badge { Text("${app.unreadNotifications.coerceAtMost(99)}") }
                            }) { Icon(Icons.Outlined.Notifications, "Уведомления") }
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val pullState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = vm.refreshing,
            onRefresh = { if (vm.section == 0) vm.reload() else vm.loadNews(reset = true) },
            state = pullState,
            modifier = Modifier.fillMaxSize().padding(padding),
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullState,
                    isRefreshing = vm.refreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "section") {
                    ConnectedToggleGroup(
                        options = listOf("Публикации", "Новости"),
                        selected = vm.section,
                        onSelect = vm::selectSection,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (vm.section == 1) {
                    newsItems(vm, onOpen = { link -> openLink(context, link) })
                } else {
                    item(key = "search") {
                        AnimatedVisibility(searchOpen) {
                            SearchField(initial = vm.query, onSearch = vm::search)
                        }
                    }
                    if (vm.stories.isNotEmpty() || !app.isGuest) {
                        item(key = "stories") {
                            StoriesRow(
                                vm.stories,
                                canAdd = !app.isGuest,
                                me = app.me,
                                onAdd = { addStory = true },
                                onOpen = { openStory = it },
                            )
                        }
                    }
                    item(key = "filters") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(FeedFilter.entries) { f ->
                                val selected = vm.filter == f
                                FilterChip(
                                    selected = selected,
                                    onClick = { vm.selectFilter(f) },
                                    label = { Text(f.label) },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Filled.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                                    } else null,
                                )
                            }
                        }
                    }
                    if (vm.tags.isNotEmpty()) {
                        item(key = "tags") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(vm.tags, key = { it.tag }) { t ->
                                    val on = vm.query == "#${t.tag}"
                                    AssistChip(
                                        onClick = {
                                            vm.search(if (on) "" else "#${t.tag}")
                                        },
                                        label = { Text("#${t.tag} · ${t.n}") },
                                        leadingIcon = { Icon(Icons.Filled.Tag, null, Modifier.size(AssistChipDefaults.IconSize)) },
                                        colors = if (on) AssistChipDefaults.assistChipColors(containerColor = cs.secondaryContainer)
                                        else AssistChipDefaults.assistChipColors(),
                                    )
                                }
                            }
                        }
                    }

                    when {
                        vm.loading && vm.posts.isEmpty() -> item(key = "loading") {
                            Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                                LoadingIndicator(Modifier.size(64.dp))
                            }
                        }
                        vm.error != null && vm.posts.isEmpty() -> item(key = "error") {
                            EmptyState(
                                Icons.Filled.Refresh, "Лента не загрузилась", vm.error ?: "",
                                actionLabel = "Повторить", onAction = { vm.reload(initial = true) },
                            )
                        }
                        vm.posts.isEmpty() -> item(key = "empty") {
                            EmptyState(
                                Icons.Filled.DynamicFeed,
                                if (vm.filter == FeedFilter.Following) "Ты ни на кого не подписан" else "Здесь пока пусто",
                                if (vm.filter == FeedFilter.Following) "Открой профиль человека и нажми «Подписаться»."
                                else "Публикации появятся здесь.",
                            )
                        }
                        else -> {
                            items(vm.posts, key = { it.post.id }) { ui ->
                                PostCard(
                                    ui = ui,
                                    me = app.me?.username,
                                    onLike = { vm.toggleLike(ui.post.id) },
                                    onComment = { app.push(Route.PostDetail(ui.post.id)) },
                                    onRepost = { vm.toggleRepost(ui.post.id) },
                                    onSave = { vm.toggleSave(ui.post.id) },
                                    onShare = { shareText(context, shareBody(ui.post)) },
                                    onAuthor = app::openProfile,
                                    onDelete = { vm.delete(ui.post.id) },
                                    onOpen = { app.push(Route.PostDetail(ui.post.id)) },
                                    poll = vm.polls[ui.post.id],
                                    onVote = { vm.vote(ui.post.id, it) },
                                    views = vm.views[ui.post.id],
                                    onReport = { reportFor = ui.post.id },
                                    onBlock = { blockFor = ui.post.author },
                                    onBoost = { vm.boost(ui.post.id) },
                                    modifier = Modifier.padding(horizontal = 12.dp).animateItem(),
                                )
                            }
                            if (vm.loadingMore) item(key = "more") {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    LoadingIndicator()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    openStory?.let { index ->
        StoryViewer(
            groups = vm.stories,
            startGroup = index,
            onAuthor = { openStory = null; app.openProfile(it) },
            onDismiss = { openStory = null },
        )
    }
    if (addStory) {
        UploadSheet(
            initialMode = UploadMode.Story,
            onDone = { vm.storiesChanged() },
            onDismiss = { addStory = false },
        )
    }
    reportFor?.let { id ->
        ReportDialog(onReport = { reason -> reportFor = null; vm.report(id, reason) }, onDismiss = { reportFor = null })
    }
    blockFor?.let { user ->
        ConfirmDialog(
            title = "Заблокировать @$user?",
            text = "Его публикации пропадут из твоей ленты, а он не сможет писать тебе.",
            confirm = "Заблокировать",
            onConfirm = { vm.block(user) },
            onDismiss = { blockFor = null },
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.newsItems(vm: FeedViewModel, onOpen: (String) -> Unit) {
    if (vm.news.isEmpty()) {
        item(key = "news-empty") {
            if (vm.newsLoading) {
                Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(56.dp)) }
            } else {
                EmptyState(Icons.Filled.Public, "Новостей пока нет", "Загляни чуть позже.")
            }
        }
        return
    }
    itemsIndexed(vm.news, key = { _, n -> "n-" + n.id }) { index, n ->
        val cs = MaterialTheme.colorScheme
        Surface(
            onClick = { onOpen(n.link) },
            shape = segmentShape(index, vm.news.size),
            color = cs.surfaceContainerLow,
            modifier = Modifier.padding(horizontal = 12.dp).animateItem(),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${n.source ?: "BBC"} · ${timeAgo(n.publishedAt)}",
                    style = MaterialTheme.typography.labelMedium, color = cs.primary,
                )
                Text(n.title, style = MaterialTheme.typography.titleMedium)
                n.summary?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
                Text("Читать полностью на BBC (может понадобиться VPN)", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }
    }
    if (vm.newsLoading) item(key = "news-more") {
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
    }
}

fun openLink(context: android.content.Context, link: String) {
    if (!Regex("^https://(www\\.)?bbc\\.(co\\.uk|com)/", RegexOption.IGNORE_CASE).containsMatchIn(link)) return
    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link))) }
}

fun shareBody(p: Post): String =
    "@${p.author} в Friends.Sky:\n\n${p.content?.takeIf { it.isNotBlank() } ?: "\uD83D\uDDBC Фото"}\n\n${SupabaseConfig.SITE}"

@Composable
private fun SearchField(initial: String, onSearch: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text("Поиск по публикациям") },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch(text) }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}

private val storyShapes = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Sunny, MaterialShapes.Clover4Leaf,
    MaterialShapes.Cookie12Sided, MaterialShapes.Flower, MaterialShapes.Gem, MaterialShapes.Pentagon,
)

@Composable
private fun StoriesRow(
    groups: List<StoryGroup>,
    canAdd: Boolean,
    me: sky.friends.app.data.Profile?,
    onAdd: () -> Unit,
    onOpen: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (canAdd) {
            item(key = "add-story") {
                Column(
                    Modifier.width(80.dp).clickable(onClick = onAdd).padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        Avatar(me?.username ?: "?", me?.avatar, 60.dp, shape = MaterialShapes.Cookie9Sided.toShape())
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(26.dp)
                                .clip(MaterialShapes.Cookie6Sided.toShape()).background(cs.primary),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp), tint = cs.onPrimary) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Твоя история", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
        itemsIndexed(groups, key = { _, g -> g.author }) { index, g ->
            val shape: Shape = storyShapes[index % storyShapes.size].toShape()
            val ring = Brush.sweepGradient(listOf(cs.primary, cs.tertiary, cs.secondary, cs.primary))
            Column(
                Modifier.width(80.dp).clickable { onOpen(index) }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(72.dp).border(3.dp, ring, shape).padding(6.dp)) {
                    Avatar(g.author, g.avatar, 60.dp, shape = shape)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "@${g.author}", style = MaterialTheme.typography.labelMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
