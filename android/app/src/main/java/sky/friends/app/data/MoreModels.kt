package sky.friends.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/* ---------- net.moments ---------- */

@Serializable
data class Video(
    val id: String,
    @SerialName("author_username") val author: String = "",
    @SerialName("author_avatar") val authorAvatar: String? = null,
    val title: String? = null,
    val description: String? = null,
    val url: String = "",
    val thumb: String? = null,
    val duration: Double = 0.0,
    val orientation: String? = null,
    val likes: Int = 0,
    val views: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
) {
    /** Как isLong() на сайте. */
    val isLong: Boolean get() = orientation == "long" || duration > 75
}

data class VideoUi(val video: Video, val liked: Boolean, val saved: Boolean, val comments: Int, val likes: Int = video.likes)

@Serializable
data class VideoIdRow(@SerialName("video_id") val videoId: String? = null)

/* ---------- local.memes ---------- */

@Serializable
data class Meme(
    val id: String,
    @SerialName("author_username") val author: String = "",
    @SerialName("author_avatar") val authorAvatar: String? = null,
    val title: String = "",
    val image: String = "",
    val origin: String? = null,
    val meaning: String? = null,
    val lore: String? = null,
    val tag: String? = null,
    val likes: Int = 0,
    val reposts: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
)

data class MemeUi(
    val meme: Meme,
    val liked: Boolean,
    val reposted: Boolean,
    val saved: Boolean,
    val comments: Int,
    val likes: Int = meme.likes,
    val reposts: Int = meme.reposts,
)

@Serializable
data class MemeIdRow(@SerialName("meme_id") val memeId: String? = null)

@Serializable
data class LikesRow(val likes: Int = 0)

/* ---------- Опросы, просмотры, теги ---------- */

@Serializable
data class Poll(
    val id: String,
    @SerialName("post_id") val postId: String? = null,
    val question: String = "",
    val options: List<String> = emptyList(),
    val counts: List<Int> = emptyList(),
    @SerialName("created_by") val createdBy: String? = null,
)

data class PollUi(val poll: Poll, val my: Int?) {
    val total: Int get() = poll.counts.sum()
}

@Serializable
data class PollVoteRow(@SerialName("poll_id") val pollId: String = "", @SerialName("option_idx") val optionIdx: Int = 0)

@Serializable
data class CountRow(@SerialName("item_id") val itemId: String = "", val n: Long = 0)

@Serializable
data class TagRow(val tag: String = "", val n: Long = 0)

/* ---------- Новости ---------- */

@Serializable
data class NewsItem(
    val id: String,
    val title: String = "",
    val summary: String? = null,
    val link: String = "",
    val source: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
)

/* ---------- Сохранённое ---------- */

@Serializable
data class SavedFullRow(
    val kind: String = "",
    @SerialName("item_id") val itemId: String = "",
    @SerialName("created_at") val createdAt: String? = null,
)

/* ---------- Группы и каналы ---------- */

@Serializable
data class ChatGroup(
    val id: String,
    val name: String = "",
    val owner: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val description: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class ChatChannel(
    val id: String,
    val name: String = "",
    val owner: String = "",
    val handle: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val description: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class GroupMemberRow(
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("chat_groups") val group: ChatGroup? = null,
)

@Serializable
data class ChannelMemberRow(
    @SerialName("channel_id") val channelId: String? = null,
    @SerialName("chat_channels") val channel: ChatChannel? = null,
)

@Serializable
data class UsernameRow(val username: String = "")

@Serializable
data class SpaceMessage(
    val id: String,
    val sender: String = "",
    val text: String? = null,
    val image: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("edited_at") val editedAt: String? = null,
)

@Serializable
data class ChannelAdmin(
    @SerialName("channel_id") val channelId: String = "",
    val username: String = "",
    @SerialName("can_post") val canPost: Boolean = true,
    @SerialName("can_delete_messages") val canDelete: Boolean = false,
    @SerialName("can_edit_info") val canEditInfo: Boolean = false,
    @SerialName("can_add_members") val canAddMembers: Boolean = false,
)

@Serializable
data class InvitePreview(
    @SerialName("group_id") val groupId: String = "",
    val name: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val members: Long = 0,
    @SerialName("is_member") val isMember: Boolean = false,
)

enum class SpaceKind { Group, Channel }

/** Группа или канал в списке чатов. */
data class Space(
    val kind: SpaceKind,
    val id: String,
    val name: String,
    val owner: String,
    val avatar: String?,
    val handle: String? = null,
    val description: String? = null,
)

/* ---------- SkyToken: кошелёк, магазин, подарки, розыгрыши ---------- */

@Serializable
data class Wallet(
    val id: String,
    val name: String = "",
    val code: String = "",
    @SerialName("is_main") val isMain: Boolean = false,
    val balance: Double = 0.0,
    val week: Double = 0.0,
)

@Serializable
data class WalletTx(
    val t: String = "",
    val kind: String? = null,
    val note: String? = null,
    val amount: Double = 0.0,
    @SerialName("created_at") val createdAt: String? = null,
    val who: String? = null,
    val code: String? = null,
)

@Serializable
data class WalletOwner(
    val owner: String = "",
    val name: String = "",
    val code: String = "",
    @SerialName("is_main") val isMain: Boolean = false,
)

@Serializable
data class TransferResult(
    val ok: Boolean = false,
    val balance: Double = 0.0,
    val to: String? = null,
    @SerialName("to_name") val toName: String? = null,
    val amount: Double = 0.0,
)

@Serializable
data class ShopItem(
    val code: String,
    val kind: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val data: JsonObject? = null,
    val sort: Int = 0,
) {
    val emoji: String? get() = data?.get("emoji")?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
}

@Serializable
data class OwnedRow(@SerialName("item_code") val itemCode: String = "")

@Serializable
data class SkyStyle(
    val username: String = "",
    val frame: String? = null,
    val color: String? = null,
    val badge: String? = null,
)

@Serializable
data class Gift(
    val id: String,
    val item: String = "",
    val name: String = "",
    val emoji: String? = null,
    val price: Double = 0.0,
    val from: String? = null,
    val anonymous: Boolean = false,
    val message: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val sell: Double? = null,
)

@Serializable
data class StockGift(
    val id: String,
    val item: String = "",
    val name: String = "",
    val emoji: String? = null,
    val price: Double = 0.0,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class Giveaway(
    val id: String,
    val creator: String = "",
    val title: String = "",
    val prize: Double = 0.0,
    val winners: Int = 1,
    @SerialName("ends_at") val endsAt: String? = null,
    val status: String = "",
    val active: Boolean = false,
    val entries: Long = 0,
    val joined: Boolean = false,
    val result: JsonElement? = null,
)

/* ---------- Админ-панель ---------- */

@Serializable
data class AdminCounts(val users: Int = 0, val posts: Int = 0, val videos: Int = 0)

@Serializable
data class AdminUser(
    val username: String = "",
    val bio: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("ban_until") val banUntil: String? = null,
    @SerialName("mute_until") val muteUntil: String? = null,
)

@Serializable
data class AdminOverview(
    val counts: AdminCounts? = null,
    val posts: List<Post> = emptyList(),
    val users: List<AdminUser> = emptyList(),
)

@Serializable
data class Report(
    val id: String,
    val reason: String = "",
    val reporter: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("post_id") val postId: String? = null,
    val posts: Post? = null,
)

@Serializable
data class BlockList(val blocked: List<String> = emptyList())
