package sky.friends.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import sky.friends.app.data.FeedFilter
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
                }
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
        val rows = api.feed(filter, page, following, query.takeIf { it.isNotBlank() })
        endReached = rows.size < SkyApi.PAGE
        page++
        val counts = runCatching { api.commentCounts(rows.map { it.id }) }.getOrDefault(emptyMap())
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

    /** Новый пост из ComposeSheet. */
    fun published(post: Post) {
        posts = listOf(toUi(post, 0)) + posts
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
    val cs = MaterialTheme.colorScheme

    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(shouldLoadMore) { if (shouldLoadMore) vm.loadMore() }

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
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val pullState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = vm.refreshing,
            onRefresh = { vm.reload() },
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
                item(key = "search") {
                    AnimatedVisibility(searchOpen) {
                        SearchField(initial = vm.query, onSearch = vm::search)
                    }
                }
                if (vm.stories.isNotEmpty()) {
                    item(key = "stories") {
                        StoriesRow(vm.stories, onOpen = { openStory = it })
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

    openStory?.let { index ->
        StoryViewer(
            groups = vm.stories,
            startGroup = index,
            onAuthor = { openStory = null; app.openProfile(it) },
            onDismiss = { openStory = null },
        )
    }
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
private fun StoriesRow(groups: List<StoryGroup>, onOpen: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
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
