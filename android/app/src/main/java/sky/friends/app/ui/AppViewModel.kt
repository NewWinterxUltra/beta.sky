package sky.friends.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.Profile
import sky.friends.app.data.Space
import sky.friends.app.data.StartupState

sealed interface AppState {
    data object Loading : AppState
    data object SignedOut : AppState
    data object Guest : AppState
    data class SignedIn(val profile: Profile) : AppState
}

/** Экраны поверх вкладок. */
sealed interface Route {
    data class PostDetail(val id: String) : Route
    data class Chat(val peer: String) : Route
    data class UserProfile(val username: String) : Route
    data class SpaceChat(val space: Space) : Route
    data class VideoPlayer(val id: String) : Route
    data object Notifications : Route
    data object Saved : Route
    data object Wallet : Route
    data object Shop : Route
    data object Admin : Route
}

enum class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    Feed("Лента", Icons.Outlined.Home, Icons.Filled.Home),
    Moments("Моменты", Icons.Outlined.PlayCircle, Icons.Filled.PlayCircle),
    Memes("Мемы", Icons.Outlined.EmojiEmotions, Icons.Filled.EmojiEmotions),
    Chats("Чаты", Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble),
    Profile("Профиль", Icons.Outlined.Person, Icons.Filled.Person),
}

class AppViewModel : ViewModel() {

    var state by mutableStateOf<AppState>(AppState.Loading)
        private set
    var tab by mutableStateOf(Tab.Feed)
    val stack = mutableStateListOf<Route>()

    var unreadMessages by mutableIntStateOf(0)
        private set
    var unreadNotifications by mutableIntStateOf(0)
        private set

    var themeMode by mutableStateOf(Sky.store.themeMode)
        private set
    var dynamicColor by mutableStateOf(Sky.store.dynamicColor)
        private set
    var mustChangePassword by mutableStateOf(false)
        private set

    /** Токен приглашения в группу из ссылки …#join=<токен>. */
    var pendingJoin by mutableStateOf<String?>(null)

    val isGuest: Boolean get() = state is AppState.Guest
    val isAdmin: Boolean get() = state is AppState.SignedIn && Sky.admin.isAdmin
    val me: Profile? get() = (state as? AppState.SignedIn)?.profile

    init {
        viewModelScope.launch {
            state = when (val s = Sky.auth.restore()) {
                StartupState.Guest -> AppState.Guest
                StartupState.SignedOut -> AppState.SignedOut
                is StartupState.SignedIn -> AppState.SignedIn(s.profile)
            }
            mustChangePassword = Sky.store.mustChangePassword
        }
    }

    fun signedIn(profile: Profile) {
        stack.clear()
        tab = Tab.Feed
        state = AppState.SignedIn(profile)
        mustChangePassword = Sky.store.mustChangePassword
    }

    fun continueAsGuest() {
        Sky.auth.continueAsGuest()
        stack.clear()
        tab = Tab.Feed
        state = AppState.Guest
    }

    /** Из гостевого режима — на экран входа. */
    fun toLogin() {
        Sky.store.clearAccount()
        stack.clear()
        state = AppState.SignedOut
    }

    fun logout() {
        viewModelScope.launch {
            Sky.auth.logout()
            stack.clear()
            unreadMessages = 0
            unreadNotifications = 0
            state = AppState.SignedOut
        }
    }

    fun profileUpdated(profile: Profile) {
        if (state is AppState.SignedIn) state = AppState.SignedIn(profile)
    }

    fun passwordChanged() {
        mustChangePassword = false
    }

    fun push(route: Route) {
        if (stack.lastOrNull() != route) stack.add(route)
    }

    fun pop(): Boolean {
        if (stack.isEmpty()) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun openProfile(username: String) {
        if (username.isBlank()) return
        if (username == me?.username) {
            stack.clear(); tab = Tab.Profile
        } else {
            push(Route.UserProfile(username))
        }
    }

    suspend fun refreshBadges() {
        if (state !is AppState.SignedIn) return
        runCatching { unreadMessages = Sky.api.unreadMessages() }
        runCatching { unreadNotifications = Sky.api.unreadNotifications() }
    }

    fun clearNotificationBadge() {
        unreadNotifications = 0
    }

    fun setTheme(mode: String) {
        themeMode = mode
        Sky.store.themeMode = mode
    }

    fun setDynamic(enabled: Boolean) {
        dynamicColor = enabled
        Sky.store.dynamicColor = enabled
    }
}
