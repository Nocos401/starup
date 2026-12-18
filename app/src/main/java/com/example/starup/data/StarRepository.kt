package com.example.starup.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.random.Random

private val Context.dataStore by preferencesDataStore("starup_prefs")

class StarRepository(private val context: Context) {
    private object Keys {
        val BALANCE = longPreferencesKey("balance")
        val TOTAL_WON = longPreferencesKey("total_won")
        val TOTAL_PLAYED = intPreferencesKey("total_played")
        val STREAK = intPreferencesKey("streak")
        val LAST_DAILY_BONUS = longPreferencesKey("last_daily_bonus")
        val LAST_WHEEL = longPreferencesKey("last_wheel")
        val LAST_GIFT_CASE = longPreferencesKey("last_gift_case")
        val OPENED_ADVENT = stringPreferencesKey("opened_advent")
        val INVENTORY = stringPreferencesKey("inventory")
        val TASKS_DATE = stringPreferencesKey("tasks_date")
        val TASKS_PROGRESS = stringPreferencesKey("tasks_progress")
        val TASKS_CLAIMED = stringPreferencesKey("tasks_claimed")
    }

    val balanceFlow: Flow<Long> = context.dataStore.data.map { it[Keys.BALANCE] ?: 100L }
    val totalWonFlow: Flow<Long> = context.dataStore.data.map { it[Keys.TOTAL_WON] ?: 0L }
    val totalPlayedFlow: Flow<Int> = context.dataStore.data.map { it[Keys.TOTAL_PLAYED] ?: 0 }
    val streakFlow: Flow<Int> = context.dataStore.data.map { it[Keys.STREAK] ?: 0 }
    val lastDailyBonusFlow: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_DAILY_BONUS] ?: 0L }
    val lastWheelFlow: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_WHEEL] ?: 0L }
    val lastGiftCaseFlow: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_GIFT_CASE] ?: 0L }
    val openedAdventFlow: Flow<Set<Int>> = context.dataStore.data.map {
        (it[Keys.OPENED_ADVENT] ?: "").split(",").mapNotNull { s -> s.toIntOrNull() }.toSet()
    }
    val inventoryFlow: Flow<List<String>> = context.dataStore.data.map {
        (it[Keys.INVENTORY] ?: "").split("||").filter { s -> s.isNotBlank() }
    }
    val tasksDateFlow: Flow<String> = context.dataStore.data.map { it[Keys.TASKS_DATE] ?: "" }
    val tasksProgressFlow: Flow<Map<String, Int>> = context.dataStore.data.map { decodeMap(it[Keys.TASKS_PROGRESS] ?: "") }
    val tasksClaimedFlow: Flow<Set<String>> = context.dataStore.data.map {
        (it[Keys.TASKS_CLAIMED] ?: "").split(",").filter { s -> s.isNotBlank() }.toSet()
    }

    suspend fun addBalance(amount: Long) {
        context.dataStore.edit { p ->
            val cur = p[Keys.BALANCE] ?: 100L
            p[Keys.BALANCE] = (cur + amount).coerceAtLeast(0L)
        }
    }

    suspend fun setBalance(amount: Long) {
        context.dataStore.edit { p -> p[Keys.BALANCE] = amount.coerceAtLeast(0L) }
    }

    suspend fun placeBet(amount: Long): Boolean {
        var ok = false
        context.dataStore.edit { p ->
            val cur = p[Keys.BALANCE] ?: 100L
            if (amount > 0 && cur >= amount) {
                p[Keys.BALANCE] = cur - amount
                p[Keys.TOTAL_PLAYED] = (p[Keys.TOTAL_PLAYED] ?: 0) + 1
                ok = true
            }
        }
        return ok
    }

    suspend fun recordWin(amount: Long) {
        if (amount <= 0) return
        context.dataStore.edit { p ->
            p[Keys.BALANCE] = (p[Keys.BALANCE] ?: 100L) + amount
            p[Keys.TOTAL_WON] = (p[Keys.TOTAL_WON] ?: 0L) + amount
        }
    }

    suspend fun claimDailyBonus(now: Long, dayMillis: Long = 86_400_000L): Long {
        var reward = 0L
        context.dataStore.edit { p ->
            val last = p[Keys.LAST_DAILY_BONUS] ?: 0L
            val sameDay = last / dayMillis == now / dayMillis
            if (!sameDay) {
                val consecutive = last > 0 && (now / dayMillis - last / dayMillis == 1L)
                val streak = if (consecutive) ((p[Keys.STREAK] ?: 0) + 1).coerceAtMost(7) else 1
                p[Keys.STREAK] = streak
                reward = 20L + streak * 10L
                p[Keys.BALANCE] = (p[Keys.BALANCE] ?: 100L) + reward
                p[Keys.LAST_DAILY_BONUS] = now
            }
        }
        return reward
    }

    suspend fun canSpinWheel(now: Long, dayMillis: Long = 86_400_000L): Boolean {
        var can = false
        context.dataStore.edit { p ->
            val last = p[Keys.LAST_WHEEL] ?: 0L
            can = last / dayMillis != now / dayMillis
        }
        return can
    }

    suspend fun markWheelSpun(now: Long) {
        context.dataStore.edit { p -> p[Keys.LAST_WHEEL] = now }
    }

    suspend fun canOpenGiftCase(now: Long): Boolean {
        var can = false
        context.dataStore.edit { p ->
            val last = p[Keys.LAST_GIFT_CASE] ?: 0L
            can = now - last >= 24L * 60 * 60 * 1000
        }
        return can
    }

    suspend fun markGiftCaseOpened(now: Long) {
        context.dataStore.edit { p -> p[Keys.LAST_GIFT_CASE] = now }
    }

    suspend fun openAdvent(day: Int): Boolean {
        var opened = false
        context.dataStore.edit { p ->
            val set = (p[Keys.OPENED_ADVENT] ?: "").split(",").mapNotNull { it.toIntOrNull() }.toMutableSet()
            if (day !in set && day in 1..24) {
                set.add(day)
                p[Keys.OPENED_ADVENT] = set.joinToString(",")
                opened = true
            }
        }
        return opened
    }

    suspend fun addInventoryItem(item: String) {
        context.dataStore.edit { p ->
            val list = (p[Keys.INVENTORY] ?: "").split("||").filter { it.isNotBlank() }.toMutableList()
            list.add(0, item)
            p[Keys.INVENTORY] = list.take(50).joinToString("||")
        }
    }

    suspend fun removeInventoryItem(index: Int): String? {
        var removed: String? = null
        context.dataStore.edit { p ->
            val list = (p[Keys.INVENTORY] ?: "").split("||").filter { it.isNotBlank() }.toMutableList()
            if (index in list.indices) {
                removed = list.removeAt(index)
                p[Keys.INVENTORY] = list.joinToString("||")
            }
        }
        return removed
    }

    suspend fun ensureTasksForDate(date: String) {
        context.dataStore.edit { p ->
            if (p[Keys.TASKS_DATE] != date) {
                p[Keys.TASKS_DATE] = date
                p[Keys.TASKS_PROGRESS] = ""
                p[Keys.TASKS_CLAIMED] = ""
            }
        }
    }

    suspend fun incTask(taskId: String, delta: Int = 1) {
        context.dataStore.edit { p ->
            val map = decodeMap(p[Keys.TASKS_PROGRESS] ?: "").toMutableMap()
            map[taskId] = (map[taskId] ?: 0) + delta
            p[Keys.TASKS_PROGRESS] = encodeMap(map)
        }
    }

    suspend fun claimTask(taskId: String, reward: Long): Boolean {
        var ok = false
        context.dataStore.edit { p ->
            val claimed = (p[Keys.TASKS_CLAIMED] ?: "").split(",").filter { it.isNotBlank() }.toMutableSet()
            if (taskId !in claimed) {
                claimed.add(taskId)
                p[Keys.TASKS_CLAIMED] = claimed.joinToString(",")
                p[Keys.BALANCE] = (p[Keys.BALANCE] ?: 100L) + reward
                ok = true
            }
        }
        return ok
    }

    private fun decodeMap(s: String): Map<String, Int> {
        if (s.isBlank()) return emptyMap()
        return s.split(",").mapNotNull {
            val parts = it.split(":")
            if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: 0) else null
        }.toMap()
    }
    private fun encodeMap(m: Map<String, Int>): String = m.entries.joinToString(",") { "${it.key}:${it.value}" }
}
