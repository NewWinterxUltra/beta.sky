package sky.friends.app.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant

private inline fun <reified T> decodeJson(s: String): T = SkyJson.decodeFromString(s)

/** RPC с понятной ошибкой: текст из `raise exception` показываем пользователю. */
private suspend fun SupabaseClient.rpcOrUserError(name: String, body: JsonElement): String =
    try {
        rpc(name, body)
    } catch (e: ApiException) {
        throw AuthError(e.serverMessage ?: "Операция не выполнена")
    }

/* ============================================================
 *  Группы и каналы
 * ============================================================ */
class SpacesApi(private val c: SupabaseClient, private val store: SessionStore) {

    private val me: String? get() = if (store.session != null) store.profile?.username else null
    private fun requireMe(): String = me ?: throw AuthError("Войди в аккаунт")

    private fun table(kind: SpaceKind) = if (kind == SpaceKind.Group) "chat_group_messages" else "chat_channel_messages"
    private fun key(kind: SpaceKind) = if (kind == SpaceKind.Group) "group_id" else "channel_id"

    suspend fun mySpaces(): List<Space> {
        val m = enc(requireMe())
        val groups: List<GroupMemberRow> = decodeJson(
            c.get("chat_group_members?select=group_id,chat_groups(id,name,owner,created_at,avatar_url)&username=eq.$m")
        )
        val channels: List<ChannelMemberRow> = decodeJson(
            c.get("chat_channel_members?select=channel_id,chat_channels(id,name,owner,created_at,avatar_url,handle)&username=eq.$m")
        )
        return groups.mapNotNull { it.group }.map { Space(SpaceKind.Group, it.id, it.name, it.owner, it.avatarUrl, description = it.description) } +
            channels.mapNotNull { it.channel }.map {
                Space(SpaceKind.Channel, it.id, it.name, it.owner, it.avatarUrl, it.handle, it.description)
            }
    }

    suspend fun createGroup(name: String, description: String, avatar: String?): Space {
        val m = requireMe()
        val json = c.insert("chat_groups", buildJsonArray {
            addJsonObject {
                put("name", name); put("owner", m); put("description", description)
                if (avatar != null) put("avatar_url", avatar) else put("avatar_url", JsonNull)
            }
        }, returning = true)
        val g = decodeJson<List<ChatGroup>>(json).first()
        try {
            c.insert("chat_group_members", buildJsonArray { addJsonObject { put("group_id", g.id); put("username", m) } })
        } catch (e: Exception) {
            runCatching { c.delete("chat_groups?id=eq.${enc(g.id)}") }
            throw e
        }
        return Space(SpaceKind.Group, g.id, g.name, g.owner, g.avatarUrl, description = g.description)
    }

    suspend fun createChannel(name: String, handle: String, description: String, avatar: String?): Space {
        val m = requireMe()
        val h = handle.trim().removePrefix("@").lowercase()
        if (!Regex("^[a-z0-9_]{4,32}$").matches(h)) throw AuthError("Тег: латиница, цифры и _, от 4 до 32 символов")
        val json = try {
            c.insert("chat_channels", buildJsonArray {
                addJsonObject {
                    put("name", name); put("owner", m); put("handle", h); put("description", description)
                    if (avatar != null) put("avatar_url", avatar) else put("avatar_url", JsonNull)
                }
            }, returning = true)
        } catch (e: ApiException) {
            if (e.errorCode == "23505" || e.code == 409) throw AuthError("Этот тег уже занят")
            throw e
        }
        val ch = decodeJson<List<ChatChannel>>(json).first()
        c.insert("chat_channel_members", buildJsonArray { addJsonObject { put("channel_id", ch.id); put("username", m) } })
        return Space(SpaceKind.Channel, ch.id, ch.name, ch.owner, ch.avatarUrl, ch.handle, ch.description)
    }

    suspend fun members(space: Space): List<String> {
        val t = if (space.kind == SpaceKind.Group) "chat_group_members" else "chat_channel_members"
        return decodeJson<List<UsernameRow>>(c.get("$t?select=username&${key(space.kind)}=eq.${enc(space.id)}")).map { it.username }
    }

