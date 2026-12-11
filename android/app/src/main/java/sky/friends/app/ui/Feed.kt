package sky.friends.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import sky.friends.app.Api
import sky.friends.app.Comment
import sky.friends.app.Net
import sky.friends.app.News
import sky.friends.app.Post
import sky.friends.app.Repo
import sky.friends.app.Story

object FeedStore {
    val posts = mutableStateListOf<Post>(); var page = 0; var end = false; var listIndex = 0; var listOffset = 0
    var filter = 0; var q = ""; var news = false
    val saved = mutableStateMapOf<String, Boolean>(); val reposted = mutableStateMapOf<String, Boolean>(); val cc = mutableStateMapOf<String, Int>()
    var stories by mutableStateOf<Map<String, List<Story>>>(emptyMap())
    fun reset() { posts.clear(); page = 0; end = false; listIndex = 0; listOffset = 0 }
}

private val FILTERS = listOf("Все" to "all", "Фото" to "media", "Подписки" to "subs", "Мои" to "mine", "Репосты" to "reposts", "Топ" to "top")

@Composable
fun FeedScreen(top: Dp, bottom: Dp) {
    val posts = FeedStore.posts
    var loading by remember { mutableStateOf(false) }
    var end by remember { mutableStateOf(FeedStore.end) }
    var err by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(FeedStore.filter) }
    var q by remember { mutableStateOf(FeedStore.q) }
    var news by remember { mutableStateOf(FeedStore.news) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState(FeedStore.listIndex, FeedStore.listOffset)
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { FeedStore.listIndex = list.firstVisibleItemIndex; FeedStore.listOffset = list.firstVisibleItemScrollOffset } }
    fun more() {
        if (loading || FeedStore.end) return
        loading = true
        scope.launch {
            try {
                val l = Api.feed(FILTERS[filter].second, FeedStore.page, q)
                if (l.size < 15) FeedStore.end = true
                posts.addAll(l.filter { n -> posts.none { it.id == n.id } }); FeedStore.page++; err = ""
                Api.commentCounts(l.map { it.id }).let { m -> l.forEach { FeedStore.cc[it.id] = m[it.id] ?: 0 } }
            } catch (e: Exception) { err = e.message ?: "Ошибка" }
            end = FeedStore.end; loading = false
        }
    }
    fun reload() { FeedStore.reset(); end = false; more() }
    LaunchedEffect(Unit) {
        if (posts.isEmpty()) more()
        try { Api.savedIds("post").forEach { FeedStore.saved[it] = true } } catch (_: Exception) {}
        try { FeedStore.stories = Api.stories(); Repo.loadAvatars(FeedStore.stories.keys) } catch (_: Exception) {}
    }
    LaunchedEffect(list) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.distinctUntilChanged()
            .filter { !news && it >= posts.size - 2 }.collect { more() }
    }
    LaunchedEffect(q) { if (q != FeedStore.q) { delay(450); FeedStore.q = q; reload() } }
    val newsList = remember { mutableStateListOf<News>() }
    LaunchedEffect(news) { if (news && newsList.isEmpty()) try { newsList.addAll(Api.news()) } catch (_: Exception) {} }

    LazyColumn(state = list, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = top + 4.dp, bottom = bottom + 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Seg(listOf("Посты", "Новости"), if (news) 1 else 0) { news = it == 1; FeedStore.news = news } }
        if (news) {
            if (newsList.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            itemsIndexed(newsList, key = { _, n -> "n" + n.link }) { i, n -> NewsCard(n, Modifier.stagger(i, "n" + n.link)) }
        } else {
            item { StoriesRow() }
            item {
                Input(q, { q = it }, "Поиск по постам и #тегам")
                Chips(FILTERS.map { it.first }, filter) { filter = it; FeedStore.filter = it; reload() }
            }
            itemsIndexed(posts, key = { _, p -> p.id }) { i, p -> PostCard(p, Modifier.stagger(i % 6, "p" + p.id).animateItem()) }
            item {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    when {
                        loading -> CircularProgressIndicator(strokeWidth = 4.dp)
                        err.isNotEmpty() -> MorphButton({ more() }, container = MaterialTheme.colorScheme.secondaryContainer, content = MaterialTheme.colorScheme.onSecondaryContainer) { Text("Повторить") }
                        end && posts.isEmpty() -> Text(if (FILTERS[filter].second == "subs") "Ты ни на кого не подписан или у них нет постов" else "Здесь пока пусто", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        end -> Text("Это все посты ✦", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsCard(n: News, modifier: Modifier) {
    val ctx = LocalContext.current; val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainerLow)
        .clickable { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(n.link))) } catch (_: Exception) {} }.padding(16.dp)) {
        Text("${n.source.ifEmpty { "BBC" }} · ${Repo.ago(n.at)}", style = MaterialTheme.typography.labelMedium, color = cs.primary)
        Text(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        if (n.summary.isNotBlank()) Text(n.summary, color = cs.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

// ---------- истории ----------
@Composable
private fun StoriesRow() {
    val cs = MaterialTheme.colorScheme
    val st = FeedStore.stories
    var add by remember { mutableStateOf(false) }
    val authors = remember(st) { st.keys.sortedBy { if (it == Net.me) 0 else 1 } }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { add = true }) {
                Box(Modifier.size(66.dp).clip(CircleShape).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, null, tint = cs.primary) }
                Text("Твоя", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
            }
        }
        itemsIndexed(authors) { i, a ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(70.dp).clickable { Nav.go(Route.Stories(authors, i, st)) }) {
                Box(Modifier.size(66.dp).clip(CircleShape).background(Brush.sweepGradient(listOf(cs.primary, cs.tertiary, Color(0xFFFFA502), cs.primary))).padding(3.dp)
                    .clip(CircleShape).background(cs.surface).padding(2.dp)) { Avatar(a, Repo.avatarOf(a), 56.dp) }
                Text("@$a", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    if (add) AddStorySheet { add = false }
}

@Composable
private fun AddStorySheet(onDone: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val toast = toaster()
    var img by remember { mutableStateOf("") }; var cap by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    val pick = rememberPhotoPicker { u -> scope.launch { try { img = Api.photo(ctx, u, 1080) } catch (e: Exception) { toast(e.message ?: "Ошибка") } } }
    LaunchedEffect(Unit) { pick() }
    Sheet(onDone) {
        Text("Новая история", style = MaterialTheme.typography.headlineSmall)
        Text("Исчезнет через 24 часа", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        val b = rememberImg(img, 720)
        Box(Modifier.fillMaxWidth().aspectRatio(0.8f).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { pick() }, contentAlignment = Alignment.Center) {
            if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text("Выбрать фото")
        }
        Spacer(Modifier.height(10.dp)); Input(cap, { cap = it }, "Подпись")
        Spacer(Modifier.height(12.dp))
        MorphButton({ if (img.isEmpty() || busy) return@MorphButton; busy = true
            scope.launch { try { Api.addStory(img, cap); FeedStore.stories = Api.stories(); toast("История опубликована"); onDone() } catch (e: Exception) { toast(e.message ?: "Ошибка"); busy = false } }
        }, Modifier.fillMaxWidth(), enabled = img.isNotEmpty() && !busy) { Text(if (busy) "Публикуем…" else "Опубликовать") }
    }
}

@Composable
fun StoriesViewer(r: Route.Stories) {
    var ai by remember { mutableStateOf(r.start) }; var si by remember { mutableStateOf(0) }
    val author = r.authors.getOrNull(ai); val list = r.all[author].orEmpty()
    val s = list.getOrNull(si)
    fun next() { if (si < list.size - 1) si++ else if (ai < r.authors.size - 1) { ai++; si = 0 } else Nav.back() }
    fun prev() { if (si > 0) si-- else if (ai > 0) { ai--; si = 0 } }
    var p by remember(ai, si) { mutableStateOf(0f) }
    LaunchedEffect(ai, si) { val t0 = System.currentTimeMillis(); while (p < 1f) { delay(30); p = (System.currentTimeMillis() - t0) / 5000f }; next() }
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(ai, si) { detectTapGestures { o -> if (o.x < size.width / 3) prev() else next() } }) {
        AnimatedContent(s, transitionSpec = { fadeIn(Motion.effects()) togetherWith fadeOut(Motion.effects()) }, label = "st") { cur ->
            val b = rememberImg(cur?.image, 1440)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { if (b != null) Image(b, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
        }
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                list.forEachIndexed { k, _ -> LinearProgressIndicator(progress = { if (k < si) 1f else if (k == si) p.coerceIn(0f, 1f) else 0f }, modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)), color = Color.White, trackColor = Color.White.copy(alpha = .3f)) }
            }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(author ?: "", Repo.avatarOf(author ?: ""), 36.dp); Spacer(Modifier.width(8.dp))
                Text("@$author", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(s?.let { Repo.ago(it.at) } ?: "", color = Color.White.copy(alpha = .7f)); Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.Close, "Закрыть", tint = Color.White, modifier = Modifier.clip(CircleShape).clickable { Nav.back() }.padding(6.dp))
            }
        }
        if (!s?.caption.isNullOrBlank()) Text(s!!.caption, color = Color.White, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp)
            .clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = .45f)).padding(12.dp))
    }
}

