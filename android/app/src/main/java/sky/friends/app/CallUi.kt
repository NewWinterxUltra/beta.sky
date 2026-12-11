package sky.friends.app

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import sky.friends.app.ui.Avatar
import sky.friends.app.ui.MorphIcon
import sky.friends.app.ui.SkyTheme
import sky.friends.app.ui.rememberImg

private fun ComponentActivity.overLock() {
    setShowWhenLocked(true); setTurnScreenOn(true)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
}

/** Экран входящего звонка: на весь экран, даже на заблокированном телефоне */
class IncomingCallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(); super.onCreate(savedInstanceState); overLock()
        setContent {
            SkyTheme {
                val s by Calls.state.collectAsState()
                LaunchedEffect(s.phase) { if (s.phase != Phase.INCOMING) finish() }
                CallBackdrop(s.peer) {
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(60.dp))
                        Text(if (s.video) "Входящий видеозвонок" else "Входящий звонок", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(30.dp))
                        Pulse { Avatar(s.peer, Repo.avatarOf(s.peer), 148.dp) }
                        Spacer(Modifier.height(26.dp))
                        Text("@${s.peer}", color = Color.White, style = MaterialTheme.typography.headlineLarge)
                        Text("Friends.Sky", color = Color.White.copy(alpha = .6f))
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                MorphIcon({ Calls.decline(); finish() }, size = 84.dp, container = Color(0xFFE5484D), content = Color.White) { Icon(Icons.Rounded.CallEnd, "Отклонить", Modifier.size(36.dp)) }
                                Spacer(Modifier.height(10.dp)); Text("Отклонить", color = Color.White)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val tr = rememberInfiniteTransition(label = "j")
                                val j by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "j")
                                val y = if (j < .25f) -kotlin.math.sin(j / .25f * Math.PI).toFloat() * 14f else 0f
                                MorphIcon({ startActivity(Intent(this@IncomingCallActivity, CallActivity::class.java).setAction(CallActivity.ACTION_ACCEPT)); finish() },
                                    size = 84.dp, container = Color(0xFF2ED573), content = Color.White, modifier = Modifier.graphicsLayer { translationY = y }) {
                                    Icon(if (s.video) Icons.Rounded.Videocam else Icons.Rounded.Call, "Ответить", Modifier.size(36.dp))
                                }
                                Spacer(Modifier.height(10.dp)); Text("Ответить", color = Color.White)
                            }
                        }
                        Spacer(Modifier.height(30.dp))
                    }
                }
            }
        }
    }
}

/** Экран разговора */
class CallActivity : ComponentActivity() {
    companion object {
        const val ACTION_ACCEPT = "sky.accept"
        const val ACTION_START = "sky.start"
        fun call(ctx: android.content.Context, peer: String, video: Boolean) =
            ctx.startActivity(Intent(ctx, CallActivity::class.java).setAction(ACTION_START).putExtra("peer", peer).putExtra("video", video))
    }
    private var pending: (() -> Unit)? = null
    private val perms = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[android.Manifest.permission.RECORD_AUDIO] == false && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            android.widget.Toast.makeText(this, "Без доступа к микрофону собеседник тебя не услышит", android.widget.Toast.LENGTH_LONG).show()
        }
        pending?.invoke(); pending = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(); super.onCreate(savedInstanceState); overLock()
        if (savedInstanceState == null) act(intent)
        setContent { SkyTheme { CallScreen { finish() } } }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); act(intent) }

    private fun act(i: Intent?) {
        when (i?.action) {
            ACTION_ACCEPT -> { Calls.cancelIncomingNotif(); withPerms(Calls.state.value.video) { accept() } }
            ACTION_START -> { val p = i.getStringExtra("peer") ?: return; val v = i.getBooleanExtra("video", false); withPerms(v) { Calls.start(p, v) } }
        }
    }
    private fun withPerms(video: Boolean, then: () -> Unit) {
        val need = mutableListOf(android.Manifest.permission.RECORD_AUDIO)
        if (video) need += android.Manifest.permission.CAMERA
        val missing = need.filter { checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) then() else { pending = then; perms.launch(missing.toTypedArray()) }
    }
    private fun accept() {
        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        Calls.accept()
    }
}

