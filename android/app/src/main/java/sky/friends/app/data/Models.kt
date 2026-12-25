package sky.friends.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/* ---------- Auth (GoTrue) ---------- */

@Serializable
data class AuthUser(
    val id: String,
    val email: String? = null,
    @SerialName("email_confirmed_at") val emailConfirmedAt: String? = null,
)

@Serializable
data class AuthSession(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long = 3600,
    @SerialName("expires_at") val expiresAt: Long = 0,
    val user: AuthUser? = null,
) {
    fun normalized(): AuthSession =
        if (expiresAt > 0) this else copy(expiresAt = System.currentTimeMillis() / 1000 + expiresIn)
}

/* ---------- Таблицы public.* (те же, что использует сайт) ---------- */

@Serializable
data class Profile(
    val id: String? = null,
    val username: String = "",
    val bio: String? = null,
    val avatar: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class Post(
    val id: String,
    @SerialName("author_username") val author: String = "",
    @SerialName("author_avatar") val authorAvatar: String? = null,
    val content: String? = null,
    val image: String? = null,
    @SerialName("repost_from") val repostFrom: String? = null,
    val likes: Int = 0,
    val reposts: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class Comment(
    val id: String,
    @SerialName("post_id") val postId: String? = null,
    @SerialName("author_username") val author: String = "",
    @SerialName("author_avatar") val authorAvatar: String? = null,
    val text: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class ChatMessage(
    val id: String,
    val sender: String = "",
    val receiver: String = "",
    val text: String? = null,
    val image: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("forwarded_from") val forwardedFrom: String? = null,
)

@Serializable
data class Story(
    val id: String,
    @SerialName("author_username") val author: String = "",
    @SerialName("author_avatar") val authorAvatar: String? = null,
    val kind: String? = null,
    val image: String? = null,
    val url: String? = null,
    val caption: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class SkyNotification(
    val id: String,
    val actor: String = "",
    val kind: String = "",
    @SerialName("ref_kind") val refKind: String? = null,
    @SerialName("ref_id") val refId: String? = null,
    val snippet: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("read_at") val readAt: String? = null,
)

@Serializable
data class PostIdRow(@SerialName("post_id") val postId: String? = null)

@Serializable
data class SavedRow(val kind: String? = null, @SerialName("item_id") val itemId: String? = null)

@Serializable
data class FollowRow(val following: String? = null)

@Serializable
data class IdRow(val id: String? = null)

/* ---------- Модели для UI ---------- */

data class Conversation(
    val peer: String,
    val lastText: String,
    val lastAt: String?,
    val mine: Boolean,
    val unread: Int,
)

data class StoryGroup(val author: String, val avatar: String?, val items: List<Story>)

data class PostUi(
    val post: Post,
    val liked: Boolean,
    val reposted: Boolean,
    val saved: Boolean,
    val comments: Int,
    val likes: Int = post.likes,
    val reposts: Int = post.reposts,
)

data class ProfileStats(val posts: Int, val followers: Int, val following: Int)

enum class FeedFilter(val label: String) {
    All("Все"),
    Photo("Фото"),
    Following("Подписки"),
    Mine("Мои"),
    Reposts("Репосты"),
    Top("Топ"),
}
