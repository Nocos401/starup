package com.example.starup.ui.screens.games

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.starup.data.StarRepository
import com.example.starup.domain.CaseGame
import com.example.starup.domain.CowDifficulty
import com.example.starup.domain.CowGame
import com.example.starup.ui.components.GhostButton
import com.example.starup.ui.components.InfoDialog
import com.example.starup.ui.components.PrimaryButton
import com.example.starup.ui.components.SmallChip
import com.example.starup.ui.formatStars
import com.example.starup.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class CowPhase { IDLE, PLAYING, CRASHED, CASHED }

@Composable
fun CowScreen(repo: StarRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val balance by repo.balanceFlow.collectAsState(initial = 100L)
    var difficulty by remember { mutableStateOf(CowDifficulty.EASY) }
    var bet by remember { mutableLongStateOf(50L) }
    var phase by remember { mutableStateOf(CowPhase.IDLE) }
    var step by remember { mutableIntStateOf(0) } // safe steps passed
    // road: true = car/crash at that index (index 0 is first step)
    val road = remember { mutableStateListOf<Boolean>() }
    var message by remember { mutableStateOf("Выбери ставку и нажми «Старт»") }
    var history by remember { mutableStateOf(listOf<Double>()) }
    var showRules by remember { mutableStateOf(false) }
    var showFair by remember { mutableStateOf(false) }
    var soundOn by remember { mutableStateOf(true) }
    var seed by remember { mutableLongStateOf(Random.nextLong().let { if (it < 0) -it else it }) }
    var rng by remember { mutableStateOf(Random(seed)) }

    // teddy gift
    var showTeddy by remember { mutableStateOf(false) }
    var teddyClaimedThisRun by remember { mutableStateOf(false) }

    // animation
    val cameraOffset = remember { Animatable(0f) } // in "tiles"
    var carAnim by remember { mutableStateOf(false) } // show car hit
    var crashStepIndex by remember { mutableIntStateOf(-1) }

    fun currentMult(): Double = if (step <= 0) 1.0 else CowGame.multiplierForStep(step, difficulty)
    fun currentReward(): Long = (bet * currentMult()).toLong()

    fun ensureRoadUpTo(target: Int) {
        while (road.size <= target + 6) {
            road.add(CowGame.isCar(rng, difficulty))
        }
    }

    fun resetRoundState() {
        road.clear()
        step = 0
        crashStepIndex = -1
        carAnim = false
        teddyClaimedThisRun = false
        showTeddy = false
        scope.launch { cameraOffset.snapTo(0f) }
    }

    fun startGame() {
        scope.launch {
            if (phase == CowPhase.PLAYING) return@launch
            if (balance < bet || bet <= 0) { message = "Не хватает звёзд"; return@launch }
            val ok = repo.placeBet(bet)
            if (!ok) { message = "Не хватает звёзд"; return@launch }
            repo.incTask("play5")
            seed = Random.nextLong().let { if (it < 0) -it else it }
            rng = Random(seed)
            resetRoundState()
            ensureRoadUpTo(0)
            phase = CowPhase.PLAYING
            message = "Иди вперёд! Забрать можно в любой момент"
        }
    }

    fun triggerTeddyIfNeeded() {
        if (!teddyClaimedThisRun && phase == CowPhase.PLAYING && currentReward() >= 15L && step > 0) {
            showTeddy = true
        }
    }

    fun doStep() {
        if (phase != CowPhase.PLAYING) return
        ensureRoadUpTo(step)
        val idx = step
        val car = road[idx]
        if (car) {
            crashStepIndex = idx
            carAnim = true
            phase = CowPhase.CRASHED
            history = listOf(0.0) + history.take(12)
            message = "Машина сбила корову! Ставка сгорела"
        } else {
            step += 1
            ensureRoadUpTo(step)
            message = "Безопасно! ${String.format("%.2f", currentMult())}x • ${formatStars(currentReward())} ⭐"
            scope.launch {
                // smooth camera scroll to keep cow centered on next tile
                cameraOffset.animateTo(step.toFloat(), animationSpec = tween(260, easing = LinearEasing))
            }
            triggerTeddyIfNeeded()
        }
    }

    fun cashout() {
        if (phase != CowPhase.PLAYING || step <= 0) return
        val win = currentReward()
        scope.launch {
            repo.recordWin(win)
            if (currentMult() >= 2.0) repo.incTask("win2x")
        }
        phase = CowPhase.CASHED
        history = listOf(currentMult()) + history.take(12)
        message = "Забрано ${String.format("%.2f", currentMult())}x = $win ⭐"
    }

    // Teddy choices
    fun sellTeddy() {
        // "продать мишку за 15 ⭐" - award 15 now, game continues? Or just gives 15?
        // Spec: "Игрок выбирает: продать мишку за 15 ⭐ или забрать мишку вместе с +10 ⭐, итого 25 ⭐ (мишка продаётся сразу по цене 15 + бонус 10)"
        // This reads as an immediate reward choice independent of continuing? Better treat as immediate bonus credited; game can continue.
        scope.launch { repo.addBalance(15L) }
        teddyClaimedThisRun = true
        showTeddy = false
        message = "Мишка продан за 15 ⭐. Игра продолжается!"
    }
    fun takeTeddyWithBonus() {
        // "забрать мишку вместе с +10 ⭐, итого 25 ⭐ (мишка продаётся сразу по цене 15 + бонус 10)"
        scope.launch {
            repo.addBalance(CaseGame.TEDDY_PRICE + CaseGame.TEDDY_BONUS)
        }
        teddyClaimedThisRun = true
        showTeddy = false
        message = "Мишка + 10 ⭐ бонуса получены (25 ⭐)! Игра продолжается!"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GhostButton("← Назад", onClick = onBack, modifier = Modifier.width(100.dp))
                Spacer(Modifier.width(10.dp))
                Text("Коровка", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                GhostButton(if (soundOn) "🔊" else "🔇", onClick = { soundOn = !soundOn }, modifier = Modifier.width(44.dp))
                Spacer(Modifier.width(6.dp))
                GhostButton("?", onClick = { showRules = true }, modifier = Modifier.width(44.dp))
                Spacer(Modifier.width(6.dp))
                GhostButton("🛡", onClick = { showFair = true }, modifier = Modifier.width(44.dp))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                CowDifficulty.entries.forEach { d ->
                    SmallChip(d.label, selected = difficulty == d) { if (phase != CowPhase.PLAYING) difficulty = d }
                }
            }
        }
        item {
            Box(
                modifier = Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF2E7D5B), Color(0xFF6BCB8B))))
            ) {
                CowRoadInfiniteCanvas(
                    step = step,
                    road = road.toList(),
                    phase = phase,
                    difficulty = difficulty,
                    cameraOffset = cameraOffset.value,
                    crashStepIndex = crashStepIndex,
                    showCarAnim = carAnim
                )
                Column(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                    Text("Бесконечная дорога", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(message, color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, lineHeight = 15.sp)
                }
                Column(Modifier.align(Alignment.TopEnd).padding(12.dp), horizontalAlignment = Alignment.End) {
                    Text(String.format("%.2fx", currentMult()), color = Gold, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Шаг $step", color = Color.White, fontSize = 12.sp)
                    if (phase == CowPhase.PLAYING && step > 0) {
                        Text("${formatStars(currentReward())} ⭐", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GhostButton("½", onClick = { if (phase != CowPhase.PLAYING) bet = (bet / 2).coerceAtLeast(10) }, modifier = Modifier.weight(1f))
                GhostButton("2×", onClick = { if (phase != CowPhase.PLAYING) bet = (bet * 2).coerceAtMost(100000) }, modifier = Modifier.weight(1f))
                GhostButton("МАКС", onClick = { if (phase != CowPhase.PLAYING) bet = balance.coerceAtLeast(10) }, modifier = Modifier.weight(1f))
            }
        }
        item {
            Text("Ставка: ${formatStars(bet)} ⭐  •  Баланс: ${formatStars(balance)} ⭐", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
        item {
            if (phase == CowPhase.PLAYING) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("Шаг вперёд", onClick = { doStep() }, modifier = Modifier.weight(1f))
                    PrimaryButton(
                        "Забрать ${if (step > 0) formatStars(currentReward()) + " ⭐" else ""}",
                        onClick = { cashout() },
                        modifier = Modifier.weight(1f),
                        enabled = step > 0,
                        brush = Brush.horizontalGradient(listOf(Green, Color(0xFF66E0A3)))
                    )
                }
            } else {
                PrimaryButton("Начать игру", onClick = { startGame() }, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            val chance = (difficulty.crashChance * 100).toInt()
            Text("Риск на шаг: ~$chance%  •  рост: +${difficulty.multStep}x/шаг", color = TextSecondary, fontSize = 12.sp)
        }
        item {
            Text("История", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (history.isEmpty()) Text("Пока пусто", color = TextSecondary, fontSize = 12.sp)
                history.forEach { h ->
                    val label = if (h == 0.0) "краш" else String.format("%.2fx", h)
                    val c = when { h == 0.0 -> Red; h >= 2.0 -> Green; else -> Gold }
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(BgCard2).padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(label, color = c, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showTeddy) {
        TeddyDialog(
            onSell = { sellTeddy() },
            onKeepBonus = { takeTeddyWithBonus() }
        )
    }

    if (showRules) InfoDialog(
        "Правила «Коровка»",
        "Бесконечная дорога по прямой. Каждый шаг — шанс, что корову собьёт машина (зависит от сложности). " +
            "Чем дальше прошла, тем больше множитель. Кнопку «Забрать» можно нажать в любой момент. " +
            "Если корову сбили — ставка и накопленная награда сгорают. " +
            "При награде от 15 ⭐ может выпасть плюшевый мишка: продать за 15 ⭐ или забрать мишку + 10 ⭐ бонусом (итого 25 ⭐). " +
            "Это симулятор на виртуальные звёзды.",
        onDismiss = { showRules = false }
    )
    if (showFair) {
        val preview = road.take(20).joinToString(",") { if (it) "1" else "0" }
        InfoDialog(
            "Проверка честности",
            "Seed раунда: $seed\nСложность: ${difficulty.label}\nШагов пройдено: $step\nПервые шаги дороги (1=машина): $preview\nРезультат генерируется локально (RNG) из seed.",
            onDismiss = { showFair = false }
        )
    }
}

@Composable
private fun TeddyDialog(onSell: () -> Unit, onKeepBonus: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(24.dp).clip(RoundedCornerShape(24.dp)).background(BgCard).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🐻", fontSize = 64.sp)
            Spacer(Modifier.height(8.dp))
            Text("Плюшевый мишка!", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text("Награда достигла 15 ⭐ — выпал подарок", color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Продать за 15 ⭐", onClick = onSell, modifier = Modifier.fillMaxWidth(), brush = Brush.horizontalGradient(listOf(Gold, Color(0xFFFFA726))))
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Мишка + 10 ⭐ бонус (итого 25 ⭐)", onClick = onKeepBonus, modifier = Modifier.fillMaxWidth(), brush = Brush.horizontalGradient(listOf(Purple, Pink)))
            Spacer(Modifier.height(8.dp))
            Text("Бонус зачисляется сразу, игра продолжается", color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun CowRoadInfiniteCanvas(
    step: Int,
    road: List<Boolean>,
    phase: CowPhase,
    difficulty: CowDifficulty,
    cameraOffset: Float,
    crashStepIndex: Int,
    showCarAnim: Boolean
) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val roadTop = h * 0.28f
        val roadBottom = h * 0.86f
        val roadH = roadBottom - roadTop
        val laneH = roadH / 3f

        // grass
        drawRect(Color(0xFF7ECF7A), topLeft = Offset.Zero, size = Size(w, roadTop))
        drawRect(Color(0xFF6BBF67), topLeft = Offset(0f, roadBottom), size = Size(w, h - roadBottom))
        // road
        drawRect(Color(0xFF4A4F66), topLeft = Offset(0f, roadTop), size = Size(w, roadH))
        // road edges
        drawLine(Color(0xFFE8D38A), Offset(0f, roadTop + 4f), Offset(w, roadTop + 4f), strokeWidth = 6f)
        drawLine(Color(0xFFE8D38A), Offset(0f, roadBottom - 4f), Offset(w, roadBottom - 4f), strokeWidth = 6f)
        // lane markers
        for (lane in 1..2) {
            val y = roadTop + laneH * lane
            var x = -((cameraOffset * 140f) % 80f)
            while (x < w + 80f) {
                drawLine(Color.White.copy(alpha = 0.7f), Offset(x, y), Offset(x + 40f, y), strokeWidth = 5f)
                x += 80f
            }
        }

        val tileW = 120f
        val startX = w * 0.22f
        val visibleRange = -1..8
        for (i in visibleRange) {
            val idx = step + i
            if (idx < 0) continue
            val cx = startX + i * tileW - (cameraOffset - step) * tileW
            if (cx < -tileW || cx > w + tileW) continue
            val cy = roadTop + roadH / 2f
            val isPassed = idx < step
            val isCurrent = idx == step
            val isCrash = phase == CowPhase.CRASHED && idx == crashStepIndex
            val color = when {
                isCrash -> Color(0xFFFF5D73)
                isPassed -> Color(0xFF35D07F)
                isCurrent -> Color(0xFFFFD54A)
                else -> Color(0xFF2B315A)
            }
            val radius = 30f
            drawCircle(color.copy(alpha = 0.28f), radius = radius, center = Offset(cx, cy))
            drawCircle(color, radius = radius, center = Offset(cx, cy), style = Stroke(3f))
            // multiplier label hint for upcoming tiles
            val m = CowGame.multiplierForStep((idx + 1).coerceAtLeast(1), difficulty)
            // draw small marker inside
            drawCircle(Color.White.copy(alpha = 0.12f), radius = 12f, center = Offset(cx, cy))
            // draw tiny lines to suggest hatch
            drawLine(color.copy(alpha = 0.8f), Offset(cx - 14f, cy), Offset(cx + 14f, cy), strokeWidth = 2f)
            drawLine(color.copy(alpha = 0.8f), Offset(cx, cy - 14f), Offset(cx, cy + 14f), strokeWidth = 2f)

            // car on crash tile
            if (isCrash && showCarAnim) {
                drawRoundRect(Color(0xFFFF5D73), topLeft = Offset(cx - 34f, cy - 20f), size = Size(68f, 38f), cornerRadius = CornerRadius(10f, 10f))
                drawRect(Color(0xFFB3E5FC), topLeft = Offset(cx - 14f, cy - 14f), size = Size(28f, 12f))
                drawCircle(Color(0xFF222222), radius = 7f, center = Offset(cx - 18f, cy + 18f))
                drawCircle(Color(0xFF222222), radius = 7f, center = Offset(cx + 18f, cy + 18f))
            }
        }

        // cow (player) - stays near left/center as camera scrolls
        val cowX = startX
        val cowY = roadTop + roadH / 2f - 52f
        val bob = if (phase == CowPhase.PLAYING) ((step % 2) * 2f) else 0f
        val cowDrawY = cowY - bob

        // shadow
        drawOval(Color.Black.copy(alpha = 0.2f), topLeft = Offset(cowX - 22f, cowDrawY + 30f), size = Size(44f, 10f))
        // body
        drawRoundRect(Color.White, topLeft = Offset(cowX - 22f, cowDrawY - 10f), size = Size(44f, 28f), cornerRadius = CornerRadius(10f, 10f))
        drawCircle(Color(0xFF2B2B2B), radius = 6f, center = Offset(cowX - 8f, cowDrawY + 4f))
        drawCircle(Color(0xFF2B2B2B), radius = 4f, center = Offset(cowX + 10f, cowDrawY + 10f))
        drawCircle(Color(0xFF2B2B2B), radius = 3f, center = Offset(cowX + 6f, cowDrawY - 2f))
        // legs
        drawLine(Color(0xFFEFEFEF), Offset(cowX - 12f, cowDrawY + 18f), Offset(cowX - 14f, cowDrawY + 30f), strokeWidth = 4f)
        drawLine(Color(0xFFEFEFEF), Offset(cowX + 12f, cowDrawY + 18f), Offset(cowX + 14f, cowDrawY + 30f), strokeWidth = 4f)
        // head
        drawCircle(Color.White, radius = 14f, center = Offset(cowX + 20f, cowDrawY - 12f))
        drawCircle(Color(0xFFFFC1CC), radius = 7f, center = Offset(cowX + 27f, cowDrawY - 6f))
        drawCircle(Color.Black, radius = 2f, center = Offset(cowX + 16f, cowDrawY - 15f))
        drawCircle(Color.Black, radius = 2f, center = Offset(cowX + 24f, cowDrawY - 17f))
        // horns
        drawLine(Color(0xFFE0C9A6), Offset(cowX + 10f, cowDrawY - 24f), Offset(cowX + 5f, cowDrawY - 33f), strokeWidth = 3f)
        drawLine(Color(0xFFE0C9A6), Offset(cowX + 28f, cowDrawY - 26f), Offset(cowX + 33f, cowDrawY - 34f), strokeWidth = 3f)
        // ears
        drawCircle(Color(0xFFF2D6D6), radius = 4f, center = Offset(cowX + 6f, cowDrawY - 16f))
        drawCircle(Color(0xFFF2D6D6), radius = 4f, center = Offset(cowX + 34f, cowDrawY - 18f))

        // crash effect
        if (phase == CowPhase.CRASHED) {
            drawCircle(Color(0xFFFFD54A).copy(alpha = 0.25f), radius = 48f, center = Offset(cowX + 10f, cowDrawY))
            drawCircle(Color(0xFFFF6D00).copy(alpha = 0.18f), radius = 70f, center = Offset(cowX + 10f, cowDrawY))
        }

        // next multiplier labels on right side
        // small hint
    }
}
