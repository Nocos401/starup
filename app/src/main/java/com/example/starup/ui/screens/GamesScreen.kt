package com.example.starup.ui.screens

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.starup.data.StarRepository
import com.example.starup.domain.FakeData
import com.example.starup.domain.LiveWin
import com.example.starup.ui.components.SectionTitle
import com.example.starup.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.random.Random

private data class GameCardDef(
    val route: String,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val color1: Long,
    val color2: Long,
    val players: Int
)

@Composable
fun GamesScreen(repo: StarRepository, onOpenGame: (String) -> Unit) {
    val games = remember {
        listOf(
            GameCardDef("game/cow", "Коровка", "Дойди до финиша", "🐮", 0xFF2E7D5B, 0xFF66D19A, 128),
            GameCardDef("game/rocket", "Ракета", "Забери до краша", "🚀", 0xFF5B3FA8, 0xFFB388FF, 214),
            GameCardDef("game/plane", "Самолёт", "Успей выпрыгнуть", "✈️", 0xFFB24A4A, 0xFFFF8A80, 96),
            GameCardDef("game/upgrade", "Апгрейд", "Умножь предмет", "⚡", 0xFF2E5BA8, 0xFF64B5F6, 57),
            GameCardDef("game/advent", "Адвент", "Открой окошко", "🎄", 0xFF1F7A5A, 0xFF4DD0A5, 73)
        )
    }
    var live by remember { mutableStateOf(List(6) { FakeData.liveWin() }) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2200)
            live = listOf(FakeData.liveWin()) + live.take(9)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BannerCarousel()
        }
        item {
            SectionTitle("LIVE выигрыши", "Реальные эмоции — виртуальные звёзды")
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                live.forEach { LiveChip(it) }
            }
        }
        item { SectionTitle("Мини-игры", "Выбирай и выигрывай ⭐") }
        items(games.chunked(2)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { g ->
                    GameCard(g, onClick = { onOpenGame(g.route) }, modifier = Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun BannerCarousel() {
    val banners = listOf(
        Triple("Зимний турнир", "Призы каждую неделю", "❄️"),
        Triple("Серия побед", "Лови множитель x5", "🔥"),
        Triple("Новый кейс", "Неон уже в игре", "💎")
    )
    var idx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(3000); idx = (idx + 1) % banners.size } }
    val b = banners[idx]
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3A2D78), Color(0xFF6C63FF), Color(0xFFB388FF))))
            .padding(18.dp)
    ) {
        Column(modifier = Modifier.align(Alignment.CenterStart)) {
            Box(
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp)
            ) { Text("СОБЫТИЕ", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(10.dp))
            Text(b.first, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(b.second, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        }
        Text(b.third, fontSize = 54.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp))
        Row(modifier = Modifier.align(Alignment.BottomCenter), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            banners.indices.forEach { i ->
                Box(Modifier.size(if (i == idx) 18.dp else 6.dp, 6.dp).clip(CircleShape).background(if (i == idx) Color.White else Color.White.copy(alpha = 0.35f)))
            }
        }
    }
}

@Composable
private fun LiveChip(item: LiveWin) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(BgCard)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(BgCard2), contentAlignment = Alignment.Center) { Text("🙂", fontSize = 14.sp) }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(item.name, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(item.game, color = TextSecondary, fontSize = 10.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text("+${item.amount} ⭐", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GameCard(game: GameCardDef, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(170.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(game.color1), Color(game.color2))))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.align(Alignment.TopStart).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(Green))
            Spacer(Modifier.width(5.dp))
            Text("${game.players} играют", color = Color.White, fontSize = 10.sp)
        }
        Text(game.emoji, fontSize = 44.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(bottom = 10.dp))
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(game.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(game.subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
        }
    }
}
