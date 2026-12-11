package sky.friends.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.Instant

data class Comment(val id: String, val author: String, val avatar: String, val text: String, val at: String)
data class Profile(val name: String, val avatar: String, val bio: String, val posts: Int, val followers: Int, val following: Int, val iFollow: Boolean)
data class Notif(val id: String, val actor: String, val kind: String, val snippet: String, val at: String, val read: Boolean, val refKind: String, val refId: String)
data class Meme(val id: String, val author: String, val title: String, val image: String, val origin: String, val meaning: String, val lore: String, val tag: String, val likes: Int, val liked: Boolean, val at: String)
data class Video(val id: String, val author: String, val avatar: String, val title: String, val desc: String, val url: String, val thumb: String, val likes: Int, val liked: Boolean, val views: Int)
data class Story(val id: String, val author: String, val avatar: String, val kind: String, val image: String, val url: String, val caption: String, val at: String)
data class Space(val kind: String, val id: String, val name: String, val avatar: String, val owner: String, val desc: String, val handle: String = "")
data class SMsg(val id: String, val sender: String, val text: String, val image: String, val at: String)
data class News(val title: String, val summary: String, val link: String, val at: String, val source: String)
data class Wallet(val id: String, val name: String, val code: String, val main: Boolean, val balance: Double, val week: Double)
data class Hist(val title: String, val sub: String, val amount: Double, val kind: String)
data class Item(val code: String, val kind: String, val name: String, val price: Double, val data: JSONObject)
data class Gift(val id: Long, val name: String, val emoji: String, val from: String, val anon: Boolean, val message: String, val sell: Double)
data class Giveaway(val id: Long, val creator: String, val title: String, val prize: Double, val winners: Int, val endsAt: String, val active: Boolean, val entries: Int, val joined: Boolean, val result: JSONObject?)

/** Всё остальное, что умеет сайт: те же таблицы и функции сервера */
object Api {
    private fun JSONArray.objs() = (0 until length()).map { getJSONObject(it) }
    private fun me() = Net.enc(Net.me)
    private fun inList(l: Collection<String>) = l.joinToString(",") { "\"" + it.replace("\"", "") + "\"" }.let { Net.enc(it) }
    private suspend fun rpcJ(fn: String, a: JSONObject = JSONObject()): String = Net.rpc(fn, a)

