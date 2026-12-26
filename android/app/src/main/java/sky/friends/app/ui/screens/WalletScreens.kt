package sky.friends.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sky.friends.app.Sky
import sky.friends.app.data.Giveaway
import sky.friends.app.data.ShopItem
import sky.friends.app.data.SkyStyle
import sky.friends.app.data.StockGift
import sky.friends.app.data.Wallet
import sky.friends.app.data.WalletOwner
import sky.friends.app.data.WalletTx
import sky.friends.app.data.fullDate
import sky.friends.app.data.timeAgo
import sky.friends.app.ui.AppViewModel
import sky.friends.app.ui.Route
import sky.friends.app.ui.components.CenterLoading
import sky.friends.app.ui.components.ConnectedToggleGroup
import sky.friends.app.ui.components.EmptyState
import sky.friends.app.ui.components.segmentShape

fun tokens(amount: Double): String {
    val s = "%.2f".format(java.util.Locale.US, amount).trimEnd('0').trimEnd('.')
    return "$s SkyToken"
}

/* ======================= Кошелёк ======================= */

class WalletViewModel : ViewModel() {
    var wallets by mutableStateOf<List<Wallet>>(emptyList())
        private set
    var selected by mutableIntStateOf(0)
    var history by mutableStateOf<List<WalletTx>>(emptyList())
        private set
    var giveaways by mutableStateOf<List<Giveaway>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set

    val current: Wallet? get() = wallets.getOrNull(selected)

    fun load() = viewModelScope.launch {
        runCatching { Sky.wallet.myWallets() }
            .onSuccess { wallets = it; if (selected >= it.size) selected = 0 }
            .onFailure { Sky.toast(it.message ?: "Кошелёк недоступен") }
        loadHistory()
        giveaways = Sky.wallet.giveaways()
        loading = false
    }

    fun select(i: Int) {
        selected = i
        viewModelScope.launch { loadHistory() }
    }

    private suspend fun loadHistory() {
        val w = current ?: return
        history = runCatching { Sky.wallet.history(w.id) }.getOrDefault(emptyList())
    }

    fun openWallet(name: String) = viewModelScope.launch {
        runCatching { Sky.wallet.openWallet(name) }
            .onSuccess { Sky.toast("Кошелёк «${it.name}» открыт"); load() }
            .onFailure { Sky.toast(it.message ?: "Не удалось открыть кошелёк") }
    }

    fun joinGiveaway(g: Giveaway) = viewModelScope.launch {
        runCatching { Sky.wallet.joinGiveaway(g.id) }
            .onSuccess { Sky.toast("Ты участвуешь в розыгрыше!"); giveaways = Sky.wallet.giveaways() }
            .onFailure { Sky.toast(it.message ?: "Не удалось") }
    }
}

