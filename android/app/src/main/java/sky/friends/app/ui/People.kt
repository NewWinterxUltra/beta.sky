package sky.friends.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import sky.friends.app.Api
import sky.friends.app.CallActivity
import sky.friends.app.Gift
import sky.friends.app.Net
import sky.friends.app.Notif
import sky.friends.app.Post
import sky.friends.app.Profile
import sky.friends.app.Repo
import sky.friends.app.SkyApp
import sky.friends.app.SkyService

@Composable
private fun Stat(n: Int, label: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$n", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black); Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileHead(p: Profile?, name: String) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(name, p?.avatar ?: Repo.avatarOf(name), 108.dp, Modifier.stagger(0, "ph$name"))
        Spacer(Modifier.height(10.dp))
        Text("@$name", style = MaterialTheme.typography.headlineMedium)
        if (!p?.bio.isNullOrBlank()) Text(p!!.bio, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, start = 16.dp, end = 16.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(p?.posts ?: 0, "постов", Modifier.weight(1f)); Stat(p?.followers ?: 0, "подписчиков", Modifier.weight(1f)); Stat(p?.following ?: 0, "подписок", Modifier.weight(1f))
        }
    }
}

@Composable
private fun GiftsRow(g: List<Gift>) {
    if (g.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    Text("Подарки · ${g.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp, start = 4.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(g) { x ->
            Column(Modifier.width(110.dp).clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainerLow).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(x.emoji, fontSize = 34.sp); Text(x.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(if (x.from.isEmpty()) "анонимно" else "от @${x.from}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

// ===================== чужой профиль =====================
@Composable
fun UserPage(name: String) {
    if (name == Net.me) { Page("Мой профиль") { MyProfileBody(0.dp, 0.dp) }; return }
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val toast = toaster(); val cs = MaterialTheme.colorScheme
    var p by remember { mutableStateOf<Profile?>(null) }; val posts = remember { mutableStateListOf<Post>() }
    val gifts = remember { mutableStateListOf<Gift>() }; var bal by remember { mutableStateOf("…") }
    LaunchedEffect(name) {
        try { p = Api.profile(name) } catch (e: Exception) { toast(e.message ?: "Ошибка") }
        try { posts.addAll(Api.userPosts(name)); Api.commentCounts(posts.map { it.id }).forEach { (k, v) -> FeedStore.cc[k] = v } } catch (_: Exception) {}
        try { gifts.addAll(Api.gifts(name)) } catch (_: Exception) {}
        bal = try { amt(org.json.JSONObject(Net.rpc("sky_wallet", org.json.JSONObject().put("p_username", name))).optDouble("balance", 0.0)) } catch (_: Exception) { "—" }
    }
    Page("@$name") {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { ProfileHead(p, name) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val f = p?.iFollow == true
                    MorphButton({ val cur = p ?: return@MorphButton; p = cur.copy(iFollow = !f, followers = cur.followers + if (f) -1 else 1)
                        scope.launch { try { Api.follow(name, !f) } catch (e: Exception) { p = cur; toast(e.message ?: "Ошибка") } } },
                        Modifier.weight(1f), container = if (f) cs.secondaryContainer else cs.primary, content = if (f) cs.onSecondaryContainer else cs.onPrimary) { Text(if (f) "Вы подписаны" else "Подписаться") }
                    MorphIcon({ Nav.go(Route.Chat(name)) }, size = 56.dp) { Icon(Icons.Rounded.Mail, "Написать") }
                    MorphIcon({ CallActivity.call(ctx, name, false) }, size = 56.dp) { Icon(Icons.Rounded.Call, "Позвонить") }
                    MorphIcon({ CallActivity.call(ctx, name, true) }, size = 56.dp) { Icon(Icons.Rounded.Videocam, "Видео") }
                }
            }
            item { Text("Баланс: $bal SkyToken", color = cs.primary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp)) }
            item { GiftsRow(gifts) }
            item { Text("Посты", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp, start = 4.dp)) }
            if (posts.isEmpty()) item { Empty("Постов пока нет") }
            items(posts, key = { it.id }) { PostCard(it, Modifier.animateItem()) }
        }
    }
}

// ===================== мой профиль (вкладка) =====================
@Composable
fun MyProfileScreen(top: Dp, bottom: Dp) { MyProfileBody(top, bottom) }

@Composable
private fun MyProfileBody(top: Dp, bottom: Dp) {
    val cs = MaterialTheme.colorScheme
    var p by remember { mutableStateOf<Profile?>(null) }; var bal by remember { mutableStateOf("…") }; var notif by remember { mutableStateOf(0) }
    val posts = remember { mutableStateListOf<Post>() }; val gifts = remember { mutableStateListOf<Gift>() }
    val online by SkyApp.online.collectAsState()
    LaunchedEffect(Unit) {
        try { p = Api.profile(Net.me) } catch (_: Exception) {}
        bal = Repo.balance()
        try { notif = Api.unreadNotifs() } catch (_: Exception) {}
        try { posts.clear(); posts.addAll(Api.userPosts(Net.me)) } catch (_: Exception) {}
        try { gifts.clear(); gifts.addAll(Api.gifts(Net.me)) } catch (_: Exception) {}
    }
    LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = top + 12.dp, bottom = bottom + 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ProfileHead(p, Net.me) }
        item {
            Row(Modifier.stagger(1, "wcard").fillMaxWidth().clip(RoundedCornerShape(28.dp)).clickable { Nav.go(Route.Wallet) }
                .background(Brush.linearGradient(listOf(Color(0xFF2F6BE0), Color(0xFF5B8DEF), Color(0xFF7DB0FF)))).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Кошелёк", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelLarge)
                    Text("$bal SkyToken", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                }
                Text("✦", color = Color.White, fontSize = 34.sp)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(Icons.Rounded.Notifications, if (notif > 0) "Уведомления · $notif" else "Уведомления", Modifier.weight(1f), cs.primaryContainer, cs.onPrimaryContainer) { Nav.go(Route.Notifs) }
                Tile(Icons.Rounded.Bookmark, "Сохранённое", Modifier.weight(1f), cs.tertiaryContainer, cs.onTertiaryContainer) { Nav.go(Route.Saved) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(Icons.Rounded.Edit, "Изменить профиль", Modifier.weight(1f), cs.secondaryContainer, cs.onSecondaryContainer) { Nav.go(Route.EditProfile) }
                Tile(Icons.Rounded.Settings, "Настройки", Modifier.weight(1f), cs.surfaceContainerHigh, cs.onSurface) { Nav.go(Route.Settings) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (online) cs.surfaceContainerLow else cs.errorContainer).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (online) Color(0xFF2ED573) else cs.error)); Spacer(Modifier.width(10.dp))
                Text(if (online) "На связи — звонки и сообщения придут даже при закрытом приложении" else "Нет связи с сервером — переподключаемся…", style = MaterialTheme.typography.bodySmall)
            }
        }
        item { GiftsRow(gifts) }
        item { Text("Мои посты", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp, start = 4.dp)) }
        if (posts.isEmpty()) item { Empty("Ты ещё ничего не публиковал — нажми «+» в Ленте") }
        items(posts, key = { "my" + it.id }) { PostCard(it, Modifier.animateItem()) }
    }
}