@Composable
private fun CallBackdrop(peer: String, content: @Composable () -> Unit) {
    val img = rememberImg(Repo.avatarOf(peer), 200)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF241A5C), Color(0xFF0E0B22), Color(0xFF05040D))))) {
        if (img != null) androidx.compose.foundation.Image(img, null, Modifier.fillMaxSize().blur(60.dp).graphicsLayer { alpha = .45f },
            contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .25f)))
        content()
    }
}

@Composable
private fun Pulse(content: @Composable () -> Unit) {
    val tr = rememberInfiniteTransition(label = "p")
    val a by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "a")
    Box(contentAlignment = Alignment.Center) {
        for (k in 0..1) {
            val t = (a + k * .5f) % 1f
            Box(Modifier.size(150.dp).graphicsLayer { scaleX = 1f + t * .7f; scaleY = scaleX; alpha = (1f - t) * .45f }.clip(CircleShape).background(Color.White))
        }
        content()
    }
}

@Composable
private fun CallScreen(onClose: () -> Unit) {
    val s by Calls.state.collectAsState()
    // закрываемся, только когда звонок уже был и закончился (пока спрашиваем разрешения, звонок ещё «не начат»)
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(s.phase) {
        if (s.phase != Phase.IDLE) seen = true
        if (s.phase == Phase.IDLE) { if (seen) onClose() else { delay(60_000); if (Calls.state.value.phase == Phase.IDLE) onClose() } }
        if (s.phase == Phase.ENDED) { delay(1300); onClose() }
    }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    CallBackdrop(s.peer) {
        if (s.remoteVideo && s.phase == Phase.ACTIVE) VideoView(Calls.remoteTrack, Modifier.fillMaxSize(), mirror = false)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(40.dp))
            if (!(s.remoteVideo && s.phase == Phase.ACTIVE)) {
                Pulse { Avatar(s.peer, Repo.avatarOf(s.peer), 128.dp) }
                Spacer(Modifier.height(22.dp))
            }
            Text("@${s.peer}", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            val sec = if (s.startedAt > 0) ((now - s.startedAt) / 1000) else 0
            Text(if (s.phase == Phase.ACTIVE) "%02d:%02d".format(sec / 60, sec % 60) else s.status,
                color = Color.White.copy(alpha = .8f), fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(s.video && s.camOn && s.phase != Phase.ENDED, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.End)) {
                Box(Modifier.size(110.dp, 160.dp).clip(RoundedCornerShape(22.dp)).background(Color.Black)) {
                    VideoView(Calls.localVideo, Modifier.fillMaxSize(), mirror = true)
                }
            }
            Spacer(Modifier.height(18.dp))
            // панель кнопок — матовое стекло
            Row(Modifier.clip(RoundedCornerShape(40.dp)).background(Color.White.copy(alpha = .14f)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                val glass = Color.White.copy(alpha = .16f)
                MorphIcon({ Calls.toggleMute() }, size = 60.dp, selected = s.muted, container = if (s.muted) Color.White else glass, content = if (s.muted) Color.Black else Color.White) {
                    Icon(if (s.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, "Микрофон")
                }
                MorphIcon({ Calls.toggleSpeaker() }, size = 60.dp, selected = s.speaker, container = if (s.speaker) Color.White else glass, content = if (s.speaker) Color.Black else Color.White) {
                    Icon(Icons.Rounded.VolumeUp, "Динамик")
                }
                if (s.video) {
                    MorphIcon({ Calls.toggleCam() }, size = 60.dp, selected = !s.camOn, container = if (!s.camOn) Color.White else glass, content = if (!s.camOn) Color.Black else Color.White) {
                        Icon(if (s.camOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, "Камера")
                    }
                    MorphIcon({ Calls.switchCam() }, size = 60.dp, container = glass, content = Color.White) { Icon(Icons.Rounded.Cameraswitch, "Сменить камеру") }
                }
                MorphIcon({ Calls.hangup() }, size = 72.dp, container = Color(0xFFE5484D), content = Color.White) { Icon(Icons.Rounded.CallEnd, "Завершить", Modifier.size(32.dp)) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VideoView(track: VideoTrack?, modifier: Modifier, mirror: Boolean) {
    if (track == null) return
    val holder = remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    AndroidView(factory = { c ->
        SurfaceViewRenderer(c).apply {
            init(Calls.egl.eglBaseContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setMirror(mirror); setEnableHardwareScaler(true)
            track.addSink(this); holder.value = this
        }
    }, modifier = modifier, onRelease = { v -> try { track.removeSink(v) } catch (_: Exception) {}; v.release() })
}
