package com.example

import com.example.domain.engine.GameConstants
import com.example.domain.engine.GameRules
import com.example.domain.engine.HintResult
import com.example.domain.engine.LevelGenerator
import com.example.domain.engine.PourMove
import com.example.domain.engine.PuzzleSolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HintSystemTest {

    private fun assertValidHint(bottles: List<List<Int>>, capacity: Int, result: HintResult) {
        assertTrue("Expected HintResult.Move but got $result", result is HintResult.Move)
        val move = result as HintResult.Move
        assertNotEquals("Hint source and target must differ", move.from, move.to)
        assertTrue("Hint source index out of range: ${move.from}", move.from in bottles.indices)
        assertTrue("Hint target index out of range: ${move.to}", move.to in bottles.indices)
        assertTrue(
            "Hint proposed invalid pour from ${move.from} (${bottles[move.from]}) to ${move.to} (${bottles[move.to]})",
            GameRules.canPour(bottles[move.from], bottles[move.to], capacity)
        )
    }

    @Test
    fun freshCampaignLevelsAlwaysProduceValidHint() {
        val sampleLevels = listOf(1, 2, 5, 10, 25, 50, 100, 500, 1200, 2500)
        for (lvlNum in sampleLevels) {
            val level = LevelGenerator.generateCampaignLevel(lvlNum)
            val result = PuzzleSolver.getHint(
                bottles = level.bottles,
                capacity = level.capacity,
                initialBottles = level.bottles,
                storedSolution = level.solution
            )
            assertValidHint(level.bottles, level.capacity, result)
        }
    }

    @Test
    fun midGameBoardUpdatesHintAccordingToCurrentState() {
        val level = LevelGenerator.generateCampaignLevel(1)
        var board = level.bottles
        var lastMove: PourMove? = null

        // Make up to 12 hint-guided moves, checking validity & color conservation every step
        val initialColorCounts = board.flatten().groupingBy { it }.eachCount()
        repeat(12) {
            if (GameRules.isBoardSolved(board, level.capacity)) return@repeat
            val hint = PuzzleSolver.getHint(
                bottles = board,
                capacity = level.capacity,
                initialBottles = level.bottles,
                storedSolution = level.solution,
                lastMove = lastMove
            )
            assertValidHint(board, level.capacity, hint)
            val move = hint as HintResult.Move
            val applied = GameRules.applyPour(board, move.from, move.to, level.capacity)
            assertTrue("applyPour returned null for validated hint $move", applied != null)
            board = applied!!.first
            lastMove = applied.second

            assertEquals(initialColorCounts, board.flatten().groupingBy { it }.eachCount())
            assertTrue(board.all { it.size <= level.capacity })
        }
    }

    @Test
    fun nonOptimalPlayerMoveStillReceivesValidHint() {
        val level = LevelGenerator.generateCampaignLevel(3)
        // Pick the first legal move into an empty tube (likely off the stored solution)
        val offPath = level.bottles.indices.firstNotNullOf { from ->
            if (level.bottles[from].isEmpty()) return@firstNotNullOf null
            level.bottles.indices.firstOrNull { to ->
                to != from && level.bottles[to].isEmpty()
            }?.let { to -> from to to }
        }
        val (nextBoard, move) = GameRules.applyPour(level.bottles, offPath.first, offPath.second, level.capacity)!!

        val hint = PuzzleSolver.getHint(
            bottles = nextBoard,
            capacity = level.capacity,
            initialBottles = level.bottles,
            storedSolution = level.solution,
            lastMove = move
        )
        assertValidHint(nextBoard, level.capacity, hint)
    }

    @Test
    fun boardsWithExtraTubesProduceValidHints() {
        val level = LevelGenerator.generateCampaignLevel(7)
        val board12 = level.bottles + listOf(emptyList())
        val board13 = board12 + listOf(emptyList())

        val hint12 = PuzzleSolver.getHint(board12, level.capacity, level.bottles, level.solution)
        val hint13 = PuzzleSolver.getHint(board13, level.capacity, level.bottles, level.solution)

        assertValidHint(board12, level.capacity, hint12)
        assertValidHint(board13, level.capacity, hint13)
    }

    @Test
    fun solvedEmptyAndStuckBoardsReturnDeadEnd() {
        val solved = listOf(
            listOf(0, 0, 0, 0, 0),
            listOf(1, 1, 1, 1, 1),
            emptyList()
        )
        assertEquals(HintResult.DeadEnd, PuzzleSolver.getHint(solved, GameConstants.BOTTLE_CAPACITY))

        assertEquals(HintResult.DeadEnd, PuzzleSolver.getHint(emptyList(), GameConstants.BOTTLE_CAPACITY))

        val stuck = listOf(
            listOf(0, 1, 0, 1, 0),
            listOf(1, 0, 1, 0, 1)
        )
        assertEquals(HintResult.DeadEnd, PuzzleSolver.getHint(stuck, GameConstants.BOTTLE_CAPACITY))
    }

    @Test
    fun hintAvoidsImmediateReversalWhenAlternativeExists() {
        val cap = GameConstants.BOTTLE_CAPACITY
        val board = listOf(
            listOf(0, 1),       // 0: mixed, top 1
            listOf(2, 2, 1),    // 1: mixed, top 1
            listOf(3, 3, 2),    // 2: mixed, top 2
            emptyList()         // 3: empty
        )
        // Pretend player just moved from 0 -> 1
        val lastMove = PourMove(from = 0, to = 1, color = 1, amount = 1)
        val hint = PuzzleSolver.getHint(board, cap, lastMove = lastMove)
        assertValidHint(board, cap, hint)
        val move = hint as HintResult.Move
        assertTrue(
            "Expected hint to avoid reversing last move (1 -> 0)",
            !(move.from == lastMove.to && move.to == lastMove.from)
        )
    }
}
