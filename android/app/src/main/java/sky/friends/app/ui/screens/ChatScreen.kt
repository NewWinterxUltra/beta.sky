package sky.friends.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiPeople
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.ChatMessage
import sky.friends.app.data.ImageLoader
import sky.friends.app.data.Profile
import sky.friends.app.data.clockTime
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.components.Avatar
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.PostImage
import sky.friends.app.ui.components.richText

class ChatViewModel(val peer: String) : ViewModel() {
    var messages by mutableStateOf<List<ChatMessage>>(emptyList())
        private set
    var profile by mutableStateOf<Profile?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var sending by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch { profile = runCatching { Sky.api.profile(peer) }.getOrNull() }
    }

    /** Опрос каждые 4 секунды, как в веб-версии. */
    suspend fun poll() {
        runCatching { Sky.api.messages(peer) }.onSuccess { list ->
            val hadUnread = list.any { it.sender == peer && it.readAt == null }
            messages = list
            if (hadUnread) runCatching { Sky.api.markRead(peer) }
        }
        loading = false
    }

    fun send(text: String, image: String? = null, onSent: () -> Unit = {}) {
        if (text.isBlank() && image == null) return
        viewModelScope.launch {
            sending = true
            runCatching { Sky.api.sendMessage(peer, text.trim(), image) }
                .onSuccess { m -> messages = messages + m; onSent() }
                .onFailure { Sky.toast("Сообщение не отправлено") }
            sending = false
        }
    }
}

@Composable
fun ChatScreen(app: AppViewModel, peer: String, onBack: () -> Unit) {
    val vm: ChatViewModel = viewModel(key = "chat-$peer") { ChatViewModel(peer) }
    val me = app.me?.username
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(peer) {
        while (true) {
            vm.poll(); delay(4_000)
        }
    }
    LaunchedEffect(vm.messages.size) {
        if (vm.messages.isNotEmpty()) listState.animateScrollToItem(0)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val data = ImageLoader.toDataUrl(context, uri, maxSide = 760, quality = 70)
            if (data != null) vm.send("", data) else Sky.toast("Не удалось открыть фото")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { app.openProfile(peer) },
                    ) {
                        Avatar(peer, vm.profile?.avatar, 40.dp, shape = MaterialShapes.Cookie9Sided.toShape())
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("@$peer", style = MaterialTheme.typography.titleMedium)
                            vm.profile?.bio?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    it, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            ChatInput(
                sending = vm.sending,
                onPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onSend = { text, clear -> vm.send(text, onSent = clear) },
            )
        },
    ) { padding ->
        when {
            vm.loading && vm.messages.isEmpty() -> CenterLoading(Modifier.padding(padding))
            vm.messages.isEmpty() -> EmptyState(
                Icons.Filled.EmojiPeople, "Начни переписку", "Напиши @$peer первым — сообщение придёт сразу.",
                Modifier.padding(padding),
            )
            else -> LazyColumn(
                state = listState,
                reverseLayout = true,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(vm.messages.asReversed(), key = { it.id }) { m ->
                    Bubble(m, mine = m.sender == me, modifier = Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMessage, mine: Boolean, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shape = if (mine) RoundedCornerShape(24.dp, 24.dp, 6.dp, 24.dp) else RoundedCornerShape(24.dp, 24.dp, 24.dp, 6.dp)
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (mine) cs.primary else cs.surfaceContainerHigh,
            contentColor = if (mine) cs.onPrimary else cs.onSurface,
            shape = shape,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!m.forwardedFrom.isNullOrBlank()) {
                    Text("Переслано от @${m.forwardedFrom}", style = MaterialTheme.typography.labelSmall)
                }
                if (!m.image.isNullOrBlank()) {
                    PostImage(m.image, Modifier.padding(bottom = 6.dp), shape = MaterialTheme.shapes.medium)
                }
                val text = m.text.orEmpty()
                if (text.isNotBlank()) {
                    Text(
                        richText(text, if (mine) cs.inversePrimary else cs.primary),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Row(
                    Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        clockTime(m.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.graphicsLayer { alpha = 0.75f },
                    )
                    if (mine) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            if (m.readAt != null) Icons.Filled.DoneAll else Icons.Filled.Done,
                            if (m.readAt != null) "Прочитано" else "Отправлено",
                            Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatInput(
    sending: Boolean,
    onPhoto: () -> Unit,
    onSend: (String, () -> Unit) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val enabled = text.isNotBlank() && !sending
    val rotation by animateFloatAsState(if (enabled) 0f else -40f, motion.defaultSpatialSpec(), label = "send")

    Surface(color = cs.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPhoto) { Icon(Icons.Filled.AddPhotoAlternate, "Фото", tint = cs.primary) }
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Сообщение") },
                modifier = Modifier.weight(1f),
                shape = CircleShape,
                maxLines = 5,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = cs.surfaceContainerHighest,
                    unfocusedContainerColor = cs.surfaceContainerHighest,
                ),
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { onSend(text) { text = "" } },
                enabled = enabled,
                shape = MaterialShapes.Cookie9Sided.toShape(),
                modifier = Modifier.size(52.dp),
            ) {
                if (sending) LoadingIndicator(Modifier.size(28.dp))
                else Icon(
                    Icons.AutoMirrored.Filled.Send, "Отправить",
                    Modifier.graphicsLayer { rotationZ = rotation },
                )
            }
        }
    }
}