@Composable
fun WalletScreen(app: AppViewModel, onBack: () -> Unit) {
    val vm: WalletViewModel = viewModel()
    var transfer by remember { mutableStateOf(false) }
    var newWallet by remember { mutableStateOf(false) }
    var newGiveaway by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(Unit) { vm.load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Кошелёк") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } },
                actions = { IconButton(onClick = { app.push(Route.Shop) }) { Icon(Icons.Filled.ShoppingBag, "Магазин") } },
            )
        },
    ) { padding ->
        if (vm.loading && vm.wallets.isEmpty()) {
            CenterLoading(Modifier.padding(padding)); return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "wallets") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(vm.wallets, key = { _, w -> w.id }) { i, w ->
                        WalletCard(
                            w, selected = i == vm.selected, onClick = { vm.select(i) },
                            onCopy = { clipboard.setText(AnnotatedString(w.code)); Sky.toast("Номер кошелька скопирован") },
                        )
                    }
                    if (vm.wallets.size < 2) {
                        item(key = "add") {
                            Surface(
                                onClick = { newWallet = true },
                                shape = MaterialTheme.shapes.extraLarge,
                                color = cs.surfaceContainerHigh,
                                modifier = Modifier.width(150.dp).height(176.dp),
                            ) {
                                Column(
                                    Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(Icons.Filled.Add, null, Modifier.size(36.dp), tint = cs.primary)
                                    Text("Второй кошелёк", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "actions") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { transfer = true }, enabled = vm.current != null, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.SwapHoriz, null); Spacer(Modifier.width(8.dp)); Text("Перевести")
                    }
                    FilledTonalButton(onClick = { app.push(Route.Shop) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.ShoppingBag, null); Spacer(Modifier.width(8.dp)); Text("Магазин")
                    }
                }
            }
            item(key = "earn") {
                Surface(shape = MaterialTheme.shapes.large, color = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer) {
                    Text(
                        "SkyToken начисляются в основной кошелёк за публикации, видео, истории, лайки, комментарии и новых подписчиков.",
                        Modifier.fillMaxWidth().padding(14.dp), style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            item(key = "gv-h") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Розыгрыши", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { newGiveaway = true }, enabled = vm.current != null) { Text("Создать") }
                }
            }
            if (vm.giveaways.isEmpty()) {
                item(key = "gv-e") {
                    Text("Сейчас розыгрышей нет.", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
            itemsIndexed(vm.giveaways, key = { _, g -> "g-" + g.id }) { i, g ->
                Surface(shape = segmentShape(i, vm.giveaways.size), color = cs.surfaceContainer) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).clip(MaterialShapes.Burst.toShape()).background(if (g.active) cs.primary else cs.outlineVariant),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Celebration, null, Modifier.size(22.dp), tint = cs.onPrimary) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${tokens(g.prize)} · победителей: ${g.winners} · участников: ${g.entries}\n" +
                                    (if (g.active) "до ${fullDate(g.endsAt)}" else "завершён") + " · от @${g.creator}",
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                            )
                        }
                        if (g.active && g.creator != app.me?.username) {
                            if (g.joined) Text("Участвуешь", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                            else FilledTonalButton(onClick = { vm.joinGiveaway(g) }) { Text("Участвовать") }
                        }
                    }
                }
            }

            item(key = "hist-h") {
                Text(
                    "История · ${vm.current?.name ?: ""}", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (vm.history.isEmpty()) {
                item(key = "hist-e") { EmptyState(Icons.Filled.AccountBalanceWallet, "Пока нет операций", "Здесь появятся начисления, переводы и покупки.") }
            }
            itemsIndexed(vm.history, key = { i, t -> "h-$i-${t.createdAt}" }) { i, t ->
                TxRow(t, segmentShape(i, vm.history.size))
            }
        }
    }

    if (transfer) vm.current?.let { w -> TransferSheet(w, onDone = { vm.load() }, onDismiss = { transfer = false }) }
    if (newWallet) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newWallet = false },
            title = { Text("Новый кошелёк") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it.take(24) }, label = { Text("Название") }, singleLine = true)
            },
            confirmButton = { Button(onClick = { newWallet = false; vm.openWallet(name) }) { Text("Открыть") } },
            dismissButton = { TextButton(onClick = { newWallet = false }) { Text("Отмена") } },
        )
    }
    if (newGiveaway) vm.current?.let { w -> GiveawaySheet(w, onDone = { vm.load() }, onDismiss = { newGiveaway = false }) }
}

