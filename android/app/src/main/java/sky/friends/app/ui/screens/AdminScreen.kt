package sky.friends.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.AdminOverview
import sky.friends.app.data.AdminUser
import sky.friends.app.data.Report
import sky.friends.app.data.parseInstant
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.Route
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.ConfirmDialog
import sky.friends.app.ui.components.ConnectedToggleGroup
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.segmentShape
import java.time.Duration
import java.time.Instant

private val reportReasons = mapOf("spam" to "Спам", "abuse" to "Оскорбления", "nsfw" to "Неприемлемое", "other" to "Другое")

private data class Pending(val title: String, val text: String, val confirm: String, val action: suspend () -> Unit, val ok: String)

@Composable
fun AdminScreen(app: AppViewModel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var overview by remember { mutableStateOf<AdminOverview?>(null) }
    var reports by remember { mutableStateOf<List<Report>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pending?>(null) }
    val cs = MaterialTheme.colorScheme

    suspend fun reload() {
        loading = overview == null
        runCatching { Sky.admin.overview() }.onSuccess { overview = it }.onFailure { Sky.toast(it.message ?: "Сводка не загрузилась") }
        reports = runCatching { Sky.admin.reports() }.getOrDefault(reports)
        loading = false
    }
    LaunchedEffect(Unit) { reload() }

    fun run(p: Pending) {
        scope.launch {
            busy = true
            runCatching { p.action() }
                .onSuccess { Sky.toast(p.ok); reload() }
                .onFailure { Sky.toast(it.message ?: "Не удалось") }
            busy = false
        }
    }

    if (!app.isAdmin) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(Icons.Filled.Shield, "Нет доступа", "Админ-панель доступна только администраторам.", actionLabel = "Назад", onAction = onBack)
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Админ-панель")
                        Text("Сводка Friends.Sky и инструменты модерации", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } },
                actions = { IconButton(onClick = { scope.launch { reload() } }) { Icon(Icons.Filled.Refresh, "Обновить") } },
            )
        },
    ) { padding ->
        if (loading) { CenterLoading(Modifier.padding(padding)); return@Scaffold }
        val o = overview
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "counts") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CountCard("аккаунтов", o?.counts?.users, Modifier.weight(1f))
                    CountCard("публикаций", o?.counts?.posts, Modifier.weight(1f))
                    CountCard("видео", o?.counts?.videos, Modifier.weight(1f))
                }
            }
            if (busy) item(key = "busy") { LinearWavyProgressIndicator(Modifier.fillMaxWidth()) }
            item(key = "tabs") {
                ConnectedToggleGroup(
                    options = listOf("Жалобы · ${reports.size}", "Публикации", "Участники"),
                    selected = tab, onSelect = { tab = it },
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            when (tab) {
                0 -> if (reports.isEmpty()) item(key = "r-e") {
                    EmptyState(Icons.Filled.Shield, "Открытых жалоб нет", "Всё спокойно.")
                } else itemsIndexed(reports, key = { _, r -> "r-" + r.id }) { i, r ->
                    Surface(shape = segmentShape(i, reports.size), color = cs.surfaceContainer) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "${reportReasons[r.reason] ?: r.reason} · от @${r.reporter} · ${timeAgo(r.createdAt)}",
                                style = MaterialTheme.typography.labelMedium, color = cs.error,
                            )
                            val p = r.posts
                            Text(
                                if (p != null) "@${p.author}: ${p.content?.takeIf { it.isNotBlank() }?.take(200) ?: "Пост без текста"}" else "Публикация уже удалена",
                                style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (p != null) {
                                    TextButton(onClick = { app.push(Route.PostDetail(p.id)) }) { Text("Открыть") }
                                    FilledTonalButton(onClick = {
                                        pending = Pending("Удалить публикацию?", "Публикация будет удалена из общей ленты.", "Удалить",
                                            { Sky.admin.deletePost(p.id); Sky.admin.resolveReport(r.id) }, "Публикация удалена")
                                    }) { Text("Удалить пост") }
                                }
                                OutlinedButton(onClick = {
                                    run(Pending("", "", "", { Sky.admin.resolveReport(r.id) }, "Жалоба закрыта"))
                                }) { Text("Закрыть") }
                            }
                        }
                    }
                }
                1 -> {
                    val posts = o?.posts.orEmpty()
                    if (posts.isEmpty()) item(key = "p-e") { EmptyState(Icons.Filled.Shield, "Публикаций пока нет", "") }
                    else itemsIndexed(posts, key = { _, p -> "p-" + p.id }) { i, p ->
                        Surface(onClick = { app.push(Route.PostDetail(p.id)) }, shape = segmentShape(i, posts.size), color = cs.surfaceContainer) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("@${p.author} · ${timeAgo(p.createdAt)}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                    Text(p.content?.takeIf { it.isNotBlank() } ?: "Публикация без текста", maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = {
                                    pending = Pending("Удалить публикацию?", "Публикация будет удалена из общей ленты.", "Удалить",
                                        { Sky.admin.deletePost(p.id) }, "Публикация удалена")
                                }) { Icon(Icons.Filled.Delete, "Удалить", tint = cs.error) }
                            }
                        }
                    }
                }
                else -> {
                    val users = o?.users.orEmpty()
                    itemsIndexed(users, key = { _, u -> "u-" + u.username }) { i, u ->
                        UserModerationRow(u, isSelf = u.username.equals(app.me?.username, true), shape = segmentShape(i, users.size),
                            onOpen = { app.openProfile(u.username) },
                            onAsk = { pending = it })
                    }
                }
            }
        }
    }

    pending?.let { p ->
        ConfirmDialog(p.title, p.text, p.confirm, onConfirm = { run(p) }, onDismiss = { pending = null })
    }
}