// ---------- карточка поста ----------
@Composable
fun PostCard(p0: Post, modifier: Modifier, onDeleted: () -> Unit = {}) {
    val cs = MaterialTheme.colorScheme; val scope = rememberCoroutineScope(); val toast = toaster()
    var p by remember(p0.id) { mutableStateOf(p0) }
    var menu by remember { mutableStateOf(false) }; var report by remember { mutableStateOf(false) }; var gone by remember { mutableStateOf(false) }
    if (gone) return
    val saved = FeedStore.saved[p.id] == true
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(cs.surfaceContainerLow).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable { Nav.go(Route.User(p.author)) }, verticalAlignment = Alignment.CenterVertically) {
                Avatar(p.author, p.avatar.ifEmpty { Repo.avatarOf(p.author) }, 42.dp); Spacer(Modifier.width(10.dp))
                Column {
                    Text("@${p.author}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(Repo.ago(p.at) + if (p.repostFrom.isNotEmpty()) " · репост @${p.repostFrom}" else "", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
            }
            Box {
                Icon(Icons.Rounded.MoreHoriz, "Меню", modifier = Modifier.clip(CircleShape).clickable { menu = true }.padding(8.dp), tint = cs.onSurfaceVariant)
                DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(20.dp)) {
                    if (p.author == Net.me) DropdownMenuItem({ Text("Удалить пост") }, { menu = false; scope.launch { try { Api.deletePost(p.id); gone = true; FeedStore.posts.removeAll { it.id == p.id }; onDeleted(); toast("Пост удалён") } catch (e: Exception) { toast(e.message ?: "Ошибка") } } })
                    else DropdownMenuItem({ Text("Пожаловаться") }, { menu = false; report = true })
                    DropdownMenuItem({ Text("Написать @${p.author}") }, { menu = false; Nav.go(Route.Chat(p.author)) })
                }
            }
        }
        if (p.text.isNotBlank()) Text(p.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp, start = 2.dp, end = 2.dp))
        if (p.image.isNotEmpty()) {
            val img = rememberImg(p.image, 1080)
            val ratio = if (img != null && img.height > 0) (img.width.toFloat() / img.height).coerceIn(0.7f, 1.9f) else 1.2f
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainerHigh)) {
                if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val heart by animateFloatAsState(if (p.liked) 1.25f else 1f, Motion.fastSpatial(), label = "h")
            Pill("${p.likes.coerceAtLeast(0)}", p.liked, onClick = {
                val on = !p.liked; val was = p; p = p.copy(liked = on, likes = p.likes + if (on) 1 else -1)
                scope.launch { try { Repo.like(p.id, on) } catch (_: Exception) { p = was } }
            }) { Icon(if (p.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, Modifier.graphicsLayer { scaleX = heart; scaleY = heart }, tint = if (p.liked) Color(0xFFE8336D) else cs.onSurfaceVariant) }
            Pill("${FeedStore.cc[p.id] ?: 0}", onClick = { Nav.go(Route.Comments(p)) }) { Icon(Icons.Rounded.ChatBubbleOutline, null, tint = cs.onSurfaceVariant) }
            if (p.author != Net.me) Pill("", FeedStore.reposted[p.id] == true, onClick = {
                if (FeedStore.reposted[p.id] == true) return@Pill
                FeedStore.reposted[p.id] = true
                scope.launch { try { Api.repost(p); toast("Репост сделан — он в твоём профиле") } catch (e: Exception) { toast(e.message ?: "Ошибка"); FeedStore.reposted.remove(p.id) } }
            }) { Icon(Icons.Rounded.Repeat, "Репост", tint = cs.onSurfaceVariant) }
            Spacer(Modifier.weight(1f))
            Pill("", saved, onClick = {
                val on = !saved; FeedStore.saved[p.id] = on
                scope.launch { try { Api.saved("post", p.id, on); if (on) toast("Сохранено") } catch (_: Exception) { FeedStore.saved[p.id] = !on } }
            }) { Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "Сохранить", tint = if (saved) cs.onTertiaryContainer else cs.onSurfaceVariant) }
        }
    }
    if (report) Sheet({ report = false }) {
        Text("Пожаловаться на пост", style = MaterialTheme.typography.headlineSmall)
        Text("Жалоба уйдёт администраторам. Автор не узнает, кто пожаловался.", color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        listOf("spam" to "Спам или реклама", "abuse" to "Оскорбления или травля", "nsfw" to "Неприемлемый контент", "other" to "Другое").forEach { (k, t) ->
            Text(t, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainerHigh)
                .clickable { report = false; scope.launch { try { Api.report(p.id, k); toast("Жалоба отправлена") } catch (e: Exception) { toast(e.message ?: "Ошибка") } } }.padding(16.dp))
        }
    }
}

