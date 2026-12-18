package com.example.starup.ui.screens.games

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.starup.data.StarRepository
import com.example.starup.domain.BotBet
import com.example.starup.domain.FakeData
import com.example.starup.domain.PlaneGame
import com.example.starup.ui.components.GhostButton
import com.example.starup.ui.components.PrimaryButton
import com.example.starup.ui.components.SmallChip
import com.example.starup.ui.formatStars
import com.example.starup.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class PlanePhase { WAIT, FLYING, CRASHED }

@Composable
fun PlaneScreen(repo: StarRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val balance by repo.balanceFlow.collectAsState(initial = 100L)
    var phase by remember { mutableStateOf(PlanePhase.WAIT) }
    var multiplier by remember { mutableDoubleStateOf(1.0) }
    var crashAt by remember { mutableDoubleStateOf(2.0) }
    var bet by remember { mutableLongStateOf(50L) }
    var betPlaced by remember { mutableStateOf(false) }
    var cashed by remember { mutableStateOf(false) }
    var speed by remember { mutableIntStateOf(2) }
    var history by remember { mutableStateOf(listOf(1.45, 2.10, 1.02, 3.80, 1.33)) }
    var message by remember { mutableStateOf("Ждём взлёта") }
    var bots by remember { mutableStateOf(listOf<BotBet>()) }
    var showRules by remember { mutableStateOf(false) }
    var showFair by remember { mutableStateOf(false) }
    var soundOn by remember { mutableStateOf(true) }
    var seed by remember { mutableLongStateOf(Random.nextLong().let { if (it < 0) -it else it }) }
    var countdown by remember { mutableIntStateOf(4) }
    var shield by remember { mutableStateOf(false) } // landing on water insurance

    fun reset() {
        phase = PlanePhase.WAIT
        multiplier = 1.0
        crashAt = PlaneGame.crashPoint()
        betPlaced = false
        cashed = false
        shield = false
        countdown = 4
        seed = Random.nextLong().let { if (it < 0) -it else it }
        bots = List(7) { BotBet(FakeData.botName(), listOf(10L,20L,50L,100L).random()) }
        message = "Ждём взлёта"
    }
    LaunchedEffect(Unit) { reset() }

    LaunchedEffect(phase) {
        when (phase) {
            PlanePhase.WAIT -> {
                for (i in 4 downTo 1) { countdown = i; delay(1000) }
                phase = PlanePhase.FLYING
            }
            PlanePhase.FLYING -> {
                val start = System.currentTimeMillis()
                while (true) {
                    val elapsed = System.currentTimeMillis() - start
                    val m = PlaneGame.multiplierAt(elapsed, speed)
                    multiplier = m
                    bots = bots.map { b ->
                        if (b.cashout == null && !b.busted) {
                            val target = 1.3 + (b.name.hashCode().toLong() and 0x7F) / 100.0
                            if (m >= target && Random.nextFloat() < 0.22f) b.copy(cashout = m) else b
                        } else b
                    }
                    if (m >= crashAt) {
                        multiplier = crashAt
                        bots = bots.map { if (it.cashout == null) it.copy(busted = true) else it }
                        if (betPlaced && !cashed) {
                            if (shield) {
                                val refund = (bet * 0.5).toLong()
                                scope.launch { repo.recordWin(refund) }
                                message = "Краш! Страховка вернула $refund ⭐"
                            } else {
                                message = "Самолёт улетел! Ставка потеряна"
                            }
                        } else {
                            message = "Раунд завершён"
                        }
                        history = listOf(crashAt) + history.take(12)
                        phase = PlanePhase.CRASHED
                        break
                    }
                    delay(80)
                }
            }
            PlanePhase.CRASHED -> { delay(2600); reset() }
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize().background(Bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GhostButton("← Назад", onClick = onBack, modifier = Modifier.width(100.dp))
                Spacer(Modifier.width(10.dp))
                Text("Самолёт", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                GhostButton(if (soundOn) "🔊" else "🔇", onClick = { soundOn = !soundOn }, modifier = Modifier.width(44.dp))
                Spacer(Modifier.width(6.dp))
                GhostButton("?", onClick = { showRules = true }, modifier = Modifier.width(44.dp))
                Spacer(Modifier.width(6.dp))
                GhostButton("🛡", onClick = { showFair = true }, modifier = Modifier.width(44.dp))
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(history) { v ->
                    val c = when { v >= 5 -> Gold; v >= 2 -> Green; else -> Blue }
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(BgCard2).padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(String.format("%.2fx", v), color = c, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Box(
                modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF6EC6FF), Color(0xFF2E7DBA), Color(0xFF1A4D7A))))
            ) {
                PlaneCanvas(multiplier = multiplier, phase = phase)
                Column(Modifier.align(Alignment.TopCenter).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (phase) {
                        PlanePhase.WAIT -> { Text("ВЗЛЁТ ЧЕРЕЗ $countdown", color = Color.White, fontWeight = FontWeight.Bold) }
                        PlanePhase.FLYING -> Text(String.format("%.2fx", multiplier), color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
                        PlanePhase.CRASHED -> Text(String.format("%.2fx", multiplier), color = Red, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Text(message, color = Color.White, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Скорость:", color = TextSecondary, fontSize = 13.sp)
                (1..4).forEach { s ->
                    SmallChip("${s}x", selected = speed == s) { if (phase != PlanePhase.FLYING) speed = s }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("1 ⭐", onClick = { if (!betPlaced) bet = 1 }, modifier = Modifier.weight(1f))
                GhostButton("2 ⭐", onClick = { if (!betPlaced) bet = 2 }, modifier = Modifier.weight(1f))
                GhostButton("50 ⭐", onClick = { if (!betPlaced) bet = 50 }, modifier = Modifier.weight(1f))
                GhostButton("100 ⭐", onClick = { if (!betPlaced) bet = 100 }, modifier = Modifier.weight(1f))
            }
        }
        item {
            Text("Ставка: ${formatStars(bet)} ⭐  •  Баланс: ${formatStars(balance)} ⭐", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
        item {
            val canBet = phase == PlanePhase.WAIT && !betPlaced && balance >= bet
            val canCash = phase == PlanePhase.FLYING && betPlaced && !cashed
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = if (betPlaced) "Ставка в игре" else "Play / Ставка",
                    onClick = {
                        scope.launch {
                            if (repo.placeBet(bet)) { betPlaced = true; repo.incTask("play5"); message = "Ставка принята" }
                            else message = "Не хватает звёзд"
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = canBet
                )
                PrimaryButton(
                    text = if (canCash) "Забрать ${(bet * multiplier).toLong()} ⭐" else "Забрать",
                    onClick = {
                        if (canCash) {
                            cashed = true
                            val win = (bet * multiplier).toLong()
                            scope.launch { repo.recordWin(win); if (multiplier >= 2.0) repo.incTask("win2x") }
                            message = "Забрано ${String.format("%.2f", multiplier)}x = $win ⭐"
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = canCash,
                    brush = Brush.horizontalGradient(listOf(Green, Color(0xFF66E0A3)))
                )
            }
        }
        item {
            PrimaryButton(
                text = if (shield) "Страховка активна" else "Посадка на воду (45 ⭐)",
                onClick = {
                    scope.launch {
                        if (!shield && phase != PlanePhase.CRASHED && repo.placeBet(45)) { shield = true; message = "Страховка куплена" }
                        else if (!shield) message = "Не хватает звёзд для страховки"
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !shield && phase != PlanePhase.CRASHED,
                brush = Brush.horizontalGradient(listOf(Blue, Color(0xFF0288D1)))
            )
        }
        item { Text("Игроки ${bots.size}", color = TextPrimary, fontWeight = FontWeight.SemiBold) }
        items(bots) { b ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgCard).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("👤"); Spacer(Modifier.width(8.dp))
                Text(b.name, color = TextPrimary, modifier = Modifier.weight(1f), fontSize = 13.sp)
                Text("${b.bet} ⭐", color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.width(8.dp))
                when {
                    b.cashout != null -> Text(String.format("x%.2f", b.cashout), color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    b.busted -> Text("улетел", color = Red, fontSize = 12.sp)
                    else -> Text("летит", color = Blue, fontSize = 12.sp)
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showRules) InfoDialog("Правила «Самолёт»", "Ставь до взлёта, следи за множителем и нажми «Забрать» до того, как самолёт улетит. Страховка «Посадка на воду» (45 ⭐) возвращает 50% ставки при краше. Это симулятор на виртуальные звёзды.", onDismiss = { showRules = false })
    if (showFair) InfoDialog("Проверка честности", "Seed раунда: $seed\nХэш: ${com.example.starup.domain.Fairness.roundHash(seed, crashAt.toString())}\nКраш-точка: ${String.format("%.2f", crashAt)}x\nСкорость: ${speed}x\nРезультат генерируется локально.", onDismiss = { showFair = false })
}

@Composable
private fun PlaneCanvas(multiplier: Double, phase: PlanePhase) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        // clouds
        drawCircle(Color.White.copy(alpha = 0.25f), radius = 50f, center = Offset(w * 0.2f, h * 0.35f))
        drawCircle(Color.White.copy(alpha = 0.2f), radius = 35f, center = Offset(w * 0.75f, h * 0.25f))
        drawCircle(Color.White.copy(alpha = 0.18f), radius = 60f, center = Offset(w * 0.6f, h * 0.55f))
        // island/water
        drawRect(Color(0xFF1E88A8), topLeft = Offset(0f, h * 0.78f), size = androidx.compose.ui.geometry.Size(w, h * 0.22f))
        drawOval(Color(0xFFF2D16B), topLeft = Offset(w * 0.05f, h * 0.72f), size = androidx.compose.ui.geometry.Size(w * 0.35f, h * 0.18f))
        drawRect(Color(0xFFD7D7D7), topLeft = Offset(w * 0.1f, h * 0.77f), size = androidx.compose.ui.geometry.Size(w * 0.25f, 10f))
        // plane
        val t = (multiplier - 1.0).coerceIn(0.0, 6.0)
        val px = (w * 0.2f + t.toFloat() * w * 0.1f).coerceIn(w * 0.15f, w * 0.8f)
        val py = (h * 0.68f - t.toFloat() * h * 0.07f).coerceIn(h * 0.25f, h * 0.7f)
        val color = if (phase == PlanePhase.CRASHED) Color(0xFFFF8A80) else Color(0xFFE53935)
        // body
        drawRoundRect(color, topLeft = Offset(px - 30f, py - 8f), size = androidx.compose.ui.geometry.Size(70f, 18f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(9f,9f))
        val tail = Path().apply { moveTo(px - 30f, py); lineTo(px - 45f, py - 18f); lineTo(px - 22f, py - 6f); close() }
        drawPath(tail, color)
        val wing = Path().apply { moveTo(px, py + 2f); lineTo(px - 10f, py + 24f); lineTo(px + 16f, py + 4f); close() }
        drawPath(wing, Color(0xFFB71C1C))
        drawCircle(Color(0xFFB3E5FC), radius = 5f, center = Offset(px + 18f, py - 2f))
        // prop
        drawLine(Color.White, Offset(px + 40f, py - 10f), Offset(px + 40f, py + 10f), strokeWidth = 3f)
    }
}
