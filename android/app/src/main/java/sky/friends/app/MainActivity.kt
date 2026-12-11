package sky.friends.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import sky.friends.app.ui.ChatScreen
import sky.friends.app.ui.ChatsScreen
import sky.friends.app.ui.FeedScreen
import sky.friends.app.ui.LoginScreen
import sky.friends.app.ui.Motion
import sky.friends.app.ui.ProfileScreen
import sky.friends.app.ui.SkyTheme

class MainActivity : ComponentActivity() {
    private val perms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { SkyService.start(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handle(intent)
        setContent {
            SkyTheme {
                var logged by remember { mutableStateOf(Net.loggedIn) }
                AnimatedContent(logged, transitionSpec = {
                    (fadeIn(Motion.effects()) + scaleIn(Motion.spatial(), 0.92f)) togetherWith (fadeOut(Motion.effects()) + scaleOut(Motion.spatial(), 1.06f))
                }, label = "auth") { ok ->
                    if (ok) Home(onLogout = { logged = false }) else LoginScreen(onDone = { logged = true; askPermissions() })
                }
            }
        }
        if (Net.loggedIn) askPermissions()
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }
    private fun handle(i: Intent?) { i?.getStringExtra("peer")?.let { SkyApp.openPeer.value = it } }

    override fun onStart() { super.onStart(); SkyApp.foreground = true; SkyService.start(this) }
    override fun onStop() { SkyApp.foreground = false; super.onStop() }

    private fun askPermissions() {
        val need = mutableListOf<String>()
        fun want(p: String) { if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need += p }
        if (Build.VERSION.SDK_INT >= 33) want(Manifest.permission.POST_NOTIFICATIONS)
        want(Manifest.permission.RECORD_AUDIO); want(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 31) want(Manifest.permission.BLUETOOTH_CONNECT)
        if (need.isEmpty()) SkyService.start(this) else perms.launch(need.toTypedArray())
    }
}

private data class Tab(val title: String, val icon: ImageVector)
private val tabs = listOf(Tab("Лента", Icons.Rounded.Home), Tab("Чаты", Icons.Rounded.ChatBubble), Tab("Профиль", Icons.Rounded.Person))

@Composable
private fun Home(onLogout: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { Net.canon(); ready = true }
    val openPeer by SkyApp.openPeer.collectAsState()
    var peer by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openPeer) { openPeer?.let { peer = it; tab = 1; SkyApp.openPeer.value = null } }
    val haze = remember { HazeState() }
    val cs = MaterialTheme.colorScheme
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val botInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val top = topInset + 64.dp
    val bottom = botInset + 96.dp

    BackHandler(peer != null) { peer = null }
    BackHandler(peer == null && tab != 0) { tab = 0 }

    Box(Modifier.fillMaxSize().background(cs.surface)) {
        // содержимое — источник для «матового стекла» панелей
        Box(Modifier.fillMaxSize().haze(haze)) {
            AnimatedContent(tab, transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(Motion.spatial()) { it / 5 * dir } + fadeIn(Motion.effects()) + scaleIn(Motion.spatial(), 0.96f)) togetherWith
                    (slideOutHorizontally(Motion.spatial()) { -it / 5 * dir } + fadeOut(Motion.effects()))
            }, label = "tabs") { t ->
                if (!ready) Box(Modifier.fillMaxSize()) else when (t) {
                    0 -> FeedScreen(top, bottom) { u -> peer = u }
                    1 -> ChatsScreen(top, bottom) { u -> peer = u }
                    else -> ProfileScreen(top, bottom, onLogout)
                }
            }
        }

        // верхняя полупрозрачная панель
        Row(Modifier.fillMaxWidth()
            .hazeChild(haze, HazeStyle(backgroundColor = cs.surface, tints = listOf(HazeTint(cs.surface.copy(alpha = .55f))), blurRadius = 28.dp))
            .statusBarsPadding().height(64.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(tabs[tab].title, transitionSpec = {
                (fadeIn(Motion.effects()) + scaleIn(Motion.fastSpatial(), 0.8f)) togetherWith fadeOut(Motion.effects())
            }, label = "title") { Text(it, style = MaterialTheme.typography.headlineMedium) }
            Spacer(Modifier.weight(1f))
            val online by SkyApp.online.collectAsState()
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (online) Color(0xFF2ED573) else cs.outline))
        }

        // плавающая навигация-«таблетка» из матового стекла
        Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp)
            .shadow(18.dp, RoundedCornerShape(36.dp), ambientColor = cs.primary.copy(alpha = .25f), spotColor = cs.primary.copy(alpha = .25f))
            .clip(RoundedCornerShape(36.dp))
            .hazeChild(haze, HazeStyle(backgroundColor = cs.surface, tints = listOf(HazeTint(cs.surfaceContainer.copy(alpha = .62f))), blurRadius = 30.dp))
            .padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { i, t -> NavItem(t, i == tab) { if (tab == i) peer = null; tab = i } }
        }

        // переписка открывается поверх, выезжая справа на пружине
        AnimatedVisibility(peer != null,
            enter = slideInHorizontally(Motion.spatial()) { it } + fadeIn(Motion.effects()),
            exit = slideOutHorizontally(Motion.spatial()) { it } + fadeOut(Motion.effects())) {
            var shown by remember { mutableStateOf(peer ?: "") }
            peer?.let { shown = it }
            ChatScreen(shown) { peer = null }
        }
    }
}

@Composable
private fun NavItem(t: Tab, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val w by animateDpAsState(if (selected) 124.dp else 60.dp, Motion.spatial(), label = "w")
    val icScale by animateFloatAsState(if (selected) 1.1f else 1f, Motion.fastSpatial(), label = "i")
    Row(Modifier.width(w).height(56.dp).clip(RoundedCornerShape(28.dp))
        .background(if (selected) cs.primary else Color.Transparent)
        .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(t.icon, t.title, tint = if (selected) cs.onPrimary else cs.onSurfaceVariant, modifier = Modifier.graphicsLayer { scaleX = icScale; scaleY = icScale })
        AnimatedVisibility(selected, enter = fadeIn(Motion.effects()) + scaleIn(Motion.fastSpatial(), 0.6f), exit = fadeOut(Motion.effects()) + scaleOut(Motion.fastSpatial(), 0.6f)) {
            Row { Spacer(Modifier.width(8.dp)); Text(t.title, color = cs.onPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}
