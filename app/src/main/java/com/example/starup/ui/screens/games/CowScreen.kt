package com.example.starup.ui.screens.games

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.starup.data.StarRepository
import com.example.starup.domain.CowDifficulty
import com.example.starup.domain.CowGame
import com.example.starup.ui.components.GhostButton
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
    var step by remember { mutableIntStateOf(0) }
    var road by remember { mutableStateOf(listOf<Boolean>()) }
    var message by remember { mutableStateOf("Выбери ставку и нажми «Начать игру»") }
    var history by remember { mutableStateOf(listOf<Double>()) }
    var winter by remember { mutableStateOf(true) }
    var auto by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showFair by remember { mutableStateOf(false) }
    var soundOn by remember { mutableStateOf(true) }
    var seed by remember { mutableLongStateOf(Random.nextLong().let { if (it < 0) -it else it }) }
    val stepsTotal = 12

    fun currentMult(): Double = if (step <= 0) 1.0 else CowGame.multiplierForStep(step, difficulty)

    fun startGame() {
        scope.launch {
            if (balance < bet || bet <= 0) { message = "Не хватает звёзд"; return@launch }
            val ok = repo.placeBet(bet)
            if (!ok) { message = "Не хватает звёзд"; return@launch }
            repo.incTask("play5")
            seed = Random.nextLong().let { if (it < 0) -it else it }
            road = CowGame.generateRoad(stepsTotal, difficulty, Random(seed))
            step = 0
            phase = CowPhase.PLAYING
            message = "Выбирай люк — машина или путь дальше"
        }
    }

    fun revealNext() {
        if (phase != CowPhase.PLAYING) return
        val idx = step
        if (idx >= road.size) return
        val car = road[idx]
        if (car) {
            phase = CowPhase.CRASHED
            history = listOf(0.0) + history.take(10)
            message = "Машина! Ставка потеряна"
        } else {
            step += 1
            message = "Безопасно! Множитель ${String.format("%.2f", currentMult())}x"
            if (step >= stepsTotal) {
                val win = (bet * currentMult()).toLong()
                scope.launch { repo.recordWin(win); if (currentMult() >= 2.0) repo.incTask("win2x") }
                phase = CowPhase.CASHED
                history = listOf(currentMult()) + history.take(10)
                message = "Финиш! +$win ⭐"
            } else if (auto && step >= 3) {
                // simple auto: cashout at step 3
                val win = (bet * currentMult()).toLong()
                scope.launch { repo.recordWin(win); if (currentMult() >= 2.0) repo.incTask("win2x") }
                phase = CowPhase.CASHED
                history = listOf(currentMult()) + history.take(10)
                message = "Авто-забор: +$win ⭐"
            }
        }
    }

    fun cashout() {
        if (phase != CowPhase.PLAYING || step <= 0) return
        val win = (bet * currentMult()).toLong()
        scope.launch { repo.recordWin(win); if (currentMult() >= 2.0) repo.incTask("win2x") }
        phase = CowPhase.CASHED
        history = listOf(currentMult()) + history.take(10)
        message = "Забрано ${String.format("%.2f", currentMult())}x = $win ⭐"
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CowDifficulty.entries.forEach { d ->
                    SmallChip(d.label, selected = difficulty == d) { if (phase != CowPhase.PLAYING) difficulty = d }
                }
            }
        }
        item {
            Box(
                modifier = Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(if (winter) listOf(Color(0xFF20345A), Color(0xFF3A5A7A)) else listOf(Color(0xFF2E7D5B), Color(0xFF6BCB8B))))
            ) {
                CowRoadCanvas(step = step, total = stepsTotal, phase = phase, winter = winter, difficulty = difficulty)
                // tappable manholes overlay (3 cols x 4 rows)
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().weight(0.18f)) {}
                    val rows = 4
                    val cols = 3
                    for (r in (rows - 1) downTo 0) {
                        Row(Modifier.fillMaxWidth().weight(1f)) {
                            Box(Modifier.weight(0.28f).fillMaxHeight())
                            for (c in 0 until cols) {
                                val idx = r * cols + c
                                Box(
                                    Modifier.weight(0.24f).fillMaxHeight().clickable(enabled = phase == CowPhase.PLAYING && idx == step) {
                                        revealNext()
                                    }
                                )
                            }
                        }
                    }
                }
                Column(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                    Text(if (winter) "❄️ Зима" else "🌿 Лето", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(message, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
                }
                Column(Modifier.align(Alignment.TopEnd).padding(12.dp), horizontalAlignment = Alignment.End) {
                    Text(String.format("%.2fx", currentMult()), color = Gold, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Шаг $step/$stepsTotal", color = Color.White, fontSize = 12.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GhostButton("½", onClick = { if (phase != CowPhase.PLAYING) bet = (bet / 2).coerceAtLeast(10) }, modifier = Modifier.weight(1f))
                GhostButton("2×", onClick = { if (phase != CowPhase.PLAYING) bet = (bet * 2).coerceAtMost(100000) }, modifier = Modifier.weight(1f))
                GhostButton("МАКС", onClick = { if (phase != CowPhase.PLAYING) bet = balance.coerceAtLeast(10) }, modifier = Modifier.weight(1f))
                GhostButton(if (winter) "Зима" else "Лето", onClick = { winter = !winter }, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ставка: ${formatStars(bet)} ⭐", color = TextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                SmallChip(if (auto) "Авто: вкл" else "Авто: выкл", selected = auto) { auto = !auto }
            }
        }
        item {
            if (phase == CowPhase.PLAYING) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("Шаг вперёд", onClick = { revealNext() }, modifier = Modifier.weight(1f))
                    PrimaryButton(
                        "Забрать ${if (step > 0) ((bet * currentMult()).toLong()).toString() + " ⭐" else ""}",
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
    }

    if (showRules) InfoDialog("Правила «Коровка»", "Выбери сложность и ставку. Нажимай «Шаг вперёд», чтобы перейти на следующий люк. Каждый безопасный шаг увеличивает множитель. Можно забрать выигрыш после любого безопасного шага. Если на люке машина — ставка сгорает. Это симулятор на виртуальные звёзды.", onDismiss = { showRules = false })
    if (showFair) InfoDialog("Проверка честности", "Seed раунда: $seed\nХэш: ${com.example.starup.domain.Fairness.roundHash(seed, road.joinToString("") { if (it) "1" else "0" })}\nСложность: ${difficulty.label}\nДорога (машина=true): ${road.joinToString(",") { if (it) "1" else "0" }}\nРезультат генерируется локально до старта раунда.", onDismiss = { showFair = false })
}

@Composable
private fun CowRoadCanvas(step: Int, total: Int, phase: CowPhase, winter: Boolean, difficulty: CowDifficulty) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        // grass/sidewalk left
        val roadLeft = w * 0.28f
        drawRect(if (winter) Color(0xFFD7E7F7) else Color(0xFF8ED18E), topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(roadLeft, h))
        // road
        drawRect(Color(0xFF4A4F66), topLeft = Offset(roadLeft, 0f), size = androidx.compose.ui.geometry.Size(w - roadLeft, h))
        // lane lines
        val laneW = (w - roadLeft) / 3f
        for (i in 1..2) {
            val x = roadLeft + laneW * i
            for (y in 0..10) {
                drawLine(Color.White.copy(alpha = 0.6f), Offset(x, y * h / 10f + 10f), Offset(x, y * h / 10f + h / 20f), strokeWidth = 4f)
            }
        }
        // manholes (steps)
        val rows = 4
        val cols = 3
        val cellH = h / (rows + 1)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val idx = r * cols + c
                if (idx >= total) continue
                val cx = roadLeft + laneW * c + laneW / 2f
                val cy = h - cellH * (r + 1)
                val isPassed = idx < step
                val isCurrent = idx == step && phase == CowPhase.PLAYING
                val isCrash = idx == step && phase == CowPhase.CRASHED
                val color = when {
                    isCrash -> Color(0xFFFF5D73)
                    isPassed -> Color(0xFF35D07F)
                    isCurrent -> Color(0xFFFFD54A)
                    else -> Color(0xFF2B315A)
                }
                drawCircle(color.copy(alpha = 0.35f), radius = 28f, center = Offset(cx, cy))
                drawCircle(color, radius = 28f, center = Offset(cx, cy), style = Stroke(3f))
            }
        }
        // cow position
        val cowIdx = (step).coerceAtMost(total - 1)
        val cowRow = cowIdx / 3
        val cowCol = cowIdx % 3
        val cowX = if (phase == CowPhase.IDLE) roadLeft / 2f else roadLeft + laneW * cowCol + laneW / 2f
        val cowY = if (phase == CowPhase.IDLE) h * 0.75f else h - cellH * (cowRow + 1) - 42f
        // cow body
        drawRoundRect(Color.White, topLeft = Offset(cowX - 20f, cowY - 10f), size = androidx.compose.ui.geometry.Size(40f, 26f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f,10f))
        drawCircle(Color(0xFF2B2B2B), radius = 5f, center = Offset(cowX - 8f, cowY + 2f))
        drawCircle(Color(0xFF2B2B2B), radius = 4f, center = Offset(cowX + 10f, cowY + 8f))
        // head
        drawCircle(Color.White, radius = 14f, center = Offset(cowX + 18f, cowY - 12f))
        drawCircle(Color(0xFFFFC1CC), radius = 7f, center = Offset(cowX + 24f, cowY - 6f))
        drawCircle(Color.Black, radius = 2f, center = Offset(cowX + 14f, cowY - 14f))
        drawCircle(Color.Black, radius = 2f, center = Offset(cowX + 22f, cowY - 16f))
        // horns
        drawLine(Color(0xFFE0C9A6), Offset(cowX + 8f, cowY - 24f), Offset(cowX + 4f, cowY - 32f), strokeWidth = 3f)
        drawLine(Color(0xFFE0C9A6), Offset(cowX + 26f, cowY - 26f), Offset(cowX + 30f, cowY - 34f), strokeWidth = 3f)

        // car when crashed
        if (phase == CowPhase.CRASHED) {
            val carRow = step / 3
            val carCol = step % 3
            val carX = roadLeft + laneW * carCol + laneW / 2f
            val carY = h - cellH * (carRow + 1)
            drawRoundRect(Color(0xFFFF5D73), topLeft = Offset(carX - 26f, carY - 16f), size = androidx.compose.ui.geometry.Size(52f, 30f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f,8f))
            drawRect(Color(0xFFB3E5FC), topLeft = Offset(carX - 10f, carY - 10f), size = androidx.compose.ui.geometry.Size(20f, 10f))
        }

        // winter decor
        if (winter) {
            for (i in 0..20) {
                val sx = (i * 53 % w.toInt()).toFloat()
                val sy = (i * 37 % h.toInt()).toFloat()
                drawCircle(Color.White.copy(alpha = 0.7f), radius = 2.5f, center = Offset(sx, sy))
            }
        }
    }
}

@Composable
fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(24.dp).clip(RoundedCornerShape(20.dp)).background(BgCard).clickable(enabled = false) {}.padding(18.dp)
        ) {
            Text(title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(text, color = TextSecondary, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            Text("Тап вне окна чтобы закрыть", color = TextSecondary, fontSize = 11.sp)
        }
    }
}
