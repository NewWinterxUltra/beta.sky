package sky.friends.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import sky.friends.app.Calls
import sky.friends.app.Dialog
import sky.friends.app.Msg
import sky.friends.app.Msgs
import sky.friends.app.Net
import sky.friends.app.Post
import sky.friends.app.Repo
import sky.friends.app.SkyApp
import sky.friends.app.SkyService

/** Плавное «выпрыгивание» элементов списка по очереди */
@Composable
fun Modifier.stagger(index: Int): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay((index.coerceAtMost(8) * 45L)); shown = true }
    val p by animateFloatAsState(if (shown) 1f else 0f, Motion.spatial(), label = "st")
    return this.graphicsLayer { alpha = p.coerceIn(0f, 1f); translationY = (1f - p) * 60f; scaleX = 0.94f + 0.06f * p; scaleY = scaleX }
}

// ===================== Вход =====================
@Composable
fun LoginScreen(onDone: () -> Unit) {
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(cs.primaryContainer, cs.surface, cs.tertiaryContainer.copy(alpha = .6f))))) {
        // мягкие «пятна» на фоне
        Box(Modifier.size(320.dp).graphicsLayer { translationX = -120f; translationY = -80f }.clip(CircleShape).background(cs.primary.copy(alpha = .14f)))
        Box(Modifier.size(260.dp).align(Alignment.BottomEnd).graphicsLayer { translationX = 90f; translationY = 60f }.clip(CircleShape).background(cs.tertiary.copy(alpha = .14f)))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("Friends.Sky", style = MaterialTheme.typography.displaySmall, color = cs.primary, modifier = Modifier.stagger(0))
            Spacer(Modifier.height(6.dp))
            Text("Твоя сеть. Твои правила.", style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant, modifier = Modifier.stagger(1))
            Spacer(Modifier.height(28.dp))
            Column(Modifier.stagger(2).clip(RoundedCornerShape(32.dp)).background(cs.surfaceContainerLowest.copy(alpha = .85f)).padding(20.dp)) {
                OutlinedTextField(user, { user = it.trim().removePrefix("@") }, label = { Text("Ник") }, singleLine = true, shape = RoundedCornerShape(20.dp),
                    prefix = { Text("@") }, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next))
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(pass, { pass = it }, label = { Text("Пароль") }, singleLine = true, shape = RoundedCornerShape(20.dp),
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done))
                AnimatedVisibility(err.isNotEmpty()) { Text(err, color = cs.error, modifier = Modifier.padding(top = 10.dp, start = 4.dp)) }
                Spacer(Modifier.height(16.dp))
                MorphButton(onClick = {
                    if (busy) return@MorphButton
                    if (user.isEmpty() || pass.isEmpty()) { err = "Введи ник и пароль"; return@MorphButton }
                    busy = true; err = ""
                    scope.launch {
                        try { Net.login(user, pass); onDone() } catch (e: Exception) { err = e.message ?: "Не удалось войти" }
                        busy = false
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = LocalContentColor.current, strokeWidth = 3.dp) else Text("Войти")
                }
                Spacer(Modifier.height(10.dp))
                Text("Регистрация и сброс пароля — на сайте, аккаунт тот же.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

// ===================== Лента =====================
@Composable
fun FeedScreen(top: Dp, bottom: Dp, onUser: (String) -> Unit) {
    val posts = remember { mutableStateListOf<Post>() }
    var page by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var end by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    fun more() {
        if (loading || end) return
        loading = true
        scope.launch {
            try { val l = Repo.feed(page); if (l.size < 15) end = true; posts.addAll(l); page++; err = "" } catch (e: Exception) { err = e.message ?: "Ошибка" }
            loading = false
        }
    }
    LaunchedEffect(Unit) { if (posts.isEmpty()) more() }
    LaunchedEffect(list) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.distinctUntilChanged()
            .filter { it >= posts.size - 3 }.collect { more() }
    }
    LazyColumn(state = list, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = top + 8.dp, bottom = bottom + 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(posts, key = { _, p -> p.id }) { i, p ->
            PostCard(p, Modifier.stagger(i % 6).animateItem(), onUser) { on ->
                val idx = posts.indexOfFirst { it.id == p.id }
                if (idx >= 0) posts[idx] = p.copy(liked = on, likes = p.likes + if (on) 1 else -1)
                scope.launch { try { Repo.like(p.id, on) } catch (_: Exception) { if (idx >= 0) posts[idx] = p } }
            }
        }
        item {
            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                when {
                    loading -> CircularProgressIndicator(strokeWidth = 4.dp)
                    err.isNotEmpty() -> MorphButton({ more() }, container = MaterialTheme.colorScheme.secondaryContainer, content = MaterialTheme.colorScheme.onSecondaryContainer) { Text("Повторить") }
                    end -> Text("Это все посты ✦", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun PostCard(p: Post, modifier: Modifier, onUser: (String) -> Unit, onLike: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(cs.surfaceContainerLow).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { onUser(p.author) }.padding(end = 8.dp)) {
            Avatar(p.author, p.avatar.ifEmpty { Repo.avatarOf(p.author) }, 42.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("@${p.author}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(Repo.ago(p.at) + if (p.repostFrom.isNotEmpty()) " · репост" else "", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
        }
        if (p.text.isNotBlank()) Text(p.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp, start = 2.dp, end = 2.dp))
        if (p.image.isNotEmpty()) {
            val img = rememberImg(p.image, 1080)
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 160.dp, max = 460.dp).clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainerHigh)) {
                if (img != null) Image(img, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
            }
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val heart by animateFloatAsState(if (p.liked) 1.25f else 1f, Motion.fastSpatial(), label = "h")
            Row(Modifier.clip(RoundedCornerShape(50)).background(if (p.liked) cs.tertiaryContainer else cs.surfaceContainerHigh)
                .clickable { onLike(!p.liked) }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (p.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, Modifier.size(20.dp).graphicsLayer { scaleX = heart; scaleY = heart },
                    tint = if (p.liked) Color(0xFFE8336D) else cs.onSurfaceVariant)
                Spacer(Modifier.width(6.dp)); Text("${p.likes.coerceAtLeast(0)}", fontWeight = FontWeight.SemiBold)
            }
            if (p.repostFrom.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Row(Modifier.clip(RoundedCornerShape(50)).background(cs.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Repeat, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("@${p.repostFrom}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

// ===================== Чаты =====================
@Composable
fun ChatsScreen(top: Dp, bottom: Dp, onOpen: (String) -> Unit) {
    val dialogs = remember { mutableStateListOf<Dialog>() }
    var loading by remember { mutableStateOf(true) }
    var q by remember { mutableStateOf("") }
    val found = remember { mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()
    suspend fun reload() { try { val l = Repo.dialogs(); dialogs.clear(); dialogs.addAll(l) } catch (_: Exception) {}; loading = false }
    LaunchedEffect(Unit) { reload() }
    LaunchedEffect(Unit) { SkyApp.incoming.collect { reload() } }
    LaunchedEffect(q) { kotlinx.coroutines.delay(300); found.clear(); if (q.length >= 2) try { found.addAll(Repo.search(q).filter { it != Net.me }) } catch (_: Exception) {} }
    val cs = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = top + 8.dp, bottom = bottom + 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        item {
            TextField(q, { q = it }, placeholder = { Text("Найти человека по нику") }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = cs.surfaceContainerHigh, unfocusedContainerColor = cs.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
        }
        if (found.isNotEmpty()) {
            itemsIndexed(found, key = { _, u -> "f$u" }) { i, u ->
                Row(Modifier.stagger(i).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.secondaryContainer).clickable { onOpen(u) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(u, Repo.avatarOf(u), 40.dp); Spacer(Modifier.width(12.dp)); Text("@$u", fontWeight = FontWeight.SemiBold)
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        else if (dialogs.isEmpty()) item { Text("Пока нет переписок. Найди друга по нику выше.", color = cs.onSurfaceVariant, modifier = Modifier.padding(24.dp)) }
        itemsIndexed(dialogs, key = { _, d -> d.peer }) { i, d ->
            val first = i == 0; val last = i == dialogs.lastIndex
            val shape = RoundedCornerShape(topStart = if (first) 28.dp else 8.dp, topEnd = if (first) 28.dp else 8.dp, bottomStart = if (last) 28.dp else 8.dp, bottomEnd = if (last) 28.dp else 8.dp)
            Row(Modifier.stagger(i).animateItem().fillMaxWidth().clip(shape).background(cs.surfaceContainerLow).clickable { onOpen(d.peer) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(d.peer, Repo.avatarOf(d.peer), 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("@${d.peer}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Repo.ago(d.last.at), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val t = (if (d.last.from == Net.me) "Ты: " else "") + d.last.text.ifBlank { if (d.last.image.isNotEmpty()) "📷 Фото" else "…" }
                        Text(t, maxLines = 1, overflow = TextOverflow.Ellipsis, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                        if (d.unread > 0) Box(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50)).background(cs.primary).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("${d.unread}", color = cs.onPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ===================== Переписка =====================
@Composable
fun ChatScreen(peer: String, onBack: () -> Unit) {
    val msgs = remember(peer) { mutableStateListOf<Msg>() }
    var text by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val list = rememberLazyListState()
    val cs = MaterialTheme.colorScheme
    LaunchedEffect(peer) {
        SkyApp.openChat = peer; Msgs.clear(ctx, peer)
        try { msgs.clear(); msgs.addAll(Repo.chat(peer)); Repo.markRead(peer) } catch (_: Exception) {}
        loading = false
    }
    androidx.compose.runtime.DisposableEffect(peer) { onDispose { if (SkyApp.openChat == peer) SkyApp.openChat = null } }
    LaunchedEffect(peer) {
        SkyApp.incoming.collect { o ->
            val m = Repo.parseMsg(o)
            if (m.from == peer && msgs.none { it.id == m.id }) { msgs.add(0, m); list.animateScrollToItem(0); Repo.markRead(peer) }
        }
    }
    Column(Modifier.fillMaxSize().background(cs.surface).imePadding()) {
        Row(Modifier.fillMaxWidth().background(cs.surfaceContainer).statusBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            MorphIcon(onBack, size = 44.dp, container = Color.Transparent, content = cs.onSurface) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад") }
            Avatar(peer, Repo.avatarOf(peer), 40.dp)
            Spacer(Modifier.width(10.dp))
            Text("@$peer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            MorphIcon({ Calls.start(peer, false); ctx.startActivity(Intent(ctx, sky.friends.app.CallActivity::class.java)) }, size = 44.dp, container = cs.secondaryContainer) { Icon(Icons.Rounded.Call, "Позвонить") }
            Spacer(Modifier.width(6.dp))
            MorphIcon({ Calls.start(peer, true); ctx.startActivity(Intent(ctx, sky.friends.app.CallActivity::class.java)) }, size = 44.dp, container = cs.secondaryContainer) { Icon(Icons.Rounded.Videocam, "Видеозвонок") }
            Spacer(Modifier.width(6.dp))
        }
        Box(Modifier.weight(1f)) {
            if (loading) CircularProgressIndicator(Modifier.align(Alignment.Center))
            LazyColumn(state = list, reverseLayout = true, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(msgs, key = { it.id }) { m -> Bubble(m, Modifier.animateItem()) }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp), verticalAlignment = Alignment.Bottom) {
            TextField(text, { text = it }, placeholder = { Text("Сообщение") }, maxLines = 5, shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = cs.surfaceContainerHigh, unfocusedContainerColor = cs.surfaceContainerHigh),
                modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            val can = text.isNotBlank()
            val sc by animateFloatAsState(if (can) 1f else 0.85f, Motion.fastSpatial(), label = "send")
            MorphIcon({
                val t = text.trim(); if (t.isEmpty()) return@MorphIcon
                text = ""
                scope.launch {
                    try { Repo.send(peer, t)?.let { msgs.add(0, it); list.animateScrollToItem(0) } } catch (e: Exception) { text = t }
                }
            }, size = 56.dp, container = if (can) cs.primary else cs.surfaceContainerHighest, content = if (can) cs.onPrimary else cs.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc }) { Icon(Icons.AutoMirrored.Rounded.Send, "Отправить") }
        }
    }
}

@Composable
fun Bubble(m: Msg, modifier: Modifier) {
    val mine = m.from == Net.me
    val cs = MaterialTheme.colorScheme
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val p by animateFloatAsState(if (shown) 1f else 0f, Motion.fastSpatial(), label = "b")
    Box(modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(Modifier.widthIn(max = 300.dp)
            .graphicsLayer { scaleX = 0.6f + 0.4f * p; scaleY = scaleX; alpha = p.coerceIn(0f, 1f); transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (mine) 1f else 0f, 1f) }
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = if (mine) 22.dp else 6.dp, bottomEnd = if (mine) 6.dp else 22.dp))
            .background(if (mine) cs.primary else cs.surfaceContainerHigh).padding(horizontal = 14.dp, vertical = 9.dp)) {
            if (m.image.isNotEmpty()) {
                val img = rememberImg(m.image, 720)
                Box(Modifier.size(220.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerHighest)) { if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            if (m.text.isNotBlank()) Text(m.text, color = if (mine) cs.onPrimary else cs.onSurface, style = MaterialTheme.typography.bodyLarge)
            Text(Repo.time(m.at) + if (mine) (if (m.read) " ✓✓" else " ✓") else "", style = MaterialTheme.typography.labelSmall,
                color = (if (mine) cs.onPrimary else cs.onSurfaceVariant).copy(alpha = .75f), modifier = Modifier.align(Alignment.End))
        }
    }
}

// ===================== Профиль =====================
@Composable
fun ProfileScreen(top: Dp, bottom: Dp, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var bio by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf<String?>(null) }
    var bal by remember { mutableStateOf("…") }
    val online by SkyApp.online.collectAsState()
    LaunchedEffect(Unit) { try { Repo.user(Net.me)?.let { bio = it.bio; avatar = it.avatar } } catch (_: Exception) {}; bal = Repo.balance() }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 16.dp, bottom = bottom + 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.stagger(0).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(Net.me, avatar, 112.dp)
                Spacer(Modifier.height(12.dp))
                Text("@${Net.me}", style = MaterialTheme.typography.headlineMedium)
                if (bio.isNotBlank()) Text(bio, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
        item {
            Row(Modifier.stagger(1).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF2F6BE0), Color(0xFF5B8DEF), Color(0xFF7DB0FF)))).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Баланс", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelLarge)
                    Text("$bal SkyToken", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                }
                Text("✦", color = Color.White, fontSize = 34.sp)
            }
        }
        item {
            Row(Modifier.stagger(2).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (online) cs.primaryContainer else cs.errorContainer).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(if (online) Color(0xFF2ED573) else cs.error))
                Spacer(Modifier.width(12.dp))
                Text(if (online) "На связи: звонки и сообщения придут даже при закрытом приложении" else "Нет связи с сервером — переподключаемся…", style = MaterialTheme.typography.bodyMedium)
            }
        }
        item { Text("Чтобы телефон звонил", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp, start = 6.dp)) }
        item {
            SettingRow(3, Icons.Rounded.PhoneInTalk, "Звонок на весь экран", "Разреши показ входящего звонка поверх блокировки") {
                val i = if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}"))
                else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                try { ctx.startActivity(i) } catch (_: Exception) { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))) }
            }
        }
        item {
            SettingRow(4, Icons.Rounded.BatteryChargingFull, "Не усыплять приложение", "Иначе система может отключить звонки в фоне") {
                val pm = ctx.getSystemService(PowerManager::class.java)
                val i = if (!pm.isIgnoringBatteryOptimizations(ctx.packageName)) Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                else Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                try { ctx.startActivity(i) } catch (_: Exception) {}
            }
        }
        item {
            SettingRow(5, Icons.Rounded.Notifications, "Уведомления", "Звук, вибрация, какие уведомления показывать") {
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            MorphButton({ SkyService.stop(ctx); Net.logout(); onLogout() }, Modifier.fillMaxWidth().stagger(6), container = cs.errorContainer, content = cs.onErrorContainer) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null); Spacer(Modifier.width(8.dp)); Text("Выйти из аккаунта")
            }
        }
    }
}

@Composable
private fun SettingRow(i: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.stagger(i).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainerLow).clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(cs.secondaryContainer), contentAlignment = Alignment.Center) { Icon(icon, null, tint = cs.onSecondaryContainer) }
        Spacer(Modifier.width(14.dp))
        Column { Text(title, fontWeight = FontWeight.SemiBold); Text(sub, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
    }
}
