package sky.friends.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.ImageLoader
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.PostImage

private const val MAX_POST = 3000

@Composable
fun ComposeSheet(app: AppViewModel, startWithPhoto: Boolean, onDismiss: () -> Unit) {
    val feed: FeedViewModel = viewModel()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val me = app.me

    var text by rememberSaveable { mutableStateOf("") }
    var image by remember { mutableStateOf<String?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var publishing by remember { mutableStateOf(false) }
    var pollOn by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    val pollValid = !pollOn || (question.isNotBlank() && options.count { it.isNotBlank() } >= 2)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            preparing = true
            image = ImageLoader.toDataUrl(context, uri, maxSide = 1100, quality = 75)
            if (image == null) Sky.toast("Не удалось открыть фото")
            preparing = false
        }
    }
    val pickPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(Unit) { if (startWithPhoto) pickPhoto() }

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    fun publish() {
        scope.launch {
            publishing = true
            runCatching {
                val post = Sky.api.createPost(text.trim().ifEmpty { if (pollOn) "\uD83D\uDCCA " + question.trim() else "" }, image)
                var poll: sky.friends.app.data.PollUi? = null
                if (pollOn) {
                    runCatching {
                        Sky.content.createPoll(post.id, question.trim(), options.map { it.trim() }.filter { it.isNotEmpty() }.take(6))
                        poll = Sky.content.pollsForPosts(listOf(post.id))[post.id]
                    }.onFailure { Sky.toast("Пост опубликован, но опрос не создался") }
                }
                post to poll
            }
                .onSuccess { (post, poll) ->
                    feed.published(post, poll)
                    Sky.toast("Опубликовано")
                    close()
                }
                .onFailure { Sky.toast("Не удалось опубликовать. Проверь соединение или ограничения аккаунта.") }
            publishing = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 16.dp).imePadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Новая публикация", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Button(
                    onClick = ::publish,
                    enabled = !publishing && !preparing && pollValid &&
                        (text.isNotBlank() || image != null || pollOn) && text.length <= MAX_POST,
                ) { Text("Опубликовать") }
            }

            AnimatedVisibility(publishing || preparing) {
                LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 12.dp))
            }

            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.Top) {
                Avatar(me?.username ?: "?", me?.avatar, 44.dp, shape = MaterialShapes.Cookie9Sided.toShape())
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Что нового? Используй @ник и #теги") },
                    modifier = Modifier.weight(1f).heightIn(min = 140.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
            }

            image?.let { src ->
                Box(Modifier.padding(vertical = 8.dp)) {
                    PostImage(src)
                    FilledTonalIconButton(
                        onClick = { image = null },
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    ) { Icon(Icons.Filled.Close, "Убрать фото") }
                }
            }

            AnimatedVisibility(pollOn) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = question, onValueChange = { question = it.take(200) },
                        label = { Text("Вопрос опроса") }, singleLine = true,
                        shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
                    )
                    options.forEachIndexed { i, value ->
                        OutlinedTextField(
                            value = value, onValueChange = { options[i] = it.take(80) },
                            label = { Text("Вариант ${i + 1}" + if (i > 1) " (необязательно)" else "") }, singleLine = true,
                            shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (options.size < 6) {
                        TextButton(onClick = { options.add("") }) { Text("+ Добавить вариант") }
                    }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = pickPhoto) { Icon(Icons.Filled.AddPhotoAlternate, "Добавить фото", tint = cs.primary) }
                IconToggleButton(checked = pollOn, onCheckedChange = { pollOn = it }) {
                    Icon(Icons.Filled.Poll, "Опрос", tint = if (pollOn) cs.tertiary else cs.primary)
                }
                Spacer(Modifier.weight(1f))
                val remaining = MAX_POST - text.length
                CircularWavyProgressIndicator(
                    progress = { (text.length / MAX_POST.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.size(28.dp),
                    color = if (remaining < 0) cs.error else cs.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "$remaining", style = MaterialTheme.typography.labelLarge,
                    color = if (remaining < 0) cs.error else cs.onSurfaceVariant,
                )
            }
        }
    }
}