    // ---------- посты ----------
    suspend fun feed(filter: String, page: Int, q: String, size: Int = 15): List<Post> {
        var path = "posts?select=id,author_username,author_avatar,content,image,likes,created_at,repost_from" +
            (if (filter == "top") "&order=likes.desc,created_at.desc" else "&order=created_at.desc") + "&offset=${page * size}&limit=$size"
        when (filter) {
            "media" -> path += "&image=neq."
            "reposts" -> path += "&repost_from=neq."
            "mine" -> path += "&author_username=eq.${me()}"
            "subs" -> { val f = following(Net.me); if (f.isEmpty()) return emptyList(); path += "&author_username=in.(${inList(f)})" }
        }
        if (q.isNotBlank()) path += "&content=ilike.${Net.enc("*$q*")}"
        return Repo.postsFrom(Net.get(path))
    }
    suspend fun userPosts(u: String): List<Post> = Repo.postsFrom(Net.get("posts?select=id,author_username,author_avatar,content,image,likes,created_at,repost_from&author_username=eq.${Net.enc(u)}&order=created_at.desc&limit=40"))
    suspend fun publish(text: String, image: String) {
        Net.insert("posts", JSONObject().put("author_username", Net.me).put("author_avatar", Repo.avatarOf(Net.me) ?: "").put("content", text).put("image", image)
            .put("likes", 0).put("reposts", 0).put("repost_from", ""))
    }
    suspend fun deletePost(id: String) = Net.delete("posts?id=eq.$id&author_username=eq.${me()}")
    suspend fun repost(p: Post) {
        try { Net.insert("post_reposts", JSONObject().put("post_id", p.id).put("username", Net.me)) } catch (e: ApiError) { if (e.code == 409) throw ApiError("Ты уже репостнул это"); throw e }
        Net.insert("posts", JSONObject().put("author_username", Net.me).put("author_avatar", Repo.avatarOf(Net.me) ?: "").put("content", p.text).put("image", p.image)
            .put("repost_from", p.repostFrom.ifEmpty { p.author }).put("likes", 0).put("reposts", 0))
    }
    suspend fun saved(kind: String, id: String, on: Boolean) {
        if (on) try { Net.insert("saved_items", JSONObject().put("username", Net.me).put("kind", kind).put("item_id", id)) } catch (e: ApiError) { if (e.code != 409) throw e }
        else Net.delete("saved_items?username=eq.${me()}&kind=eq.$kind&item_id=eq.$id")
    }
    suspend fun savedIds(kind: String): Set<String> = Net.get("saved_items?select=item_id&username=eq.${me()}&kind=eq.$kind").objs().map { it.optString("item_id") }.toSet()
    suspend fun savedPosts(): List<Post> {
        val ids = savedIds("post"); if (ids.isEmpty()) return emptyList()
        return Repo.postsFrom(Net.get("posts?select=id,author_username,author_avatar,content,image,likes,created_at,repost_from&id=in.(${ids.joinToString(",")})&order=created_at.desc"))
    }
    suspend fun report(id: String, reason: String) {
        try { Net.insert("reports", JSONObject().put("reporter", Net.me).put("post_id", id).put("reason", reason)) }
        catch (e: ApiError) { if (e.code == 409) throw ApiError("Ты уже жаловался на этот пост"); throw e }
    }
    suspend fun commentCounts(ids: List<String>): Map<String, Int> {
        if (ids.isEmpty()) return emptyMap()
        val m = HashMap<String, Int>()
        Net.get("comments?select=post_id&post_id=in.(${ids.joinToString(",")})&limit=5000").objs().forEach { val k = it.optString("post_id"); m[k] = (m[k] ?: 0) + 1 }
        return m
    }
    suspend fun comments(post: String): List<Comment> = Net.get("comments?select=*&post_id=eq.$post&order=created_at.asc&limit=200").objs()
        .map { Comment(it.optString("id"), it.optString("author_username"), it.optString("author_avatar"), it.optString("text"), it.optString("created_at")) }
    suspend fun comment(post: String, text: String): Comment? = Net.insert("comments", JSONObject().put("post_id", post).put("author_username", Net.me)
        .put("author_avatar", Repo.avatarOf(Net.me) ?: "").put("text", text))?.let { Comment(it.optString("id"), Net.me, "", text, it.optString("created_at")) }
    suspend fun news(): List<News> = Net.get("news_items?select=title,summary,link,published_at,source&order=published_at.desc&limit=40").objs()
        .map { News(it.optString("title"), it.optString("summary"), it.optString("link"), it.optString("published_at"), it.optString("source")) }

    // ---------- люди ----------
    suspend fun following(u: String): List<String> = Net.get("follows?select=following&follower=eq.${Net.enc(u)}").objs().map { it.optString("following") }
    suspend fun profile(u: String): Profile {
        val usr = Repo.user(u) ?: throw ApiError("Пользователь не найден")
        val posts = Net.get("posts?select=id&author_username=eq.${Net.enc(u)}&limit=1000").length()
        val fol = Net.get("follows?select=follower&following=eq.${Net.enc(u)}").objs().map { it.optString("follower") }
        val fing = Net.get("follows?select=following&follower=eq.${Net.enc(u)}").length()
        return Profile(usr.name, usr.avatar, usr.bio, posts, fol.size, fing, fol.contains(Net.me))
    }
    suspend fun follow(u: String, on: Boolean) {
        if (on) Net.insert("follows", JSONObject().put("follower", Net.me).put("following", u))
        else Net.delete("follows?follower=eq.${me()}&following=eq.${Net.enc(u)}")
    }
    suspend fun saveProfile(bio: String?, avatar: String?) {
        val o = JSONObject(); if (bio != null) o.put("bio", bio); if (avatar != null) o.put("avatar", avatar)
        Net.patch("users?username=eq.${me()}", o)
    }
    suspend fun notifications(): List<Notif> {
        val l = Net.get("notifications?select=*&order=created_at.desc&limit=60").objs()
        if (l.any { it.isNull("read_at") }) try { Net.patch("notifications?recipient=eq.${me()}&read_at=is.null", JSONObject().put("read_at", Instant.now().toString())) } catch (_: Exception) {}
        Repo.loadAvatars(l.map { it.optString("actor") })
        return l.map { Notif(it.optString("id"), it.optString("actor"), it.optString("kind"), it.optString("snippet"), it.optString("created_at"), !it.isNull("read_at"), it.optString("ref_kind"), it.optString("ref_id")) }
    }
    suspend fun unreadNotifs(): Int = Net.get("notifications?select=id&read_at=is.null&limit=99").length()

