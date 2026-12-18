package com.example.starup.domain

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

enum class CowDifficulty(val label: String, val crashChance: Double, val multStep: Double) {
    EASY("Лёгкая", 0.10, 0.08),
    MEDIUM("Средняя", 0.18, 0.14),
    HARD("Тяжёлая", 0.28, 0.22),
    HARDCORE("Хардкор", 0.40, 0.35)
}

object CowGame {
    fun multiplierForStep(step: Int, diff: CowDifficulty): Double {
        // step starts at 1 for first safe tile
        val m = 1.0 + step * diff.multStep + (step / 6.0) * diff.multStep
        return round2(m)
    }

    fun isCar(random: Random, diff: CowDifficulty): Boolean = random.nextDouble() < diff.crashChance

    fun generateRoad(steps: Int, diff: CowDifficulty, random: Random = Random.Default): List<Boolean> {
        return List(steps) { isCar(random, diff) } // true = car/crash
    }
}

object CrashGame {
    // Provably-fair style-ish local crash point. House edge via minimum/curve.
    fun crashPoint(random: Random = Random.Default): Double {
        // exponential distribution with cap
        val u = random.nextDouble().coerceIn(0.000001, 0.999999)
        val raw = 1.0 / (1.0 - u * 0.99) // grows
        val point = min(100.0, max(1.0, raw / 1.5))
        return round2(point)
    }

    fun multiplierAt(elapsedMs: Long): Double {
        val t = elapsedMs / 1000.0
        val m = 1.0 + t * 0.55 + t * t * 0.06
        return round2(m)
    }
}

object PlaneGame {
    fun crashPoint(random: Random = Random.Default): Double = CrashGame.crashPoint(random)
    fun multiplierAt(elapsedMs: Long, speed: Int): Double {
        val factor = when (speed) { 1 -> 0.7; 2 -> 1.0; 3 -> 1.4; else -> 1.9 }
        val t = elapsedMs / 1000.0 * factor
        val m = 1.0 + t * 0.6 + t * t * 0.08
        return round2(m)
    }
}

object UpgradeGame {
    fun chance(bet: Long, targetPrice: Long): Double {
        if (targetPrice <= 0) return 0.0
        val raw = bet.toDouble() / targetPrice.toDouble()
        val withEdge = raw * 0.95
        return min(0.95, max(0.02, withEdge))
    }
    fun roll(random: Random = Random.Default): Double = random.nextDouble() // 0..1
    fun isWin(bet: Long, targetPrice: Long, roll: Double): Boolean = roll < chance(bet, targetPrice)
}

object CaseGame {
    fun rollRarity(random: Random = Random.Default): Rarity {
        val total = Rarity.entries.sumOf { it.weight }
        var r = random.nextInt(total)
        for (rar in Rarity.entries) {
            r -= rar.weight
            if (r < 0) return rar
        }
        return Rarity.COMMON
    }
    fun rollItem(caseDef: CaseDef, random: Random = Random.Default): PrizeItem {
        val rarity = when (caseDef.id) {
            "nft" -> if (random.nextDouble() < 0.15) Rarity.EPIC else Rarity.RARE
            "myth" -> listOf(Rarity.RARE, Rarity.EPIC, Rarity.LEGENDARY, Rarity.EPIC).random(random)
            "neon" -> listOf(Rarity.COMMON, Rarity.RARE, Rarity.EPIC, Rarity.RARE).random(random)
            else -> rollRarity(random)
        }
        val pool = PrizeCatalog.byRarity(rarity).ifEmpty { PrizeCatalog.all }
        return pool[random.nextInt(pool.size)]
    }
}

fun round2(v: Double): Double = floor(v * 100) / 100.0
