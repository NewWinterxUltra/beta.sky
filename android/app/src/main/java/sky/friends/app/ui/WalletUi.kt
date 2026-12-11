package sky.friends.app.ui

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import sky.friends.app.Api
import sky.friends.app.Giveaway
import sky.friends.app.Gift
import sky.friends.app.Hist
import sky.friends.app.Item
import sky.friends.app.Net
import sky.friends.app.Post
import sky.friends.app.Repo
import sky.friends.app.Wallet

object WalletStore { var cur = 0 }

private fun prettyCode(c: String) = c.chunked(4).joinToString(" ")
private fun icon(k: String) = mapOf("first_post" to "✍️", "likes_10" to "❤️", "followers" to "👥", "top_day" to "🏆", "top_week" to "👑", "in" to "💸", "out" to "↗️",
    "shop" to "🛍", "boost" to "🚀", "gift" to "🎁", "gift_sold" to "🎁", "giveaway" to "🎉", "refund" to "↩️")[k] ?: "✦"

@Composable
private fun WalletCard(w: Wallet) {
    Column(Modifier.fillMaxWidth().aspectRatio(1.65f).clip(RoundedCornerShape(32.dp))
        .background(Brush.linearGradient(if (w.main) listOf(Color(0xFF1F55D6), Color(0xFF3F7CF0), Color(0xFF79AEFF)) else listOf(Color(0xFF5B2BD8), Color(0xFF8A4DF0), Color(0xFFD08BFF))))
        .padding(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("✦ SkyToken", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Text(w.name, color = Color.White.copy(alpha = .85f), fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.weight(1f))
        Text(amt(w.balance), color = Color.White, fontWeight = FontWeight.Black, fontSize = 38.sp)
        if (w.week > 0) Text("+${amt(w.week)} за неделю", color = Color.White.copy(alpha = .85f))
        Spacer(Modifier.height(8.dp))
        Text(prettyCode(w.code), color = Color.White.copy(alpha = .9f), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
    }
}

@Composable
fun WalletPage() {
    val ws = remember { mutableStateListOf<Wallet>() }; val hist = remember { mutableStateListOf<Hist>() }
    var loading by remember { mutableStateOf(true) }; var sheet by remember { mutableStateOf("") }; var refresh by remember { mutableStateOf(0) }
    val toast = toaster(); val cs = MaterialTheme.colorScheme
    LaunchedEffect(refresh) { try { val l = Api.wallets(); ws.clear(); ws.addAll(l) } catch (e: Exception) { toast(e.message ?: "Ошибка") }; loading = false }
    val pager = rememberPagerState(WalletStore.cur) { ws.size }
    val w = ws.getOrNull(pager.currentPage)
    LaunchedEffect(w?.id, refresh) { WalletStore.cur = pager.currentPage; hist.clear(); if (w != null) try { hist.addAll(Api.history(w.id)) } catch (_: Exception) {} }
    Page("Кошелёк") {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (loading) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            item { HorizontalPager(pager, pageSpacing = 12.dp, modifier = Modifier.stagger(0, "wc")) { i -> WalletCard(ws[i]) } }
            item {
                Row(Modifier.fillMaxWidth().stagger(1, "wa"), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Act("Пополнить", Icons.Rounded.Add, true) { sheet = "top" }
                    Act("Перевести", Icons.AutoMirrored.Rounded.CallMade) { sheet = "send" }
                    Act("QR-код", Icons.Rounded.QrCode2) { sheet = "qr" }
                    if (ws.size < 2) Act("Ещё кошелёк", Icons.Rounded.AddCard) { sheet = "new" }
                }
            }
            item {
                Row(Modifier.stagger(2, "wt"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WTile("🛍", "Магазин", "рамки, цвета, значки", cs.primaryContainer, cs.onPrimaryContainer, Modifier.weight(1f)) { Nav.go(Route.Shop) }
                    WTile("🎁", "Подарки", "купить и подарить", cs.tertiaryContainer, cs.onTertiaryContainer, Modifier.weight(1f)) { Nav.go(Route.Gifts) }
                    WTile("🎉", "Розыгрыши", "разыграй SkyToken", cs.secondaryContainer, cs.onSecondaryContainer, Modifier.weight(1f)) { Nav.go(Route.Giveaways) }
                }
            }
            item { Text("История · ${w?.name ?: ""}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp, start = 4.dp)) }
            if (!loading && hist.isEmpty()) item { Empty("Операций пока нет") }
            itemsIndexed(hist) { i, h ->
                Row(Modifier.stagger(i, "h${w?.id}$i").fillMaxWidth().clip(groupShape(i, hist.size)).background(cs.surfaceContainerLow).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) { Text(icon(h.kind), fontSize = 18.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { Text(h.title, fontWeight = FontWeight.SemiBold); Text(h.sub, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) }
                    Text((if (h.amount < 0) "" else "+") + amt(h.amount), fontWeight = FontWeight.Bold, color = if (h.amount < 0) cs.error else cs.primary)
                }
            }
        }
    }
    when (sheet) {
        "top" -> Sheet({ sheet = "" }) {
            Text("Как пополнить", style = MaterialTheme.typography.headlineSmall)
            listOf(Triple("❤️ Лайк на твой пост или видео", "от другого человека", "+0,25"), Triple("💬 Комментарий к твоему посту", "", "+0,5"),
                Triple("👤 Новый подписчик", "", "+2"), Triple("✍️ Первый пост, первое видео", "первая история — +5", "+10"),
                Triple("🔥 Пост набрал 5 лайков", "10 лайков — ещё +15", "+5"), Triple("🏆 Самый популярный пост дня", "итоги в 00:05 по Москве", "+10"),
                Triple("👑 Самый популярный пост недели", "по понедельникам", "+50"), Triple("💸 Перевод от друга", "попроси у друга перевод на номер кошелька", "")).forEach { (a, sub, b) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(a); if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) }
                    Text(b, color = cs.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        "send" -> if (w != null) TransferSheet(w) { sheet = ""; refresh++ }
        "qr" -> if (w != null) ReceiveSheet(w) { sheet = "" }
        "new" -> NewWalletSheet { sheet = ""; refresh++ }
    }
}

@Composable
private fun Act(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, primary: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MorphIcon(onClick, size = 64.dp, container = if (primary) cs.primary else cs.secondaryContainer, content = if (primary) cs.onPrimary else cs.onSecondaryContainer) { Icon(icon, label) }
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun WTile(e: String, t: String, s: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(26.dp)).background(bg).clickable(onClick = onClick).padding(14.dp)) {
        Text(e, fontSize = 28.sp); Text(t, color = fg, fontWeight = FontWeight.Bold); Text(s, color = fg.copy(alpha = .75f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun TransferSheet(from: Wallet, onDone: () -> Unit) {
    val scope = rememberCoroutineScope(); val toast = toaster(); val cs = MaterialTheme.colorScheme
    var code by remember { mutableStateOf("") }; var sum by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    var to by remember { mutableStateOf<JSONObject?>(null) }; var step by remember { mutableStateOf(0) }; var busy by remember { mutableStateOf(false) }; var res by remember { mutableStateOf<JSONObject?>(null) }
    val raw = code.uppercase().filter { it.isLetterOrDigit() }
    LaunchedEffect(raw) { to = null; if (raw.length == 24) try { to = Api.resolve(raw) } catch (_: Exception) {} }
    val v = sum.replace(",", ".").replace(" ", "").toDoubleOrNull() ?: 0.0
    Sheet(onDone) {
        when (step) {
            0 -> {
                Text("Перевод", style = MaterialTheme.typography.headlineSmall)
                Text("с «${from.name}» · на балансе ${amt(from.balance)}", color = cs.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Input(prettyCode(raw), { code = it }, "Номер кошелька: FSKY ….")
                Text(when { raw.length < 24 -> "Попроси у друга номер кошелька или QR-код"; to == null -> "Такого кошелька нет"; else -> "Получатель: @${to!!.optString("owner")} · «${to!!.optString("name")}»" },
                    color = if (to != null) cs.primary else cs.onSurfaceVariant, modifier = Modifier.padding(6.dp))
                Input(sum, { sum = it.filter { c -> c.isDigit() || c == ',' || c == '.' } }, "Сумма")
                Spacer(Modifier.height(8.dp)); Input(note, { note = it.take(80) }, "Комментарий (необязательно)")
                Spacer(Modifier.height(12.dp))
                MorphButton({ when { to == null -> toast("Проверь номер кошелька"); v <= 0 -> toast("Укажи сумму"); v > from.balance -> toast("Не хватает SkyToken"); else -> step = 1 } }, Modifier.fillMaxWidth()) { Text("Дальше") }
            }
            1 -> {
                Text("Подтверди перевод", style = MaterialTheme.typography.headlineSmall)
                Text("${amt(v)} SkyToken → @${to?.optString("owner")}", style = MaterialTheme.typography.titleLarge, color = cs.primary, modifier = Modifier.padding(vertical = 10.dp))
                Text("Кошелёк ${prettyCode(raw)}", color = cs.onSurfaceVariant); if (note.isNotBlank()) Text("«$note»", color = cs.onSurfaceVariant)
                Text("Отменить перевод будет нельзя.", color = cs.error, modifier = Modifier.padding(vertical = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MorphButton({ step = 0 }, Modifier.weight(1f), container = cs.surfaceContainerHigh, content = cs.onSurface) { Text("Назад") }
                    MorphButton({ if (busy) return@MorphButton; busy = true
                        scope.launch { try { res = Api.transfer(from.id, raw, v, note); step = 2 } catch (e: Exception) { toast(e.message ?: "Ошибка"); busy = false } }
                    }, Modifier.weight(1f)) { Text(if (busy) "Переводим…" else "Перевести") }
                }
            }
            else -> {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("✅", fontSize = 56.sp); Text("Перевод выполнен", style = MaterialTheme.typography.headlineSmall)
                    val tx = res?.optLong("tx", 0) ?: 0
                    if (tx > 0) Text("Операция № ${tx.toString().padStart(6, '0')}", color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp)); MorphButton(onDone, Modifier.fillMaxWidth()) { Text("Готово") }
                }
            }
        }
    }
}

@Composable
private fun ReceiveSheet(w: Wallet, onDone: () -> Unit) {
    val ctx = LocalContext.current; val link = "https://newwinterxultra.github.io/beta.sky/#pay=${w.code}"
    val bmp = remember(w.code) { qr(link).asImageBitmap() }
    Sheet(onDone) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Получить SkyToken", style = MaterialTheme.typography.headlineSmall)
            Text("Друг сканирует камерой — откроется перевод тебе", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Image(bmp, "QR-код", Modifier.size(240.dp).clip(RoundedCornerShape(24.dp)).background(Color.White).padding(10.dp))
            Spacer(Modifier.height(10.dp))
            Text(prettyCode(w.code), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            MorphButton({ ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Мой кошелёк SkyToken: ${prettyCode(w.code)}\n$link"), "Поделиться")) }, Modifier.fillMaxWidth()) { Text("Поделиться номером") }
        }
    }
}

@Composable
private fun NewWalletSheet(onDone: () -> Unit) {
    val scope = rememberCoroutineScope(); val toast = toaster(); var name by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    Sheet(onDone) {
        Text("Второй кошелёк", style = MaterialTheme.typography.headlineSmall); Text("Со своим номером — например, копилка", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp)); Input(name, { name = it.take(24) }, "Название, например «Копилка»"); Spacer(Modifier.height(12.dp))
        MorphButton({ if (busy) return@MorphButton; busy = true; scope.launch { try { Api.openWallet(name.trim()); toast("Кошелёк открыт"); onDone() } catch (e: Exception) { toast(e.message ?: "Ошибка"); busy = false } } }, Modifier.fillMaxWidth()) { Text("Открыть") }
    }
}

/** Окно оплаты: с какого кошелька, цена, подтверждение */
@Composable
fun PaySheet(title: String, what: String, price: Double, onDismiss: () -> Unit, pay: suspend (String) -> Unit) {
    val scope = rememberCoroutineScope(); val toast = toaster(); val cs = MaterialTheme.colorScheme
    val ws = remember { mutableStateListOf<Wallet>() }; var sel by remember { mutableStateOf(0) }; var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { try { ws.addAll(Api.wallets()) } catch (_: Exception) {} }
    val w = ws.getOrNull(sel)
    Sheet(onDismiss) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(what, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
        Text("${amt(price)} SkyToken", style = MaterialTheme.typography.headlineMedium, color = cs.primary)
        Spacer(Modifier.height(8.dp))
        if (ws.size > 1) Seg(ws.map { it.name }, sel) { sel = it }
        Text(if (w == null) "Загружаем кошелёк…" else "С кошелька «${w.name}» · на балансе ${amt(w.balance)}", color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        if (w != null && w.balance < price) Text("Не хватает ${amt(price - w.balance)} SkyToken", color = cs.error)
        Spacer(Modifier.height(8.dp))
        MorphButton({ if (busy || w == null || w.balance < price) return@MorphButton; busy = true
            scope.launch { try { pay(w.id); onDismiss() } catch (e: Exception) { toast(e.message ?: "Ошибка"); busy = false } } },
            Modifier.fillMaxWidth(), enabled = w != null && w.balance >= price && !busy) { Text(if (busy) "Оплачиваем…" else "Оплатить") }
    }
}

// ===================== магазин =====================
@Composable
fun ShopPage() {
    val items = remember { mutableStateListOf<Item>() }; var owned by remember { mutableStateOf(setOf<String>()) }; var style by remember { mutableStateOf(JSONObject()) }
    var tab by remember { mutableStateOf(0) }; var buy by remember { mutableStateOf<Item?>(null) }; var boost by remember { mutableStateOf<Post?>(null) }
    val posts = remember { mutableStateListOf<Post>() }; val scope = rememberCoroutineScope(); val toast = toaster(); val cs = MaterialTheme.colorScheme
    suspend fun load() { try { val l = Api.items(); items.clear(); items.addAll(l); owned = Api.owned(); style = Api.style() } catch (e: Exception) { toast(e.message ?: "Ошибка") } }
    LaunchedEffect(Unit) { load(); try { posts.addAll(Api.userPosts(Net.me)) } catch (_: Exception) {} }
    Page("Магазин SkyToken") {
        Seg(listOf("Оформление", "Продвижение", "Реакции"), tab, Modifier.padding(12.dp)) { tab = it }
        when (tab) {
            0 -> LazyVerticalGrid(GridCells.Adaptive(104.dp), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("frame" to "Рамка аватарки", "color" to "Цвет ника", "badge" to "Значок у ника").forEach { (k, t) ->
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { Text(t, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                    items(items.filter { it.kind == k }, key = { it.code }) { it2 ->
                        val own = owned.contains(it2.code); val on = style.optString(k) == it2.code
                        Column(Modifier.clip(RoundedCornerShape(if (on) 16.dp else 24.dp)).background(if (on) cs.primaryContainer else cs.surfaceContainerLow)
                            .clickable {
                                if (!own) buy = it2
                                else scope.launch { try { Api.equip(k, if (on) null else it2.code); style = Api.style() } catch (e: Exception) { toast(e.message ?: "Ошибка") } }
                            }.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(it2.data.optString("emoji").ifEmpty { when (k) { "frame" -> "🖼"; "color" -> "🎨"; else -> "✦" } }, fontSize = 28.sp)
                            Text(it2.name, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1)
                            Text(if (on) "Надето ✓" else if (own) "Надеть" else "✦ ${amt(it2.price)}", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                        }
                    }
                }
            }
            1 -> LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text("Поднятый пост 24 часа показывается первым в Ленте с пометкой «🚀 Продвигается».", color = cs.onSurfaceVariant, modifier = Modifier.padding(4.dp)) }
                if (posts.isEmpty()) item { Empty("У тебя пока нет постов") }
                items(posts, key = { it.id }) { p ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainerLow).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.text.ifBlank { "📷 Фото" }, maxLines = 2, modifier = Modifier.weight(1f))
                        MorphButton({ boost = p }, height = 44.dp) { Text("Поднять") }
                    }
                }
            }
            else -> {
                val pack = items.firstOrNull { it.code == "reactions_pack" }
                Column(Modifier.padding(16.dp)) {
                    val em = pack?.data?.optJSONArray("emojis")
                    Text((0 until (em?.length() ?: 0)).joinToString("  ") { em!!.getString(it) }, fontSize = 30.sp, lineHeight = 44.sp)
                    Text("10 особых реакций для сообщений в чатах на сайте.", color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
                    if (owned.contains("reactions_pack")) Text("Набор куплен ✓", color = cs.primary, fontWeight = FontWeight.Bold)
                    else if (pack != null) MorphButton({ buy = pack }, Modifier.fillMaxWidth()) { Text("Купить за ${amt(pack.price)} SkyToken") }
                }
            }
        }
    }
    buy?.let { it2 -> PaySheet("Покупка", "«${it2.name}»", it2.price, { buy = null }) { w -> Api.buy(w, it2.code); toast("Куплено!"); load() } }
    boost?.let { p -> val price = items.firstOrNull { it.code == "boost_24" }?.price ?: 10.0
        PaySheet("Поднять пост", "Первым в Ленте на 24 часа", price, { boost = null }) { w -> Api.boost(w, p.id); toast("Пост поднят 🚀") } }
}

// ===================== подарки =====================
@Composable
fun GiftsPage() {
    var tab by remember { mutableStateOf(0) }; val items = remember { mutableStateListOf<Item>() }; val stock = remember { mutableStateListOf<JSONObject>() }; val got = remember { mutableStateListOf<Gift>() }
    var buy by remember { mutableStateOf<Item?>(null) }; var give by remember { mutableStateOf<JSONObject?>(null) }; var refresh by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope(); val toast = toaster(); val cs = MaterialTheme.colorScheme
    LaunchedEffect(refresh) {
        try { if (items.isEmpty()) items.addAll(Api.items().filter { it.kind == "gift" }) } catch (_: Exception) {}
        try { stock.clear(); stock.addAll(Api.giftStock()) } catch (_: Exception) {}
        try { got.clear(); got.addAll(Api.gifts(Net.me)) } catch (_: Exception) {}
    }
    Page("Подарки") {
        Seg(listOf("Купить", "Мои · ${stock.size}", "Полученные"), tab, Modifier.padding(12.dp)) { tab = it }
        LazyVerticalGrid(GridCells.Adaptive(104.dp), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (tab) {
                0 -> items(items, key = { it.code }) { g ->
                    Column(Modifier.clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainerLow).clickable { buy = g }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(g.data.optString("emoji"), fontSize = 38.sp); Text(g.name, fontWeight = FontWeight.SemiBold); Text("✦ ${amt(g.price)}", color = cs.primary, style = MaterialTheme.typography.labelMedium)
                    }
                }
                1 -> { if (stock.isEmpty()) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { Empty("Пока пусто — купи подарок во вкладке «Купить»") }
                    items(stock, key = { it.optLong("id") }) { s ->
                        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(cs.tertiaryContainer).clickable { give = s }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(s.optString("emoji"), fontSize = 38.sp); Text(s.optString("name"), fontWeight = FontWeight.SemiBold, color = cs.onTertiaryContainer); Text("Подарить", color = cs.onTertiaryContainer, style = MaterialTheme.typography.labelMedium)
                        }
                    } }
                else -> { if (got.isEmpty()) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { Empty("Тебе пока ничего не дарили") }
                    items(got, key = { it.id }) { g ->
                        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainerLow).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(g.emoji, fontSize = 36.sp); Text(g.name, fontWeight = FontWeight.SemiBold)
                            Text(if (g.from.isEmpty()) "анонимно" else "от @${g.from}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            if (g.message.isNotBlank()) Text("«${g.message}»", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                            if (g.sell > 0) Text("Обменять на ${amt(g.sell)}", color = cs.primary, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(50))
                                .clickable { scope.launch { try { val r = Api.sellGift(g.id); toast("+${amt(r.optDouble("amount"))} SkyToken"); refresh++ } catch (e: Exception) { toast(e.message ?: "Ошибка") } } }.padding(6.dp))
                        }
                    } }
            }
        }
    }
    buy?.let { g -> PaySheet("Покупка подарка", "${g.data.optString("emoji")} «${g.name}» — попадёт во вкладку «Мои»", g.price, { buy = null }) { w -> Api.buyGift(w, g.code); toast("Подарок куплен"); refresh++; tab = 1 } }
    give?.let { s -> GiveSheet(s) { give = null; refresh++ } }
}

@Composable
private fun GiveSheet(s: JSONObject, onDone: () -> Unit) {
    val scope = rememberCoroutineScope(); val toast = toaster()
    var to by remember { mutableStateOf("") }; var msg by remember { mutableStateOf("") }; var anon by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }; var done by remember { mutableStateOf(false) }
    Sheet(onDone) {
        if (done) { Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Text(s.optString("emoji"), fontSize = 64.sp); Text("Подарок отправлен!", style = MaterialTheme.typography.headlineSmall); Spacer(Modifier.height(12.dp)); MorphButton(onDone, Modifier.fillMaxWidth()) { Text("Готово") } }; return@Sheet }
        Text("Подарить ${s.optString("emoji")} «${s.optString("name")}»", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp)); Input(to, { to = it.trim().removePrefix("@") }, "@ник друга")
        Spacer(Modifier.height(8.dp)); Input(msg, { msg = it.take(120) }, "Подпись (необязательно)")
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(anon, { anon = it }); Text("Анонимно — имя увидит только получатель") }
        MorphButton({ if (busy || to.isEmpty()) return@MorphButton; if (to == Net.me) { toast("Себе подарить нельзя"); return@MorphButton }; busy = true
            scope.launch { try { Api.giveGift(s.optLong("id"), to, msg, anon); done = true } catch (e: Exception) { toast(e.message ?: "Ошибка"); busy = false } } }, Modifier.fillMaxWidth()) { Text(if (busy) "Дарим…" else "Подарить") }
    }
}

// ===================== розыгрыши =====================
@Composable
fun GiveawaysPage() {
    val l = remember { mutableStateListOf<Giveaway>() }; var refresh by remember { mutableStateOf(0) }; var create by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope(); val toast = toaster(); val cs = MaterialTheme.colorScheme
    LaunchedEffect(refresh) { try { val x = Api.giveaways(); l.clear(); l.addAll(x) } catch (_: Exception) {} }
    Page("Розыгрыши") {
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { MorphButton({ create = true }, Modifier.fillMaxWidth()) { Text("🎉 Устроить розыгрыш") } }
            if (l.isEmpty()) item { Empty("Пока нет розыгрышей. Устрой первый!") }
            itemsIndexed(l, key = { _, g -> g.id }) { i, g ->
                Column(Modifier.stagger(i, "g" + g.id).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (g.active) cs.primaryContainer else cs.surfaceContainerLow).padding(16.dp)) {
                    Row { Text(g.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text("✦ ${amt(g.prize)}", color = cs.primary, fontWeight = FontWeight.Bold) }
                    Text("от @${g.creator} · победителей: ${g.winners} · участников: ${g.entries}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    if (g.active) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⏳ до ${Repo.time(g.endsAt)} ${Repo.ago(g.endsAt).let { "" }}", modifier = Modifier.weight(1f))
                        when { g.creator == Net.me -> Text("твой розыгрыш", color = cs.primary); g.joined -> Text("ты участвуешь ✓", color = Color(0xFF0A7D4F))
                            else -> MorphButton({ scope.launch { try { Api.joinGiveaway(g.id); refresh++ } catch (e: Exception) { toast(e.message ?: "Ошибка") } } }, height = 42.dp) { Text("Участвовать") } }
                    } else {
                        val ws = g.result?.optJSONArray("winners")
                        Text(if (ws != null && ws.length() > 0) "🏁 Победители: " + (0 until ws.length()).joinToString(", ") { "@" + ws.getString(it) } + " · по ${amt(g.result!!.optDouble("share"))}" else "🏁 Участников не было — фонд вернулся")
                    }
                }
            }
        }
    }
    if (create) NewGiveawaySheet { create = false; refresh++ }
}

@Composable
private fun NewGiveawaySheet(onDone: () -> Unit) {
    val toast = toaster(); var title by remember { mutableStateOf("") }; var prize by remember { mutableStateOf("") }
    var win by remember { mutableStateOf(0) }; var dur by remember { mutableStateOf(2) }; var pay by remember { mutableStateOf(false) }
    val wins = listOf(1, 2, 3, 5, 10); val durs = listOf(1 to "1 ч", 6 to "6 ч", 24 to "1 день", 72 to "3 дня", 168 to "7 дней")
    val v = prize.replace(",", ".").toDoubleOrNull() ?: 0.0
    if (pay) { PaySheet("Розыгрыш", "«$title» · победителей: ${wins[win]}", v, onDone) { w -> Api.createGiveaway(w, title.trim(), Math.round(v * 100) / 100.0, wins[win], durs[dur].first); toast("Розыгрыш запущен 🎉") }; return }
    Sheet(onDone) {
        Text("Новый розыгрыш", style = MaterialTheme.typography.headlineSmall); Spacer(Modifier.height(10.dp))
        Input(title, { title = it.take(80) }, "Название"); Spacer(Modifier.height(8.dp))
        Input(prize, { prize = it.filter { c -> c.isDigit() || c == ',' || c == '.' } }, "Призовой фонд, SkyToken")
        Text("Победителей", modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)); Seg(wins.map { "$it" }, win) { win = it }
        Text("Длительность", modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)); Seg(durs.map { it.second }, dur) { dur = it }
        Text("Фонд спишется сразу. Когда время выйдет, сервер случайно выберет победителей и разделит приз. Если никто не участвовал — фонд вернётся.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 10.dp))
        MorphButton({ when { title.isBlank() -> toast("Придумай название"); v < 1 -> toast("Фонд — минимум 1 SkyToken"); else -> pay = true } }, Modifier.fillMaxWidth()) { Text("Дальше") }
    }
}
