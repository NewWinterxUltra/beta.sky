package sky.friends.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.screens.AuthScreen
import sky.friends.app.ui.screens.ChatScreen
import sky.friends.app.ui.screens.ChatsScreen
import sky.friends.app.ui.screens.ComposeSheet
import sky.friends.app.ui.screens.FeedScreen
import sky.friends.app.ui.screens.NotificationsScreen
import sky.friends.app.ui.screens.PostScreen
import sky.friends.app.ui.screens.JoinGroupDialog
import sky.friends.app.ui.screens.AdminScreen
import sky.friends.app.ui.screens.ShopScreen
import sky.friends.app.ui.screens.WalletScreen
import sky.friends.app.ui.screens.SavedScreen
import sky.friends.app.ui.screens.VideoPlayerScreen
import sky.friends.app.ui.screens.SpaceChatScreen
import sky.friends.app.ui.screens.MemesScreen
import sky.friends.app.ui.screens.MomentsScreen
import sky.friends.app.ui.screens.ProfileScreen

@Composable
fun SkyRoot(app: AppViewModel) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = app.state,
        contentKey = { it::class },
        transitionSpec = {
            (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.92f)) togetherWith
                fadeOut(motion.fastEffectsSpec())
        },
        label = "root",
    ) { state ->
        when (state) {
            AppState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ContainedLoadingIndicator()
            }
            AppState.SignedOut -> AuthScreen(onSignedIn = app::signedIn, onGuest = app::continueAsGuest)
            else -> MainScreen(app)
        }
    }
}

@Composable
private fun MainScreen(app: AppViewModel) {
    val snackbar = remember { SnackbarHostState() }
    val motion = MaterialTheme.motionScheme
    var compose by rememberSaveable { mutableStateOf<Boolean?>(null) } // null — закрыт, true — сразу с фото

    LaunchedEffect(Unit) { Sky.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(app.state) {
        while (true) {
            app.refreshBadges(); delay(20_000)
        }
    }

    val top = app.stack.lastOrNull()
    BackHandler(enabled = top != null) { app.pop() }
    BackHandler(enabled = top == null && app.tab != Tab.Feed) { app.tab = Tab.Feed }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = app.stack.size to top,
            transitionSpec = {
                val forward = targetState.first > initialState.first
                if (forward) {
                    (slideInHorizontally(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec())) togetherWith
                        (slideOutHorizontally(motion.defaultSpatialSpec()) { -it / 4 } + fadeOut(motion.fastEffectsSpec()))
                } else {
                    (slideInHorizontally(motion.defaultSpatialSpec()) { -it / 4 } + fadeIn(motion.defaultEffectsSpec())) togetherWith
                        (slideOutHorizontally(motion.defaultSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()))
                }
            },
            label = "stack",
        ) { (_, route) ->
            when (route) {
                null -> Tabs(app, onCompose = { withPhoto -> compose = withPhoto })
                is Route.PostDetail -> PostScreen(app, route.id, onBack = { app.pop() })
                is Route.Chat -> ChatScreen(app, route.peer, onBack = { app.pop() })
                is Route.UserProfile -> ProfileScreen(app, route.username, onBack = { app.pop() })
                is Route.SpaceChat -> SpaceChatScreen(app, route.space, onBack = { app.pop() })
                is Route.VideoPlayer -> VideoPlayerScreen(app, route.id, onBack = { app.pop() })
                Route.Notifications -> NotificationsScreen(app, onBack = { app.pop() })
                Route.Saved -> SavedScreen(app, onBack = { app.pop() })
                Route.Wallet -> WalletScreen(app, onBack = { app.pop() })
                Route.Shop -> ShopScreen(app, onBack = { app.pop() })
                Route.Admin -> AdminScreen(app, onBack = { app.pop() })
            }
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp),
        )
    }

    compose?.let { withPhoto ->
        ComposeSheet(app, startWithPhoto = withPhoto, onDismiss = { compose = null })
    }

    if (app.mustChangePassword) ChangePasswordDialog(app)

    val join = app.pendingJoin
    if (join != null) {
        if (app.isGuest) {
            LaunchedEffect(join) { Sky.toast("Войди, чтобы вступить в группу"); app.pendingJoin = null }
        } else {
            JoinGroupDialog(app, join)
        }
    }
}

