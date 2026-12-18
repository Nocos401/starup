package com.example.starup.ui.screens

import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.starup.data.StarRepository
import com.example.starup.ui.components.PrimaryButton
import com.example.starup.ui.components.SectionTitle
import com.example.starup.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun BonusesScreen(repo: StarRepository) {
    val scope = rememberCoroutineScope()
    val streak by repo.streakFlow.collectAsState(initial = 0)
    val lastDaily by repo.lastDailyBonusFlow.collectAsState(initial = 0L)
    val lastWheel by repo.lastWheelFlow.collectAsState(initial = 0L)
    val balance by repo.balanceFlow.collectAsState(initial = 100L)
    val totalWon by repo.totalWonFlow.collectAsState(initial = 0L)
    val played by repo.totalPlayedFlow.collectAsState(initial = 0)
    var wheelResult by remember { mutableStateOf<Long?>(null) }
    var spinning by remember { mutableStateOf(false) }
    val rotation = remember { Animatable(0f) }

    val now = System.currentTimeMillis()
    val dayMs = 86_400_000L
    val dailyAvailable = lastDaily == 0L || lastDaily / dayMs != now / dayMs
    val wheelAvailable = lastWheel == 0L || lastWheel / dayMs != now / dayMs

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF3D2A7A), Color(0xFFD46BFF))))
                    .padding(18.dp)
            ) {
                Column {
                    Text("Бонусы", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Заходи каждый день и забирай ⭐", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(BgCard).padding(16.dp)) {
                SectionTitle("Ежедневный бонус", "Стрик: $streak дн.")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    (1..7).forEach { d ->
                        val active = d <= streak
                        Column(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (active) Purple.copy(alpha = 0.35f) else BgCard2)
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Д$d", color = if (active) Color.White else TextSecondary, fontSize = 10.sp)
                            Text("+${20 + d * 10}", color = if (active) Gold else TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                PrimaryButton(
                    text = if (dailyAvailable) "Забрать бонус" else "Уже получено сегодня",
                    onClick = { scope.launch { repo.claimDailyBonus(System.currentTimeMillis()) } },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = dailyAvailable
                )
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(BgCard).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SectionTitle("Колесо удачи", "1 раз в сутки")
                Spacer(Modifier.height(14.dp))
                Box(contentAlignment = Alignment.Center) {
                    Wheel(modifier = Modifier.size(220.dp).rotate(rotation.value))
                    Box(Modifier.size(54.dp).clip(CircleShape).background(BgCard).border(2.dp, Gold.copy(alpha=0.5f), CircleShape), contentAlignment = Alignment.Center) {
                        Text("⭐", fontSize = 22.sp)
                    }
                    // pointer
                    Text("▼", color = Gold, fontSize = 22.sp, modifier = Modifier.align(Alignment.TopCenter).offset(y = (-6).dp))
                }
                Spacer(Modifier.height(10.dp))
                if (wheelResult != null) Text("Выигрыш: +$wheelResult ⭐", color = Gold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    text = when { spinning -> "Крутится..."; wheelAvailable -> "Крутить"; else -> "Приходи завтра" },
                    onClick = {
                        if (spinning || !wheelAvailable) return@PrimaryButton
                        scope.launch {
                            spinning = true
                            val prizes = listOf(10L, 25L, 50L, 100L, 15L, 75L, 200L, 30L)
                            val idx = Random.nextInt(prizes.size)
                            val target = 360f * 5 + (360f / prizes.size) * idx + 360f / prizes.size / 2f
                            rotation.snapTo(0f)
                            rotation.animateTo(target, animationSpec = tween(3200, easing = FastOutSlowInEasing))
                            val win = prizes[idx]
                            repo.addBalance(win)
                            repo.markWheelSpun(System.currentTimeMillis())
                            wheelResult = win
                            spinning = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = wheelAvailable && !spinning,
                    brush = Brush.horizontalGradient(listOf(Pink, Violet))
                )
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(BgCard).padding(16.dp)) {
                SectionTitle("Достижения", "Твой прогресс")
                Spacer(Modifier.height(10.dp))
                Achievement("Первые шаги", "Сыграй 1 раунд", played >= 1)
                Achievement("На разогреве", "Сыграй 20 раундов", played >= 20)
                Achievement("Коллекционер", "Выиграй 1000 ⭐ суммарно", totalWon >= 1000)
                Achievement("Звёздный магнат", "Баланс 5000+ ⭐", balance >= 5000)
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun Wheel(modifier: Modifier = Modifier) {
    val colors = listOf(Color(0xFF6C63FF), Color(0xFF8B5CF6), Color(0xFF4FC3F7), Color(0xFFFFD54A), Color(0xFF35D07F), Color(0xFFFF8A80), Color(0xFFD46BFF), Color(0xFF64B5F6))
    Canvas(modifier = modifier) {
        val sweep = 360f / colors.size
        colors.forEachIndexed { i, c ->
            drawArc(color = c, startAngle = i * sweep, sweepAngle = sweep - 2f, useCenter = true)
        }
        drawCircle(color = Color(0xFF14172B), radius = size.minDimension * 0.12f)
        drawCircle(color = Color.White.copy(alpha = 0.2f), radius = size.minDimension / 2f, style = Stroke(6f))
    }
}

@Composable
private fun Achievement(title: String, desc: String, done: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(if (done) Green.copy(alpha = 0.2f) else BgCard2), contentAlignment = Alignment.Center) {
            Text(if (done) "✅" else "🔒", fontSize = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = if (done) TextPrimary else TextSecondary, fontWeight = FontWeight.SemiBold)
            Text(desc, color = TextSecondary, fontSize = 12.sp)
        }
    }
}


