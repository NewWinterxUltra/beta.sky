package sky.friends.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class Phase { IDLE, INCOMING, OUTGOING, CONNECTING, ACTIVE, ENDED }

data class CallState(
    val phase: Phase = Phase.IDLE,
    val peer: String = "",
    val video: Boolean = false,
    val status: String = "",
    val startedAt: Long = 0,
    val muted: Boolean = false,
    val speaker: Boolean = false,
    val camOn: Boolean = false,
    val remoteVideo: Boolean = false,
)

/**
 * Звонки один-на-один. Протокол тот же, что у сайта:
 * {k:'offer', sdp, video} → {k:'ans', sdp} → {k:'ice', c} … {k:'end'} / {k:'busy'}.
 */
@SuppressLint("StaticFieldLeak")
object Calls {
    private const val TAG = "calls"
    const val NOTIF_CALL = 7001
    const val NOTIF_MISSED = 7002

    lateinit var ctx: Context
    val state = MutableStateFlow(CallState())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val egl: EglBase by lazy { EglBase.create() }
    private var factory: PeerConnectionFactory? = null
    private var pc: PeerConnection? = null
    private var audioTrack: AudioTrack? = null
    private var videoTrack: VideoTrack? = null
    var remoteTrack: VideoTrack? = null; private set
    val localVideo: VideoTrack? get() = videoTrack
    private var capturer: CameraVideoCapturer? = null
    private var texHelper: SurfaceTextureHelper? = null
    private var audioSrc: org.webrtc.AudioSource? = null
    private var videoSrc: org.webrtc.VideoSource? = null
    private var restartJob: Job? = null

    private var offerSdp: JSONObject? = null
    private var relayOffer = false
    private val inIce = mutableListOf<JSONObject>()
    private val outIce = mutableListOf<JSONObject>()
    private var canSend = false
    private var caller = false
    private var timeout: Job? = null
    private var ringtone: Ringtone? = null
    private var tone: ToneGenerator? = null
    private var toneJob: Job? = null
    private var focus: AudioFocusRequest? = null

    fun init(c: Context) { ctx = c.applicationContext }

    private fun set(f: (CallState) -> CallState) { state.value = f(state.value) }

    // ---------- сигналы от собеседника ----------
    fun onSignal(p: JSONObject) = scope.launch {
        val from = p.optString("from"); val k = p.optString("k")
        val s = state.value
        when (k) {
            "offer" -> onOffer(p, from)
            "ans" -> if (s.peer == from && caller) {
                val sd = p.optJSONObject("sdp") ?: return@launch
                try { setRemote(sd); drain(); if (s.phase == Phase.OUTGOING) { stopTones(); set { it.copy(phase = Phase.CONNECTING, status = "Соединяем…") }
                    timeout?.cancel(); timeout = scope.launch { delay(25_000); if (state.value.phase == Phase.CONNECTING) { Net.signal(from, JSONObject().put("k", "end")); finish("Не удалось соединиться") } } } } catch (e: Exception) { Log.w(TAG, "ans", e) }
            }
            "ice" -> if (s.peer == from) {
                val c = p.optJSONObject("c") ?: return@launch
                val conn = pc
                if (conn != null && conn.remoteDescription != null) addIce(c) else inIce.add(c)
            }
            "end" -> if (s.peer == from) {
                if (s.phase == Phase.INCOMING) { missed(from); finish("Звонок отменён", notify = false) }
                else finish(if (s.phase == Phase.OUTGOING) "Звонок отклонён" else "Собеседник завершил звонок", notify = false)
            }
            "busy" -> if (s.peer == from) finish("Абонент занят", notify = false)
            "relay" -> if (s.peer == from && s.phase != Phase.IDLE) finish("Собеседник перешёл на звонок через сервер — он пока работает только на сайте", notify = false)
        }
    }

