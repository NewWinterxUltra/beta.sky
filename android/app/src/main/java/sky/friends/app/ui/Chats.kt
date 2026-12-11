package sky.friends.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sky.friends.app.Api
import sky.friends.app.CallActivity
import sky.friends.app.Dialog
import sky.friends.app.Msg
import sky.friends.app.Msgs
import sky.friends.app.Net
import sky.friends.app.Repo
import sky.friends.app.SMsg
import sky.friends.app.SkyApp
import sky.friends.app.Space

object ChatsStore {
    val dialogs = mutableStateListOf<Dialog>(); val spaces = mutableStateListOf<Space>(); var loaded = false; var seg = 0
    fun clear() { dialogs.clear(); spaces.clear(); loaded = false }
}

@Composable
fun ChatsScreen(top: Dp, bottom: Dp) {
    val dialogs = ChatsStore.dialogs; val spaces = ChatsStore.spaces
    var loading by remember { mutableStateOf(!ChatsStore.loaded) }; var seg by remember { mutableStateOf(ChatsStore.seg) }
    var q by remember { mutableStateOf("") }; val found = remember { mutableStateListOf<String>() }
    val cs = MaterialTheme.colorScheme
    suspend fun reload() {
        try { val l = Repo.dialogs(); dialogs.clear(); dialogs.addAll(l) } catch (_: Exception) {}
        try { val s = Api.spaces(); spaces.clear(); spaces.addAll(s) } catch (_: Exception) {}
        ChatsStore.loaded = true; loading = false
    }
    LaunchedEffect(Unit) { reload() }
    LaunchedEffect(Unit) { SkyApp.incoming.collect { reload() } }
    LaunchedEffect(q) { delay(300); found.clear(); if (q.length >= 2) try { found.addAll(Repo.search(q).filter { it != Net.me }) } catch (_: Exception) {} }
    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = top + 4.dp, bottom = bottom + 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        item { Seg(listOf("Личные", "Группы", "Каналы"), seg, Modifier.padding(bottom = 8.dp)) { seg = it; ChatsStore.seg = it } }
        if (seg == 0) {
            item { Box(Modifier.padding(bottom = 8.dp)) { Input(q, { q = it }, "Найти человека по нику") } }
            itemsIndexed(found, key = { _, u -> "f$u" }) { i, u ->
                Row(Modifier.stagger(i).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.secondaryContainer).clickable { Nav.go(Route.Chat(u)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(u, Repo.avatarOf(u), 40.dp); Spacer(Modifier.width(12.dp)); Text("@$u", fontWeight = FontWeight.SemiBold)
                }
            }
            if (loading) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (dialogs.isEmpty()) item { Empty("Пока нет переписок. Найди друга по нику выше.") }
            itemsIndexed(dialogs, key = { _, d -> d.peer }) { i, d ->
                Row(Modifier.stagger(i, "d" + d.peer).animateItem().fillMaxWidth().clip(groupShape(i, dialogs.size)).background(cs.surfaceContainerLow).clickable { Nav.go(Route.Chat(d.peer)) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(d.peer, Repo.avatarOf(d.peer), 52.dp); Spacer(Modifier.width(14.dp))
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
        } else {
            val l = spaces.filter { it.kind == if (seg == 1) "group" else "channel" }
            if (loading) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (l.isEmpty()) item { Empty(if (seg == 1) "Ты пока не состоишь в группах. Вступить можно по ссылке-приглашению." else "Ты пока не подписан на каналы.") }
            itemsIndexed(l, key = { _, s -> s.kind + s.id }) { i, s ->
                Row(Modifier.stagger(i, "s" + s.id).fillMaxWidth().clip(groupShape(i, l.size)).background(cs.surfaceContainerLow).clickable { Nav.go(Route.Group(s)) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(s.name, s.avatar, 52.dp); Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (s.kind == "channel") (if (s.handle.isNotEmpty()) "@${s.handle}" else "канал") else s.desc.ifBlank { "группа" }, color = cs.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
    }
}

fun groupShape(i: Int, n: Int): RoundedCornerShape {
    val f = i == 0; val l = i == n - 1
    return RoundedCornerShape(topStart = if (f) 28.dp else 8.dp, topEnd = if (f) 28.dp else 8.dp, bottomStart = if (l) 28.dp else 8.dp, bottomEnd = if (l) 28.dp else 8.dp)
}

/** Пузырь сообщения: в группах подписан ником отправителя */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MsgBubble(from: String, text: String, image: String, at: String, mine: Boolean, read: Boolean?, showName: Boolean, animate: Boolean, modifier: Modifier, onLong: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    var shown by remember { mutableStateOf(!animate) }
    LaunchedEffect(Unit) { shown = true }
    val p by animateFloatAsState(if (shown) 1f else 0f, Motion.fastSpatial(), label = "b")
    Row(modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Bottom) {
        if (showName && !mine) { Avatar(from, Repo.avatarOf(from), 30.dp, Modifier.clickable { Nav.go(Route.User(from)) }); Spacer(Modifier.width(6.dp)) }
        Column(Modifier.widthIn(max = 290.dp)
            .graphicsLayer { scaleX = 0.6f + 0.4f * p; scaleY = scaleX; alpha = p.coerceIn(0f, 1f); transformOrigin = TransformOrigin(if (mine) 1f else 0f, 1f) }
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = if (mine) 22.dp else 6.dp, bottomEnd = if (mine) 6.dp else 22.dp))
            .background(if (mine) cs.primary else cs.surfaceContainerHigh)
            .combinedClickable(onClick = {}, onLongClick = onLong).padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (showName && !mine) Text("@$from", color = cs.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            if (image.isNotEmpty()) {
                val img = rememberImg(image, 720)
                val ratio = if (img != null && img.height > 0) (img.width.toFloat() / img.height).coerceIn(0.6f, 1.8f) else 1f
                Box(Modifier.padding(vertical = 4.dp).size(240.dp, (240 / ratio).dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerHighest)) {
                    if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            if (text.isNotBlank()) Text(text, color = if (mine) cs.onPrimary else cs.onSurface, style = MaterialTheme.typography.bodyLarge)
            Text(Repo.time(at) + if (mine && read != null) (if (read) " ✓✓" else " ✓") else "", style = MaterialTheme.typography.labelSmall,
                color = (if (mine) cs.onPrimary else cs.onSurfaceVariant).copy(alpha = .75f), modifier = Modifier.align(Alignment.End))
        }
    }
}

/** Поле ввода + кнопки «фото» и «отправить» */
@Composable
private fun Composer(onSend: suspend (String, String) -> Boolean, enabled: Boolean = true, hint: String = "Сообщение") {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val toast = toaster(); val cs = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    val pick = rememberPhotoPicker { u -> scope.launch { busy = true; try { val img = Api.photo(ctx, u); if (!onSend("", img)) toast("Фото не отправилось") } catch (e: Exception) { toast(e.message ?: "Ошибка") }; busy = false } }
    if (!enabled) { Text("Писать в канал могут только администраторы", color = cs.onSurfaceVariant, modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)); return }
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp), verticalAlignment = Alignment.Bottom) {
        MorphIcon(pick, size = 52.dp, container = cs.surfaceContainerHigh, content = cs.onSurfaceVariant) { if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Image, "Фото") }
        Spacer(Modifier.width(6.dp))
        Input(text, { text = it }, hint, Modifier.weight(1f), lines = 5)
        Spacer(Modifier.width(6.dp))
        val can = text.isNotBlank()
        val sc by animateFloatAsState(if (can) 1f else 0.85f, Motion.fastSpatial(), label = "send")
        MorphIcon({ val t = text.trim(); if (t.isEmpty()) return@MorphIcon; text = ""; scope.launch { if (!onSend(t, "")) { text = t; toast("Не отправилось") } } },
            size = 52.dp, container = if (can) cs.primary else cs.surfaceContainerHighest, content = if (can) cs.onPrimary else cs.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc }) { Icon(Icons.AutoMirrored.Rounded.Send, "Отправить") }
    }
}

// ===================== личная переписка =====================
@Composable
fun ChatPage(peer: String) {
    val msgs = remember(peer) { mutableStateListOf<Msg>() }; val old = remember(peer) { HashSet<String>() }
    var loading by remember { mutableStateOf(true) }; var tick by remember { mutableStateOf(0) }; var del by remember { mutableStateOf<Msg?>(null) }
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current; val list = rememberLazyListState(); val cs = MaterialTheme.colorScheme; val toast = toaster()
    LaunchedEffect(peer) {
        SkyApp.openChat = peer; Msgs.clear(ctx, peer)
        try { val l = Repo.chat(peer); l.forEach { old.add(it.id) }; msgs.clear(); msgs.addAll(l); Repo.markRead(peer) } catch (_: Exception) {}
        loading = false
        if (Repo.avatarOf(peer) == null) try { Repo.user(peer); tick++ } catch (_: Exception) {}
    }
    DisposableEffect(peer) { onDispose { if (SkyApp.openChat == peer) SkyApp.openChat = null } }
    LaunchedEffect(peer) {
        SkyApp.incoming.collect { o -> val m = Repo.parseMsg(o); if (m.from == peer && msgs.none { it.id == m.id }) { msgs.add(0, m); list.animateScrollToItem(0); Repo.markRead(peer) } }
    }
    Column(Modifier.fillMaxSize().background(cs.surface).imePadding()) {
        Row(Modifier.fillMaxWidth().background(cs.surfaceContainer).statusBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            MorphIcon({ Nav.back() }, size = 44.dp, container = Color.Transparent, content = cs.onSurface) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад") }
            Row(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable { Nav.go(Route.User(peer)) }, verticalAlignment = Alignment.CenterVertically) {
                key(tick) { Avatar(peer, Repo.avatarOf(peer), 40.dp) }; Spacer(Modifier.width(10.dp))
                Text("@$peer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            MorphIcon({ CallActivity.call(ctx, peer, false) }, size = 44.dp) { Icon(Icons.Rounded.Call, "Позвонить") }
            Spacer(Modifier.width(6.dp))
            MorphIcon({ CallActivity.call(ctx, peer, true) }, size = 44.dp) { Icon(Icons.Rounded.Videocam, "Видеозвонок") }
            Spacer(Modifier.width(6.dp))
        }
        Box(Modifier.weight(1f)) {
            if (loading) CircularProgressIndicator(Modifier.align(Alignment.Center))
            else if (msgs.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Empty("Напиши первым 👋") }
            LazyColumn(state = list, reverseLayout = true, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(msgs, key = { it.id }) { m ->
                    MsgBubble(m.from, m.text, m.image, m.at, m.from == Net.me, m.read, false, !old.contains(m.id), Modifier.animateItem(),
                        onLong = if (m.from == Net.me) ({ del = m }) else null)
                }
            }
        }
        Composer({ t, img -> try { Api.sendDm(peer, t, img)?.let { msgs.add(0, it); list.animateScrollToItem(0) }; true } catch (_: Exception) { false } })
    }
    del?.let { m ->
        AlertDialog(onDismissRequest = { del = null }, title = { Text("Удалить сообщение?") }, text = { Text("Оно исчезнет у вас обоих.") },
            confirmButton = { TextButton({ del = null; scope.launch { try { Api.deleteDm(m.id); msgs.removeAll { it.id == m.id } } catch (e: Exception) { toast(e.message ?: "Ошибка") } } }) { Text("Удалить") } },
            dismissButton = { TextButton({ del = null }) { Text("Отмена") } })
    }
}

// ===================== группа или канал =====================
@Composable
fun SpacePage(s: Space) {
    val msgs = remember(s.id) { mutableStateListOf<SMsg>() }; val old = remember(s.id) { HashSet<String>() }
    var loading by remember { mutableStateOf(true) }; var can by remember { mutableStateOf(s.kind == "group") }
    val list = rememberLazyListState()
    suspend fun load(first: Boolean) {
        try { val l = Api.spaceMsgs(s); if (first) l.forEach { old.add(it.id) }
            val fresh = l.filter { n -> msgs.none { it.id == n.id } }
            if (first) { msgs.clear(); msgs.addAll(l) } else if (fresh.isNotEmpty()) { msgs.addAll(0, fresh); list.animateScrollToItem(0) }
        } catch (_: Exception) {}
    }
    LaunchedEffect(s.id) { load(true); loading = false; try { can = Api.canPost(s) } catch (_: Exception) {}
        while (true) { delay(4000); load(false) } }  // как на сайте: обновляем раз в 4 секунды
    Page(s.name, if (s.kind == "channel") "канал" else "группа") {
        Box(Modifier.weight(1f)) {
            if (loading) CircularProgressIndicator(Modifier.align(Alignment.Center))
            LazyColumn(state = list, reverseLayout = true, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(msgs, key = { it.id }) { m -> MsgBubble(m.sender, m.text, m.image, m.at, m.sender == Net.me, null, s.kind == "group", !old.contains(m.id), Modifier.animateItem()) }
            }
        }
        Box(Modifier.imePadding()) {
            Composer({ t, img -> try { Api.sendSpace(s, t, img)?.let { old.add(it.id); msgs.add(0, it); list.animateScrollToItem(0) }; true } catch (_: Exception) { false } }, enabled = can,
                hint = if (s.kind == "channel") "Публикация в канал" else "Сообщение")
        }
    }
}

@Suppress("unused") private val searchIcon = Icons.Rounded.Search
@Suppress("unused") private val circle = CircleShape