    suspend fun leave(space: Space) {
        val m = enc(requireMe())
        val t = if (space.kind == SpaceKind.Group) "chat_group_members" else "chat_channel_members"
        c.delete("$t?${key(space.kind)}=eq.${enc(space.id)}&username=eq.$m")
    }

    suspend fun deleteSpace(space: Space) {
        val m = enc(requireMe())
        val t = if (space.kind == SpaceKind.Group) "chat_groups" else "chat_channels"
        c.delete("$t?id=eq.${enc(space.id)}&owner=eq.$m")
    }

    suspend fun messages(space: Space): List<SpaceMessage> =
        decodeJson<List<SpaceMessage>>(
            c.get("${table(space.kind)}?select=*&${key(space.kind)}=eq.${enc(space.id)}&order=created_at.desc&limit=150")
        ).sortedBy { epochMillis(it.createdAt) }

    suspend fun send(space: Space, text: String, image: String?): SpaceMessage {
        val m = requireMe()
        val json = c.insert(table(space.kind), buildJsonArray {
            addJsonObject {
                put(key(space.kind), space.id); put("sender", m); put("text", text); put("image", image ?: "")
            }
        }, returning = true)
        return decodeJson<List<SpaceMessage>>(json).first()
    }

    suspend fun deleteMessage(space: Space, id: String) = c.delete("${table(space.kind)}?id=eq.${enc(id)}")

    suspend fun editMessage(space: Space, id: String, text: String) =
        c.update("${table(space.kind)}?id=eq.${enc(id)}", buildJsonObject {
            put("text", text); put("edited_at", Instant.now().toString())
        })

    /** Права текущего пользователя в канале (null — не админ). */
    suspend fun myChannelAdmin(channelId: String): ChannelAdmin? {
        val m = me ?: return null
        return runCatching {
            decodeJson<List<ChannelAdmin>>(c.get("chat_channel_admins?select=*&channel_id=eq.${enc(channelId)}&username=eq.${enc(m)}&limit=1"))
                .firstOrNull()
        }.getOrNull()
    }

    suspend fun channelAdmins(channelId: String): List<ChannelAdmin> =
        decodeJson(c.get("chat_channel_admins?select=*&channel_id=eq.${enc(channelId)}&order=created_at.asc"))

    suspend fun addChannelAdmin(channelId: String, username: String) {
        val m = requireMe()
        c.insert("chat_channel_admins", buildJsonArray {
            addJsonObject {
                put("channel_id", channelId); put("username", username); put("granted_by", m)
                put("can_post", true); put("can_delete_messages", false); put("can_edit_info", false); put("can_add_members", false)
            }
        })
    }

    suspend fun removeChannelAdmin(channelId: String, username: String) =
        c.delete("chat_channel_admins?channel_id=eq.${enc(channelId)}&username=eq.${enc(username)}")

    suspend fun subscribers(channelId: String): Int =
        c.count("chat_channel_members?select=username&channel_id=eq.${enc(channelId)}")

    suspend fun searchChannels(query: String): List<ChatChannel> {
        val q = query.trim().removePrefix("@").lowercase().replace(Regex("[\\\\%_*]"), "")
        if (q.isEmpty()) return emptyList()
        return decodeJson(
            c.get("chat_channels?select=id,name,handle,avatar_url,owner,description&handle=not.is.null&handle=ilike.${enc("$q*")}&limit=8")
        )
    }

    suspend fun isChannelMember(channelId: String): Boolean {
        val m = me ?: return false
        return decodeJson<List<UsernameRow>>(
            c.get("chat_channel_members?select=username&channel_id=eq.${enc(channelId)}&username=eq.${enc(m)}&limit=1")
        ).isNotEmpty()
    }

    suspend fun subscribe(channelId: String) {
        val m = requireMe()
        try {
            c.insert("chat_channel_members", buildJsonArray { addJsonObject { put("channel_id", channelId); put("username", m) } })
        } catch (e: ApiException) {
            if (e.code != 409) throw e
        }
    }

    /** Пригласительная ссылка в группу (как на сайте: <сайт>#join=<токен>). */
    suspend fun inviteLink(groupId: String, reset: Boolean): String {
        val token = try {
            decodeJson<String>(c.rpc("chat_group_invite_link", buildJsonObject { put("p_group", groupId); put("p_reset", reset) }))
        } catch (e: ApiException) {
            throw AuthError(if (e.errorCode == "42501") "Ссылку может создать только создатель группы" else "Не удалось получить ссылку")
        }
        return SupabaseConfig.SITE + "#join=" + token
    }