    private suspend fun onOffer(p: JSONObject, from: String) {
        val s = state.value
        val restart = p.optBoolean("restart")
        if (restart && s.peer == from && pc != null) {
            try { setRemote(p.getJSONObject("sdp")); drain(); val a = createAnswer(); Net.signal(from, JSONObject().put("k", "ans").put("sdp", sdpJson(a))) } catch (e: Exception) { Log.w(TAG, "restart", e) }
            return
        }
        if (s.phase != Phase.IDLE && s.phase != Phase.ENDED) {
            if (s.peer == from && s.phase == Phase.INCOMING) { offerSdp = p.optJSONObject("sdp"); return }
            if (s.peer == from && s.phase == Phase.OUTGOING && caller) {
                // оба позвонили одновременно: уступает тот, чей ник «меньше» — как на сайте
                if (Net.me < from) return
                releaseMedia(); caller = false
                offerSdp = p.optJSONObject("sdp"); relayOffer = p.optBoolean("relay")
                set { it.copy(phase = Phase.INCOMING, video = p.optBoolean("video")) }
                accept(); return
            }
            Net.signal(from, JSONObject().put("k", "busy")); return
        }
        offerSdp = p.optJSONObject("sdp"); relayOffer = p.optBoolean("relay") || offerSdp == null
        inIce.clear(); outIce.clear(); canSend = false; caller = false; restarts = 0
        state.value = CallState(phase = Phase.INCOMING, peer = from, video = p.optBoolean("video"), status = if (p.optBoolean("video")) "Видеозвонок" else "Аудиозвонок")
        ring()
        showIncoming(from, p.optBoolean("video"))
        timeout?.cancel(); timeout = scope.launch { delay(45_000); if (state.value.phase == Phase.INCOMING && state.value.peer == from) { missed(from); finish("Пропущенный звонок", notify = false) } }
    }

    // ---------- действия пользователя ----------
    fun accept() = scope.launch {
        val s = state.value; if (s.phase != Phase.INCOMING) return@launch
        stopRinging(); cancelIncomingNotif(); timeout?.cancel()
        if (relayOffer) { Net.signal(s.peer, JSONObject().put("k", "end")); finish("Этот звонок идёт через сервер — пока его можно принять только на сайте", notify = false); return@launch }
        set { it.copy(phase = Phase.CONNECTING, status = "Соединяем…", speaker = it.video, camOn = it.video) }
        SkyService.callStarted(ctx)
        try {
            makePc()
            setRemote(offerSdp!!); drain()
            addLocalTracks(s.video)
            val a = createAnswer()
            Net.signal(s.peer, JSONObject().put("k", "ans").put("sdp", sdpJson(a)))
            flushIce()
            timeout = scope.launch { delay(25_000); if (state.value.phase == Phase.CONNECTING) finish("Не удалось соединиться") }
        } catch (e: Exception) { Log.w(TAG, "accept", e); finish("Не удалось принять звонок") }
    }

    fun decline() = scope.launch {
        val s = state.value; if (s.phase != Phase.INCOMING) return@launch
        Net.signal(s.peer, JSONObject().put("k", "end")); finish("", notify = false)
    }

