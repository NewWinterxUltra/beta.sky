package sky.friends.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ModeComment
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import sky.friends.app.data.PollUi
import sky.friends.app.data.PostUi
import sky.friends.app.data.timeAgo

@Composable
fun PostCard(
    ui: PostUi,
    me: String?,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onRepost: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onAuthor: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    poll: PollUi? = null,
    onVote: (Int) -> Unit = {},
    views: Long? = null,
    onReport: (() -> Unit)? = null,
    onBlock: (() -> Unit)? = null,
    onBoost: (() -> Unit)? = null,
) {
    val p = ui.post
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
    ) {
        Column(
            Modifier
                .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
                .padding(16.dp)
        ) {
            if (!p.repostFrom.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 10.dp).clickable { onAuthor(p.repostFrom.orEmpty()) },
                ) {
                    Icon(Icons.Filled.Repeat, null, Modifier.size(16.dp), tint = cs.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "репост от @${p.repostFrom}",
                        style = MaterialTheme.typography.labelMedium, color = cs.primary,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(
                    p.author, p.authorAvatar, 44.dp,
                    Modifier.clickable { onAuthor(p.author) },
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).clickable { onAuthor(p.author) }) {
                    Text(
                        "@${p.author}", style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(timeAgo(p.createdAt), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Ещё") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Поделиться") },
                            leadingIcon = { Icon(Icons.Filled.Share, null) },
                            onClick = { menu = false; onShare() },
                        )
                        if (me != null && me == p.author) {
                            if (onBoost != null) {
                                DropdownMenuItem(
                                    text = { Text("Поднять на 24 ч (SkyToken)") },
                                    leadingIcon = { Icon(Icons.Filled.Whatshot, null) },
                                    onClick = { menu = false; onBoost() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Удалить") },
                                leadingIcon = { Icon(Icons.Filled.Delete, null) },
                                onClick = { menu = false; onDelete() },
                            )
                        }
                        if (me != null && me != p.author) {
                            if (onReport != null) {
                                DropdownMenuItem(
                                    text = { Text("Пожаловаться") },
                                    leadingIcon = { Icon(Icons.Filled.Flag, null) },
                                    onClick = { menu = false; onReport() },
                                )
                            }
                            if (onBlock != null) {
                                DropdownMenuItem(
                                    text = { Text("Заблокировать @${p.author}") },
                                    leadingIcon = { Icon(Icons.Filled.Block, null) },
                                    onClick = { menu = false; onBlock() },
                                )
                            }
                        }
                    }
                }
            }

            val text = p.content.orEmpty()
            if (text.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(richText(text, cs.primary), style = MaterialTheme.typography.bodyLarge)
            }
            if (!p.image.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                PostImage(p.image)
            }
            if (poll != null) {
                Spacer(Modifier.height(12.dp))
                PollView(poll, onVote)
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                LikePill(ui.liked, ui.likes, onLike)
                ExpressivePill(Icons.Outlined.ModeComment, ui.comments.compact(), onComment, contentDescription = "Комментарии")
                ExpressivePill(
                    Icons.Filled.Repeat, ui.reposts.compact(), onRepost,
                    active = ui.reposted, contentDescription = "Репост",
                )
                Spacer(Modifier.weight(1f))
                if (views != null && views > 0) {
                    Icon(Icons.Outlined.Visibility, null, Modifier.size(16.dp), tint = cs.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(views.toInt().compact(), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
                ExpressivePill(
                    if (ui.saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null, onSave,
                    active = ui.saved, contentDescription = "Сохранить",
                )
            }
        }
    }
}

/** Лайк с пружинным «прыжком» сердечка из MotionScheme.expressive(). */
@Composable
fun LikePill(liked: Boolean, count: Int, onClick: () -> Unit) {
    val motion = MaterialTheme.motionScheme
    val scale = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(liked) }
    LaunchedEffect(liked) {
        if (liked && !previous) {
            scale.animateTo(1.45f, motion.fastSpatialSpec())
            scale.animateTo(1f, motion.defaultSpatialSpec())
        }
        previous = liked
    }
    ExpressivePill(
        icon = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
        label = count.compact(),
        onClick = onClick,
        active = liked,
        iconScale = scale.value,
        contentDescription = "Нравится",
    )
}