    // ---------- мемы, видео, истории ----------
    suspend fun memes(): List<Meme> {
        val l = Net.get("memes?select=*&order=created_at.desc&limit=60").objs()
        val mine = Net.get("meme_likes?select=meme_id&username=eq.${me()}").objs().map { it.optString("meme_id") }.toSet()
        return l.map { Meme(it.optString("id"), it.optString("author_username"), it.optString("title"), it.optString("image"), it.optString("origin"), it.optString("meaning"),
            it.optString("lore"), it.optString("tag"), it.optInt("likes"), mine.contains(it.optString("id")), it.optString("created_at")) }
    }
    suspend fun likeMeme(id: String, on: Boolean) {
        if (on) try { Net.insert("meme_likes", JSONObject().put("meme_id", id).put("username", Net.me)) } catch (e: ApiError) { if (e.code != 409) throw e }
        else Net.delete("meme_likes?meme_id=eq.$id&username=eq.${me()}")
    }
    suspend fun addMeme(title: String, image: String, origin: String, meaning: String) {
        Net.insert("memes", JSONObject().put("author_username", Net.me).put("author_avatar", Repo.avatarOf(Net.me) ?: "").put("title", title).put("image", image)
            .put("origin", origin).put("meaning", meaning).put("lore", "").put("likes", 0).put("reposts", 0))
    }
    suspend fun videos(): List<Video> {
        val l = Net.get("videos?select=id,author_username,author_avatar,title,description,url,thumb,likes,views&order=created_at.desc&limit=40").objs()
        val mine = Net.get("video_likes?select=video_id&username=eq.${me()}").objs().map { it.optString("video_id") }.toSet()
        return l.map { Video(it.optString("id"), it.optString("author_username"), it.optString("author_avatar"), it.optString("title"), it.optString("description"),
            it.optString("url"), it.optString("thumb"), it.optInt("likes"), mine.contains(it.optString("id")), it.optInt("views")) }
    }
    suspend fun likeVideo(id: String, on: Boolean) {
        if (on) try { Net.insert("video_likes", JSONObject().put("video_id", id).put("username", Net.me)) } catch (e: ApiError) { if (e.code != 409) throw e }
        else Net.delete("video_likes?video_id=eq.$id&username=eq.${me()}")
    }
    suspend fun countView(id: String) { try { rpcJ("anonet_increment_video_views", JSONObject().put("p_video_id", id)) } catch (_: Exception) {} }
    suspend fun stories(): Map<String, List<Story>> {
        val since = Instant.now().minusSeconds(86400).toString()
        val l = Net.get("stories?select=*&created_at=gte.${Net.enc(since)}&order=created_at.asc&limit=200").objs()
        return l.map { Story(it.optString("id"), it.optString("author_username"), it.optString("author_avatar"), it.optString("kind"), it.optString("image"), it.optString("url"), it.optString("caption"), it.optString("created_at")) }
            .groupBy { it.author }
    }
    suspend fun addStory(image: String, caption: String) {
        Net.insert("stories", JSONObject().put("author_username", Net.me).put("author_avatar", Repo.avatarOf(Net.me) ?: "").put("kind", "image").put("image", image).put("url", "").put("caption", caption))
    }

