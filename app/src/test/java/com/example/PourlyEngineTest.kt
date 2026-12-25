package com.example

import com.example.domain.engine.ActiveBoardSnapshot
import com.example.domain.engine.DailyRecord
import com.example.domain.engine.DeterministicRng
import com.example.domain.engine.GameConstants
import com.example.domain.engine.GameRules
import com.example.domain.engine.LevelGenerator
import com.example.domain.engine.LevelRecord
import com.example.domain.engine.LiquidColor
import com.example.domain.engine.Mulberry32
import com.example.domain.engine.PlayerProgress
import com.example.domain.merge.ProgressMerge
import com.example.domain.physics.PourGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PourlyEngineTest {

    @Test
    fun deterministicRng_matchesExpectedSequence() {
        val h1 = DeterministicRng.fnv1a32("pourly-v4-extreme-level-1")
        val h2 = DeterministicRng.fnv1a32("pourly-v4-extreme-level-1")
        assertEquals(h1, h2)
        val h3 = DeterministicRng.fnv1a32("pourly-v4-extreme-level-2")
        assertTrue(h1 != h3)

        val r1 = Mulberry32(h1)
        val r2 = Mulberry32(h2)
        repeat(10) {
            assertEquals(r1.nextDouble(), r2.nextDouble(), 0.0)
        }
    }

    @Test
    fun colorPalette_hasExactly8RequestedColorsAndSymbols() {
        val expectedNames = setOf(
            "Red", "Blue", "Yellow", "Pink",
            "Purple", "Brown", "Emerald Green", "Orange"
        )
        assertEquals(8, LiquidColor.ORDER.size)
        assertEquals(expectedNames, LiquidColor.ORDER.map { it.displayName }.toSet())
        assertEquals(8, LiquidColor.ORDER.map { it.id }.toSet().size)
        assertEquals(8, LiquidColor.ORDER.map { it.symbol }.toSet().size)
    }

    @Test
    fun generatedLevels_satisfyAllCoreInvariants() {
        val sampleLevels = listOf(1, 10, 61, 451)
        for (lvl in sampleLevels) {
            val data = LevelGenerator.generateCampaignLevel(lvl)
            assertEquals("Level $lvl capacity must be 5", 5, data.capacity)
            assertEquals("Level $lvl colors must be 8", 8, data.colorCount)
            assertEquals("Level $lvl bottle count = colors + 3", data.colorCount + 3, data.bottles.size)
            assertEquals("Level $lvl total bottles must be 11 (6+5)", 11, data.bottles.size)

            val empties = data.bottles.count { it.isEmpty() }
            assertEquals("Level $lvl must have strictly 3 empty bottles", 3, empties)

            for (b in data.bottles) {
                if (b.isNotEmpty()) {
                    assertEquals("Level $lvl starter bottle must be full (5 segments)", GameConstants.BOTTLE_CAPACITY, b.size)
                    assertFalse("Level $lvl starter bottle must not be uniform monochrome", GameRules.isBottleUniform(b))
                    assertTrue("Level $lvl layer colors must be within 0..7", b.all { it in 0 until 8 })
                }
            }
            assertTrue("Level $lvl must include solution witness", data.solution.isNotEmpty())
        }
    }

    @Test
    fun gameRules_pourAndStarsWorkCorrectly() {
        val board = listOf(
            listOf(0, 1, 1),
            listOf(1),
            emptyList()
        )
        assertTrue(GameRules.canPour(board[0], board[1], 4))
        assertEquals(2, GameRules.pourAmount(board[0], board[1], 4))
        val res = GameRules.applyPour(board, 0, 1, 4)!!
        assertEquals(listOf(0), res.first[0])
        assertEquals(listOf(1, 1, 1), res.first[1])
        assertFalse(GameRules.isBottleSolved(res.first[1], 4))

        assertEquals(3, GameRules.computeStars(20, 20))
        assertEquals(2, GameRules.computeStars(28, 20))
        assertEquals(1, GameRules.computeStars(40, 20))
    }

    @Test
    fun pourGeometry_anglesAndStreamWidthsInRange() {
        val (start, end) = PourGeometry.tiltAngles(1f, 0.5f)
        assertTrue("start tilt in 44..80", start in 44f..80f)
        assertTrue("end tilt > start and <= 88", end > start && end <= 88f)

        val (startLow, endLow) = PourGeometry.tiltAngles(0.25f, 0f)
        assertTrue("almost-empty bottle tilts deeper", startLow > start && endLow >= end)

        val (mouth, impact) = PourGeometry.streamWidths(64f)
        assertTrue(mouth in 5.5f..13.0f)
        assertEquals(mouth * 0.80f, impact, 0.001f)

        // Multi-row direction check: pouring from row 0 right edge to row 1 left edge pours LEFT
        val rightEdge = androidx.compose.ui.geometry.Offset(300f, 100f)
        val leftEdge = androidx.compose.ui.geometry.Offset(20f, 280f)
        assertFalse(PourGeometry.resolvePourRight(rightEdge, leftEdge, 50f, 400f))
        assertTrue(PourGeometry.resolvePourRight(leftEdge, rightEdge, 50f, 400f))
    }

    @Test
    fun progressMerge_mergesLosslessly() {
        val local = PlayerProgress(
            currentLevel = 12,
            highestUnlocked = 12,
            hintsRemaining = 5,
            skipsRemaining = 2,
            faucetsRemaining = 1,
            dailyStreak = 3,
            levels = mapOf(
                1 to LevelRecord(1, 22, 20, 2, "2026-01-01T00:00:00Z")
            ),
            dailyHistory = mapOf(
                "2026-12-20" to DailyRecord("2026-12-20", 45, 40, "2026-12-20T10:00:00Z")
            ),
            activeBoard = ActiveBoardSnapshot(
                levelId = "level-12",
                levelNumber = 12,
                initialBottles = emptyList(),
                bottles = emptyList(),
                history = emptyList(),
                moves = 3,
                extraTubesUsed = 0,
                savedAt = "2026-12-21T08:00:00Z"
            )
        )
        val remote = PlayerProgress(
            currentLevel = 15,
            highestUnlocked = 15,
            hintsRemaining = 120, // should clamp to 99
            skipsRemaining = 4,
            faucetsRemaining = 3,
            dailyStreak = 5,
            levels = mapOf(
                1 to LevelRecord(1, 19, 20, 3, "2026-01-02T00:00:00Z"),
                2 to LevelRecord(2, 24, 24, 3, "2026-01-03T00:00:00Z")
            ),
            activeBoard = ActiveBoardSnapshot(
                levelId = "level-15",
                levelNumber = 15,
                initialBottles = emptyList(),
                bottles = emptyList(),
                history = emptyList(),
                moves = 1,
                extraTubesUsed = 0,
                savedAt = "2026-12-21T09:00:00Z"
            )
        )

        val merged = ProgressMerge.mergePlayerProgress(local, remote)
        assertEquals(15, merged.currentLevel)
        assertEquals(99, merged.hintsRemaining)
        assertEquals(4, merged.skipsRemaining)
        assertEquals(3, merged.faucetsRemaining)
        assertEquals(5, merged.dailyStreak)
        assertEquals(19, merged.levels[1]?.bestMoves)
        assertEquals(3, merged.levels[1]?.stars)
        assertEquals(2, merged.levels.size)
        assertEquals("level-15", merged.activeBoard?.levelId)
    }
}
