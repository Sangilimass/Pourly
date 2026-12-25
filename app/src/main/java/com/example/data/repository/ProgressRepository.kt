package com.example.data.repository

import com.example.data.local.BoardJsonCodec.toEntity
import com.example.data.local.BoardJsonCodec.toModel
import com.example.data.local.PourlyDatabase
import com.example.data.local.SettingsRepository
import com.example.domain.engine.ActiveBoardSnapshot
import com.example.domain.engine.GameConstants
import com.example.domain.engine.GameRules
import com.example.domain.engine.LevelRecord
import com.example.domain.engine.PlayerProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ProgressRepository(
    private val db: PourlyDatabase,
    private val settingsRepo: SettingsRepository
) {
    val progressFlow: Flow<PlayerProgress> = combine(
        settingsRepo.countersFlow,
        db.levelRecordDao().observeAll(),
        db.dailyRecordDao().observeAll(),
        db.activeBoardDao().observeActive()
    ) { counters, levelEntities, dailyEntities, activeEntity ->
        PlayerProgress(
            currentLevel = counters.currentLevel,
            highestUnlocked = counters.highestUnlocked,
            totalCompleted = maxOf(counters.totalCompleted, levelEntities.size),
            totalHintsUsed = counters.totalHintsUsed,
            totalUndosUsed = counters.totalUndosUsed,
            undosRemaining = counters.undosRemaining,
            hintsRemaining = counters.hintsRemaining,
            skipsRemaining = counters.skipsRemaining,
            faucetsRemaining = counters.faucetsRemaining,
            dailyStreak = counters.dailyStreak,
            lastDailyDate = counters.lastDailyDate,
            levels = levelEntities.associate { it.levelNumber to it.toModel() },
            dailyHistory = dailyEntities.associate { it.dateKey to it.toModel() },
            activeBoard = activeEntity?.toModel()
        )
    }

    suspend fun getActiveBoard(): ActiveBoardSnapshot? =
        db.activeBoardDao().getActive()?.toModel()

    suspend fun saveActiveBoard(snapshot: ActiveBoardSnapshot) {
        db.activeBoardDao().save(snapshot.toEntity())
    }

    suspend fun clearActiveBoard() {
        db.activeBoardDao().clear()
    }

    suspend fun recordLevelComplete(levelNumber: Int, moves: Int, moveTarget: Int) {
        val stars = GameRules.computeStars(moves, moveTarget)
        val record = LevelRecord(
            levelNumber = levelNumber,
            bestMoves = moves,
            moveTarget = moveTarget,
            stars = stars,
            completedAt = isoNow()
        )
        db.levelRecordDao().upsert(record.toEntity())
        db.activeBoardDao().clear()
        settingsRepo.updateCounters { c ->
            val nextLevel = levelNumber + 1
            c.copy(
                currentLevel = maxOf(c.currentLevel, nextLevel),
                highestUnlocked = maxOf(c.highestUnlocked, nextLevel),
                totalCompleted = c.totalCompleted + 1,
                undosRemaining = maxOf(c.undosRemaining, GameConstants.DEFAULT_UNDOS),
                hintsRemaining = maxOf(c.hintsRemaining, GameConstants.DEFAULT_HINTS)
            )
        }
    }

    suspend fun setCurrentLevel(levelNumber: Int) {
        settingsRepo.updateCounters { c ->
            c.copy(
                currentLevel = levelNumber.coerceAtLeast(1),
                highestUnlocked = maxOf(c.highestUnlocked, levelNumber.coerceAtLeast(1))
            )
        }
    }

    suspend fun consumeHint() {
        settingsRepo.updateCounters { c ->
            c.copy(
                hintsRemaining = (c.hintsRemaining - 1).coerceAtLeast(0),
                totalHintsUsed = c.totalHintsUsed + 1
            )
        }
    }

    suspend fun consumeUndo() {
        settingsRepo.updateCounters { c ->
            c.copy(
                undosRemaining = (c.undosRemaining - 1).coerceAtLeast(0),
                totalUndosUsed = c.totalUndosUsed + 1
            )
        }
    }

    suspend fun consumeSkip(nextLevel: Int) {
        db.activeBoardDao().clear()
        settingsRepo.updateCounters { c ->
            c.copy(
                skipsRemaining = (c.skipsRemaining - 1).coerceAtLeast(0),
                currentLevel = nextLevel.coerceAtLeast(1),
                highestUnlocked = maxOf(c.highestUnlocked, nextLevel.coerceAtLeast(1)),
                hintsRemaining = maxOf(c.hintsRemaining, GameConstants.DEFAULT_HINTS)
            )
        }
    }

    suspend fun consumeFaucet() {
        settingsRepo.updateCounters { c ->
            c.copy(faucetsRemaining = (c.faucetsRemaining - 1).coerceAtLeast(0))
        }
    }

    suspend fun refillBoosters() {
        settingsRepo.updateCounters { c ->
            c.copy(
                undosRemaining = maxOf(c.undosRemaining, GameConstants.DEFAULT_UNDOS),
                hintsRemaining = maxOf(c.hintsRemaining, GameConstants.DEFAULT_HINTS),
                skipsRemaining = maxOf(c.skipsRemaining, GameConstants.DEFAULT_SKIPS),
                faucetsRemaining = maxOf(c.faucetsRemaining, GameConstants.DEFAULT_FAUCETS)
            )
        }
    }

    suspend fun resetAll() {
        db.levelRecordDao().clearAll()
        db.dailyRecordDao().clearAll()
        db.activeBoardDao().clear()
        settingsRepo.resetProgress()
    }

    companion object {
        fun isoNow(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            return fmt.format(Date())
        }
    }
}
