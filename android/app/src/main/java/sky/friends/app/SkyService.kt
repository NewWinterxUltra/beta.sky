package sky.friends.app

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject

/**
 * Фоновая служба: держит соединение с сервером, чтобы телефон звонил
 * и показывал сообщения, даже когда приложение закрыто.
 */
class SkyService : Service() {
    private var rt: Realtime? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        goForeground()
        rt = Realtime(
            onSignal = { Calls.onSignal(it) },
            onMessage = { onDm(it) },
            onState = { SkyApp.online.value = it },
        ).also { it.start(); it.presence(SkyApp.foreground) }
        current = this
    }
    fun presence(on: Boolean) = rt?.presence(on)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Net.loggedIn) { stopSelf(); return START_NOT_STICKY }
        goForeground()
        rt?.start()
        return START_STICKY
    }

    override fun onDestroy() { rt?.stop(); if (current === this) current = null; super.onDestroy() }

    private fun goForeground() {
        val s = Calls.state.value
        val inCall = s.phase == Phase.CONNECTING || s.phase == Phase.ACTIVE || s.phase == Phase.OUTGOING
        val open = PendingIntent.getActivity(this, 1, Intent(this, if (inCall) CallActivity::class.java else MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val n = if (inCall) {
            val hang = PendingIntent.getBroadcast(this, 2, Intent(this, CallActionReceiver::class.java).setAction("hangup"), PendingIntent.FLAG_IMMUTABLE)
            NotificationCompat.Builder(this, SkyApp.CH_ONGOING)
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setContentTitle("@${s.peer}").setContentText("Идёт звонок · Friends.Sky")
                .setOngoing(true).setContentIntent(open).setUsesChronometer(s.startedAt > 0).setWhen(if (s.startedAt > 0) s.startedAt else System.currentTimeMillis())
                .setStyle(NotificationCompat.CallStyle.forOngoingCall(Person.Builder().setName("@${s.peer}").build(), hang))
                .build()
        } else NotificationCompat.Builder(this, SkyApp.CH_BG)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle("Friends.Sky на связи")
            .setContentText("Звонки и сообщения придут, даже если приложение закрыто")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true).setContentIntent(open).build()
        var type = 0
        if (Build.VERSION.SDK_INT >= 34) {
            type = ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
            if (inCall) {
                if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED)
                    type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                if (s.video && ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED)
                    type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
        }
        try { ServiceCompat.startForeground(this, ID, n, type) }
        catch (e: Exception) { try { ServiceCompat.startForeground(this, ID, n, if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING else 0) } catch (_: Exception) {} }
    }

    private fun onDm(m: JSONObject) {
        SkyApp.incoming.tryEmit(m)
        val from = m.optString("sender")
        if (from.isEmpty() || from == Net.me) return
        if (SkyApp.foreground && SkyApp.openChat == from) return
        val text = m.optString("text").ifBlank { if (m.optString("image").isNotEmpty()) "📷 Фото" else "Новое сообщение" }
        val open = PendingIntent.getActivity(this, from.hashCode(), Intent(this, MainActivity::class.java).putExtra("peer", from)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val nm = getSystemService(NotificationManager::class.java)
        val id = 9000 + (from.hashCode() and 0xfff)
        // складываем сообщения от одного человека в одно уведомление, как в мессенджерах
        val prev = Msgs.history.getOrPut(from) { mutableListOf() }
        prev.add(text); while (prev.size > 6) prev.removeAt(0)
        val sender = Person.Builder().setName("@$from").build()
        val style = NotificationCompat.MessagingStyle(Person.Builder().setName("Я").build())
        prev.forEach { style.addMessage(it, System.currentTimeMillis(), sender) }
        val n = NotificationCompat.Builder(this, SkyApp.CH_MSG)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("@$from").setContentText(text)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true).setContentIntent(open).build()
        try { nm.notify(id, n) } catch (_: SecurityException) {}
    }

    companion object {
        const val ID = 4242
        @Volatile var current: SkyService? = null
        fun start(ctx: Context) {
            if (!Net.loggedIn) return
            try { ContextCompat.startForegroundService(ctx, Intent(ctx, SkyService::class.java)) } catch (_: Exception) {}
        }
        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, SkyService::class.java)) }
        /** во время звонка уведомление службы превращается в «Идёт звонок» с кнопкой «Завершить» */
        fun callStarted(ctx: Context) = start(ctx)
        fun callEnded(ctx: Context) = start(ctx)
    }
}

object Msgs {
    val history = HashMap<String, MutableList<String>>()
    fun clear(ctx: Context, peer: String) {
        history.remove(peer)
        ctx.getSystemService(NotificationManager::class.java).cancel(9000 + (peer.hashCode() and 0xfff))
    }
}

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) { "decline" -> Calls.decline(); "hangup" -> Calls.hangup() }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { SkyService.start(c) }
}