// ---------- новый пост ----------
@Composable
fun NewPostSheet(onDone: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val toast = toaster(); val cs = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }; var img by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    val pick = rememberPhotoPicker { u -> scope.launch { try { img = Api.photo(ctx, u) } catch (e: Exception) { toast(e.message ?: "Ошибка") } } }
    Sheet(onDone) {
        Text("Новый пост", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Input(text, { text = it }, "Что нового? #теги работают", lines = 6, modifier = Modifier.heightIn(min = 120.dp))
        val b = rememberImg(img, 720)
        if (b != null) Box(Modifier.padding(top = 10.dp).fillMaxWidth().aspectRatio(1.4f).clip(RoundedCornerShape(22.dp))) {
            Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Icon(Icons.Rounded.Close, "Убрать", tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(CircleShape).background(Color.Black.copy(alpha = .5f)).clickable { img = "" }.padding(6.dp))
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            MorphIcon(pick, size = 56.dp) { Icon(Icons.Rounded.Image, "Фото") }
            Spacer(Modifier.width(10.dp))
            MorphButton({
                if (busy || (text.isBlank() && img.isEmpty())) { if (!busy) toast("Напиши что-нибудь или добавь фото"); return@MorphButton }
                busy = true
                scope.launch { try { Api.publish(text.trim(), img); FeedStore.reset(); toast("Опубликовано"); onDone() } catch (e: Exception) { toast(e.message ?: "Не удалось опубликовать"); busy = false } }
            }, Modifier.weight(1f)) { Text(if (busy) "Публикуем…" else "Опубликовать") }
        }
    }
}

