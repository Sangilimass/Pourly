package com.example.domain.merge

import com.example.domain.engine.ActiveBoardSnapshot
import com.example.domain.engine.DailyRecord
import com.example.domain.engine.GameConstants
import com.example.domain.engine.LevelRecord
import com.example.domain.engine.PlayerProgress

/**
 * Lossless cross-device merge matching Pourly Web v2.0.0 (`progress-merge.ts`).
 */
object ProgressMerge {
    fun mergePlayerProgress(local: PlayerProgress, remote: PlayerProgress): PlayerProgress {
        val mergedLevels = LinkedHashMap<Int, LevelRecord>()
        val allLevelKeys = local.levels.keys + remote.levels.keys
        for (k in allLevelKeys) {
            val a = local.levels[k]
            val b = remote.levels[k]
            mergedLevels[k] = when {
                a == null -> b!!
                b == null -> a
                else -> LevelRecord(
                    levelNumber = k,
                    bestMoves = minOf(a.bestMoves, b.bestMoves),
                    moveTarget = minOf(a.moveTarget, b.moveTarget),
                    stars = maxOf(a.stars, b.stars),
                    completedAt = if (a.completedAt <= b.completedAt) a.completedAt else b.completedAt
                )
            }
        }

        val mergedDaily = LinkedHashMap<String, DailyRecord>()
        val allDailyKeys = local.dailyHistory.keys + remote.dailyHistory.keys
        for (k in allDailyKeys) {
            val a = local.dailyHistory[k]
            val b = remote.dailyHistory[k]
            mergedDaily[k] = when {
                a == null -> b!!
                b == null -> a
                else -> DailyRecord(
                    dateKey = k,
                    moves = minOf(a.moves, b.moves),
                    moveTarget = minOf(a.moveTarget, b.moveTarget),
                    completedAt = if (a.completedAt <= b.completedAt) a.completedAt else b.completedAt
                )
            }
        }

        val newestBoard: ActiveBoardSnapshot? = when {
            local.activeBoard == null -> remote.activeBoard
            remote.activeBoard == null -> local.activeBoard
            local.activeBoard.savedAt >= remote.activeBoard.savedAt -> local.activeBoard
            else -> remote.activeBoard
        }

        val lastDaily = when {
            local.lastDailyDate == null -> remote.lastDailyDate
            remote.lastDailyDate == null -> local.lastDailyDate
            local.lastDailyDate >= remote.lastDailyDate -> local.lastDailyDate
            else -> remote.lastDailyDate
        }

        return PlayerProgress(
            currentLevel = maxOf(local.currentLevel, remote.currentLevel),
            highestUnlocked = maxOf(local.highestUnlocked, remote.highestUnlocked),
            totalCompleted = maxOf(mergedLevels.size, maxOf(local.totalCompleted, remote.totalCompleted)),
            totalHintsUsed = maxOf(local.totalHintsUsed, remote.totalHintsUsed),
            totalUndosUsed = maxOf(local.totalUndosUsed, remote.totalUndosUsed),
            hintsRemaining = maxOf(local.hintsRemaining, remote.hintsRemaining).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
            skipsRemaining = maxOf(local.skipsRemaining, remote.skipsRemaining).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
            faucetsRemaining = maxOf(local.faucetsRemaining, remote.faucetsRemaining).coerceIn(0, GameConstants.MAX_BOOSTER_CAP),
            dailyStreak = maxOf(local.dailyStreak, remote.dailyStreak),
            lastDailyDate = lastDaily,
            levels = mergedLevels,
            dailyHistory = mergedDaily,
            activeBoard = newestBoard
        )
    }

    /**
     * Guard before hydrating a saved board onto a generated level.
     */
    fun canHydrateBoard(saved: ActiveBoardSnapshot?, levelId: String, baseBottleCount: Int): Boolean {
        if (saved == null) return false
        return saved.levelId == levelId &&
            saved.initialBottles.size == baseBottleCount &&
            saved.bottles.size >= baseBottleCount
    }
}