@Composable
private fun Tile(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, modifier: Modifier, bg: Color, fg: Color, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(24.dp)).background(bg).clickable(onClick = onClick).padding(16.dp)) {
        Icon(icon, null, tint = fg); Spacer(Modifier.height(8.dp)); Text(text, color = fg, fontWeight = FontWeight.SemiBold)
    }
}

// ===================== изменить профиль =====================
@Composable
fun EditProfilePage() {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val toast = toaster()
    var bio by remember { mutableStateOf("") }; var avatar by remember { mutableStateOf<String?>(null) }; var newAv by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { Repo.user(Net.me)?.let { bio = it.bio; avatar = it.avatar } }
    val pick = rememberPhotoPicker { u -> scope.launch { try { newAv = Api.photo(ctx, u, 512, 85) } catch (e: Exception) { toast(e.message ?: "Ошибка") } } }
    Page("Изменить профиль") {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.clickable { pick() }) { Avatar(Net.me, newAv ?: avatar, 120.dp) }
            Text("Нажми, чтобы сменить фото", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(8.dp).clickable { pick() })
            Spacer(Modifier.height(12.dp))
            Input(bio, { bio = it.take(160) }, "О себе", lines = 4)
            Spacer(Modifier.height(16.dp))
            MorphButton({ if (busy) return@MorphButton; busy = true
                scope.launch { try { Api.saveProfile(bio.trim(), newAv); Repo.user(Net.me); toast("Сохранено"); Nav.back() } catch (e: Exception) { toast(e.message ?: "Ошибка"); busy = false } }
            }, Modifier.fillMaxWidth()) { Text(if (busy) "Сохраняем…" else "Сохранить") }
        }
    }
}

