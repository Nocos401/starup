package com.example.starup.domain

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

enum class CowDifficulty(val label: String, val crashChance: Double, val multStep: Double) {
    EASY("Лёгкая", 0.05, 0.08),
    MEDIUM("Средняя", 0.12, 0.14),
    HARD("Тяжёлая", 0.22, 0.22),
    HARDCORE("Хардкор", 0.35, 0.35)
}

object CowGame {
    fun multiplierForStep(step: Int, diff: CowDifficulty): Double {
        // step starts at 1 for first safe tile
        val base = 1.0 + step * diff.multStep
        val bonus = (step * step) * diff.multStep * 0.012
        return round2(base + bonus)
    }

    fun isCar(random: Random, diff: CowDifficulty): Boolean = random.nextDouble() < diff.crashChance
}

object CrashGame {
    // Provably-fair style-ish local crash point. House edge via minimum/curve.
    fun crashPoint(random: Random = Random.Default): Double {
        val u = random.nextDouble().coerceIn(0.000001, 0.999999)
        val raw = 1.0 / (1.0 - u * 0.99)
        val point = min(100.0, max(1.0, raw / 1.5))
        return round2(point)
    }

    /**
     * Smooth takeoff: slow start then exponential acceleration.
     * t in seconds.
     */
    fun multiplierAt(elapsedMs: Long): Double {
        val t = elapsedMs / 1000.0
        // ease-in: quadratic blend for first ~2.2s, then exponential dominates
        val slow = 1.0 + t * 0.18 + t * t * 0.04
        val fast = 0.85 + 0.25 * kotlin.math.exp(0.42 * t)
        val blend = smoothstep(0.8, 3.2, t)
        val m = slow * (1.0 - blend) + fast * blend
        return round2(m.coerceAtLeast(1.0))
    }

    fun progressForMultiplier(m: Double): Double {
        // normalized 0..1-ish for visuals
        return ((m - 1.0) / 8.0).coerceIn(0.0, 1.5)
    }
}

enum class PlaneSpeed(val label: String, val factor: Double, val bombChance: Double, val bonusChance: Double) {
    SLOW("Медленно", 0.75, 0.10, 0.55),
    NORMAL("Обычно", 1.0, 0.18, 0.50),
    FAST("Быстро", 1.35, 0.28, 0.45),
    TURBO("Турбо", 1.75, 0.40, 0.40)
}

enum class PlanePickupKind { PLUS1, PLUS5, MUL2, MUL3, BOMB }

data class PlanePickup(
    val at: Double, // progress 0..1
    val y: Float,   // -0.6..0.6 relative altitude lane
    val kind: PlanePickupKind
)

data class PlaneRoundPlan(
    val seed: Long,
    val speed: PlaneSpeed,
    val durationMs: Long,
    val pickups: List<PlanePickup>,
    val finishWin: Boolean // whether it can reach end without forced fail; bombs may still sink it
)

object PlaneGame {
    fun generatePlan(speed: PlaneSpeed, random: Random = Random.Default, seed: Long = 0L): PlaneRoundPlan {
        val duration = when (speed) {
            PlaneSpeed.SLOW -> 12000L
            PlaneSpeed.NORMAL -> 10000L
            PlaneSpeed.FAST -> 8500L
            PlaneSpeed.TURBO -> 7000L
        }
        val count = when (speed) {
            PlaneSpeed.SLOW -> 10
            PlaneSpeed.NORMAL -> 12
            PlaneSpeed.FAST -> 14
            PlaneSpeed.TURBO -> 16
        }
        val pickups = mutableListOf<PlanePickup>()
        for (i in 0 until count) {
            val at = ((i + 1).toDouble() / (count + 1)) * 0.9 + random.nextDouble() * 0.03
            val y = (random.nextFloat() * 1.2f) - 0.6f
            val roll = random.nextDouble()
            val kind = when {
                roll < speed.bombChance -> PlanePickupKind.BOMB
                else -> {
                    val bRoll = random.nextDouble()
                    when {
                        bRoll < 0.45 -> PlanePickupKind.PLUS1
                        bRoll < 0.75 -> PlanePickupKind.PLUS5
                        bRoll < 0.92 -> PlanePickupKind.MUL2
                        else -> PlanePickupKind.MUL3
                    }
                }
            }
            pickups.add(PlanePickup(at = at.coerceIn(0.05, 0.95), y = y, kind = kind))
        }
        // ensure at least some bonuses
        if (pickups.none { it.kind != PlanePickupKind.BOMB }) {
            pickups[0] = pickups[0].copy(kind = PlanePickupKind.PLUS5)
        }
        return PlaneRoundPlan(seed = seed, speed = speed, durationMs = duration, pickups = pickups.sortedBy { it.at }, finishWin = true)
    }

    fun pickupLabel(kind: PlanePickupKind): String = when (kind) {
        PlanePickupKind.PLUS1 -> "+1 ⭐"
        PlanePickupKind.PLUS5 -> "+5 ⭐"
        PlanePickupKind.MUL2 -> "×2"
        PlanePickupKind.MUL3 -> "×3"
        PlanePickupKind.BOMB -> "Бомба"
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
    const val TEDDY_NAME = "Плюшевый мишка"
    const val TEDDY_EMOJI = "🐻"
    const val TEDDY_PRICE = 15L
    const val TEDDY_BONUS = 10L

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
        // Small chance to drop teddy in cases (the special mechanic)
        val teddyChance = when (caseDef.id) {
            "daily" -> 0.18
            "nft" -> 0.10
            "newyear" -> 0.12
            "space" -> 0.10
            "neon" -> 0.08
            "myth" -> 0.05
            else -> 0.10
        }
        if (random.nextDouble() < teddyChance) return PrizeItem(TEDDY_NAME, TEDDY_EMOJI, TEDDY_PRICE, Rarity.RARE)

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

private fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
    return t * t * (3 - 2 * t)
}
