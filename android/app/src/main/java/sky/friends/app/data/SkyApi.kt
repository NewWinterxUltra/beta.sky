package sky.friends.app.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Все операции соцсети поверх тех же таблиц, что использует сайт. */
class SkyApi(private val c: SupabaseClient, private val store: SessionStore) {

    companion object { const val PAGE = 12 }

    val me: String? get() = if (store.session != null) store.profile?.username else null
    val signedIn: Boolean get() = me != null

    private fun requireMe(): String = me ?: throw AuthError("Войди в аккаунт, чтобы сделать это")
    private inline fun <reified T> decode(s: String): T = SkyJson.decodeFromString(s)
    private fun now() = Instant.now().toString()

    /* ---------- Лента ---------- */

    suspend fun feed(filter: FeedFilter, page: Int, following: List<String>, query: String?): List<Post> {
        val q = StringBuilder("posts?select=*")
        q.append(if (filter == FeedFilter.Top) "&order=likes.desc,created_at.desc" else "&order=created_at.desc")
        when (filter) {
            FeedFilter.Photo -> q.append("&image=neq.")
            FeedFilter.Reposts -> q.append("&repost_from=neq.")
            FeedFilter.Following -> q.append("&author_username=in.").append(inList(following))
            FeedFilter.Mine -> q.append("&author_username=eq.").append(enc(requireMe()))
            else -> Unit
        }
        if (!query.isNullOrBlank()) q.append("&content=ilike.").append(enc("*${query.trim()}*"))
        q.append("&offset=${page * PAGE}&limit=$PAGE")
        return decode(c.get(q.toString()))
    }

    suspend fun post(id: String): Post? =
        decode<List<Post>>(c.get("posts?select=*&id=eq.${enc(id)}&limit=1")).firstOrNull()

    suspend fun userPosts(username: String): List<Post> =
        decode(c.get("posts?select=*&author_username=eq.${enc(username)}&order=created_at.desc&limit=60"))

    suspend fun commentCounts(ids: List<String>): Map<String, Int> {
        if (ids.isEmpty()) return emptyMap()
        val rows: List<PostIdRow> = decode(c.get("comments?select=post_id&post_id=in.${inList(ids)}"))
        return rows.mapNotNull { it.postId }.groupingBy { it }.eachCount()
    }

    suspend fun likedPostIds(): Set<String> {
        val m = me ?: return emptySet()
        return decode<List<PostIdRow>>(c.get("post_likes?select=post_id&username=eq.${enc(m)}"))
            .mapNotNull { it.postId }.toSet()
    }

    suspend fun repostedPostIds(): Set<String> {
        val m = me ?: return emptySet()
        return decode<List<PostIdRow>>(c.get("post_reposts?select=post_id&username=eq.${enc(m)}"))
            .mapNotNull { it.postId }.toSet()
    }

    suspend fun savedPostIds(): Set<String> {
        val m = me ?: return emptySet()
        return decode<List<SavedRow>>(c.get("saved_items?select=kind,item_id&username=eq.${enc(m)}&kind=eq.post"))
            .mapNotNull { it.itemId }.toSet()
    }

    /** Ставит/снимает лайк и возвращает актуальное число лайков. */
    suspend fun setLike(postId: String, like: Boolean): Int {
        val m = requireMe()
        if (like) {
            try {
                c.insert("post_likes", buildJsonArray { addJsonObject { put("post_id", postId); put("username", m) } })
            } catch (e: ApiException) {
                if (e.code != 409) throw e // уже лайкнуто
            }
        } else {
            c.delete("post_likes?post_id=eq.${enc(postId)}&username=eq.${enc(m)}")
        }
        return c.count("post_likes?select=post_id&post_id=eq.${enc(postId)}")
    }