    // ---------- группы и каналы ----------
    suspend fun spaces(): List<Space> {
        val gids = Net.get("chat_group_members?select=group_id&username=eq.${me()}").objs().map { it.optString("group_id") }
        val cids = Net.get("chat_channel_members?select=channel_id&username=eq.${me()}").objs().map { it.optString("channel_id") }
        val out = mutableListOf<Space>()
        if (gids.isNotEmpty()) Net.get("chat_groups?select=*&id=in.(${gids.joinToString(",")})").objs().forEach { out += Space("group", it.optString("id"), it.optString("name"), it.optString("avatar_url"), it.optString("owner"), it.optString("description")) }
        if (cids.isNotEmpty()) Net.get("chat_channels?select=*&id=in.(${cids.joinToString(",")})").objs().forEach { out += Space("channel", it.optString("id"), it.optString("name"), it.optString("avatar_url"), it.optString("owner"), it.optString("description"), it.optString("handle")) }
        return out
    }
    private fun table(k: String) = if (k == "group") "chat_group_messages" to "group_id" else "chat_channel_messages" to "channel_id"
    suspend fun spaceMsgs(s: Space): List<SMsg> {
        val (t, key) = table(s.kind)
        val l = Net.get("$t?select=id,sender,text,image,created_at&$key=eq.${s.id}&order=created_at.desc&limit=120").objs()
        Repo.loadAvatars(l.map { it.optString("sender") })
        return l.map { SMsg(it.optString("id"), it.optString("sender"), it.optString("text"), it.optString("image"), it.optString("created_at")) }
    }
    suspend fun canPost(s: Space): Boolean {
        if (s.kind == "group" || s.owner == Net.me) return true
        return Net.get("chat_channel_admins?select=can_post&channel_id=eq.${s.id}&username=eq.${me()}").objs().any { it.optBoolean("can_post") }
    }
    suspend fun sendSpace(s: Space, text: String, image: String): SMsg? {
        val (t, key) = table(s.kind)
        return Net.insert(t, JSONObject().put(key, s.id).put("sender", Net.me).put("text", text).put("image", image))
            ?.let { SMsg(it.optString("id"), Net.me, text, image, it.optString("created_at")) }
    }
    suspend fun sendDm(peer: String, text: String, image: String): Msg? =
        Net.insert("messages", JSONObject().put("sender", Net.me).put("receiver", peer).put("text", text).put("image", image))?.let { Repo.parseMsg(it) }
    suspend fun deleteDm(id: String) = Net.delete("messages?id=eq.$id&sender=eq.${me()}")

