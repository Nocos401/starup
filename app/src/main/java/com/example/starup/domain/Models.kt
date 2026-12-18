package com.example.starup.domain

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Rarity(val label: String, val color: Long, val weight: Int) {
    COMMON("Обычный", 0xFF8A93B2, 60),
    RARE("Редкий", 0xFF4FC3F7, 25),
    EPIC("Эпический", 0xFFB388FF, 12),
    LEGENDARY("Легендарный", 0xFFFFD54A, 3)
}

data class PrizeItem(val name: String, val emoji: String, val price: Long, val rarity: Rarity)

object PrizeCatalog {
    val all = listOf(
        PrizeItem("Стикер", "🎟️", 20, Rarity.COMMON),
        PrizeItem("Брелок", "🧸", 35, Rarity.COMMON),
        PrizeItem("Кепка", "🧢", 60, Rarity.COMMON),
        PrizeItem("Наушники", "🎧", 120, Rarity.RARE),
        PrizeItem("Геймпад", "🎮", 180, Rarity.RARE),
        PrizeItem("Сноуборд", "🏂", 260, Rarity.RARE),
        PrizeItem("Часы", "⌚", 450, Rarity.EPIC),
        PrizeItem("Дрон", "🛸", 700, Rarity.EPIC),
        PrizeItem("Телефон", "📱", 1200, Rarity.LEGENDARY),
        PrizeItem("Корона", "👑", 2500, Rarity.LEGENDARY)
    )
    fun byRarity(r: Rarity) = all.filter { it.rarity == r }
}

data class CaseDef(
    val id: String,
    val name: String,
    val price: Long,
    val emoji: String,
    val tag: String = "",
    val free: Boolean = false
)

object CaseCatalog {
    val cases = listOf(
        CaseDef("daily", "Подарок дня", 0, "🎁", "FREE", free = true),
        CaseDef("nft", "NFT-кейс", 0, "🧊", "FREE", free = true),
        CaseDef("newyear", "Новогодний", 150, "🎄", "Новый год"),
        CaseDef("space", "Космос", 250, "🚀", "Хит"),
        CaseDef("neon", "Неон", 500, "💎", "Топ"),
        CaseDef("myth", "Мифик", 1200, "🐉", "Редкий")
    )
}

data class LiveWin(val name: String, val game: String, val amount: Long, val mult: Double?)

object FakeData {
    private val names = listOf("Artem","Mila","Danya","Vika","Kirill","Lina","Nikita","Sasha","Polina","Egor","Maks","Alina","Yura","Sofi","Timur","Olya")
    private val games = listOf("Коровка","Ракета","Самолёт","Апгрейд","Кейсы")
    fun randomOnline(): Int = Random.nextInt(4000, 4601)
    fun liveWin(): LiveWin {
        val mult = if (Random.nextBoolean()) (110 + Random.nextInt(490)) / 100.0 else null
        val base = (20 + Random.nextInt(400)).toLong()
        val amount = if (mult != null) (base * mult).toLong() else (30 + Random.nextInt(900)).toLong()
        return LiveWin(names.random(), games.random(), amount, mult)
    }
    fun botName() = names.random() + Random.nextInt(10, 99)
}

data class BotBet(val name: String, val bet: Long, var cashout: Double? = null, var busted: Boolean = false)
