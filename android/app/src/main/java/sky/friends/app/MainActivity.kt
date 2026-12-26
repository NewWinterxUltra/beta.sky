package sky.friends.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.SkyRoot
import sky.friends.app.ui.theme.SkyTheme

class MainActivity : ComponentActivity() {

    private val app: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleLink(intent)
        enableEdgeToEdge()
        setContent {
            val dark = when (app.themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            SkyTheme(darkTheme = dark, dynamicColor = app.dynamicColor) {
                SkyRoot(app)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    /** Ссылка-приглашение в группу: https://newwinterxultra.github.io/beta.sky/#join=<токен> */
    private fun handleLink(intent: Intent?) {
        val fragment = intent?.data?.fragment ?: return
        Regex("join=([A-Za-z0-9_-]+)").find(fragment)?.groupValues?.get(1)?.let { app.pendingJoin = it }
    }
}
