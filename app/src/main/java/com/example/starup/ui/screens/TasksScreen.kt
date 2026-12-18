package com.example.starup.ui.screens

import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.starup.ui.components.PrimaryButton
import com.example.starup.ui.components.SectionTitle
import com.example.starup.ui.theme.*
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class TaskDef(val id: String, val title: String, val desc: String, val target: Int, val reward: Long, val emoji: String)

@Composable
fun TasksScreen(repo: StarRepository) {
    val scope = rememberCoroutineScope()
    val tasks = listOf(
        TaskDef("play5", "Сыграй 5 раундов", "Любая мини-игра", 5, 50, "🎮"),
        TaskDef("win2x", "Выиграй с x2+", "Забери выигрыш с множителем 2.0 или выше", 1, 80, "📈"),
        TaskDef("openCase", "Открой кейс", "Любой кейс", 1, 60, "📦"),
        TaskDef("playRocket", "3 полёта в Ракете", "Сделай 3 ставки в Ракете", 3, 70, "🚀")
    )
    val today = remember { LocalDate.now().toString() }
    val progress by repo.tasksProgressFlow.collectAsState(initial = emptyMap())
    val claimed by repo.tasksClaimedFlow.collectAsState(initial = emptySet())

    LaunchedEffect(today) { repo.ensureTasksForDate(today) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF2A2F66), Color(0xFF6C63FF))))
                    .padding(18.dp)
            ) {
                Column {
                    Text("Ежедневные задания", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Обновляются каждый день", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                }
            }
        }
        items(tasks) { task ->
            val p = (progress[task.id] ?: 0).coerceAtMost(task.target)
            val isClaimed = task.id in claimed
            val done = p >= task.target
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(BgCard).padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(BgCard2), contentAlignment = Alignment.Center) {
                        Text(task.emoji, fontSize = 22.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(task.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(task.desc, color = TextSecondary, fontSize = 12.sp)
                    }
                    Text("+${task.reward} ⭐", color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { p.toFloat() / task.target.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                    color = Purple,
                    trackColor = BgCard2
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$p / ${task.target}", color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    val label = when { isClaimed -> "Получено"; done -> "Забрать"; else -> "В процессе" }
                    PrimaryButton(
                        text = label,
                        onClick = { scope.launch { repo.claimTask(task.id, task.reward) } },
                        modifier = Modifier.width(140.dp).height(40.dp),
                        enabled = done && !isClaimed,
                        brush = Brush.horizontalGradient(if (done && !isClaimed) listOf(Green, Color(0xFF66E0A3)) else listOf(BgCard2, BgCard2))
                    )
                }
            }
        }
        item {
            Text("Задания засчитываются автоматически во время игры.", color = TextSecondary, fontSize = 12.sp)
        }
    }
}