    // ---------- кошелёк ----------
    suspend fun wallets(): List<Wallet> = JSONArray(rpcJ("sky_my_wallets")).objs().map {
        Wallet(it.optString("id"), it.optString("name"), it.optString("code"), it.optBoolean("is_main"), it.optDouble("balance", 0.0), it.optDouble("week", 0.0)) }
    suspend fun history(w: String): List<Hist> = JSONArray(rpcJ("sky_history", JSONObject().put("p_wallet", w))).objs().map { a ->
        val t = a.optString("t"); val who = a.optString("who"); val note = a.optString("note").takeIf { it != "null" } ?: ""
        val tx = a.optLong("tx", 0).let { if (it > 0) "№ " + it.toString().padStart(6, '0') + " · " else "" }
        val title = when (t) {
            "in" -> if (who.startsWith("self:")) "С кошелька «${who.removePrefix("self:")}»" else "Перевод от @$who"
            "out" -> if (who.startsWith("self:")) "На кошелёк «${who.removePrefix("self:")}»" else "Перевод @$who"
            else -> note.ifEmpty { "Награда" }
        }
        Hist(title, tx + Repo.ago(a.optString("created_at")) + (if ((t == "in" || t == "out") && note.isNotEmpty()) " · $note" else ""), a.optDouble("amount", 0.0), if (t == "award" || t == "spend" || t.isEmpty()) a.optString("kind") else t)
    }
    suspend fun resolve(code: String): JSONObject? = rpcJ("sky_resolve", JSONObject().put("p_to", code)).let { if (it.isBlank() || it == "null") null else JSONObject(it) }
    suspend fun transfer(from: String, to: String, amount: Double, note: String): JSONObject =
        JSONObject(rpcJ("sky_transfer", JSONObject().put("p_from", from).put("p_to", to).put("p_amount", Math.round(amount * 100) / 100.0).put("p_note", note.ifBlank { JSONObject.NULL })))
    suspend fun openWallet(name: String) = rpcJ("sky_open_wallet", JSONObject().put("p_name", name.ifBlank { JSONObject.NULL }))
    suspend fun items(): List<Item> = Net.get("sky_items?select=code,kind,name,price,data&order=sort").objs().map { Item(it.optString("code"), it.optString("kind"), it.optString("name"), it.optDouble("price"), it.optJSONObject("data") ?: JSONObject()) }
    suspend fun owned(): Set<String> = Net.get("sky_owned?select=item_code&username=eq.${me()}").objs().map { it.optString("item_code") }.toSet()
    suspend fun style(): JSONObject = Net.get("sky_style?select=frame,color,badge&username=eq.${me()}").optJSONObject(0) ?: JSONObject()
    suspend fun buy(wallet: String, item: String) = rpcJ("sky_buy", JSONObject().put("p_wallet", wallet).put("p_item", item))
    suspend fun equip(kind: String, item: String?) = rpcJ("sky_equip", JSONObject().put("p_kind", kind).put("p_item", item ?: JSONObject.NULL))
    suspend fun boost(wallet: String, post: String) = rpcJ("sky_boost", JSONObject().put("p_wallet", wallet).put("p_post", post))
    suspend fun buyGift(wallet: String, item: String) = rpcJ("sky_buy_gift", JSONObject().put("p_wallet", wallet).put("p_item", item))
    suspend fun giftStock(): List<JSONObject> = JSONArray(rpcJ("sky_my_gift_stock")).objs()
    suspend fun giveGift(stock: Long, to: String, msg: String, anon: Boolean) = JSONObject(rpcJ("sky_give_gift", JSONObject().put("p_stock", stock).put("p_to", to).put("p_message", msg.ifBlank { JSONObject.NULL }).put("p_anonymous", anon)))
    suspend fun gifts(u: String): List<Gift> = JSONArray(rpcJ("sky_user_gifts", JSONObject().put("p_username", u))).objs().map {
        Gift(it.optLong("id"), it.optString("name"), it.optString("emoji"), if (it.isNull("from")) "" else it.optString("from"), it.optBoolean("anonymous"), if (it.isNull("message")) "" else it.optString("message"), it.optDouble("sell", 0.0)) }
    suspend fun sellGift(id: Long) = JSONObject(rpcJ("sky_sell_gift", JSONObject().put("p_gift", id)))
    suspend fun giveaways(): List<Giveaway> = JSONArray(rpcJ("sky_giveaways_list")).objs().map {
        Giveaway(it.optLong("id"), it.optString("creator"), it.optString("title"), it.optDouble("prize"), it.optInt("winners"), it.optString("ends_at"), it.optBoolean("active"), it.optInt("entries"), it.optBoolean("joined"), it.optJSONObject("result")) }
    suspend fun joinGiveaway(id: Long) = rpcJ("sky_giveaway_join", JSONObject().put("p_id", id))
    suspend fun createGiveaway(wallet: String, title: String, prize: Double, winners: Int, hours: Int) =
        rpcJ("sky_giveaway_create", JSONObject().put("p_wallet", wallet).put("p_title", title).put("p_prize", prize).put("p_winners", winners).put("p_hours", hours))

    // ---------- фото: сжимаем как сайт (JPEG, до 1280 px) и кладём в базу как data:-ссылку ----------
    suspend fun photo(ctx: Context, uri: Uri, max: Int = 1280, q: Int = 82): String = withContext(Dispatchers.IO) {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw ApiError("Не удалось открыть фото")
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var s = 1; while (o.outWidth / (s * 2) >= max || o.outHeight / (s * 2) >= max) s *= 2
        var b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s }) ?: throw ApiError("Это не картинка")
        val rot = try { when (ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f } } catch (_: Exception) { 0f }
        val k = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
        if (k < 1f || rot != 0f) { val m = Matrix().apply { postScale(k, k); postRotate(rot) }; b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true) }
        val out = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, q, out)
        "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