    fun start(peer: String, video: Boolean) = scope.launch {
        if (state.value.phase != Phase.IDLE && state.value.phase != Phase.ENDED) return@launch
        caller = true; inIce.clear(); outIce.clear(); canSend = false; relayOffer = false; restarts = 0
        state.value = CallState(phase = Phase.OUTGOING, peer = peer, video = video, status = "Вызов…", speaker = video, camOn = video)
        SkyService.callStarted(ctx)
        try {
            makePc(); addLocalTracks(video)
            val c = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", video.toString()))
            }
            val o = sdpCall { obs -> pc!!.createOffer(obs, c) }
            setLocal(o)
            val ok = Net.signal(peer, JSONObject().put("k", "offer").put("sdp", sdpJson(o)).put("video", video))
            flushIce()
            if (!ok) { finish("Нет связи с сервером — попробуй ещё раз"); return@launch }
            set { it.copy(status = "Вызов… ждём ответа") }
            outTone()
            timeout?.cancel(); timeout = scope.launch { delay(45_000); if (state.value.phase == Phase.OUTGOING) { Net.signal(peer, JSONObject().put("k", "end")); finish("Абонент не ответил", notify = false) } }
        } catch (e: Exception) { Log.w(TAG, "start", e); finish("Не удалось позвонить") }
    }

    fun hangup() = scope.launch {
        val s = state.value; if (s.phase == Phase.IDLE || s.phase == Phase.ENDED) return@launch
        Net.signal(s.peer, JSONObject().put("k", "end")); finish("Звонок завершён", notify = false)
    }

    fun toggleMute() { val m = !state.value.muted; audioTrack?.setEnabled(!m); set { it.copy(muted = m) } }
    fun toggleSpeaker() { val sp = !state.value.speaker; route(sp); set { it.copy(speaker = sp) } }
    fun toggleCam() { val on = !state.value.camOn; videoTrack?.setEnabled(on); set { it.copy(camOn = on) } }
    fun switchCam() { try { capturer?.switchCamera(null) } catch (_: Exception) {} }

    private var restarts = 0
    private suspend fun iceRestart() {
        val conn = pc ?: return
        if (!caller) return
        if (restarts++ >= 2) { Net.signal(state.value.peer, JSONObject().put("k", "end")); finish("Связь потеряна"); return }
        try {
            val c = MediaConstraints().apply { mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true")) }
            val o = sdpCall { obs -> conn.createOffer(obs, c) }
            setLocal(o)
            Net.signal(state.value.peer, JSONObject().put("k", "offer").put("restart", true).put("sdp", sdpJson(o)).put("video", state.value.video))
            restartJob = scope.launch { delay(10_000); if (pc?.connectionState() != PeerConnection.PeerConnectionState.CONNECTED) { Net.signal(state.value.peer, JSONObject().put("k", "end")); finish("Связь потеряна") } }
        } catch (e: Exception) { Log.w(TAG, "restart", e) }
    }

    // ---------- WebRTC ----------
    private fun fac(): PeerConnectionFactory {
        factory?.let { return it }
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(ctx).createInitializationOptions())
        val adm = JavaAudioDeviceModule.builder(ctx).setUseHardwareAcousticEchoCanceler(true).setUseHardwareNoiseSuppressor(true).createAudioDeviceModule()
        val f = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
        factory = f; return f
    }

    /** STUN Google + TURN openrelay с теми же временными паролями, что считает сайт */
    private fun iceServers(): List<PeerConnection.IceServer> {
        val l = mutableListOf(PeerConnection.IceServer.builder(listOf("stun:stun.l.google.com:19302", "stun:stun1.l.google.com:19302")).createIceServer())
        try {
            val u = "${System.currentTimeMillis() / 1000 + 86400}:anonmoments"
            val mac = Mac.getInstance("HmacSHA1"); mac.init(SecretKeySpec("openrelayprojectsecret".toByteArray(), "HmacSHA1"))
            val c = Base64.encodeToString(mac.doFinal(u.toByteArray()), Base64.NO_WRAP)
            l.add(PeerConnection.IceServer.builder("turn:staticauth.openrelay.metered.ca:80?transport=udp").setUsername(u).setPassword(c).createIceServer())
            l.add(PeerConnection.IceServer.builder("turns:staticauth.openrelay.metered.ca:443?transport=tcp").setUsername(u).setPassword(c).createIceServer())
        } catch (_: Exception) {}
        return l
    }

    private fun makePc() {
        audio(true)
        val cfg = PeerConnection.RTCConfiguration(iceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            iceCandidatePoolSize = 4
        }
        pc = fac().createPeerConnection(cfg, object : PeerConnection.Observer {
            override fun onIceCandidate(c: IceCandidate) {
                val j = JSONObject().put("candidate", c.sdp).put("sdpMid", c.sdpMid).put("sdpMLineIndex", c.sdpMLineIndex)
                scope.launch { if (canSend) Net.signal(state.value.peer, JSONObject().put("k", "ice").put("c", j)) else outIce.add(j) }
            }
            override fun onConnectionChange(s: PeerConnection.PeerConnectionState) {
                scope.launch {
                    when (s) {
                        PeerConnection.PeerConnectionState.CONNECTED -> {
                            timeout?.cancel(); stopTones(); restartJob?.cancel(); restarts = 0
                            set { it.copy(phase = Phase.ACTIVE, status = "На связи", startedAt = if (it.startedAt > 0) it.startedAt else System.currentTimeMillis()) }
                            SkyService.callStarted(ctx)
                        }
                        PeerConnection.PeerConnectionState.DISCONNECTED -> {
                            set { it.copy(status = "Восстанавливаем…") }
                            restartJob?.cancel(); restartJob = scope.launch { delay(3500); if (pc?.connectionState() != PeerConnection.PeerConnectionState.CONNECTED) iceRestart() }
                        }
                        PeerConnection.PeerConnectionState.FAILED -> if (caller && restartJob?.isActive != true) iceRestart() else {
                            restartJob?.cancel(); restartJob = scope.launch { delay(10_000); if (pc?.connectionState() != PeerConnection.PeerConnectionState.CONNECTED) { Net.signal(state.value.peer, JSONObject().put("k", "end")); finish("Связь потеряна") } }
                        }
                        else -> {}
                    }
                }
            }
            override fun onTrack(t: RtpTransceiver) {
                val tr = t.receiver.track()
                if (tr is VideoTrack) scope.launch { remoteTrack = tr; set { it.copy(remoteVideo = true) } }
            }
            override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {}
            override fun onIceConnectionReceivingChange(p0: Boolean) {}
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
            override fun onAddStream(p0: MediaStream?) {}
            override fun onRemoveStream(p0: MediaStream?) {}
            override fun onDataChannel(p0: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {}
        }) ?: throw Exception("pc")
    }

    private fun addLocalTracks(video: Boolean) {
        val f = fac()
        val src = f.createAudioSource(MediaConstraints()); audioSrc = src
        audioTrack = f.createAudioTrack("a0", src).also { pc!!.addTrack(it, listOf("s0")) }
        if (video) {
            try {
                val en = Camera2Enumerator(ctx)
                val name = en.deviceNames.firstOrNull { en.isFrontFacing(it) } ?: en.deviceNames.firstOrNull() ?: return
                val cap = en.createCapturer(name, null)
                val helper = SurfaceTextureHelper.create("cap", egl.eglBaseContext)
                val vs = f.createVideoSource(false); videoSrc = vs
                cap.initialize(helper, ctx, vs.capturerObserver)
                cap.startCapture(960, 540, 24)
                capturer = cap; texHelper = helper
                videoTrack = f.createVideoTrack("v0", vs).also { pc!!.addTrack(it, listOf("s0")) }
            } catch (e: Exception) { Log.w(TAG, "camera", e); set { it.copy(camOn = false) } }
        }
    }

    private suspend fun sdpCall(block: (SdpObserver) -> Unit): SessionDescription = suspendCancellableCoroutine { cont ->
        block(object : SdpObserver {
            override fun onCreateSuccess(d: SessionDescription) { if (cont.isActive) cont.resume(d) }
            override fun onCreateFailure(e: String?) { if (cont.isActive) cont.resumeWithException(Exception(e)) }
            override fun onSetSuccess() {}
            override fun onSetFailure(e: String?) {}
        })
    }
    private suspend fun setCall(block: (SdpObserver) -> Unit): Unit = suspendCancellableCoroutine { cont ->
        block(object : SdpObserver {
            override fun onCreateSuccess(d: SessionDescription?) {}
            override fun onCreateFailure(e: String?) {}
            override fun onSetSuccess() { if (cont.isActive) cont.resume(Unit) }
            override fun onSetFailure(e: String?) { if (cont.isActive) cont.resumeWithException(Exception(e)) }
        })
    }
    private suspend fun setRemote(j: JSONObject) {
        val type = if (j.optString("type") == "answer") SessionDescription.Type.ANSWER else SessionDescription.Type.OFFER
        val d = SessionDescription(type, j.getString("sdp"))
        setCall { pc!!.setRemoteDescription(it, d) }
    }
    private suspend fun setLocal(d: SessionDescription) = setCall { pc!!.setLocalDescription(it, d) }
    private suspend fun createAnswer(): SessionDescription { val a = sdpCall { pc!!.createAnswer(it, MediaConstraints()) }; setLocal(a); return a }
    private fun sdpJson(d: SessionDescription) = JSONObject().put("type", d.type.canonicalForm()).put("sdp", d.description)
    private fun addIce(c: JSONObject) {
        try { pc?.addIceCandidate(IceCandidate(c.optString("sdpMid"), c.optInt("sdpMLineIndex"), c.getString("candidate"))) } catch (e: Exception) { Log.w(TAG, "ice", e) }
    }
    private fun drain() { val l = inIce.toList(); inIce.clear(); l.forEach { addIce(it) } }
    private suspend fun flushIce() { canSend = true; val l = outIce.toList(); outIce.clear(); l.forEach { Net.signal(state.value.peer, JSONObject().put("k", "ice").put("c", it)) } }

    private fun releaseMedia() {
        restartJob?.cancel()
        val cap = capturer; val th = texHelper; val conn = pc; val at = audioTrack; val vt = videoTrack; val asrc = audioSrc; val vsrc = videoSrc
        capturer = null; texHelper = null; pc = null; audioTrack = null; videoTrack = null; remoteTrack = null; audioSrc = null; videoSrc = null
        try { conn?.close() } catch (_: Exception) {}
        // экран звонка сначала отпускает видео, потом освобождаем камеру и движок
        scope.launch {
            delay(700)
            try { cap?.stopCapture() } catch (_: Exception) {}
            try { cap?.dispose() } catch (_: Exception) {}
            try { th?.dispose() } catch (_: Exception) {}
            try { conn?.dispose() } catch (_: Exception) {}
            try { at?.dispose() } catch (_: Exception) {}
            try { vt?.dispose() } catch (_: Exception) {}
            try { asrc?.dispose() } catch (_: Exception) {}
            try { vsrc?.dispose() } catch (_: Exception) {}
        }
    }

    private fun finish(msg: String, notify: Boolean = true) {
        timeout?.cancel(); stopRinging(); stopTones(); cancelIncomingNotif()
        set { it.copy(remoteVideo = false, camOn = false) }
        releaseMedia(); audio(false)
        offerSdp = null; inIce.clear(); outIce.clear(); canSend = false
        set { it.copy(phase = Phase.ENDED, status = msg) }
        SkyService.callEnded(ctx)
        scope.launch { delay(1600); if (state.value.phase == Phase.ENDED) state.value = CallState() }
    }

    // ---------- звук ----------
    private fun am() = ctx.getSystemService(AudioManager::class.java)

    @Suppress("DEPRECATION")
    private fun audio(on: Boolean) {
        val a = am()
        if (on) {
            a.mode = AudioManager.MODE_IN_COMMUNICATION
            val fr = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).build()
            a.requestAudioFocus(fr); focus = fr
            route(state.value.speaker)
        } else {
            focus?.let { a.abandonAudioFocusRequest(it) }; focus = null
            if (Build.VERSION.SDK_INT >= 31) a.clearCommunicationDevice() else a.isSpeakerphoneOn = false
            a.mode = AudioManager.MODE_NORMAL
        }
    }

    @Suppress("DEPRECATION")
    private fun route(speaker: Boolean) {
        val a = am()
        if (Build.VERSION.SDK_INT >= 31) {
            val want = if (speaker) android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            val bt = a.availableCommunicationDevices.firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET }
            val dev = if (!speaker && bt != null) bt else a.availableCommunicationDevices.firstOrNull { it.type == want }
            if (dev != null) a.setCommunicationDevice(dev)
        } else a.isSpeakerphoneOn = speaker
    }

    /** Настоящий звонок: рингтон телефона по кругу + вибрация (если не беззвучный режим) */
    private fun ring() {
        stopRinging()
        val a = am()
        try {
            if (a.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                val r = RingtoneManager.getRingtone(ctx, RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
                r?.audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                if (Build.VERSION.SDK_INT >= 28) r?.isLooping = true
                r?.play(); ringtone = r
            }
        } catch (e: Exception) { Log.w(TAG, "ringtone", e) }
        if (a.ringerMode != AudioManager.RINGER_MODE_SILENT) {
            val pattern = longArrayOf(0, 900, 700, 900, 1400)
            vib()?.vibrate(VibrationEffect.createWaveform(pattern, 0), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build())
        }
    }
    private fun vib(): Vibrator? = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
    private fun stopRinging() { try { ringtone?.stop() } catch (_: Exception) {}; ringtone = null; try { vib()?.cancel() } catch (_: Exception) {} }

    /** гудки для звонящего */
    private fun outTone() {
        stopTones()
        toneJob = scope.launch {
            val t = try { ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70) } catch (e: Exception) { null }
            tone = t
            while (true) { t?.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1000); delay(4000) }
        }
    }
    private fun stopTones() { toneJob?.cancel(); toneJob = null; try { tone?.release() } catch (_: Exception) {}; tone = null }

    // ---------- уведомления ----------
    private fun pi(cls: Class<*>, action: String, code: Int): PendingIntent =
        PendingIntent.getActivity(ctx, code, Intent(ctx, cls).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun showIncoming(from: String, video: Boolean) {
        val full = pi(IncomingCallActivity::class.java, "ring", 11)
        val answer = pi(CallActivity::class.java, CallActivity.ACTION_ACCEPT, 12)
        val decline = PendingIntent.getBroadcast(ctx, 13, Intent(ctx, CallActionReceiver::class.java).setAction("decline"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val person = Person.Builder().setName("@$from").setImportant(true).build()
        val n = NotificationCompat.Builder(ctx, SkyApp.CH_CALL)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("@$from")
            .setContentText(if (video) "Входящий видеозвонок · Friends.Sky" else "Входящий звонок · Friends.Sky")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true).setAutoCancel(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(person, decline, answer).setIsVideo(video))
            .build()
        n.flags = n.flags or Notification.FLAG_INSISTENT
        try { ctx.getSystemService(NotificationManager::class.java).notify(NOTIF_CALL, n) } catch (e: SecurityException) { Log.w(TAG, "notify", e) }
        // если приложение открыто — сразу показываем экран звонка
        if (SkyApp.foreground) try { ctx.startActivity(Intent(ctx, IncomingCallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }
    fun cancelIncomingNotif() { ctx.getSystemService(NotificationManager::class.java).cancel(NOTIF_CALL) }

    private fun missed(from: String) {
        val open = PendingIntent.getActivity(ctx, 21, Intent(ctx, MainActivity::class.java).putExtra("peer", from).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, SkyApp.CH_MISSED)
            .setSmallIcon(android.R.drawable.sym_call_missed)
            .setContentTitle("Пропущенный звонок")
            .setContentText("@$from звонил(а) тебе")
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setAutoCancel(true).setContentIntent(open).build()
        try { ctx.getSystemService(NotificationManager::class.java).notify(NOTIF_MISSED + from.hashCode() % 1000, n) } catch (_: SecurityException) {}
    }
}