    /** Репост как на сайте: отметка в post_reposts + копия публикации в ленте автора. */
    suspend fun setRepost(post: Post, on: Boolean): Int {
        val m = requireMe()
        val origin = post.repostFrom?.takeIf { it.isNotBlank() } ?: post.author
        if (on) {
            c.insert("post_reposts", buildJsonArray { addJsonObject { put("post_id", post.id); put("username", m) } })
            c.insert("posts", buildJsonArray {
                addJsonObject {
                    put("author_username", m)
                    put("author_avatar", store.profile?.avatar ?: "")
                    put("content", post.content ?: "")
                    put("image", post.image ?: "")
                    put("repost_from", origin)
                    put("likes", 0)
                    put("reposts", 0)
                }
            })
        } else {
            c.delete("post_reposts?post_id=eq.${enc(post.id)}&username=eq.${enc(m)}")
            val q = StringBuilder("posts?select=id&author_username=eq.${enc(m)}&repost_from=eq.${enc(origin)}")
            val content = post.content ?: ""
            val image = post.image ?: ""
            if (content.length < 1500) q.append("&content=eq.${enc(content)}")
            if (image.length < 1500) q.append("&image=eq.${enc(image)}")
            q.append("&order=created_at.desc&limit=1")
            val copy = decode<List<IdRow>>(c.get(q.toString())).firstOrNull()?.id
            if (copy != null) deletePost(copy)
        }
        return c.count("post_reposts?select=post_id&post_id=eq.${enc(post.id)}")
    }

    suspend fun setSaved(postId: String, on: Boolean) {
        val m = requireMe()
        if (on) {
            try {
                c.insert("saved_items", buildJsonArray {
                    addJsonObject { put("username", m); put("kind", "post"); put("item_id", postId) }
                })
            } catch (e: ApiException) {
                if (e.code != 409) throw e
            }
        } else {
            c.delete("saved_items?username=eq.${enc(m)}&kind=eq.post&item_id=eq.${enc(postId)}")
        }
    }

    suspend fun createPost(text: String, image: String?): Post {
        val m = requireMe()
        val json = c.insert("posts", buildJsonArray {
            addJsonObject {
                put("author_username", m)
                put("author_avatar", store.profile?.avatar ?: "")
                put("content", text)
                put("image", image ?: "")
                put("likes", 0)
                put("reposts", 0)
                put("repost_from", "")
            }
        }, returning = true)
        return decode<List<Post>>(json).first()
    }

    suspend fun deletePost(id: String) {
        val m = requireMe()
        val p = enc(id)
        c.delete("comments?post_id=eq.$p")
        c.delete("post_likes?post_id=eq.$p")
        c.delete("post_reposts?post_id=eq.$p")
        c.delete("posts?id=eq.$p&author_username=eq.${enc(m)}")
    }

    /* ---------- Комментарии ---------- */

    suspend fun comments(postId: String): List<Comment> =
        decode(c.get("comments?select=*&post_id=eq.${enc(postId)}&order=created_at.asc"))

    suspend fun addComment(postId: String, text: String): Comment {
        val m = requireMe()
        val json = c.insert("comments", buildJsonArray {
            addJsonObject {
                put("post_id", postId)
                put("author_username", m)
                put("author_avatar", store.profile?.avatar ?: "")
                put("text", text)
            }
        }, returning = true)
        return decode<List<Comment>>(json).first()
    }

    suspend fun deleteComment(id: String) = c.delete("comments?id=eq.${enc(id)}")

    /* ---------- Истории (24 часа) ---------- */

    suspend fun stories(): List<StoryGroup> {
        val since = Instant.now().minus(1, ChronoUnit.DAYS).toString()
        val rows: List<Story> =
            decode(c.get("stories?select=*&created_at=gte.${enc(since)}&order=created_at.asc&limit=200"))
        return rows.groupBy { it.author }
            .map { (author, items) -> StoryGroup(author, items.lastOrNull { !it.authorAvatar.isNullOrBlank() }?.authorAvatar, items) }
            .sortedByDescending { g -> g.items.maxOf { it.createdAt ?: "" } }
    }

    /* ---------- Профили и подписки ---------- */

    suspend fun profile(username: String): Profile? =
        decode<List<Profile>>(c.get("users?select=username,bio,avatar,created_at&username=eq.${enc(username)}&limit=1"))
            .firstOrNull()

    suspend fun stats(username: String): ProfileStats {
        val u = enc(username)
        return ProfileStats(
            posts = c.count("posts?select=id&author_username=eq.$u"),
            followers = c.count("follows?select=id&following=eq.$u"),
            following = c.count("follows?select=id&follower=eq.$u"),
        )
    }

    suspend fun following(): List<String> {
        val m = me ?: return emptyList()
        return decode<List<FollowRow>>(c.get("follows?select=following&follower=eq.${enc(m)}"))
            .mapNotNull { it.following }
    }

