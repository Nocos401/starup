package com.example.starup.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.starup.data.StarRepository
import com.example.starup.domain.FakeData
import com.example.starup.ui.screens.BonusesScreen
import com.example.starup.ui.screens.CasesScreen
import com.example.starup.ui.screens.GamesScreen
import com.example.starup.ui.screens.TasksScreen
import com.example.starup.ui.screens.games.CowScreen
import com.example.starup.ui.screens.games.RocketScreen
import com.example.starup.ui.screens.games.PlaneScreen
import com.example.starup.ui.screens.games.UpgradeScreen
import com.example.starup.ui.screens.games.AdventScreen
import com.example.starup.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed class Tab(val route: String, val label: String, val icon: String) {
    data object Games : Tab("games", "Игры", "🎮")
    data object Cases : Tab("cases", "Кейсы", "📦")
    data object Tasks : Tab("tasks", "Задания", "✅")
    data object Bonuses : Tab("bonuses", "Бонусы", "🎁")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarUpRoot(repo: StarRepository) {
    val nav = rememberNavController()
    val tabs = listOf(Tab.Games, Tab.Cases, Tab.Tasks, Tab.Bonuses)
    val balance by repo.balanceFlow.collectAsState(initial = 100L)
    var online by remember { mutableIntStateOf(FakeData.randomOnline()) }
    var showBalanceSheet by remember { mutableStateOf(false) }
    var showBalanceMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) {
            delay(2500)
            online = (online + (-18..18).random()).coerceIn(4000, 4600)
        }
    }

    Scaffold(
        containerColor = Bg,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Bg)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(Purple, Violet))),
                        contentAlignment = Alignment.Center
                    ) { Text("⭐", fontSize = 18.sp) }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("StarUP", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Green))
                            Spacer(Modifier.width(6.dp))
                            Text("$online онлайн", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                    Box {
                        BalancePill(balance = balance, onClick = { showBalanceMenu = true })
                        DropdownMenu(expanded = showBalanceMenu, onDismissRequest = { showBalanceMenu = false }, containerColor = BgCard) {
                            DropdownMenuItem(text = { Text("Баланс: ${formatStars(balance)} ⭐", color = TextPrimary) }, onClick = { showBalanceMenu = false })
                            DropdownMenuItem(text = { Text("Выдать баланс", color = Gold) }, onClick = { showBalanceMenu = false; showBalanceSheet = true })
                            DropdownMenuItem(text = { Text("Обнулить", color = Red) }, onClick = { showBalanceMenu = false; scope.launch { repo.setBalance(0L) } })
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(BgCard2),
                        contentAlignment = Alignment.Center
                    ) { Text("😎", fontSize = 18.sp) }
                }
            }
        },
        bottomBar = {
            val backStack by nav.currentBackStackEntryAsState()
            val current = backStack?.destination?.route
            NavigationBar(
                containerColor = Color(0xFF181C35),
                modifier = Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(28.dp))
            ) {
                tabs.forEach { tab ->
                    val selected = current == tab.route || (tab == Tab.Games && current?.startsWith("game/") == true)
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Text(tab.icon, fontSize = 18.sp) },
                        label = { Text(tab.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Purple.copy(alpha = 0.25f),
                            selectedTextColor = TextPrimary,
                            unselectedTextColor = TextSecondary
                        )
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController = nav, startDestination = Tab.Games.route, modifier = Modifier.padding(padding)) {
            composable(Tab.Games.route) { GamesScreen(repo = repo, onOpenGame = { nav.navigate(it) }) }
            composable(Tab.Cases.route) { CasesScreen(repo = repo) }
            composable(Tab.Tasks.route) { TasksScreen(repo = repo) }
            composable(Tab.Bonuses.route) { BonusesScreen(repo = repo) }
            composable("game/rocket") { RocketScreen(repo = repo, onBack = { nav.popBackStack() }) }
            composable("game/cow") { CowScreen(repo = repo, onBack = { nav.popBackStack() }) }
            composable("game/plane") { PlaneScreen(repo = repo, onBack = { nav.popBackStack() }) }
            composable("game/upgrade") { UpgradeScreen(repo = repo, onBack = { nav.popBackStack() }) }
            composable("game/advent") { AdventScreen(repo = repo, onBack = { nav.popBackStack() }) }
        }
    }

    if (showBalanceSheet) {
        BalanceSheet(
            balance = balance,
            onDismiss = { showBalanceSheet = false },
            onAdd = { amount ->
                scope.launch { repo.addBalance(amount) }
            },
            onReset = { scope.launch { repo.setBalance(0L) } }
        )
    }
}

@Composable
fun BalancePill(balance: Long, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(BgCard2)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Purple, Violet))),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp)) }
        Spacer(Modifier.width(8.dp))
        AnimatedContent(targetState = balance, label = "bal") { b ->
            Text(formatStars(b), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(4.dp))
        Text("⭐", fontSize = 13.sp)
        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
    }
}

fun formatStars(v: Long): String {
    val s = v.toString()
    val sb = StringBuilder()
    var c = 0
    for (i in s.lastIndex downTo 0) {
        sb.append(s[i]); c++; if (c % 3 == 0 && i != 0) sb.append(' ')
    }
    return sb.reverse().toString()
}
