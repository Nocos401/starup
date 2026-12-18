package com.example.starup.ui.screens.games

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.geometry.Size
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
import com.example.starup.domain.PlanePickup
import com.example.starup.domain.PlanePickupKind
import com.example.starup.domain.PlaneRoundPlan
import com.example.starup.domain.PlaneSpeed
import com.example.starup.ui.components.GhostButton
import com.example.starup.ui.components.InfoDialog
import com.example.starup.ui.components.PrimaryButton
import com.example.starup.ui.components.SmallChip
import com.example.starup.ui.formatStars
import com.example.starup.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

private enum class PlanePhase { WAIT, FLYING, LANDED, CRASHED }

private data class FloatText(val text: String, val color: Color, val x: Float, val y: Float, val ageMs: Long = 0L)

@Composable
fun PlaneScreen(repo: StarRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val balance by repo.balanceFlow.collectAsState(initial = 100L)

    var phase by remember { mutableStateOf(PlanePhase.WAIT) }
    var speed by remember { mutableStateOf(PlaneSpeed.NORMAL) }
    var bet by remember { mutableLongStateOf(50L) }
    var betPlaced by remember { mutableStateOf(false) }
    var shield by remember { mutableStateOf(false) } // water landing insurance
    var message by remember { mutableStateOf("Выбери скорость и ставку, затем жми Play") }

    var progress by remember { mutableStateOf(0f) } // 0..1 across map
    var altitude by remember { mutableStateOf(0.55f) } // 0..1 (0 = water/crash)
    var collected by remember { mutableLongStateOf(0L) }
    var multiplier by remember { mutableDoubleStateOf(1.0) }
    var history by remember { mutableStateOf(listOf<String>()) }
    var showRules by remember { mutableStateOf(false) }
    var showFair by remember { mutableStateOf(false) }
    var soundOn by remember { mutableStateOf(true) }
    var seed by remember { mutableLongStateOf(Random.nextLong().let { if (it < 0) -it else it }) }
    var plan by remember { mutableStateOf(PlaneRoundPlan(seed = 0L, speed = PlaneSpeed.NORMAL, durationMs = 10000L, pickups = emptyList(), finishWin = true)) }
    var bots by remember { mutableStateOf(listOf<BotBet>()) }
    val hitPickups = remember { mutableStateListOf<Int>() }
    val floatTexts = remember { mutableStateListOf<FloatText>() }

    fun resetRound() {
        phase = PlanePhase.WAIT
        progress = 0f
        altitude = 0.55f
        collected = 0L
        multiplier = 1.0
        betPlaced = false
        shield = false
        hitPickups.clear()
        floatTexts.clear()
        seed = Random.nextLong().let { if (it < 0) -it else it }
        plan = PlaneGame.generatePlan(speed, Random(seed), seed)
        bots = List(7) { BotBet(FakeData.botName(), listOf(10L, 20L, 50L, 100L).random()) }
        message = "Выбери скорость и ставку, затем жми Play"
    }

    LaunchedEffect(Unit) { resetRound() }

    fun totalWin(): Long {
        // collected is additive stars (includes bet base logic? no - we track bonus winnings from pickups relative to bet)
        // Design: start from bet, apply pickups.
        val base = if (betPlaced) bet else 0L
        val fromMult = (base * multiplier).toLong()
        return (fromMult + collected).coerceAtLeast(0L)
    }

    fun startFlight() {
        if (phase != PlanePhase.WAIT) return
        scope.launch {
            if (!betPlaced) {
                if (balance < bet || bet <= 0) { message = "Не хватает звёзд"; return@launch }
                val ok = repo.placeBet(bet)
                if (!ok) { message = "Не хватает звёзд"; return@launch }
                betPlaced = true
                repo.incTask("play5")
            }
            // plan/seed already prepared for this round; keep them for fairness verification
            hitPickups.clear()
            floatTexts.clear()
            progress = 0f
            altitude = 0.58f
            collected = 0L
            multiplier = 1.0
            phase = PlanePhase.FLYING
            message = "Самолёт взлетел!"
        }
    }

    LaunchedEffect(phase) {
        if (phase != PlanePhase.FLYING) return@LaunchedEffect
        val start = System.currentTimeMillis()
        val total = plan.durationMs
        var lastTick = start
        while (phase == PlanePhase.FLYING) {
            val now = System.currentTimeMillis()
            val dt = (now - lastTick).coerceAtMost(100L)
            lastTick = now
            val elapsed = now - start
            progress = (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)

            // natural wave + gentle descent pressure by speed
            val wave = (sin(progress * 18f) * 0.05f) + (sin(progress * 7f) * 0.025f)
            val decay = when (plan.speed) {
                PlaneSpeed.SLOW -> 0.0009f
                PlaneSpeed.NORMAL -> 0.0013f
                PlaneSpeed.FAST -> 0.0018f
                PlaneSpeed.TURBO -> 0.0024f
            }
            altitude = (altitude + wave * 0.02f - decay * (dt / 16f)).coerceIn(0f, 1f)

            // pickup collisions
            plan.pickups.forEachIndexed { idx, p ->
                if (idx in hitPickups) return@forEachIndexed
                val dx = kotlin.math.abs(progress - p.at.toFloat())
                val dy = kotlin.math.abs((altitude - 0.5f) - p.y)
                if (dx < 0.025f && dy < 0.16f) {
                    hitPickups.add(idx)
                    when (p.kind) {
                        PlanePickupKind.PLUS1 -> {
                            collected += 1
                            altitude = (altitude + 0.06f).coerceAtMost(1f)
                            floatTexts.add(FloatText("+1 ⭐", Green, progress, altitude))
                            message = "Подобрал +1 ⭐"
                        }
                        PlanePickupKind.PLUS5 -> {
                            collected += 5
                            altitude = (altitude + 0.10f).coerceAtMost(1f)
                            floatTexts.add(FloatText("+5 ⭐", Green, progress, altitude))
                            message = "Подобрал +5 ⭐"
                        }
                        PlanePickupKind.MUL2 -> {
                            multiplier *= 2.0
                            altitude = (altitude + 0.08f).coerceAtMost(1f)
                            floatTexts.add(FloatText("×2", Gold, progress, altitude))
                            message = "Множитель ×2!"
                        }
                        PlanePickupKind.MUL3 -> {
                            multiplier *= 3.0
                            altitude = (altitude + 0.10f).coerceAtMost(1f)
                            floatTexts.add(FloatText("×3", Gold, progress, altitude))
                            message = "Множитель ×3!"
                        }
                        PlanePickupKind.BOMB -> {
                            altitude = (altitude - 0.28f).coerceAtLeast(0f)
                            collected = (collected - 3).coerceAtLeast(0L)
                            multiplier = (multiplier * 0.8).coerceAtLeast(1.0)
                            floatTexts.add(FloatText("-бомба", Red, progress, altitude))
                            message = "Бомба! -3 ⭐ и просадка"
                        }
                    }
                }
            }

            // age floating texts
            if (floatTexts.isNotEmpty()) {
                val aged = floatTexts.map { it.copy(ageMs = it.ageMs + dt) }.filter { it.ageMs < 1200 }
                floatTexts.clear(); floatTexts.addAll(aged)
            }

            // bots visual
            bots = bots.map { b ->
                if (b.cashout == null && !b.busted) {
                    // bots "survive" randomly to end depending on speed
                    val failChance = when (plan.speed) { PlaneSpeed.SLOW -> 0.001; PlaneSpeed.NORMAL -> 0.002; PlaneSpeed.FAST -> 0.003; PlaneSpeed.TURBO -> 0.004 }
                    if (Random.nextDouble() < failChance) b.copy(busted = true) else b
                } else b
            }

            // crash check
            if (altitude <= 0.02f) {
                altitude = 0f
                val refund = if (shield) (bet / 2) else 0L
                if (refund > 0) {
                    repo.recordWin(refund)
                    message = "Упал в воду! Страховка вернула $refund ⭐"
                    history = listOf("💧 ${formatStars(refund)}") + history.take(12)
                } else {
                    message = "Самолёт упал в воду. Ставка сгорела"
                    history = listOf("💥 0") + history.take(12)
                }
                bots = bots.map { if (it.cashout == null) it.copy(busted = true) else it }
                phase = PlanePhase.CRASHED
                return@LaunchedEffect
            }

            // finish
            if (progress >= 1f) {
                progress = 1f
                val win = totalWin().coerceAtLeast(0L)
                if (win > 0) {
                    repo.recordWin(win)
                    if (multiplier >= 2.0) repo.incTask("win2x")
                }
                message = "Приземление! +${formatStars(win)} ⭐"
                history = listOf("✅ ${String.format("%.2f", multiplier)}x") + history.take(12)
                bots = bots.map { if (it.cashout == null) it.copy(cashout = multiplier) else it }
                phase = PlanePhase.LANDED
                return@LaunchedEffect
            }

            delay(50)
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
                    val c = when { v.startsWith("✅") -> Green; v.startsWith("💧") -> Blue; else -> Red }
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(BgCard2).padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(v, color = c, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Box(
                modifier = Modifier.fillMaxWidth().height(290.dp).clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF6EC6FF), Color(0xFF2E7DBA), Color(0xFF1A4D7A))))
            ) {
                PlaneAutoCanvas(progress = progress, altitude = altitude, phase = phase, pickups = plan.pickups, hit = hitPickups.toSet())
                // floating pickup texts
                floatTexts.forEach { ft ->
                    val alpha = (1f - (ft.ageMs / 1200f)).coerceIn(0f, 1f)
                    val xFrac = 0.12f + ft.x * 0.76f
                    val waterYFrac = 0.78f
                    val yFrac = waterYFrac - 0.06f - (ft.y * (waterYFrac - 0.15f)) - (ft.ageMs / 1800f)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(start = (xFrac * 300).dp.coerceAtLeast(0.dp), top = (yFrac * 260).dp.coerceAtLeast(0.dp))
                    ) {
                        Text(ft.text, color = ft.color.copy(alpha = alpha), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                }
                Column(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                    Text(message, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Высота: ${(altitude * 100).toInt()}%", color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp)
                }
                Column(Modifier.align(Alignment.TopEnd).padding(12.dp), horizontalAlignment = Alignment.End) {
                    Text(String.format("%.2fx", multiplier), color = Gold, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                    Text("+${formatStars(collected)} ⭐", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Итого: ${formatStars(totalWin())} ⭐", color = Color.White, fontSize = 12.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Скорость:", color = TextSecondary, fontSize = 13.sp)
                SmallChip("Медл", selected = speed == PlaneSpeed.SLOW) { if (phase == PlanePhase.WAIT) { speed = PlaneSpeed.SLOW; plan = PlaneGame.generatePlan(speed, Random(seed), seed) } }
                SmallChip("Норм", selected = speed == PlaneSpeed.NORMAL) { if (phase == PlanePhase.WAIT) { speed = PlaneSpeed.NORMAL; plan = PlaneGame.generatePlan(speed, Random(seed), seed) } }
                SmallChip("Быстро", selected = speed == PlaneSpeed.FAST) { if (phase == PlanePhase.WAIT) { speed = PlaneSpeed.FAST; plan = PlaneGame.generatePlan(speed, Random(seed), seed) } }
                SmallChip("Турбо", selected = speed == PlaneSpeed.TURBO) { if (phase == PlanePhase.WAIT) { speed = PlaneSpeed.TURBO; plan = PlaneGame.generatePlan(speed, Random(seed), seed) } }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("10", onClick = { if (phase == PlanePhase.WAIT && !betPlaced) bet = 10 }, modifier = Modifier.weight(1f))
                GhostButton("50", onClick = { if (phase == PlanePhase.WAIT && !betPlaced) bet = 50 }, modifier = Modifier.weight(1f))
                GhostButton("100", onClick = { if (phase == PlanePhase.WAIT && !betPlaced) bet = 100 }, modifier = Modifier.weight(1f))
                GhostButton("МАКС", onClick = { if (phase == PlanePhase.WAIT && !betPlaced) bet = balance.coerceAtLeast(10) }, modifier = Modifier.weight(1f))
            }
        }
        item {
            Text("Ставка: ${formatStars(bet)} ⭐  •  Баланс: ${formatStars(balance)} ⭐", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
        item {
            val canPlay = phase == PlanePhase.WAIT
            val canNew = phase == PlanePhase.LANDED || phase == PlanePhase.CRASHED
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = when (phase) {
                        PlanePhase.WAIT -> "Play"
                        PlanePhase.FLYING -> "В полёте..."
                        PlanePhase.LANDED, PlanePhase.CRASHED -> "Новый раунд"
                    },
                    onClick = {
                        if (canPlay) startFlight() else if (canNew) resetRound()
                    },
                    modifier = Modifier.weight(1f),
                    enabled = canPlay || canNew
                )
                PrimaryButton(
                    text = if (shield) "Страховка куплена" else "Посадка на воду (45 ⭐)",
                    onClick = {
                        scope.launch {
                            if (!shield && phase == PlanePhase.WAIT) {
                                if (repo.placeBet(45)) { shield = true; message = "Страховка активна (возврат 50% при падении)" }
                                else message = "Не хватает звёзд для страховки"
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !shield && phase == PlanePhase.WAIT,
                    brush = Brush.horizontalGradient(listOf(Blue, Color(0xFF0288D1)))
                )
            }
        }
        item { Text("Игроки ${bots.size}", color = TextPrimary, fontWeight = FontWeight.SemiBold) }
        items(bots) { b ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgCard).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("👤"); Spacer(Modifier.width(8.dp))
                Text(b.name, color = TextPrimary, modifier = Modifier.weight(1f), fontSize = 13.sp)
                Text("${b.bet} ⭐", color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.width(8.dp))
                when {
                    b.cashout != null -> Text("долетел", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    b.busted -> Text("упал", color = Red, fontSize = 12.sp)
                    else -> Text("летит", color = Blue, fontSize = 12.sp)
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showRules) InfoDialog(
        "Правила «Самолёт»",
        "Выбери ставку и скорость (выше скорость = выше риск и награды), затем нажми Play. " +
            "Самолёт летит сам: покачивается вверх-вниз. По пути встречаются бонусы (+1 ⭐, +5 ⭐, ×2, ×3) и бомбы. " +
            "Бонус поднимает самолёт и увеличивает выигрыш, бомба опускает и уменьшает награду. " +
            "Если высота упадёт до воды — самолёт разобьётся, ставка сгорит. " +
            "Награда выплачивается только при успешной посадке на правом островке. " +
            "Страховка «Посадка на воду» (45 ⭐) возвращает 50% ставки при падении. Это симулятор на виртуальные звёзды.",
        onDismiss = { showRules = false }
    )
    if (showFair) {
        val pickupsStr = plan.pickups.joinToString { "${it.kind}@${"%.2f".format(it.at)}" }
        InfoDialog(
            "Проверка честности",
            "Seed раунда: $seed\nСкорость: ${speed.label}\nДлительность: ${plan.durationMs}мс\nПредметы: ${plan.pickups.size}\n$pickupsStr\nТрасса генерируется локально (RNG) из seed до старта.",
            onDismiss = { showFair = false }
        )
    }
}

@Composable
private fun PlaneAutoCanvas(
    progress: Float,
    altitude: Float,
    phase: PlanePhase,
    pickups: List<PlanePickup>,
    hit: Set<Int>
) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val waterY = h * 0.78f

        // sky details
        drawCircle(Color.White.copy(alpha = 0.22f), radius = 50f, center = Offset(w * 0.15f, h * 0.25f))
        drawCircle(Color.White.copy(alpha = 0.18f), radius = 35f, center = Offset(w * 0.22f, h * 0.23f))
        drawCircle(Color.White.copy(alpha = 0.16f), radius = 60f, center = Offset(w * 0.7f, h * 0.2f))
        drawCircle(Color.White.copy(alpha = 0.12f), radius = 35f, center = Offset(w * 0.78f, h * 0.22f))

        // water
        drawRect(Brush.verticalGradient(listOf(Color(0xFF2F9CC0), Color(0xFF156A8A))), topLeft = Offset(0f, waterY), size = Size(w, h - waterY))
        // waves
        var x = 0f
        while (x < w) {
            drawLine(Color.White.copy(alpha = 0.25f), Offset(x, waterY + 10f), Offset(x + 18f, waterY + 10f), strokeWidth = 2f)
            x += 34f
        }

        // left island (start)
        drawOval(Color(0xFFF2D16B), topLeft = Offset(w * 0.02f, waterY - 22f), size = Size(w * 0.22f, h * 0.16f))
        drawRect(Color(0xFFD7D7D7), topLeft = Offset(w * 0.05f, waterY - 10f), size = Size(w * 0.15f, 8f))
        // palm-ish
        drawLine(Color(0xFF8D6E63), Offset(w * 0.06f, waterY - 10f), Offset(w * 0.06f, waterY - 45f), strokeWidth = 4f)
        drawCircle(Color(0xFF66BB6A), radius = 10f, center = Offset(w * 0.06f, waterY - 48f))

        // right island (finish)
        drawOval(Color(0xFFF2D16B), topLeft = Offset(w * 0.76f, waterY - 22f), size = Size(w * 0.22f, h * 0.16f))
        drawRect(Color(0xFFD7D7D7), topLeft = Offset(w * 0.8f, waterY - 10f), size = Size(w * 0.15f, 8f))
        drawLine(Color(0xFF8D6E63), Offset(w * 0.93f, waterY - 10f), Offset(w * 0.93f, waterY - 45f), strokeWidth = 4f)
        drawCircle(Color(0xFF66BB6A), radius = 10f, center = Offset(w * 0.93f, waterY - 48f))
        // flag
        drawLine(Color.White, Offset(w * 0.86f, waterY - 10f), Offset(w * 0.86f, waterY - 40f), strokeWidth = 2f)
        val flag = Path().apply { moveTo(w * 0.86f, waterY - 40f); lineTo(w * 0.90f, waterY - 34f); lineTo(w * 0.86f, waterY - 28f); close() }
        drawPath(flag, Color(0xFFFF5D73))

        // flight path (faint)
        val path = Path()
        val steps = 40
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val px = w * 0.12f + t * (w * 0.76f)
            val wave = (sin(t * 18f) * 0.05f) + (sin(t * 7f) * 0.025f)
            val baseAlt = 0.55f + wave
            val py = waterY - 20f - baseAlt * (waterY - h * 0.15f)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, Color.White.copy(alpha = 0.15f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))

        // pickups
        pickups.forEachIndexed { idx, p ->
            if (idx in hit) return@forEachIndexed
            val px = w * 0.12f + p.at.toFloat() * (w * 0.76f)
            val py = waterY - 20f - ((0.5f + p.y) * (waterY - h * 0.15f))
            when (p.kind) {
                PlanePickupKind.BOMB -> {
                    drawCircle(Color(0xFF333333), radius = 12f, center = Offset(px, py))
                    drawCircle(Color(0xFFFF5D73), radius = 4f, center = Offset(px, py - 10f))
                    drawLine(Color(0xFFFFD54A), Offset(px, py - 14f), Offset(px + 4f, py - 20f), strokeWidth = 2f)
                }
                PlanePickupKind.PLUS1, PlanePickupKind.PLUS5 -> {
                    drawCircle(Color(0xFF35D07F), radius = 13f, center = Offset(px, py))
                    drawCircle(Color.White.copy(alpha = 0.25f), radius = 6f, center = Offset(px - 2f, py - 2f))
                }
                PlanePickupKind.MUL2, PlanePickupKind.MUL3 -> {
                    drawCircle(Color(0xFFFFD54A), radius = 13f, center = Offset(px, py))
                    drawCircle(Color.White.copy(alpha = 0.25f), radius = 6f, center = Offset(px - 2f, py - 2f))
                }
            }
        }

        // plane position
        val planeX = w * 0.12f + progress * (w * 0.76f)
        val planeY = waterY - 20f - (altitude * (waterY - h * 0.15f))
        val tilt = (sin(progress * 10f) * 0.15f)

        // shadow on water
        drawOval(Color.Black.copy(alpha = 0.15f), topLeft = Offset(planeX - 18f, waterY + 8f), size = Size(36f, 8f))

        // plane body
        val color = when (phase) {
            PlanePhase.CRASHED -> Color(0xFFFF8A80)
            else -> Color(0xFFE53935)
        }
        drawRoundRect(color, topLeft = Offset(planeX - 28f, planeY - 8f), size = Size(64f, 18f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(9f, 9f))
        val tail = Path().apply { moveTo(planeX - 28f, planeY); lineTo(planeX - 44f, planeY - 18f); lineTo(planeX - 20f, planeY - 6f); close() }
        drawPath(tail, color)
        val wing = Path().apply { moveTo(planeX, planeY + 2f); lineTo(planeX - 12f, planeY + 24f); lineTo(planeX + 16f, planeY + 4f); close() }
        drawPath(wing, Color(0xFFB71C1C))
        drawCircle(Color(0xFFB3E5FC), radius = 5f, center = Offset(planeX + 18f, planeY - 2f))
        // prop
        drawLine(Color.White, Offset(planeX + 36f, planeY - 10f), Offset(planeX + 36f, planeY + 10f), strokeWidth = 3f)
        // small trail
        if (phase == PlanePhase.FLYING) {
            drawLine(Color.White.copy(alpha = 0.4f), Offset(planeX - 44f, planeY + 2f), Offset(planeX - 70f, planeY + 6f), strokeWidth = 2f)
        }


        // crash splash
        if (phase == PlanePhase.CRASHED) {
            drawCircle(Color.White.copy(alpha = 0.35f), radius = 28f, center = Offset(planeX, waterY - 5f))
            drawCircle(Color(0xFFB3E5FC).copy(alpha = 0.35f), radius = 44f, center = Offset(planeX, waterY - 5f))
        }
        // landed marker
        if (phase == PlanePhase.LANDED) {
            drawCircle(Color(0xFF66FF99).copy(alpha = 0.25f), radius = 40f, center = Offset(planeX, planeY))
        }
    }
}