// ===================== уведомления =====================
@Composable
fun NotifsPage() {
    val l = remember { mutableStateListOf<Notif>() }; var loading by remember { mutableStateOf(true) }; val cs = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { try { l.addAll(Api.notifications()) } catch (_: Exception) {}; loading = false }
    fun text(n: Notif) = when (n.kind) {
        "like" -> "лайкнул(а) твой пост"; "comment" -> "прокомментировал(а)"; "follow" -> "подписался(-ась) на тебя"; "repost" -> "репостнул(а) твой пост"
        "mention" -> "упомянул(а) тебя"; "gift" -> "сделал(а) тебе подарок"; else -> n.kind
    }
    Page("Уведомления") {
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (loading) item { Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (l.isEmpty()) item { Empty("Уведомлений пока нет") }
            itemsIndexed(l, key = { _, n -> n.id }) { i, n ->
                Row(Modifier.stagger(i, "nt" + n.id).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (n.read) cs.surfaceContainerLow else cs.primaryContainer)
                    .clickable { Nav.go(Route.User(n.actor)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(n.actor, Repo.avatarOf(n.actor), 42.dp); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("@${n.actor} ${text(n)}", fontWeight = FontWeight.SemiBold)
                        if (n.snippet.isNotBlank()) Text(n.snippet, color = cs.onSurfaceVariant, maxLines = 2)
                        Text(Repo.ago(n.at), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ===================== сохранённое =====================
@Composable
fun SavedPage() {
    val l = remember { mutableStateListOf<Post>() }; var loading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { try { l.addAll(Api.savedPosts()); Api.commentCounts(l.map { it.id }).forEach { (k, v) -> FeedStore.cc[k] = v } } catch (_: Exception) {}; loading = false }
    Page("Сохранённое") {
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (loading) item { Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (l.isEmpty()) item { Empty("Ты ещё ничего не сохранил — нажми на закладку у поста") }
            items(l, key = { it.id }) { PostCard(it, Modifier.animateItem()) }
        }
    }
}

// ===================== настройки =====================
@Composable
fun SettingsPage(onLogout: () -> Unit) {
    val ctx = LocalContext.current; val cs = MaterialTheme.colorScheme
    Page("Настройки") {
        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text("Чтобы телефон звонил", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 6.dp)) }
            item {
                SettingRow(1, Icons.Rounded.PhoneInTalk, "Звонок на весь экран", "Разреши показ входящего звонка поверх блокировки") {
                    val i = if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}"))
                    else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                    try { ctx.startActivity(i) } catch (_: Exception) { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))) }
                }
            }
            item {
                SettingRow(2, Icons.Rounded.BatteryChargingFull, "Не усыплять приложение", "Иначе система может отключить звонки в фоне") {
                    val pm = ctx.getSystemService(PowerManager::class.java)
                    val i = if (!pm.isIgnoringBatteryOptimizations(ctx.packageName)) Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                    else Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    try { ctx.startActivity(i) } catch (_: Exception) {}
                }
            }
            item {
                SettingRow(3, Icons.Rounded.Notifications, "Уведомления", "Звук, вибрация, какие уведомления показывать") {
                    ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                MorphButton({ SkyService.stop(ctx); Net.logout(); FeedStore.reset(); FeedStore.saved.clear(); ChatsStore.clear(); MemeStore.loaded = false; VideoStore.loaded = false; Nav.stack.clear(); onLogout() },
                    Modifier.fillMaxWidth(), container = cs.errorContainer, content = cs.onErrorContainer) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null); Spacer(Modifier.width(8.dp)); Text("Выйти из аккаунта")
                }
            }
        }
    }
}

@Suppress("unused") private val giftIcon = Icons.Rounded.CardGiftcard
@Suppress("unused") private val walletIcon = Icons.Rounded.AccountBalanceWallet