    suspend fun invitePreview(token: String): InvitePreview? =
        runCatching {
            decodeJson<List<InvitePreview>>(c.rpc("chat_group_invite_preview", buildJsonObject { put("p_token", token) })).firstOrNull()
        }.getOrNull()

    suspend fun join(token: String) {
        c.rpcOrUserError("chat_group_join", buildJsonObject { put("p_token", token) })
    }
}

/* ============================================================
 *  SkyToken: кошельки, переводы, магазин, подарки, розыгрыши
 * ============================================================ */
class WalletApi(private val c: SupabaseClient, private val store: SessionStore) {

    private val me: String? get() = if (store.session != null) store.profile?.username else null
    private fun requireMe(): String = me ?: throw AuthError("Войди в аккаунт")

    suspend fun myWallets(): List<Wallet> = decodeJson(c.rpcOrUserError("sky_my_wallets", buildJsonObject { }))

    suspend fun openWallet(name: String?): Wallet =
        decodeJson(c.rpcOrUserError("sky_open_wallet", buildJsonObject {
            if (name.isNullOrBlank()) put("p_name", JsonNull) else put("p_name", name.trim())
        }))

    suspend fun history(walletId: String): List<WalletTx> =
        decodeJson(c.rpcOrUserError("sky_history", buildJsonObject { put("p_wallet", walletId) }))

    /** Ник или номер кошелька → владелец; null, если не найден. */
    suspend fun resolve(to: String): WalletOwner? {
        val raw = c.rpcOrUserError("sky_resolve", buildJsonObject { put("p_to", to.trim().removePrefix("@")) })
        if (raw.isBlank() || raw == "null") return null
        return runCatching { decodeJson<WalletOwner>(raw) }.getOrNull()?.takeIf { it.owner.isNotBlank() }
    }

    suspend fun transfer(fromWallet: String, to: String, amount: Double, note: String?): TransferResult {
        requireMe()
        return decodeJson(c.rpcOrUserError("sky_transfer", buildJsonObject {
            put("p_from", fromWallet)
            put("p_to", to.trim().removePrefix("@"))
            put("p_amount", Math.round(amount * 100) / 100.0)
            if (note.isNullOrBlank()) put("p_note", JsonNull) else put("p_note", note.trim())
        }))
    }

    suspend fun items(): List<ShopItem> = decodeJson(c.get("sky_items?select=code,kind,name,price,data,sort&order=sort.asc"))

    suspend fun owned(): Set<String> {
        val m = me ?: return emptySet()
        return decodeJson<List<OwnedRow>>(c.get("sky_owned?select=item_code&username=eq.${enc(m)}")).map { it.itemCode }.toSet()
    }

    suspend fun style(username: String): SkyStyle? =
        decodeJson<List<SkyStyle>>(c.get("sky_style?select=username,frame,color,badge&username=eq.${enc(username)}&limit=1")).firstOrNull()

    suspend fun buy(walletId: String, item: String) {
        c.rpcOrUserError("sky_buy", buildJsonObject { put("p_wallet", walletId); put("p_item", item) })
    }

    /** kind: frame | color | badge; item = null — снять. */
    suspend fun equip(kind: String, item: String?) {
        c.rpcOrUserError("sky_equip", buildJsonObject {
            put("p_kind", kind); if (item == null) put("p_item", JsonNull) else put("p_item", item)
        })
    }

    suspend fun boost(walletId: String, postId: String) {
        c.rpcOrUserError("sky_boost", buildJsonObject { put("p_wallet", walletId); put("p_post", postId) })
    }

    suspend fun buyGift(walletId: String, item: String) {
        c.rpcOrUserError("sky_buy_gift", buildJsonObject { put("p_wallet", walletId); put("p_item", item) })
    }

    suspend fun myGiftStock(): List<StockGift> = decodeJson(c.rpcOrUserError("sky_my_gift_stock", buildJsonObject { }))

