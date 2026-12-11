package sky.friends.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

class SkyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        Net.init(this)
        channels(this)
        Calls.init(this)
    }

    companion object {
        lateinit var app: SkyApp
        const val CH_BG = "bg"
        const val CH_MSG = "msg"
        const val CH_CALL = "call2"
        const val CH_ONGOING = "ongoing"
        const val CH_MISSED = "missed"

        /** новые личные сообщения — экраны чатов обновляются сразу */
        val incoming = MutableSharedFlow<JSONObject>(extraBufferCapacity = 64)
        /** с кем открыт чат прямо сейчас (чтобы не слать уведомление о нём) */
        @Volatile var openChat: String? = null
        @Volatile var foreground = false
        val online = MutableStateFlow(false)
        /** открыть чат по нажатию на уведомление */
        val openPeer = MutableStateFlow<String?>(null)

        fun channels(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH_BG, "Подключение в фоне", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Нужно, чтобы звонки и сообщения приходили, когда приложение закрыто"; setShowBadge(false)
            })
            nm.createNotificationChannel(NotificationChannel(CH_MSG, "Сообщения", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
            })
            nm.createNotificationChannel(NotificationChannel(CH_CALL, "Входящие звонки", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Звонок на весь экран со звуком"
                // звук играем сами (зацикленный рингтон), чтобы он не обрывался
                setSound(null, null); enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            })
            nm.createNotificationChannel(NotificationChannel(CH_ONGOING, "Идёт звонок", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null); enableVibration(false)
            })
            nm.createNotificationChannel(NotificationChannel(CH_MISSED, "Пропущенные звонки", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
            })
        }
    }
}