// ---------- комментарии ----------
@Composable
fun CommentsPage(p: Post) {
    val list = remember { mutableStateListOf<Comment>() }; var loading by remember { mutableStateOf(true) }
    var text by remember { mutableStateOf("") }; val scope = rememberCoroutineScope(); val toast = toaster(); val cs = MaterialTheme.colorScheme
    LaunchedEffect(p.id) { try { val l = Api.comments(p.id); Repo.loadAvatars(l.map { it.author }); list.addAll(l) } catch (_: Exception) {}; loading = false }
    Page("Комментарии", "к посту @${p.author}") {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { PostCard(p, Modifier) }
            if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (list.isEmpty()) item { Empty("Комментариев пока нет — будь первым") }
            itemsIndexed(list, key = { _, c -> c.id }) { i, c ->
                Row(Modifier.stagger(i, "c" + c.id).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainerLow).padding(12.dp)) {
                    Avatar(c.author, c.avatar.ifEmpty { Repo.avatarOf(c.author) }, 36.dp, Modifier.clickable { Nav.go(Route.User(c.author)) }); Spacer(Modifier.width(10.dp))
                    Column { Row { Text("@${c.author}", fontWeight = FontWeight.Bold); Text("  " + Repo.ago(c.at), color = cs.onSurfaceVariant, style = MaterialTheme.typography.labelMedium) }; Text(c.text) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Input(text, { text = it }, "Комментарий", Modifier.weight(1f), lines = 4)
            Spacer(Modifier.width(8.dp))
            MorphIcon({
                val t = text.trim(); if (t.isEmpty()) return@MorphIcon; text = ""
                scope.launch { try { Api.comment(p.id, t)?.let { list.add(it); FeedStore.cc[p.id] = list.size } } catch (e: Exception) { text = t; toast(e.message ?: "Ошибка") } }
            }, size = 56.dp, container = cs.primary, content = cs.onPrimary) { Icon(Icons.AutoMirrored.Rounded.Send, "Отправить") }
        }
    }
}