    suspend fun giveGift(stockId: String, to: String, message: String?, anonymous: Boolean) {
        c.rpcOrUserError("sky_give_gift", buildJsonObject {
            put("p_stock", stockId.toLong())
            put("p_to", to.trim().removePrefix("@"))
            if (message.isNullOrBlank()) put("p_message", JsonNull) else put("p_message", message.trim())
            put("p_anonymous", anonymous)
        })
    }

    suspend fun userGifts(username: String): List<Gift> =
        runCatching {
            decodeJson<List<Gift>>(c.rpc("sky_user_gifts", buildJsonObject { put("p_username", username) }))
        }.getOrDefault(emptyList())

    suspend fun sellGift(giftId: String): Double {
        val raw = c.rpcOrUserError("sky_sell_gift", buildJsonObject { put("p_gift", giftId.toLong()) })
        return runCatching {
            SkyJson.parseToJsonElement(raw).jsonObject["amount"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
        }.getOrNull() ?: 0.0
    }

    suspend fun giveaways(): List<Giveaway> =
        runCatching { decodeJson<List<Giveaway>>(c.rpc("sky_giveaways_list", buildJsonObject { })) }.getOrDefault(emptyList())

    suspend fun joinGiveaway(id: String) {
        c.rpcOrUserError("sky_giveaway_join", buildJsonObject { put("p_id", id.toLong()) })
    }

    suspend fun createGiveaway(walletId: String, title: String, prize: Double, winners: Int, hours: Int) {
        c.rpcOrUserError("sky_giveaway_create", buildJsonObject {
            put("p_wallet", walletId); put("p_title", title); put("p_prize", prize)
            put("p_winners", winners); put("p_hours", hours)
        })
    }
}

/* ============================================================
 *  Админ-панель (через edge function anonet-auth, как на сайте)
 * ============================================================ */
class AdminApi(private val c: SupabaseClient, private val store: SessionStore) {

    val isAdmin: Boolean get() = store.role == "admin" && store.session != null

    private suspend fun action(name: String, build: JsonObjectBuilder.() -> Unit = {}): String {
        val r = c.invokeFunctionAuthed("anonet-auth", buildJsonObject { put("action", name); build() })
        if (!r.ok) {
            val code = runCatching { SkyJson.parseToJsonElement(r.body).jsonObject["error"]?.jsonPrimitive?.contentOrNull }.getOrNull()
            throw AuthError(
                when (code) {
                    "cannot_delete_admin" -> "Нельзя удалить аккаунт администратора"
                    "forbidden", "not_admin" -> "Нет прав администратора"
                    else -> "Ошибка сервера" + (code?.let { " ($it)" } ?: "")
                }
            )
        }
        return r.body
    }

    private fun okOf(body: String): Boolean =
        runCatching { SkyJson.parseToJsonElement(body).jsonObject["ok"]?.jsonPrimitive?.booleanOrNull }.getOrNull() == true

    suspend fun overview(): AdminOverview = decodeJson(action("admin_overview"))

    suspend fun deletePost(postId: String) {
        if (!okOf(action("admin_delete_post") { put("post_id", postId) })) throw AuthError("Не удалось удалить публикацию")
    }

    /** mode: "ban" | "mute"; hours: 24 или 876000 (пермач) */
    suspend fun moderate(username: String, mode: String, enabled: Boolean, hours: Int) {
        val body = action("admin_set_moderation") {
            put("target_username", username); put("mode", mode); put("enabled", enabled)
            put("duration_hours", hours); put("reason", "Нарушение правил")
        }
        if (!okOf(body)) throw AuthError("Не удалось применить ограничение")
    }

    suspend fun deleteUser(username: String) {
        if (!okOf(action("admin_delete_user") { put("target_username", username) })) throw AuthError("Не удалось удалить аккаунт")
    }

    suspend fun reports(): List<Report> =
        decodeJson(c.get("reports?select=id,reason,reporter,created_at,post_id,posts(id,author_username,content,image)&status=eq.open&order=created_at.desc&limit=50"))

    suspend fun resolveReport(id: String) {
        val m = store.profile?.username ?: return
        c.update("reports?id=eq.${enc(id)}", buildJsonObject { put("status", "resolved"); put("resolved_by", m) })
    }
}
