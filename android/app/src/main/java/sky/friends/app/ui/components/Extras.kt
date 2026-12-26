package sky.friends.app.ui.components

import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.Comment
import sky.friends.app.data.CommentTarget
import sky.friends.app.data.PollUi
import sky.friends.app.data.timeAgo

/* ---------- Видеоплеер (Media3 ExoPlayer) ---------- */

@OptIn(UnstableApi::class)
@Composable
fun SkyVideoPlayer(
    url: String,
    playing: Boolean,
    modifier: Modifier = Modifier,
    loop: Boolean = true,
    controls: Boolean = false,
    fill: Boolean = true,
    onStarted: () -> Unit = {},
) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            prepare()
        }
    }
    var started by remember(url) { mutableStateOf(false) }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(player, playing) {
        player.playWhenReady = playing
        if (playing && !started) { started = true; onStarted() }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = controls
                resizeMode = if (fill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = { it.player = player },
        modifier = modifier.background(Color.Black),
    )
}

fun formatDuration(seconds: Double): String {
    val s = seconds.toInt().coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/* ---------- Опрос ---------- */

@Composable
fun PollView(poll: PollUi, onVote: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val total = poll.total.coerceAtLeast(1)
    val voted = poll.my != null
    Column(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(cs.surfaceContainerHigh).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("\uD83D\uDCCA " + poll.poll.question, style = MaterialTheme.typography.titleSmall)
        poll.poll.options.forEachIndexed { i, option ->
            val count = poll.poll.counts.getOrElse(i) { 0 }
            val fraction by animateFloatAsState(
                if (voted) count.toFloat() / total else 0f, motion.defaultSpatialSpec(), label = "poll",
            )
            val mine = poll.my == i
            Box(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(CircleShape)
                    .background(cs.surfaceContainerHighest)
                    .clickable { onVote(i) },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().heightIn(min = 44.dp)
                        .background(if (mine) cs.primaryContainer else cs.secondaryContainer.copy(alpha = 0.6f))
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (mine) {
                        Icon(Icons.Filled.CheckCircle, null, Modifier.size(18.dp), tint = cs.primary)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(option, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    if (voted) Text("${(count * 100f / total).toInt()}%", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Text(
            "${poll.total} голос(ов)" + if (!voted) " · нажми, чтобы проголосовать" else "",
            style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant,
        )
    }
}

/* ---------- Жалоба ---------- */

private val reasons = listOf("spam" to "Спам", "abuse" to "Оскорбления", "nsfw" to "Неприемлемый контент", "other" to "Другое")

@Composable
fun ReportDialog(onReport: (String) -> Unit, onDismiss: () -> Unit) {
    var choice by remember { mutableStateOf("spam") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Пожаловаться") },
        text = {
            Column {
                reasons.forEach { (code, label) ->
                    Row(
                        Modifier.fillMaxWidth().selectable(choice == code, role = Role.RadioButton) { choice = code }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = choice == code, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onReport(choice) }) { Text("Отправить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

/* ---------- Подтверждение ---------- */

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { Button(onClick = { onDismiss(); onConfirm() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

/* ---------- Комментарии к видео и мемам (нижний лист) ---------- */

@Composable
fun CommentsSheet(
    target: CommentTarget,
    itemId: String,
    itemOwner: String?,
    me: String?,
    onAuthor: (String) -> Unit,
    onCountChanged: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(itemId) {
        runCatching { Sky.content.comments(target, itemId) }
            .onSuccess { comments = it; onCountChanged(it.size) }
            .onFailure { Sky.toast("Комментарии недоступны") }
        loading = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().imePadding()) {
            Text(
                "Комментарии · ${comments.size}", style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 460.dp)) {
                when {
                    loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                    comments.isEmpty() -> Text(
                        "Пока никто не комментировал.", color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                    else -> LazyColumn(Modifier.fillMaxWidth()) {
                        items(comments, key = { it.id }) { c ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
                                Avatar(
                                    c.author, c.authorAvatar, 36.dp, Modifier.clickable { onAuthor(c.author) },
                                    shape = MaterialShapes.Cookie6Sided.toShape(),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("@${c.author} · ${timeAgo(c.createdAt)}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                    Text(richText(c.text.orEmpty(), cs.primary), style = MaterialTheme.typography.bodyMedium)
                                }
                                if (me != null && (c.author == me || itemOwner == me)) {
                                    IconButton(onClick = {
                                        scope.launch {
                                            runCatching { Sky.content.deleteComment(target, c.id) }
                                                .onSuccess { comments = comments - c; onCountChanged(comments.size) }
                                                .onFailure { Sky.toast("Не удалось удалить") }
                                        }
                                    }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Filled.Delete, "Удалить", Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (me != null) {
                Surface(color = cs.surfaceContainer) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = text, onValueChange = { text = it },
                            placeholder = { Text("Написать комментарий…") },
                            modifier = Modifier.weight(1f), shape = CircleShape, maxLines = 4,
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                focusedContainerColor = cs.surfaceContainerHighest, unfocusedContainerColor = cs.surfaceContainerHighest,
                            ),
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledIconButton(
                            onClick = {
                                val t = text.trim()
                                scope.launch {
                                    sending = true
                                    runCatching { Sky.content.addComment(target, itemId, t) }
                                        .onSuccess { comments = comments + it; text = ""; onCountChanged(comments.size) }
                                        .onFailure { Sky.toast("Не отправлено") }
                                    sending = false
                                }
                            },
                            enabled = text.isNotBlank() && !sending,
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            modifier = Modifier.size(52.dp),
                        ) {
                            if (sending) LoadingIndicator(Modifier.size(28.dp)) else Icon(Icons.AutoMirrored.Filled.Send, "Отправить")
                        }
                    }
                }
            }
        }
    }
}
