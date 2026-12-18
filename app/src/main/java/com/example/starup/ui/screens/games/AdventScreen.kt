package com.example.starup.ui.screens.games

import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.example.starup.ui.components.GhostButton
import com.example.starup.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun AdventScreen(repo: StarRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val opened by repo.openedAdventFlow.collectAsState(initial = emptySet())
    var message by remember { mutableStateOf("Открывай по одному окошку в день (демо: можно открыть любое закрытое)") }

    Column(modifier = Modifier.fillMaxSize().background(Bg).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GhostButton("← Назад", onClick = onBack, modifier = Modifier.width(100.dp))
            Spacer(Modifier.width(10.dp))
            Text("Адвент", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFF1F7A5A), Color(0xFF4DD0A5)))).padding(16.dp)) {
            Column {
                Text("Праздничный календарь", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(message, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(4), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            items((1..24).toList()) { day ->
                val isOpen = day in opened
                Box(
                    modifier = Modifier.aspectRatio(0.9f).clip(RoundedCornerShape(16.dp))
                        .background(if (isOpen) Purple.copy(alpha = 0.25f) else BgCard)
                        .border(1.dp, if (isOpen) Gold.copy(alpha = 0.7f) else Purple.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                        .clickable(enabled = !isOpen) {
                            scope.launch {
                                val ok = repo.openAdvent(day)
                                if (ok) {
                                    val reward = listOf(10L, 15L, 20L, 25L, 40L, 50L, 75L, 100L).random()
                                    repo.addBalance(reward)
                                    repo.incTask("play5") // light engagement
                                    message = "День $day: +$reward ⭐"
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (isOpen) "🎁" else "❄️", fontSize = 24.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("$day", color = if (isOpen) Gold else TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
