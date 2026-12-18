package com.example.starup.ui.screens

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.starup.data.StarRepository
import com.example.starup.domain.*
import com.example.starup.ui.components.PrimaryButton
import com.example.starup.ui.components.SectionTitle
import com.example.starup.ui.components.SmallChip
import com.example.starup.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun CasesScreen(repo: StarRepository) {
    val scope = rememberCoroutineScope()
    val balance by repo.balanceFlow.collectAsState(initial = 100L)
    val lastGift by repo.lastGiftCaseFlow.collectAsState(initial = 0L)
    val inventory by repo.inventoryFlow.collectAsState(initial = emptyList())
    var tab by remember { mutableStateOf("Подарки") }
    var filter by remember { mutableStateOf("Все") }
    var query by remember { mutableStateOf("") }
    var sortCheap by remember { mutableStateOf(true) }
    var opening by remember { mutableStateOf<CaseDef?>(null) }
    var wonItem by remember { mutableStateOf<PrizeItem?>(null) }
    var showRoulette by remember { mutableStateOf(false) }
    var rouletteItems by remember { mutableStateOf(listOf<PrizeItem>()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF3A1D5A), Color(0xFF8B5CF6))))
                    .padding(16.dp)
            ) {
                Column(Modifier.align(Alignment.CenterStart)) {
                    Text("Кейс-батл", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Открой против бота — забери оба", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.2f)).padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text("Скоро / демо внутри кейса", color = Color.White, fontSize = 11.sp)
                    }
                }
                Text("⚔️", fontSize = 48.sp, modifier = Modifier.align(Alignment.CenterEnd))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Подарки", "Скины").forEach { t -> SmallChip(t, selected = tab == t) { tab = t } }
            }
        }
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Все", "Новый год", "Хит", "Редкий").forEach { f -> SmallChip(f, selected = filter == f) { filter = f } }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Поиск кейса", color = TextSecondary) },
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Purple, unfocusedBorderColor = BgCard2,
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, cursorColor = Purple
                    ),
                    shape = RoundedCornerShape(14.dp)
                )
                SmallChip(if (sortCheap) "Цена ↑" else "Цена ↓", selected = true) { sortCheap = !sortCheap }
            }
        }
        item { SectionTitle("Бесплатные", "Забирай каждый день") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                val gift = CaseCatalog.cases.first { it.id == "daily" }
                val remaining = (24L * 60 * 60 * 1000 - (now - lastGift)).coerceAtLeast(0L)
                val canOpen = remaining == 0L || lastGift == 0L
                CaseCard(
                    caseDef = gift,
                    subtitle = if (canOpen) "Готово!" else formatMs(remaining),
                    modifier = Modifier.weight(1f)
                ) { opening = gift }
                val nft = CaseCatalog.cases.first { it.id == "nft" }
                CaseCard(caseDef = nft, subtitle = "Бесплатно", modifier = Modifier.weight(1f)) { opening = nft }
            }
        }
        item { SectionTitle("Платные кейсы", "Больше риск — круче приз") }
        val paid = CaseCatalog.cases.filter { !it.free }
            .filter { filter == "Все" || it.tag == filter }
            .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
            .let { list -> if (sortCheap) list.sortedBy { c -> c.price } else list.sortedByDescending { c -> c.price } }
        items(paid.chunked(2)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { c ->
                    CaseCard(caseDef = c, subtitle = "${c.price} ⭐", modifier = Modifier.weight(1f)) { opening = c }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item { SectionTitle("Инвентарь", "Твои последние предметы") }
        if (inventory.isEmpty()) {
            item { Text("Пока пусто — открой кейс!", color = TextSecondary, fontSize = 13.sp) }
        } else {
            val shown = inventory.take(10)
            items(shown.size) { i ->
                val itemStr = shown[i]
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgCard).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(itemStr.substringBefore("|"), fontSize = 22.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(itemStr.substringAfter("|").substringBefore("|"), color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(itemStr.substringAfterLast("|"), color = TextSecondary, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(BgCard2).clickable {
                            scope.launch {
                                val removed = repo.removeInventoryItem(i)
                                if (removed != null) {
                                    val price = removed.substringAfterLast("|").filter { it.isDigit() }.toLongOrNull() ?: 0L
                                    repo.addBalance(price)
                                }
                            }
                        }.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) { Text("Продать", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    val caseToOpen = opening
    if (caseToOpen != null && !showRoulette) {
        CaseOpenDialog(
            caseDef = caseToOpen,
            balance = balance,
            canOpenGift = (caseToOpen.id != "daily") || (lastGift == 0L || now - lastGift >= 24L * 60 * 60 * 1000),
            onDismiss = { opening = null },
            onOpen = {
                scope.launch {
                    if (caseToOpen.free) {
                        if (caseToOpen.id == "daily") {
                            val can = repo.canOpenGiftCase(System.currentTimeMillis())
                            if (!can) return@launch
                            repo.markGiftCaseOpened(System.currentTimeMillis())
                        }
                    } else {
                        val ok = repo.placeBet(caseToOpen.price)
                        if (!ok) return@launch
                    }
                    repo.incTask("openCase")
                    repo.incTask("play5")
                    rouletteItems = List(30) { CaseGame.rollItem(caseToOpen) }
                    wonItem = CaseGame.rollItem(caseToOpen)
                    rouletteItems = rouletteItems.toMutableList().also { it[24] = wonItem!! }
                    showRoulette = true
                }
            }
        )
    }

    if (showRoulette && wonItem != null) {
        val isTeddy = wonItem!!.name == CaseGame.TEDDY_NAME
        RouletteDialog(
            rollItems = rouletteItems,
            won = wonItem!!,
            isTeddy = isTeddy,
            onSell = {
                scope.launch {
                    repo.addBalance(wonItem!!.price)
                    showRoulette = false; opening = null; wonItem = null
                }
            },
            onKeep = {
                scope.launch {
                    repo.addInventoryItem("${wonItem!!.emoji}|${wonItem!!.name}|${wonItem!!.price} ⭐")
                    showRoulette = false; opening = null; wonItem = null
                }
            },
            onTeddyBonus = {
                scope.launch {
                    // мишка + 10 ⭐ бонус, итого 25 ⭐ (мишка продаётся сразу по цене 15 + бонус 10)
                    repo.addBalance(CaseGame.TEDDY_PRICE + CaseGame.TEDDY_BONUS)
                    repo.addInventoryItem("${wonItem!!.emoji}|${wonItem!!.name}|${wonItem!!.price} ⭐")
                    showRoulette = false; opening = null; wonItem = null
                }
            }
        )
    }
}

@Composable
private fun CaseCard(caseDef: CaseDef, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.height(150.dp).clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(BgCard2, Color(0xFF2D3568))))
            .border(1.dp, Purple.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        if (caseDef.tag.isNotBlank()) {
            Box(Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(8.dp)).background(Purple.copy(alpha = 0.35f)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                Text(caseDef.tag, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(caseDef.emoji, fontSize = 44.sp, modifier = Modifier.align(Alignment.Center))
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(caseDef.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = if (subtitle == "Готово!") Green else Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CaseOpenDialog(caseDef: CaseDef, balance: Long, canOpenGift: Boolean, onDismiss: () -> Unit, onOpen: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(24.dp).clip(RoundedCornerShape(24.dp)).background(BgCard).clickable(enabled = false){}.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(caseDef.emoji, fontSize = 64.sp)
            Spacer(Modifier.height(8.dp))
            Text(caseDef.name, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(if (caseDef.free) "Бесплатное открытие" else "Цена: ${caseDef.price} ⭐", color = TextSecondary)
            Spacer(Modifier.height(16.dp))
            val enabled = if (caseDef.free) canOpenGift else balance >= caseDef.price
            PrimaryButton(
                text = when {
                    caseDef.id == "daily" && !canOpenGift -> "Ещё рано"
                    !caseDef.free && balance < caseDef.price -> "Не хватает звёзд"
                    else -> "Открыть"
                },
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled
            )
            Spacer(Modifier.height(8.dp))
            Text("Нажми вне окна чтобы закрыть", color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun RouletteDialog(
    rollItems: List<PrizeItem>,
    won: PrizeItem,
    isTeddy: Boolean,
    onSell: () -> Unit,
    onKeep: () -> Unit,
    onTeddyBonus: () -> Unit
) {
    val listState = rememberLazyListState()
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(200)
        if (rollItems.size > 24) {
            listState.animateScrollToItem(20)
            delay(100)
            listState.animateScrollToItem(24)
        }
        finished = true
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(16.dp).clip(RoundedCornerShape(24.dp)).background(BgCard).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Открытие кейса", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Box {
                LazyRow(state = listState, modifier = Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(rollItems.size) { i ->
                        val it = rollItems[i]
                        val isWon = i == 24
                        Column(
                            modifier = Modifier.width(90.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp))
                                .background(BgCard2)
                                .border(if (isWon && finished) 2.dp else 0.dp, Gold, RoundedCornerShape(14.dp))
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(it.emoji, fontSize = 28.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(it.name, color = TextPrimary, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Text(it.rarity.label, color = Color(it.rarity.color), fontSize = 9.sp)
                        }
                    }
                }
                Box(Modifier.align(Alignment.Center).width(2.dp).height(110.dp).background(Gold))
            }
            Spacer(Modifier.height(16.dp))
            if (finished) {
                Text("Выпало: ${won.emoji} ${won.name}", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("${won.price} ⭐ • ${won.rarity.label}", color = Color(won.rarity.color), fontSize = 13.sp)
                if (isTeddy) {
                    Spacer(Modifier.height(8.dp))
                    Text("Подарок-мишка! Можно продать за 15 ⭐ или забрать мишку + 10 ⭐ бонусом (итого 25 ⭐).", color = TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(14.dp))
                if (isTeddy) {
                    PrimaryButton("Продать за 15 ⭐", onClick = onSell, modifier = Modifier.fillMaxWidth(), brush = Brush.horizontalGradient(listOf(Gold, Color(0xFFFFA726))))
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton("Мишка + 10 ⭐ бонус (25 ⭐)", onClick = onTeddyBonus, modifier = Modifier.fillMaxWidth(), brush = Brush.horizontalGradient(listOf(Purple, Pink)))
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton("Оставить мишку", onClick = onKeep, modifier = Modifier.fillMaxWidth())
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        PrimaryButton("Продать за ${won.price} ⭐", onClick = onSell, modifier = Modifier.weight(1f), brush = Brush.horizontalGradient(listOf(Gold, Color(0xFFFFA726))))
                        PrimaryButton("Оставить", onClick = onKeep, modifier = Modifier.weight(1f))
                    }
                }
            } else {
                Text("Крутим...", color = TextSecondary)
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return "%02d:%02d:%02d".format(h, m, s)
}
