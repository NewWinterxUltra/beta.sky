package sky.friends.app

import android.app.Application
import kotlinx.coroutines.flow.MutableSharedFlow
import sky.friends.app.data.AuthRepository
import sky.friends.app.data.SessionStore
import sky.friends.app.data.SkyApi
import sky.friends.app.data.SupabaseClient

/** Простой сервис-локатор: один клиент Supabase на всё приложение. */
object Sky {
    lateinit var store: SessionStore
        private set
    lateinit var client: SupabaseClient
        private set
    lateinit var auth: AuthRepository
        private set
    lateinit var api: SkyApi
        private set

    /** Короткие сообщения для Snackbar из любого места. */
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    fun toast(text: String) {
        messages.tryEmit(text)
    }

    fun init(app: Application) {
        store = SessionStore(app)
        client = SupabaseClient(store)
        auth = AuthRepository(client, store)
        api = SkyApi(client, store)
    }
}

class SkyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Sky.init(this)
    }
}