    suspend fun setFollow(username: String, on: Boolean) {
        val m = requireMe()
        if (on) {
            try {
                c.insert("follows", buildJsonObject { put("follower", m); put("following", username) })
            } catch (e: ApiException) {
                if (e.code != 409) throw e
            }
        } else {
            c.delete("follows?follower=eq.${enc(m)}&following=eq.${enc(username)}")
        }
    }

    suspend fun users(): List<Profile> {
        val m = me
        val filter = if (m != null) "&username=neq.${enc(m)}" else ""
        return decode(c.get("users?select=username,avatar,bio$filter&order=username.asc&limit=1000"))
    }

    /** Обновляет био и/или аватар (data URL), возвращает новый профиль. */
    suspend fun updateProfile(bio: String?, avatar: String?): Profile {
        val p = store.profile ?: throw AuthError("Нет профиля")
        if (bio == null && avatar == null) return p
        val id = p.id ?: throw AuthError("Нет id профиля")
        c.update("users?id=eq.${enc(id)}", buildJsonObject {
            if (bio != null) put("bio", bio)
            if (avatar != null) put("avatar", avatar)
        })
        val updated = p.copy(bio = bio ?: p.bio, avatar = avatar ?: p.avatar)
        store.profile = updated
        return updated
    }

    /* ---------- Личные сообщения ---------- */

    suspend fun conversations(): List<Conversation> {
        val m = requireMe()
        val e = enc(m)
        val cols = "id,sender,receiver,text,created_at,read_at"
        val received: List<ChatMessage> =
            decode(c.get("messages?select=$cols&receiver=eq.$e&order=created_at.desc&limit=200"))
        val sent: List<ChatMessage> =
            decode(c.get("messages?select=$cols&sender=eq.$e&order=created_at.desc&limit=200"))
        return (received + sent).distinctBy { it.id }
            .groupBy { if (it.sender == m) it.receiver else it.sender }
            .filterKeys { it.isNotBlank() }
            .map { (peer, list) ->
                val last = list.maxBy { epochMillis(it.createdAt) }
                Conversation(
                    peer = peer,
                    lastText = last.text?.takeIf { it.isNotBlank() } ?: "\uD83D\uDDBC Фото",
                    lastAt = last.createdAt,
                    mine = last.sender == m,
                    unread = list.count { it.receiver == m && it.sender == peer && it.readAt == null },
                )
            }
            .sortedByDescending { epochMillis(it.lastAt) }
    }

    suspend fun messages(peer: String): List<ChatMessage> {
        val m = enc(requireMe())
        val p = enc(peer)
        val a: List<ChatMessage> = decode(c.get("messages?select=*&sender=eq.$m&receiver=eq.$p&order=created_at.desc&limit=150"))
        val b: List<ChatMessage> = decode(c.get("messages?select=*&sender=eq.$p&receiver=eq.$m&order=created_at.desc&limit=150"))
        return (a + b).distinctBy { it.id }.sortedBy { epochMillis(it.createdAt) }
    }

    suspend fun sendMessage(peer: String, text: String, image: String? = null): ChatMessage {
        val m = requireMe()
        val json = c.insert("messages", buildJsonArray {
            addJsonObject {
                put("sender", m)
                put("receiver", peer)
                put("text", text)
                put("image", image ?: "")
            }
        }, returning = true)
        return decode<List<ChatMessage>>(json).first()
    }

    suspend fun markRead(peer: String) {
        val m = enc(requireMe())
        val p = enc(peer)
        val now = now()
        runCatching { c.update("messages?sender=eq.$p&receiver=eq.$m&delivered_at=is.null", buildJsonObject { put("delivered_at", now) }) }
        runCatching { c.update("messages?sender=eq.$p&receiver=eq.$m&read_at=is.null", buildJsonObject { put("read_at", now) }) }
    }

    suspend fun unreadMessages(): Int {
        val m = me ?: return 0
        return c.count("messages?select=id&receiver=eq.${enc(m)}&read_at=is.null")
    }

    /* ---------- Уведомления ---------- */

    suspend fun notifications(): List<SkyNotification> {
        requireMe()
        return decode(c.get("notifications?select=*&order=created_at.desc&limit=60"))
    }

    suspend fun unreadNotifications(): Int {
        if (me == null) return 0
        return c.count("notifications?select=id&read_at=is.null")
    }

    suspend fun markNotificationsRead() {
        val m = requireMe()
        c.update("notifications?recipient=eq.${enc(m)}&read_at=is.null", buildJsonObject { put("read_at", now()) })
    }
}
