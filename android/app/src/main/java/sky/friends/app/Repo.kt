package sky.friends.app

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Post(val id: String, val author: String, val avatar: String, val text: String, val image: String,
                val likes: Int, val at: String, val repostFrom: String, val liked: Boolean)
data class Msg(val id: String, val from: String, val to: String, val text: String, val image: String, val at: String, val read: Boolean)
data class Dialog(val peer: String, val last: Msg, val unread: Int)
data class User(val name: String, val avatar: String, val bio: String)

/** Запросы к той же базе, что использует сайт */
object Repo {
    private val avatars = HashMap<String, String>()

    fun avatarOf(u: String): String? = avatars[u]

    suspend fun loadAvatars(names: Collection<String>) {
        val need = names.filter { it.isNotEmpty() && !avatars.containsKey(it) }.distinct()
        if (need.isEmpty()) return
        val list = need.joinToString(",") { "\"" + it.replace("\"", "") + "\"" }
        val a = Net.get("users?select=username,avatar&username=in.(${Net.enc(list)})")
        need.forEach { avatars[it] = "" }
        for (i in 0 until a.length()) a.getJSONObject(i).let { avatars[it.optString("username")] = it.optString("avatar") }
    }

    suspend fun feed(page: Int, size: Int = 15): List<Post> =
        postsFrom(Net.get("posts?select=id,author_username,author_avatar,content,image,likes,created_at,repost_from&order=created_at.desc&offset=${page * size}&limit=$size"))

    suspend fun postsFrom(a: JSONArray): List<Post> {
        val ids = (0 until a.length()).map { a.getJSONObject(it).optString("id") }
        // число лайков считаем по таблице лайков — так же, как сайт
        val liked = HashSet<String>(); val cnt = HashMap<String, Int>()
        if (ids.isNotEmpty()) {
            val l = Net.get("post_likes?select=post_id,username&post_id=in.(${ids.joinToString(",")})&limit=5000")
            for (i in 0 until l.length()) l.getJSONObject(i).let { o ->
                val pid = o.optString("post_id"); cnt[pid] = (cnt[pid] ?: 0) + 1
                if (o.optString("username") == Net.me) liked.add(pid)
            }
        }
        val authors = (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optString("author_avatar").isEmpty() }.map { it.optString("author_username") }
        try { loadAvatars(authors) } catch (_: Exception) {}
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i); val id = o.optString("id")
            Post(id, o.optString("author_username"), o.optString("author_avatar"), o.optString("content"),
                o.optString("image"), cnt[id] ?: 0, o.optString("created_at"), o.optString("repost_from"), liked.contains(id))
        }
    }

    suspend fun like(id: String, on: Boolean) {
        if (on) try { Net.insert("post_likes", JSONObject().put("post_id", id).put("username", Net.me)) } catch (e: ApiError) { if (e.code != 409) throw e }
        else Net.delete("post_likes?post_id=eq.$id&username=eq.${Net.enc(Net.me)}")
    }

    private fun msg(o: JSONObject) = Msg(o.optString("id"), o.optString("sender"), o.optString("receiver"), o.optString("text"),
        o.optString("image"), o.optString("created_at"), o.optString("read_at").isNotEmpty() && o.optString("read_at") != "null")

    fun parseMsg(o: JSONObject) = msg(o)

    suspend fun dialogs(): List<Dialog> {
        val me = Net.me
        val a = Net.get("messages?select=id,sender,receiver,text,image,created_at,read_at&or=(sender.eq.${Net.enc(me)},receiver.eq.${Net.enc(me)})&order=created_at.desc&limit=400")
        val map = LinkedHashMap<String, Dialog>()
        for (i in 0 until a.length()) {
            val m = msg(a.getJSONObject(i))
            val peer = if (m.from == me) m.to else m.from
            if (peer.isEmpty()) continue
            val d = map[peer]
            val unread = if (m.to == me && !m.read) 1 else 0
            map[peer] = if (d == null) Dialog(peer, m, unread) else d.copy(unread = d.unread + unread)
        }
        loadAvatars(map.keys)
        return map.values.toList()
    }

    suspend fun chat(peer: String): List<Msg> {
        val me = Net.enc(Net.me); val p = Net.enc(peer)
        val a = Net.get("messages?select=id,sender,receiver,text,image,created_at,read_at&or=(and(sender.eq.$me,receiver.eq.$p),and(sender.eq.$p,receiver.eq.$me))&order=created_at.desc&limit=120")
        return (0 until a.length()).map { msg(a.getJSONObject(it)) }
    }

    suspend fun markRead(peer: String) {
        val now = Instant.now().toString()
        try {
            Net.patch("messages?sender=eq.${Net.enc(peer)}&receiver=eq.${Net.enc(Net.me)}&delivered_at=is.null", JSONObject().put("delivered_at", now))
            Net.patch("messages?sender=eq.${Net.enc(peer)}&receiver=eq.${Net.enc(Net.me)}&read_at=is.null", JSONObject().put("read_at", now))
        } catch (_: Exception) {}
    }

    suspend fun send(peer: String, text: String): Msg? {
        val r = Net.insert("messages", JSONObject().put("sender", Net.me).put("receiver", peer).put("text", text)) ?: return null
        return msg(r)
    }

    suspend fun user(name: String): User? {
        val a = Net.get("users?select=username,avatar,bio&username=eq.${Net.enc(name)}")
        val o = a.optJSONObject(0) ?: return null
        avatars[name] = o.optString("avatar")
        return User(o.optString("username"), o.optString("avatar"), o.optString("bio"))
    }

    suspend fun search(q: String): List<String> {
        if (q.isBlank()) return emptyList()
        val a = Net.get("users?select=username,avatar&username=ilike.${Net.enc("*$q*")}&limit=20")
        return (0 until a.length()).map { a.getJSONObject(it).also { o -> avatars[o.optString("username")] = o.optString("avatar") }.optString("username") }
    }

    suspend fun balance(): String = try {
        val o = JSONObject(Net.rpc("sky_wallet", JSONObject().put("p_username", Net.me)))
        String.format(Locale("ru"), "%,.2f", o.optDouble("balance", 0.0))
    } catch (e: Exception) { "—" }

    private val day = DateTimeFormatter.ofPattern("d MMM", Locale("ru"))
    private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale("ru"))
    private fun parseT(iso: String): Instant = java.time.OffsetDateTime.parse(iso.replace(" ", "T")).toInstant()
    fun ago(iso: String): String = try {
        val t = parseT(iso)
        val s = (System.currentTimeMillis() - t.toEpochMilli()) / 1000
        when {
            s < 60 -> "сейчас"; s < 3600 -> "${s / 60} мин"; s < 86400 -> "${s / 3600} ч"
            else -> day.format(t.atZone(ZoneId.systemDefault()))
        }
    } catch (e: Exception) { "" }
    fun time(iso: String): String = try { hm.format(parseT(iso).atZone(ZoneId.systemDefault())) } catch (e: Exception) { "" }

    @Suppress("unused") private fun JSONArray.objs() = (0 until length()).map { getJSONObject(it) }
}