@Composable
private fun WalletCard(w: Wallet, selected: Boolean, onClick: () -> Unit, onCopy: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.width(260.dp).height(176.dp)
            .then(if (selected) Modifier.border(3.dp, cs.primary, MaterialTheme.shapes.extraLarge) else Modifier),
        color = Color.Transparent,
    ) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(cs.primary, cs.tertiary)))) {
            Box(
                Modifier.size(140.dp).align(Alignment.TopEnd).padding(8.dp)
                    .clip(MaterialShapes.Cookie12Sided.toShape()).background(Color.White.copy(alpha = 0.12f))
            )
            Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AccountBalanceWallet, null, tint = cs.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(w.name + if (w.isMain) " · основной" else "", color = cs.onPrimary, style = MaterialTheme.typography.titleSmall)
                }
                Column {
                    Text(tokens(w.balance), color = cs.onPrimary, style = MaterialTheme.typography.headlineSmall)
                    Text("+${tokens(w.week)} за неделю", color = cs.onPrimary.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("№ ${w.code}", color = cs.onPrimary, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.ContentCopy, "Копировать", Modifier.size(18.dp), tint = cs.onPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TxRow(t: WalletTx, shape: androidx.compose.ui.graphics.Shape) {
    val cs = MaterialTheme.colorScheme
    val incoming = t.amount >= 0
    val title = when (t.t) {
        "award" -> "Начисление" + (t.kind?.let { " · " + awardLabel(it) } ?: "")
        "in" -> "Перевод от " + whoLabel(t.who)
        "out" -> "Перевод для " + whoLabel(t.who)
        "spend" -> "Покупка" + (t.kind?.let { " · " + spendLabel(it) } ?: "")
        else -> t.kind ?: "Операция"
    }
    Surface(shape = shape, color = cs.surfaceContainer) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = {
                Box(
                    Modifier.size(40.dp).clip(MaterialShapes.Cookie6Sided.toShape())
                        .background(if (incoming) cs.primaryContainer else cs.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (incoming) Icons.AutoMirrored.Filled.CallReceived else Icons.AutoMirrored.Filled.CallMade, null,
                        tint = if (incoming) cs.onPrimaryContainer else cs.onErrorContainer,
                    )
                }
            },
            headlineContent = { Text(title) },
            supportingContent = {
                Text(listOfNotNull(t.note?.takeIf { it.isNotBlank() }, timeAgo(t.createdAt)).joinToString(" · "))
            },
            trailingContent = {
                Text(
                    (if (incoming) "+" else "") + "%.2f".format(java.util.Locale.US, t.amount),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (incoming) cs.primary else cs.error,
                )
            },
        )
    }
}

private fun whoLabel(who: String?): String = when {
    who == null -> "—"
    who.startsWith("self:") -> "своего кошелька «${who.removePrefix("self:")}»"
    else -> "@$who"
}

private fun awardLabel(kind: String) = when (kind) {
    "post" -> "публикация"; "video" -> "видео"; "story" -> "история"; "like", "post_like" -> "лайк"
    "video_like" -> "лайк видео"; "comment" -> "комментарий"; "follow" -> "подписчик"; "top" -> "топ дня"
    else -> kind
}

private fun spendLabel(kind: String) = when (kind) {
    "buy" -> "магазин"; "boost" -> "поднятие поста"; "gift" -> "подарок"; "giveaway" -> "розыгрыш"
    else -> kind
}

/* ---------- Перевод ---------- */

@Composable
fun TransferSheet(from: Wallet, onDone: () -> Unit, onDismiss: () -> Unit, initialTo: String = "") {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var to by remember { mutableStateOf(initialTo) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var resolved by remember { mutableStateOf<WalletOwner?>(null) }
    var busy by remember { mutableStateOf(false) }
    val value = amount.replace(',', '.').toDoubleOrNull()

    LaunchedEffect(to) {
        resolved = null
        if (to.trim().length >= 3) {
            delay(400)
            resolved = runCatching { Sky.wallet.resolve(to) }.getOrNull()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Перевод SkyToken", style = MaterialTheme.typography.titleLarge)
            Text("С кошелька «${from.name}» · доступно ${tokens(from.balance)}", style = MaterialTheme.typography.bodySmall)
            if (busy) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            OutlinedTextField(
                value = to, onValueChange = { to = it.trim() }, label = { Text("Кому: ник или номер кошелька") },
                singleLine = true, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
                supportingText = {
                    val r = resolved
                    if (r != null) Text("Получатель: @${r.owner} · кошелёк «${r.name}»")
                    else if (to.length >= 3) Text("Ищем получателя…")
                },
            )
            OutlinedTextField(
                value = amount, onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' || it == ',' }.take(10) },
                label = { Text("Сумма") }, singleLine = true, shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note, onValueChange = { note = it.take(120) }, label = { Text("Комментарий (необязательно)") },
                singleLine = true, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = !busy && to.isNotBlank() && value != null && value >= 0.01,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    scope.launch {
                        busy = true
                        runCatching { Sky.wallet.transfer(from.id, to, value ?: 0.0, note) }
                            .onSuccess {
                                Sky.toast("Отправлено ${tokens(it.amount)} → @${it.to ?: to}")
                                onDone(); sheetState.hide(); onDismiss()
                            }
                            .onFailure { Sky.toast(it.message ?: "Перевод не выполнен") }
                        busy = false
                    }
                },
            ) { Text("Перевести") }
        }
    }
}

/* ---------- Новый розыгрыш ---------- */

@Composable
private fun GiveawaySheet(w: Wallet, onDone: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var prize by remember { mutableStateOf("") }
    var winners by remember { mutableStateOf("1") }
    var hours by remember { mutableIntStateOf(1) }
    var busy by remember { mutableStateOf(false) }
    val hourOptions = listOf(1, 6, 24, 72)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Новый розыгрыш", style = MaterialTheme.typography.titleLarge)
            Text("Приз спишется с кошелька «${w.name}» (${tokens(w.balance)})", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = prize, onValueChange = { v -> prize = v.filter { it.isDigit() || it == '.' }.take(8) }, label = { Text("Общий приз, SkyToken (от 1)") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = winners, onValueChange = { v -> winners = v.filter { it.isDigit() }.take(2) }, label = { Text("Победителей (1–10)") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
            )
            Text("Длительность", style = MaterialTheme.typography.labelLarge)
            ConnectedToggleGroup(
                options = listOf("1 ч", "6 ч", "24 ч", "3 дня"),
                selected = hourOptions.indexOf(hours).coerceAtLeast(0),
                onSelect = { hours = hourOptions[it] },
            )
            Button(
                enabled = !busy && title.isNotBlank() && (prize.toDoubleOrNull() ?: 0.0) >= 1 && (winners.toIntOrNull() ?: 0) in 1..10,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = {
                    scope.launch {
                        busy = true
                        runCatching { Sky.wallet.createGiveaway(w.id, title.trim(), prize.toDouble(), winners.toInt(), hours) }
                            .onSuccess { Sky.toast("Розыгрыш запущен \uD83C\uDF89"); onDone(); onDismiss() }
                            .onFailure { Sky.toast(it.message ?: "Не удалось создать розыгрыш") }
                        busy = false
                    }
                },
            ) { Text("Запустить") }
        }
    }
}

/* ======================= Магазин ======================= */

private val kindTitles = listOf(
    "frame" to "Рамки аватара", "color" to "Цвет ника", "badge" to "Значки",
    "reactions" to "Реакции", "boost" to "Продвижение", "gift" to "Подарки",
)

@Composable
fun ShopScreen(app: AppViewModel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<ShopItem>>(emptyList()) }
    var owned by remember { mutableStateOf<Set<String>>(emptySet()) }
    var style by remember { mutableStateOf<SkyStyle?>(null) }
    var stock by remember { mutableStateOf<List<StockGift>>(emptyList()) }
    var wallet by remember { mutableStateOf<Wallet?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var giveFor by remember { mutableStateOf<StockGift?>(null) }
    val me = app.me?.username
    val cs = MaterialTheme.colorScheme

    suspend fun reload() {
        items = runCatching { Sky.wallet.items() }.getOrDefault(items)
        owned = runCatching { Sky.wallet.owned() }.getOrDefault(owned)
        style = me?.let { runCatching { Sky.wallet.style(it) }.getOrNull() }
        stock = runCatching { Sky.wallet.myGiftStock() }.getOrDefault(stock)
        wallet = runCatching { Sky.wallet.myWallets().firstOrNull() }.getOrNull()
        loading = false
    }
    LaunchedEffect(Unit) { reload() }

    fun act(ok: String, block: suspend () -> Unit) {
        scope.launch {
            busy = true
            runCatching { block() }
                .onSuccess { Sky.toast(ok); reload() }
                .onFailure { Sky.toast(it.message ?: "Не удалось") }
            busy = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Магазин")
                        wallet?.let { Text("Баланс: ${tokens(it.balance)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } },
            )
        },
    ) { padding ->
        if (loading) { CenterLoading(Modifier.padding(padding)); return@Scaffold }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (busy) item(key = "busy") { LinearWavyProgressIndicator(Modifier.fillMaxWidth()) }
            if (stock.isNotEmpty()) {
                item(key = "stock-h") { Text("Подарки в запасе", style = MaterialTheme.typography.titleLarge) }
                items(stock, key = { "s-" + it.id }) { g ->
                    Surface(shape = MaterialTheme.shapes.large, color = cs.secondaryContainer) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(g.emoji ?: "\uD83C\uDF81", style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.width(12.dp))
                            Text(g.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Button(onClick = { giveFor = g }) { Text("Подарить") }
                        }
                    }
                }
            }
            kindTitles.forEach { (kind, title) ->
                val list = items.filter { it.kind == kind }
                if (list.isNotEmpty()) {
                    item(key = "h-$kind") { Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp)) }
                    items(list, key = { it.code }) { item ->
                        val isOwned = item.code in owned
                        val equipped = when (kind) {
                            "frame" -> style?.frame == item.code
                            "color" -> style?.color == item.code
                            "badge" -> style?.badge == item.code
                            else -> false
                        }
                        ShopRow(
                            item = item, owned = isOwned, equipped = equipped,
                            onBuy = {
                                val w = wallet
                                if (w == null) Sky.toast("Нет кошелька")
                                else if (kind == "gift") act("Подарок добавлен в запас") { Sky.wallet.buyGift(w.id, item.code) }
                                else if (kind == "boost") Sky.toast("Поднять пост можно из меню «⋯» у своей публикации")
                                else act("Куплено: ${item.name}") { Sky.wallet.buy(w.id, item.code) }
                            },
                            onEquip = {
                                act(if (equipped) "Снято" else "Надето") { Sky.wallet.equip(kind, if (equipped) null else item.code) }
                            },
                        )
                    }
                }
            }
        }
    }

    giveFor?.let { g ->
        var to by remember(g.id) { mutableStateOf("") }
        var message by remember(g.id) { mutableStateOf("") }
        var anon by remember(g.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { giveFor = null },
            title = { Text("Подарить ${g.emoji ?: ""} ${g.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = to, onValueChange = { to = it.trim().removePrefix("@") }, label = { Text("Ник получателя") }, singleLine = true)
                    OutlinedTextField(value = message, onValueChange = { message = it.take(120) }, label = { Text("Пожелание") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = anon, onCheckedChange = { anon = it })
                        Text("Анонимно")
                    }
                }
            },
            confirmButton = {
                Button(enabled = to.length >= 3, onClick = {
                    giveFor = null
                    act("Подарок отправлен @$to \uD83C\uDF81") { Sky.wallet.giveGift(g.id, to, message, anon) }
                }) { Text("Подарить") }
            },
            dismissButton = { TextButton(onClick = { giveFor = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun ShopRow(item: ShopItem, owned: Boolean, equipped: Boolean, onBuy: () -> Unit, onEquip: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val equippable = item.kind in setOf("frame", "color", "badge")
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (equipped) cs.primaryContainer else cs.surfaceContainerLow),
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(cs.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                val e = item.emoji
                if (e != null) Text(e, style = MaterialTheme.typography.titleLarge)
                else Icon(
                    when (item.kind) { "gift" -> Icons.Filled.CardGiftcard; "color" -> Icons.Filled.Star; else -> Icons.Filled.EmojiEvents },
                    null, tint = cs.primary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                Text(tokens(item.price), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            when {
                equippable && owned -> if (equipped) OutlinedButton(onClick = onEquip) { Text("Снять") } else FilledTonalButton(onClick = onEquip) { Text("Надеть") }
                owned && item.kind != "gift" -> Text("Куплено", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                else -> Button(onClick = onBuy) { Text(if (item.kind == "gift") "В запас" else "Купить") }
            }
        }
    }
}
