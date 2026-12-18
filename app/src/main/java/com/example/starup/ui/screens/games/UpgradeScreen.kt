package com.example.starup.ui.screens.games

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.starup.data.StarRepository
import com.example.starup.domain.PrizeCatalog
import com.example.starup.domain.PrizeItem
import com.example.starup.domain.UpgradeGame
import com.example.starup.ui.components.GhostButton
import com.example.starup.ui.components.InfoDialog
import com.example.starup.ui.components.PrimaryButton
import com.example.starup.ui.formatStars
import com.example.starup.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun UpgradeScreen(repo: StarRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val balance by repo.balanceFlow.collectAsState(initial = 100L)
    var bet by remember { mutableLongStateOf(50L) }
    var selected by remember { mutableStateOf(PrizeCatalog.all[3]) }
    var spinning by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf("Выбери предмет и крути") }
    var lastWin by remember { mutableStateOf<Boolean?>(null) }
    val rotation = remember { Animatable(0f) }
    var showRules by remember { mutableStateOf(false) }
    var showFair by remember { mutableStateOf(false) }
    var soundOn by remember { mutableStateOf(true) }
    var lastRoll by remember { mutableDoubleStateOf(0.0) }

    val chance = UpgradeGame.chance(bet, selected.price)

    LazyColumn(modifier = Modifier.fillMaxSize().background(Bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GhostButton("← Назад", onClick = onBack, modifier = Modifier.width(100.dp))
                Spacer(Modifier.width(10.dp))
                Text("Апгрейд", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                GhostButton(if (soundOn) "🔊" else "🔇", onClick = { soundOn = !soundOn }, modifier = Modifier.width(44.dp))
                Spacer(Modifier.width(6.dp))
                GhostButton("?", onClick = { showRules = true }, modifier = Modifier.width(44.dp))
                Spacer(Modifier.width(6.dp))
                GhostButton("🛡", onClick = { showFair = true }, modifier = Modifier.width(44.dp))
            }
        }
        item {
            Box(
                modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(24.dp)).background(BgCard),
                contentAlignment = Alignment.Center
            ) {
                UpgradeWheel(chance = chance, modifier = Modifier.size(220.dp).rotate(rotation.value), win = lastWin)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(selected.emoji, fontSize = 34.sp)
                    Text(String.format("%.1f%%", chance * 100), color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    Text("шанс", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
        item { Text(resultText, color = when(lastWin){true->Green; false->Red; null->TextSecondary}, fontWeight = FontWeight.SemiBold) }
        item {
            Text("Ставка: ${formatStars(bet)} ⭐  •  Баланс: ${formatStars(balance)} ⭐", color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("½", onClick = { bet = (bet/2).coerceAtLeast(10) }, modifier = Modifier.weight(1f))
                GhostButton("2×", onClick = { bet = (bet*2).coerceAtMost(100000) }, modifier = Modifier.weight(1f))
                GhostButton("+50", onClick = { bet += 50 }, modifier = Modifier.weight(1f))
                GhostButton("МАКС", onClick = { bet = balance.coerceAtLeast(10) }, modifier = Modifier.weight(1f))
            }
        }
        item {
            PrimaryButton(
                text = if (spinning) "Крутим..." else "Крутить апгрейд",
                onClick = {
                    if (spinning) return@PrimaryButton
                    scope.launch {
                        if (bet <= 0 || balance < bet) { resultText = "Не хватает звёзд"; return@launch }
                        val ok = repo.placeBet(bet)
                        if (!ok) { resultText = "Не хватает звёзд"; return@launch }
                        repo.incTask("play5")
                        spinning = true
                        lastWin = null
                        val roll = UpgradeGame.roll()
                        lastRoll = roll
                        val win = UpgradeGame.isWin(bet, selected.price, roll)
                        val targetAngle = 360f * 5 + (roll.toFloat() * 360f)
                        rotation.snapTo(0f)
                        rotation.animateTo(targetAngle, animationSpec = tween(2800, easing = FastOutSlowInEasing))
                        if (win) {
                            repo.recordWin(selected.price)
                            repo.incTask("win2x")
                            resultText = "Успех! Получен ${selected.name} (${selected.price} ⭐)"
                            lastWin = true
                        } else {
                            resultText = "Неудача. Предмет не выпал."
                            lastWin = false
                        }
                        spinning = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !spinning
            )
        }
        item { Text("Целевой предмет", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        items(PrizeCatalog.all) { item ->
            val selectedNow = item.name == selected.name
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(if (selectedNow) Purple.copy(alpha = 0.18f) else BgCard)
                    .border(if (selectedNow) 1.dp else 0.dp, Purple, RoundedCornerShape(16.dp))
                    .clickable { if (!spinning) selected = item }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(BgCard2), contentAlignment = Alignment.Center) {
                    Text(item.emoji, fontSize = 22.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.name, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(item.rarity.label, color = Color(item.rarity.color), fontSize = 12.sp)
                }
                Text("${item.price} ⭐", color = Gold, fontWeight = FontWeight.Bold)
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showRules) InfoDialog("Правила «Апгрейд»", "Выбери ставку и целевой предмет. Шанс выигрыша зависит от отношения ставки к цене предмета (с небольшой комиссией). При успехе ты получаешь стоимость предмета в звёздах. Это симулятор на виртуальные звёзды.", onDismiss = { showRules = false })
    if (showFair) InfoDialog("Проверка честности", "Последний roll: ${String.format("%.4f", lastRoll)}\nШанс: ${String.format("%.2f%%", chance*100)}\nПобеда если roll < шанс. Генерация локальная.", onDismiss = { showFair = false })
}

@Composable
private fun UpgradeWheel(chance: Double, modifier: Modifier = Modifier, win: Boolean?) {
    val sweep = (chance.coerceIn(0.0, 1.0) * 360.0).toFloat()
    Canvas(modifier = modifier) {
        drawCircle(color = BgCard2)
        drawArc(color = if (win == false) Red else Green, startAngle = -90f, sweepAngle = sweep, useCenter = true)
        drawCircle(color = Bg, radius = size.minDimension * 0.32f)
        drawCircle(color = Color.White.copy(alpha = 0.15f), radius = size.minDimension / 2f, style = Stroke(8f))
        // pointer marker line
        drawLine(Gold, Offset(size.width / 2f, 0f), Offset(size.width / 2f, 18f), strokeWidth = 8f)
    }
}