@Composable
private fun Tabs(app: AppViewModel, onCompose: (Boolean) -> Unit) {
    val holder = rememberSaveableStateHolder()
    val motion = MaterialTheme.motionScheme
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = fabExpanded) { fabExpanded = false }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ShortNavigationBar {
                Tab.entries.forEach { t ->
                    val badge = when (t) {
                        Tab.Chats -> app.unreadMessages
                        else -> 0
                    }
                    val selected = app.tab == t
                    ShortNavigationBarItem(
                        selected = selected,
                        onClick = { app.tab = t; fabExpanded = false },
                        icon = {
                            BadgedBox(badge = { if (badge > 0) Badge { Text(if (badge > 99) "99+" else "$badge") } }) {
                                Icon(if (selected) t.selectedIcon else t.icon, contentDescription = t.label)
                            }
                        },
                        label = { Text(t.label) },
                    )
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = app.tab == Tab.Feed && !app.isGuest,
                enter = scaleIn(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                FloatingActionButtonMenu(
                    expanded = fabExpanded,
                    button = {
                        ToggleFloatingActionButton(
                            checked = fabExpanded,
                            onCheckedChange = { fabExpanded = it },
                        ) {
                            Icon(
                                if (fabExpanded) Icons.Filled.Close else Icons.Filled.Edit,
                                contentDescription = "Создать",
                            )
                        }
                    },
                ) {
                    FloatingActionButtonMenuItem(
                        onClick = { fabExpanded = false; onCompose(false) },
                        icon = { Icon(Icons.Filled.Edit, null) },
                        text = { Text("Пост") },
                    )
                    FloatingActionButtonMenuItem(
                        onClick = { fabExpanded = false; onCompose(true) },
                        icon = { Icon(Icons.Filled.AddPhotoAlternate, null) },
                        text = { Text("Фото") },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            AnimatedContent(
                targetState = app.tab,
                transitionSpec = {
                    (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.96f)) togetherWith
                        fadeOut(motion.fastEffectsSpec())
                },
                label = "tabs",
            ) { tab ->
                holder.SaveableStateProvider(tab.name) {
                    when (tab) {
                        Tab.Feed -> FeedScreen(app)
                        Tab.Moments -> MomentsScreen(app)
                        Tab.Memes -> MemesScreen(app)
                        Tab.Chats -> if (app.isGuest) GuestGate(app, "Чаты") else ChatsScreen(app)
                        Tab.Profile -> if (app.isGuest) GuestGate(app, "Профиль") else ProfileScreen(app, null, onBack = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestGate(app: AppViewModel, title: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        EmptyState(
            icon = Icons.AutoMirrored.Filled.Login,
            title = "$title — для участников",
            text = "Гостевой режим — только просмотр ленты. Войди или создай аккаунт, чтобы писать, общаться и получать уведомления.",
            actionLabel = "Войти или зарегистрироваться",
            onAction = app::toLogin,
        )
    }
}

@Composable
private fun ChangePasswordDialog(app: AppViewModel) {
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { },
        title = { Text("Задай новый пароль") },
        text = {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; error = null },
                label = { Text("Новый пароль (от 8 символов)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                isError = error != null,
                supportingText = { error?.let { Text(it) } },
                singleLine = true,
            )
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        runCatching { Sky.auth.changePassword(password) }
                            .onSuccess { app.passwordChanged(); Sky.toast("Пароль обновлён") }
                            .onFailure { error = it.message ?: "Не удалось сохранить пароль" }
                        busy = false
                    }
                },
            ) { Text("Сохранить") }
        },
    )
}