@Composable
private fun CountCard(label: String, value: Int?, modifier: Modifier = Modifier) {
    Card(modifier, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value?.toString() ?: "—", style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun UserModerationRow(
    u: AdminUser,
    isSelf: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    onOpen: () -> Unit,
    onAsk: (Pending) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val now = Instant.now()
    val banUntil = parseInstant(u.banUntil)
    val banned = banUntil != null && banUntil.isAfter(now)
    val permaban = banned && Duration.between(now, banUntil).toDays() > 50 * 365
    val muted = parseInstant(u.muteUntil)?.isAfter(now) == true
    Surface(onClick = onOpen, shape = shape, color = cs.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("@${u.username} · ${timeAgo(u.createdAt)}", style = MaterialTheme.typography.titleSmall)
            Text(u.bio?.takeIf { it.isNotBlank() } ?: "Без описания", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2)
            val status = listOfNotNull(if (permaban) "пермабан" else if (banned) "бан" else null, if (muted) "мут" else null)
            if (status.isNotEmpty()) Text("Статус: " + status.joinToString(", "), style = MaterialTheme.typography.labelMedium, color = cs.error)
            if (!isSelf) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = {
                        onAsk(Pending(if (banned && !permaban) "Снять бан?" else "Бан на 24 часа?",
                            if (banned && !permaban) "Доступ к аккаунту будет восстановлен." else "Блокировка аккаунта на 24 часа.", "Да",
                            { Sky.admin.moderate(u.username, "ban", !(banned && !permaban), 24) },
                            if (banned && !permaban) "Бан снят" else "Бан выдан на 24 часа"))
                    }, label = { Text(if (banned && !permaban) "Снять бан" else "Бан 24 ч") })
                    AssistChip(onClick = {
                        onAsk(Pending(if (permaban) "Снять пермабан?" else "Пермабан?",
                            if (permaban) "Доступ к аккаунту будет восстановлен." else "Блокировка аккаунта на 100 лет.", "Да",
                            { Sky.admin.moderate(u.username, "ban", !permaban, 876000) },
                            if (permaban) "Пермабан снят" else "Выдан пермабан"))
                    }, label = { Text(if (permaban) "Снять пермач" else "Пермабан") })
                    AssistChip(onClick = {
                        onAsk(Pending(if (muted) "Снять мут?" else "Мут на 24 часа?",
                            if (muted) "Ограничение будет снято." else "Нельзя будет публиковать, комментировать и писать сообщения.", "Да",
                            { Sky.admin.moderate(u.username, "mute", !muted, 24) },
                            if (muted) "Мут снят" else "Мут выдан на 24 часа"))
                    }, label = { Text(if (muted) "Снять мут" else "Мут") })
                    AssistChip(onClick = {
                        onAsk(Pending("Удалить аккаунт @${u.username}?",
                            "Аккаунт будет удалён без возможности восстановления вместе с публикациями, комментариями, видео и сообщениями.",
                            "Удалить навсегда", { Sky.admin.deleteUser(u.username) }, "Аккаунт удалён"))
                    }, label = { Text("Удалить", color = cs.error) })
                }
            }
        }
    }
}
