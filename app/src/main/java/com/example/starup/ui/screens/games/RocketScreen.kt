package com.example.starup.ui.screens.games

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.*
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
import com.example.starup.domain.CrashGame
import com.example.starup.domain.FakeData
import com.example.starup.ui.components.GhostButton
import com.example.starup.ui.components.PrimaryButton
import com.example.starup.ui.formatStars
import com.example.starup.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class RocketPhase { BETTING, FLYING, CRASHED }

@Composable
fun RocketScreen(repo: StarRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val balance by repo.balanceFlow.collectAsState(initial = 100L)
    var phase by remember { mutableStateOf(RocketPhase.BETTING) }
    var countdown by remember { mutableIntStateOf(5) }
    var multiplier by remember { mutableDoubleStateOf(1.0) }
    var crashAt by remember { mutableDoubleStateOf(2.0) }
    var bet by remember { mutableLongStateOf(50L) }
    var myBetActive by remember { mutableStateOf(false) }
    var cashedOut by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Сделай ставку до старта") }
    var history by remember { mutableStateOf(listOf(1.80, 2.22, 1.18, 3.41, 1.05, 6.10)) }
    var bots by remember { mutableStateOf(listOf<BotBet>()) }
    var autoCashout by remember { mutableStateOf("") }
    var roundSeed by remember { mutableLongStateOf(Random.nextLong().let { if (it < 0) -it else it }) }
    var showRules by remember { mutableStateOf(false) }
    var showFair by remember { mutableStateOf(false) }
    var soundOn by remember { mutableStateOf(true) }

    fun resetRound() {
        phase = RocketPhase.BETTING
        countdown = 5
        multiplier = 1.0
        crashAt = CrashGame.crashPoint()
        myBetActive = false
        cashedOut = false
        message = "Сделай ставку до старта"
        roundSeed = Random.nextLong().let { if (it < 0) -it else it }
        bots = List(8) { BotBet(FakeData.botName(), listOf(10L,20L,50L,100L,25L).random(), cashout = null) }.toMutableList()
    }

    LaunchedEffect(Unit) { resetRound() }

    LaunchedEffect(phase) {
        when (phase) {
            RocketPhase.BETTING -> {
                for (i in 5 downTo 1) { countdown = i; delay(1000) }
                phase = RocketPhase.FLYING
            }
            RocketPhase.FLYING -> {
                val start = System.currentTimeMillis()
                while (true) {
                    val elapsed = System.currentTimeMillis() - start
                    val m = CrashGame.multiplierAt(elapsed)
                    multiplier = m
                    bots = bots.map { b ->
                        if (b.cashout == null && !b.busted) {
                            val target = 1.2 + (b.name.hashCode().toLong() and 0xFF) / 120.0
                            if (m >= target && Random.nextFloat() < 0.25f) b.copy(cashout = m) else b
                        } else b
                    }
                    val ac = autoCashout.toDoubleOrNull()
                    if (myBetActive && !cashedOut && ac != null && m >= ac) {
                        cashedOut = true
                        val win = (bet * m).toLong()
                        repo.recordWin(win)
                        repo.incTask("win2x")
                        message = "Автовывод! +$win ⭐"
                    }
                    if (m >= crashAt) {
                        multiplier = crashAt
                        bots = bots.map { if (it.cashout == null) it.copy(busted = true) else it }
                        message = if (myBetActive && !cashedOut) "Краш! Ставка потеряна" else "Раунд завершён"
                        history = listOf(crashAt) + history.take(12)
                        phase = RocketPhase.CRASHED
                        break
                    }
                    delay(80)
                }
            }
            RocketPhase.CRASHED -> {
                delay(2500)
                resetRound()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GhostButton("← Назад", onClick = onBack, modifier = Modifier.width(100.dp))
                Spacer(Modifier.width(10.dp))
                Text("Ракета", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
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
                    .background(Brush.verticalGradient(listOf(Color(0xFF1A1140), Color(0xFF2D1B69), Color(0xFF4A2F8F))))
            ) {
                RocketSky(multiplier = multiplier, phase = phase)
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (phase) {
                        RocketPhase.BETTING -> {
                            Text("СТАРТ ЧЕРЕЗ", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("$countdown", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        RocketPhase.FLYING -> {
                            Text(String.format("%.2fx", multiplier), color = Green, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Летим!", color = Color.White.copy(alpha = 0.8f))
                        }
                        RocketPhase.CRASHED -> {
                            Text(String.format("%.2fx", multiplier), color = Red, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
                            Text("КРАШ", color = Red, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(message, color = Color.White, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GhostButton("½", onClick = { bet = (bet / 2).coerceAtLeast(10) }, modifier = Modifier.weight(1f))
                GhostButton("2×", onClick = { bet = (bet * 2).coerceAtMost(100000) }, modifier = Modifier.weight(1f))
                GhostButton("МИН", onClick = { bet = 10 }, modifier = Modifier.weight(1f))
                GhostButton("МАКС", onClick = { bet = balance.coerceAtLeast(10) }, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Ставка: ${formatStars(bet)} ⭐", color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text("Баланс: ${formatStars(balance)} ⭐", color = TextSecondary, fontSize = 12.sp)
                }
                val canBet = phase == RocketPhase.BETTING && !myBetActive && balance >= bet && bet > 0
                val canCashout = phase == RocketPhase.FLYING && myBetActive && !cashedOut
                if (canCashout) {
                    PrimaryButton(
                        text = "Забрать ${(bet * multiplier).toLong()} ⭐",
                        onClick = {
                            if (phase == RocketPhase.FLYING && myBetActive && !cashedOut) {
                                cashedOut = true
                                val win = (bet * multiplier).toLong()
                                scope.launch {
                                    repo.recordWin(win)
                                    if (multiplier >= 2.0) repo.incTask("win2x")
                                }
                                message = "Забрано ${String.format("%.2f", multiplier)}x = $win ⭐"
                            }
                        },
                        modifier = Modifier.weight(1f),
                        brush = Brush.horizontalGradient(listOf(Green, Color(0xFF66E0A3)))
                    )
                } else {
                    PrimaryButton(
                        text = if (myBetActive && !cashedOut) "Ставка принята" else "Сделать ставку",
                        onClick = {
                            scope.launch {
                                if (repo.placeBet(bet)) {
                                    myBetActive = true
                                    repo.incTask("play5")
                                    repo.incTask("playRocket")
                                    message = "Ставка $bet ⭐ принята"
                                } else message = "Не хватает звёзд"
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = canBet
                    )
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Автовывод (x): ", color = TextSecondary, fontSize = 13.sp)
                GhostButton(autoCashout.ifBlank { "выкл" }, onClick = {
                    autoCashout = when (autoCashout) { "" -> "1.5"; "1.5" -> "2.0"; "2.0" -> "3.0"; else -> "" }
                }, modifier = Modifier.width(90.dp))
            }
        }
        item {
            Text("Игроки ${bots.size} · банк ${formatStars(bots.sumOf { it.bet })} ⭐", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
        items(bots) { b ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgCard).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("👤", fontSize = 16.sp)
                Spacer(Modifier.width(8.dp))
                Text(b.name, color = TextPrimary, modifier = Modifier.weight(1f), fontSize = 13.sp)
                Text("${b.bet} ⭐", color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.width(10.dp))
                when {
                    b.cashout != null -> Text(String.format("x%.2f", b.cashout), color = Green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    b.busted -> Text("краш", color = Red, fontSize = 12.sp)
                    else -> Text("в игре", color = Blue, fontSize = 12.sp)
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showRules) InfoDialog("Правила Ракеты", "Сделай ставку во время отсчёта. После старта множитель растёт. Нажми «Забрать» до краша, чтобы получить ставку × множитель. Если ракета взорвётся раньше — ставка сгорает. Это симулятор на виртуальные звёзды.", onDismiss = { showRules = false })
    if (showFair) InfoDialog("Проверка честности", "Seed раунда: $roundSeed\nХэш: ${com.example.starup.domain.Fairness.roundHash(roundSeed, crashAt.toString())}\nКраш-точка: ${String.format("%.2f", crashAt)}x\nРезультат генерируется локально (RNG) до начала раунда и не зависит от ставки.", onDismiss = { showFair = false })
}

@Composable
private fun RocketSky(multiplier: Double, phase: RocketPhase) {
    val inf = rememberInfiniteTransition(label = "stars")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "d")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        for (i in 0..30) {
            val x = ((i * 97 % w.toInt()) + w * drift * (if (i % 2 == 0) 0.2f else -0.1f)) % w
            val y = ((i * 53 % h.toInt()).toFloat())
            drawCircle(Color.White.copy(alpha = 0.6f), radius = if (i % 3 == 0) 3f else 1.5f, center = Offset(x, y))
        }
        drawCircle(Color.White.copy(alpha = 0.08f), radius = 90f, center = Offset(w * 0.2f, h * 0.8f))
        drawCircle(Color.White.copy(alpha = 0.08f), radius = 70f, center = Offset(w * 0.75f, h * 0.75f))
        val rocketY = when (phase) {
            RocketPhase.BETTING -> h * 0.72f
            RocketPhase.FLYING -> (h * 0.68f - (multiplier.toFloat() * 18f)).coerceIn(h * 0.25f, h * 0.72f)
            RocketPhase.CRASHED -> h * 0.45f
        }
        val rx = w * 0.5f
        if (phase == RocketPhase.FLYING) {
            val flame = Path().apply {
                moveTo(rx - 10f, rocketY + 28f); lineTo(rx, rocketY + 55f + (drift * 10f)); lineTo(rx + 10f, rocketY + 28f); close()
            }
            drawPath(flame, Brush.verticalGradient(listOf(Color(0xFFFFD54A), Color(0xFFFF6D00))))
        }
        drawRoundRect(Color(0xFFECEFF1), topLeft = Offset(rx - 14f, rocketY - 28f), size = androidx.compose.ui.geometry.Size(28f, 56f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f,14f))
        drawCircle(Color(0xFF6C63FF), radius = 8f, center = Offset(rx, rocketY - 6f))
        val nose = Path().apply { moveTo(rx - 14f, rocketY - 28f); lineTo(rx, rocketY - 52f); lineTo(rx + 14f, rocketY - 28f); close() }
        drawPath(nose, Color(0xFFFF5D73))
        val lf = Path().apply { moveTo(rx - 14f, rocketY + 10f); lineTo(rx - 30f, rocketY + 34f); lineTo(rx - 14f, rocketY + 26f); close() }
        val rf = Path().apply { moveTo(rx + 14f, rocketY + 10f); lineTo(rx + 30f, rocketY + 34f); lineTo(rx + 14f, rocketY + 26f); close() }
        drawPath(lf, Color(0xFF8B5CF6)); drawPath(rf, Color(0xFF8B5CF6))
        drawCircle(Color.White, radius = 7f, center = Offset(rx, rocketY - 58f))
        drawCircle(Color(0xFF333333), radius = 2f, center = Offset(rx - 3f, rocketY - 60f))
        drawCircle(Color(0xFF333333), radius = 2f, center = Offset(rx + 3f, rocketY - 60f))
        if (phase == RocketPhase.CRASHED) {
            drawCircle(Color(0xFFFF8A65).copy(alpha = 0.35f), radius = 50f, center = Offset(rx, rocketY))
            drawCircle(Color(0xFFFFD54A).copy(alpha = 0.25f), radius = 30f, center = Offset(rx, rocketY))
        }
    }
}
