package sky.friends.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import sky.friends.app.data.StoryGroup
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.RemoteImage
import sky.friends.app.ui.components.SkyVideoPlayer
import sky.friends.app.ui.components.openSite

@Composable
fun StoryViewer(
    groups: List<StoryGroup>,
    startGroup: Int,
    onAuthor: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var g by remember { mutableIntStateOf(startGroup) }
    var i by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }
    val context = LocalContext.current

    val group = groups.getOrNull(g)
    val story = group?.items?.getOrNull(i)
    if (group == null || story == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    fun next() {
        when {
            i < group.items.lastIndex -> i++
            g < groups.lastIndex -> { g++; i = 0 }
            else -> onDismiss()
        }
    }

    fun prev() {
        when {
            i > 0 -> i--
            g > 0 -> { g--; i = 0 }
        }
    }

    val isVideo = story.kind == "video" && !story.url.isNullOrBlank()
    LaunchedEffect(g, i) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(if (isVideo) 15_000 else 5_000, easing = LinearEasing))
        next()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val hasImage = !isVideo && !story.image.isNullOrBlank()
            if (isVideo) {
                SkyVideoPlayer(url = story.url.orEmpty(), playing = true, loop = false, fill = false, modifier = Modifier.fillMaxSize())
            } else if (hasImage) {
                RemoteImage(story.image, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            } else {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        story.caption?.takeIf { it.isNotBlank() } ?: "История",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White, textAlign = TextAlign.Center,
                    )
                }
            }

            // зоны касания: слева — назад, справа — вперёд
            Row(Modifier.fillMaxSize()) {
                val none = remember { MutableInteractionSource() }
                Box(Modifier.weight(1f).fillMaxHeight().clickable(none, null) { prev() })
                Box(Modifier.weight(2f).fillMaxHeight().clickable(none, null) { next() })
            }

            Column(Modifier.fillMaxWidth().systemBarsPadding().padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    group.items.forEachIndexed { idx, _ ->
                        LinearWavyProgressIndicator(
                            progress = { if (idx < i) 1f else if (idx == i) progress.value else 0f },
                            modifier = Modifier.weight(1f),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f),
                        )
                    }
                }
                Row(
                    Modifier.padding(top = 12.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier.weight(1f).clickable { onAuthor(group.author) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(group.author, group.avatar, 40.dp, shape = MaterialShapes.Cookie9Sided.toShape())
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("@${group.author}", color = Color.White, style = MaterialTheme.typography.titleSmall)
                            Text(timeAgo(story.createdAt), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Закрыть", tint = Color.White) }
                }
            }

            if ((hasImage || isVideo) && !story.caption.isNullOrBlank()) {
                Text(
                    story.caption,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .systemBarsPadding()
                        .padding(24.dp)
                        .background(Color.Black.copy(alpha = 0.45f), MaterialTheme.shapes.large)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}
