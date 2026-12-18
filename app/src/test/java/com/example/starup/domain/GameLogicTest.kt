package com.example.starup.domain

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GameLogicTest {
    @Test
    fun crashPoint_inRange() {
        repeat(200) {
            val p = CrashGame.crashPoint(Random(it))
            assertTrue("crash point $p", p >= 1.0 && p <= 100.0)
        }
    }

    @Test
    fun rocketMultiplier_grows() {
        val m1 = CrashGame.multiplierAt(0L)
        val m2 = CrashGame.multiplierAt(1000L)
        val m3 = CrashGame.multiplierAt(3000L)
        assertTrue(m1 >= 1.0)
        assertTrue(m2 > m1)
        assertTrue(m3 > m2)
    }

    @Test
    fun cowMultiplier_growsWithStep() {
        val d = CowDifficulty.MEDIUM
        val m1 = CowGame.multiplierForStep(1, d)
        val m3 = CowGame.multiplierForStep(3, d)
        assertTrue(m3 > m1)
        assertTrue(m1 > 1.0)
    }

    @Test
    fun cowIsCar_deterministic() {
        val r1 = CowGame.isCar(Random(42), CowDifficulty.HARD)
        val r2 = CowGame.isCar(Random(42), CowDifficulty.HARD)
        assertEquals(r1, r2)
    }

    @Test
    fun upgradeChance_hasEdgeAndBounds() {
        assertTrue(UpgradeGame.chance(10, 1000) >= 0.02)
        assertTrue(UpgradeGame.chance(100000, 10) <= 0.95)
        val c = UpgradeGame.chance(100, 200)
        assertTrue(c > 0.0 && c < 0.5) // 50% raw minus edge
    }

    @Test
    fun upgradeWin_deterministic() {
        val win = UpgradeGame.isWin(100, 100, 0.1)
        val lose = UpgradeGame.isWin(100, 1000, 0.99)
        assertTrue(win)
        assertFalse(lose)
    }

    @Test
    fun caseRoll_returnsItem() {
        val item = CaseGame.rollItem(CaseCatalog.cases.first { it.id == "neon" }, Random(1))
        assertNotNull(item.name)
        assertTrue(item.price > 0)
    }

    @Test
    fun planePlan_respectsSpeed() {
        val slow = PlaneGame.generatePlan(PlaneSpeed.SLOW, Random(7), seed = 7L)
        val turbo = PlaneGame.generatePlan(PlaneSpeed.TURBO, Random(7), seed = 7L)
        assertTrue(slow.durationMs > turbo.durationMs)
        assertTrue(turbo.pickups.size > slow.pickups.size)
        assertEquals(10L, slow.pickups.size.toLong())
        assertEquals(16L, turbo.pickups.size.toLong())
    }
}
