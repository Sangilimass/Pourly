package com.example.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.HapticsController
import com.example.audio.PourlyAudioEngine
import com.example.data.local.PourlyDatabase
import com.example.data.local.SettingsRepository
import com.example.data.repository.ProgressRepository
import com.example.domain.engine.ActiveBoardSnapshot
import com.example.domain.engine.GameConstants
import com.example.domain.engine.GameRules
import com.example.domain.engine.GameSettings
import com.example.domain.engine.HintResult
import com.example.domain.engine.LevelData
import com.example.domain.engine.LevelGenerator
import com.example.domain.engine.PlayerProfile
import com.example.domain.engine.PlayerProgress
import com.example.domain.engine.PourMove
import com.example.domain.engine.PuzzleSolver
import com.example.domain.merge.ProgressMerge
import com.example.domain.physics.ActivePourAnim
import com.example.domain.physics.PourGeometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen { HOME, GAME }

data class GameUiState(
    val screen: AppScreen = AppScreen.HOME,
    val settings: GameSettings = GameSettings(),
    val profile: PlayerProfile = PlayerProfile(),
    val progress: PlayerProgress = PlayerProgress(),
    val currentLevel: LevelData? = null,
    val bottles: List<List<Int>> = emptyList(),
    val initialBottles: List<List<Int>> = emptyList(),
    val history: List<PourMove> = emptyList(),
    val moves: Int = 0,
    val extraTubesUsed: Int = 0,
    val selectedBottleIndex: Int? = null,
    val activePour: ActivePourAnim? = null,
    val hintMove: Pair<Int, Int>? = null,
    val shakingBottleIndex: Int? = null,
    val completedFlashTokens: Map<Int, Long> = emptyMap(),
    val isGenerating: Boolean = false,
    val isSolvingHint: Boolean = false,
    val isAdLoading: Boolean = false,
    val isCelebratingWin: Boolean = false,
    val winCelebrationToken: Long = 0L,
    val showWinDialog: Boolean = false,
    val lastWinStars: Int = 3,
    val showSaveProgressDialog: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showThemePickerSheet: Boolean = false,
    val showProfileSheet: Boolean = false,
    val toastMessage: String? = null
)

class PourlyViewModel(application: Application) : AndroidViewModel(application) {
    private val db = PourlyDatabase.getInstance(application)
    private val settingsRepo = SettingsRepository(application)
    private val progressRepo = ProgressRepository(db, settingsRepo)
    private val audio = PourlyAudioEngine(application)
    private val haptics = HapticsController(application)

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var saveBoardJob: Job? = null
    private var pourCommitJob: Job? = null
    private var winDialogJob: Job? = null
    private var hintClearJob: Job? = null
    private var toastClearJob: Job? = null
    private var systemReduceMotion = false

    init {
        systemReduceMotion = try {
            Settings.Global.getFloat(
                application.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }

        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                audio.soundEnabled = s.soundEnabled
                audio.calmMode = s.relaxMode
                haptics.hapticsEnabled = s.hapticsEnabled
                _uiState.update { it.copy(settings = s) }
            }
        }
        viewModelScope.launch {
            settingsRepo.profileFlow.collect { p ->
                _uiState.update { it.copy(profile = p) }
            }
        }
        viewModelScope.launch {
            progressRepo.progressFlow.collect { prog ->
                _uiState.update { it.copy(progress = prog) }
            }
        }
    }

    val isMotionReduced: Boolean
        get() = _uiState.value.settings.reducedMotion || systemReduceMotion

    fun onPlayClicked() {
        audio.playGameStart()
        haptics.tick()
        winDialogJob?.cancel()
        val targetLevel = _uiState.value.progress.currentLevel.coerceAtLeast(1)
        _uiState.update { it.copy(screen = AppScreen.GAME, isCelebratingWin = false, showWinDialog = false) }
        loadLevel(targetLevel, tryHydrate = true)
    }

    fun onRequestHome() {
        audio.playToggle()
        haptics.tick()
        val state = _uiState.value
        if (state.screen == AppScreen.GAME && !state.profile.isSignedIn) {
            _uiState.update { it.copy(showSaveProgressDialog = true) }
        } else {
            navigateHome()
        }
    }

    fun navigateHome() {
        winDialogJob?.cancel()
        flushActiveBoardSave()
        _uiState.update {
            it.copy(
                screen = AppScreen.HOME,
                showSaveProgressDialog = false,
                isCelebratingWin = false,
                showWinDialog = false,
                selectedBottleIndex = null,
                hintMove = null
            )
        }
    }

    fun dismissSaveProgressDialog() {
        _uiState.update { it.copy(showSaveProgressDialog = false) }
    }

    fun openAccountFromSavePrompt() {
        _uiState.update {
            it.copy(
                showSaveProgressDialog = false,
                showProfileSheet = true
            )
        }
    }

    fun loadLevel(levelNumber: Int, tryHydrate: Boolean = false) {
        pourCommitJob?.cancel()
        winDialogJob?.cancel()
        audio.resetChainStep()
        _uiState.update {
            it.copy(
                isGenerating = true,
                selectedBottleIndex = null,
                activePour = null,
                hintMove = null,
                isCelebratingWin = false,
                showWinDialog = false
            )
        }
        viewModelScope.launch {
            val level = withContext(Dispatchers.Default) {
                LevelGenerator.generateCampaignLevel(levelNumber)
            }
            val saved = if (tryHydrate) progressRepo.getActiveBoard() else null
            val hydrated = if (
                ProgressMerge.canHydrateBoard(saved, level.id, level.bottles.size) &&
                saved!!.bottles.all { b ->
                    b.size <= level.capacity && b.all { it in 0 until GameConstants.MAX_COLORS }
                }
            ) {
                saved
            } else null

            _uiState.update {
                it.copy(
                    currentLevel = level,
                    bottles = hydrated?.bottles ?: level.bottles,
                    initialBottles = level.bottles,
                    history = hydrated?.history ?: emptyList(),
                    moves = hydrated?.moves ?: 0,
                    extraTubesUsed = hydrated?.extraTubesUsed ?: 0,
                    isGenerating = false,
                    selectedBottleIndex = null,
                    activePour = null,
                    hintMove = null,
                    showWinDialog = false
                )
            }
            if (hydrated == null) {
                progressRepo.setCurrentLevel(levelNumber)
                scheduleActiveBoardSave()
            }
        }
    }

    fun onBottleTapped(index: Int) {
        val state = _uiState.value
        if (state.isGenerating || state.activePour != null || state.isCelebratingWin || state.showWinDialog) return
        val level = state.currentLevel ?: return
        val bottles = state.bottles
        if (index !in bottles.indices) return
        val tapped = bottles[index]
        val selected = state.selectedBottleIndex

        if (selected == null) {
            if (tapped.isEmpty() || GameRules.isBottleSolved(tapped, level.capacity)) {
                triggerShake(index)
                return
            }
            audio.playSelect(tapped.size.toFloat() / level.capacity)
            haptics.tick()
            _uiState.update { it.copy(selectedBottleIndex = index) }
            if (state.hintMove?.first == index) {
                showToast("Now tap the green TO bottle to pour", durationMs = 2800L)
            }
            return
        }

        if (selected == index) {
            audio.playDeselect(tapped.size.toFloat() / level.capacity)
            haptics.tick()
            _uiState.update { it.copy(selectedBottleIndex = null) }
            return
        }

        val src = bottles[selected]
        val amount = GameRules.pourAmount(src, tapped, level.capacity)
        if (amount <= 0) {
            // If player tapped a different non-empty unsolved bottle, smoothly switch selection
            if (tapped.isNotEmpty() && !GameRules.isBottleSolved(tapped, level.capacity)) {
                audio.playSelect(tapped.size.toFloat() / level.capacity)
                haptics.tick()
                _uiState.update { it.copy(selectedBottleIndex = index) }
                if (state.hintMove?.first == index) {
                    showToast("Now tap the green TO bottle to pour", durationMs = 2800L)
                }
            } else {
                triggerShake(index)
            }
            return
        }

        executePour(selected, index, src.last(), amount, level.capacity)
    }

    private fun executePour(from: Int, to: Int, color: Int, amount: Int, capacity: Int) {
        val state = _uiState.value
        val srcBefore = state.bottles[from]
        val dstBefore = state.bottles[to]
        val result = GameRules.applyPour(state.bottles, from, to, capacity) ?: return
        val (nextBottles, move) = result

        val startSrcFill = srcBefore.size.toFloat() / capacity
        val endSrcFill = (srcBefore.size - amount).toFloat() / capacity
        val startDstFill = dstBefore.size.toFloat() / capacity
        val endDstFill = (dstBefore.size + amount).toFloat() / capacity

        if (isMotionReduced) {
            audio.playPour(amount, startDstFill, 260L)
            commitBoardAfterPour(nextBottles, move, to, capacity)
            return
        }

        val anim = ActivePourAnim(
            fromIndex = from,
            toIndex = to,
            colorIndex = color,
            amount = amount,
            startSrcFill = startSrcFill,
            endSrcFill = endSrcFill,
            startDstFill = startDstFill,
            endDstFill = endDstFill
        )
        val totalMs = PourGeometry.totalDurationMs(amount)
        audio.playPour(amount, startDstFill, PourGeometry.pourPhaseDurationMs(amount) + 120L)

        _uiState.update {
            it.copy(
                selectedBottleIndex = null,
                hintMove = null,
                activePour = anim
            )
        }

        pourCommitJob?.cancel()
        pourCommitJob = viewModelScope.launch {
            delay(totalMs)
            commitBoardAfterPour(nextBottles, move, to, capacity)
        }
    }

    private fun commitBoardAfterPour(
        nextBottles: List<List<Int>>,
        move: PourMove,
        toIndex: Int,
        capacity: Int
    ) {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        val nextHistory = (state.history + move).takeLast(GameConstants.MAX_HISTORY_MOVES)
        val nextMoves = state.moves + 1
        val dstNowCompleted = GameRules.isBottleSolved(nextBottles[toIndex], capacity)
        val flashTokens = if (dstNowCompleted) {
            audio.playBottleComplete()
            haptics.bottleComplete()
            state.completedFlashTokens + (toIndex to System.currentTimeMillis())
        } else {
            state.completedFlashTokens
        }

        val boardWon = GameRules.isBoardSolved(nextBottles, capacity)
        val winStars = if (boardWon) GameRules.computeStars(nextMoves, level.moveTarget) else 3
        val showWinImmediately = boardWon && isMotionReduced
        val celebrateBeforeDialog = boardWon && !isMotionReduced
        val celebToken = if (celebrateBeforeDialog) System.currentTimeMillis() else state.winCelebrationToken

        _uiState.update {
            it.copy(
                bottles = nextBottles,
                history = nextHistory,
                moves = nextMoves,
                selectedBottleIndex = null,
                activePour = null,
                completedFlashTokens = flashTokens,
                isCelebratingWin = celebrateBeforeDialog,
                winCelebrationToken = celebToken,
                showWinDialog = showWinImmediately,
                lastWinStars = winStars
            )
        }

        if (boardWon) {
            audio.playWin()
            haptics.win()
            viewModelScope.launch {
                progressRepo.recordLevelComplete(level.levelNumber, nextMoves, level.moveTarget)
            }
            if (celebrateBeforeDialog) {
                winDialogJob?.cancel()
                winDialogJob = viewModelScope.launch {
                    delay(780L)
                    _uiState.update { latest ->
                        if (latest.isCelebratingWin && latest.currentLevel?.id == level.id) {
                            latest.copy(isCelebratingWin = false, showWinDialog = true)
                        } else {
                            latest
                        }
                    }
                }
            }
        } else {
            scheduleActiveBoardSave()
        }
    }

    private fun triggerShake(index: Int) {
        audio.playInvalid()
        haptics.invalid()
        _uiState.update { it.copy(shakingBottleIndex = index) }
        viewModelScope.launch {
            delay(280L)
            _uiState.update { if (it.shakingBottleIndex == index) it.copy(shakingBottleIndex = null) else it }
        }
    }

    fun onUndo() {
        val state = _uiState.value
        if (state.isGenerating || state.activePour != null || state.isCelebratingWin || state.history.isEmpty()) return
        if (state.progress.undosRemaining <= 0) {
            showToast("No undos left — tap Restart!")
            return
        }
        val last = state.history.last()
        val bottles = state.bottles.toMutableList()
        if (last.from !in bottles.indices || last.to !in bottles.indices) return
        val dst = bottles[last.to]
        val amt = if (last.amount > 0) last.amount else 1
        if (dst.size < amt) return
        val restored = dst.subList(dst.size - amt, dst.size).toList()
        bottles[last.to] = dst.subList(0, dst.size - amt).toList()
        bottles[last.from] = bottles[last.from] + restored
        audio.playUndo()
        haptics.tick()
        _uiState.update {
            it.copy(
                bottles = bottles,
                history = it.history.dropLast(1),
                selectedBottleIndex = null,
                hintMove = null
            )
        }
        viewModelScope.launch { progressRepo.consumeUndo() }
        scheduleActiveBoardSave()
    }

    fun onRestart() {
        val state = _uiState.value
        if (state.isGenerating || state.activePour != null || state.isCelebratingWin) return
        val init = state.initialBottles
        if (init.isEmpty()) return
        winDialogJob?.cancel()
        audio.playRestart()
        audio.resetChainStep()
        haptics.tick()
        _uiState.update {
            it.copy(
                bottles = init,
                history = emptyList(),
                moves = 0,
                extraTubesUsed = 0,
                selectedBottleIndex = null,
                hintMove = null,
                isCelebratingWin = false,
                showWinDialog = false
            )
        }
        scheduleActiveBoardSave()
    }

    fun onHint() {
        val state = _uiState.value
        if (state.isGenerating || state.activePour != null || state.isSolvingHint || state.isCelebratingWin || state.showWinDialog) return
        val level = state.currentLevel ?: return

        // If a valid hint is already visible on this exact board, keep it without charging again
        val existingHint = state.hintMove
        if (existingHint != null &&
            existingHint.first in state.bottles.indices &&
            existingHint.second in state.bottles.indices &&
            GameRules.canPour(state.bottles[existingHint.first], state.bottles[existingHint.second], level.capacity)
        ) {
            audio.playHint()
            haptics.tick()
            val msg = if (state.selectedBottleIndex == existingHint.first) {
                "Now tap the green TO bottle to pour"
            } else {
                "Tap the amber FROM bottle, then pour into green"
            }
            showToast(msg, durationMs = 3000L)
            return
        }

        if (state.progress.hintsRemaining <= 0) {
            audio.playInvalid()
            haptics.invalid()
            showToast("No hints left — win or skip to refill", durationMs = 2800L)
            return
        }

        val snapshotBottles = state.bottles
        val snapshotLastMove = state.history.lastOrNull()
        _uiState.update { it.copy(isSolvingHint = true, selectedBottleIndex = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                PuzzleSolver.getHint(
                    bottles = snapshotBottles,
                    capacity = level.capacity,
                    initialBottles = state.initialBottles,
                    storedSolution = level.solution,
                    lastMove = snapshotLastMove
                )
            }
            val latest = _uiState.value
            if (latest.bottles != snapshotBottles || latest.currentLevel?.id != level.id || latest.showWinDialog) {
                _uiState.update { it.copy(isSolvingHint = false) }
                return@launch
            }
            when (result) {
                is HintResult.Move -> {
                    val stillValid = result.from in latest.bottles.indices &&
                        result.to in latest.bottles.indices &&
                        GameRules.canPour(latest.bottles[result.from], latest.bottles[result.to], level.capacity)
                    if (!stillValid) {
                        audio.playInvalid()
                        haptics.invalid()
                        _uiState.update { it.copy(isSolvingHint = false) }
                        showToast("No winning move found — try Undo or Tube+1")
                        return@launch
                    }
                    audio.playHint()
                    haptics.tick()
                    progressRepo.consumeHint()
                    hintClearJob?.cancel()
                    _uiState.update {
                        it.copy(isSolvingHint = false, hintMove = result.from to result.to)
                    }
                    showToast("Tap the amber FROM bottle, then pour into green", durationMs = 3400L)
                }
                HintResult.DeadEnd -> {
                    audio.playInvalid()
                    haptics.invalid()
                    _uiState.update { it.copy(isSolvingHint = false) }
                    showToast("No winning move found — try Undo or Tube+1", durationMs = 3000L)
                }
            }
        }
    }

    /**
     * Checks whether a valid hint already exists on screen or solves one off the main thread
     * before launching a rewarded ad so players never watch an ad for a dead-end board.
     */
    fun prepareHint(onReadyForAd: (Pair<Int, Int>) -> Unit) {
        val state = _uiState.value
        if (state.isGenerating || state.activePour != null || state.isSolvingHint || state.isCelebratingWin || state.showWinDialog) return
        val level = state.currentLevel ?: return

        // If a valid hint is already visible on this exact board, remind without showing another ad
        val existingHint = state.hintMove
        if (existingHint != null &&
            existingHint.first in state.bottles.indices &&
            existingHint.second in state.bottles.indices &&
            GameRules.canPour(state.bottles[existingHint.first], state.bottles[existingHint.second], level.capacity)
        ) {
            audio.playHint()
            haptics.tick()
            val msg = if (state.selectedBottleIndex == existingHint.first) {
                "Now tap the green TO bottle to pour"
            } else {
                "Tap the amber FROM bottle, then pour into green"
            }
            showToast(msg, durationMs = 3000L)
            return
        }

        val snapshotBottles = state.bottles
        val snapshotLastMove = state.history.lastOrNull()
        _uiState.update { it.copy(isSolvingHint = true, selectedBottleIndex = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                PuzzleSolver.getHint(
                    bottles = snapshotBottles,
                    capacity = level.capacity,
                    initialBottles = state.initialBottles,
                    storedSolution = level.solution,
                    lastMove = snapshotLastMove
                )
            }
            val latest = _uiState.value
            if (latest.bottles != snapshotBottles || latest.currentLevel?.id != level.id || latest.showWinDialog) {
                _uiState.update { it.copy(isSolvingHint = false) }
                return@launch
            }
            _uiState.update { it.copy(isSolvingHint = false) }
            when (result) {
                is HintResult.Move -> {
                    val stillValid = result.from in latest.bottles.indices &&
                        result.to in latest.bottles.indices &&
                        GameRules.canPour(latest.bottles[result.from], latest.bottles[result.to], level.capacity)
                    if (stillValid) {
                        onReadyForAd(result.from to result.to)
                    } else {
                        audio.playInvalid()
                        haptics.invalid()
                        showToast("No winning move found — try Undo or Tube+1")
                    }
                }
                HintResult.DeadEnd -> {
                    audio.playInvalid()
                    haptics.invalid()
                    showToast("No winning move found — try Undo or Tube+1", durationMs = 3000L)
                }
            }
        }
    }

    /**
     * Grants and displays the verified hint move strictly after Unity Ads confirms completion.
     */
    fun applyHintMove(from: Int, to: Int) {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        if (state.isGenerating || state.activePour != null || state.isCelebratingWin || state.showWinDialog) return
        val valid = from in state.bottles.indices &&
            to in state.bottles.indices &&
            GameRules.canPour(state.bottles[from], state.bottles[to], level.capacity)
        if (!valid) {
            onHint()
            return
        }
        audio.playHint()
        haptics.tick()
        if (state.progress.hintsRemaining > 0) {
            viewModelScope.launch { progressRepo.consumeHint() }
        }
        hintClearJob?.cancel()
        _uiState.update {
            it.copy(selectedBottleIndex = null, hintMove = from to to)
        }
        showToast("Tap the amber FROM bottle, then pour into green", durationMs = 3400L)
    }

    fun setAdLoading(loading: Boolean) {
        _uiState.update { it.copy(isAdLoading = loading) }
    }

    /**
     * Verifies a valid move exists before showing a rewarded ad for Auto-Fill so players
     * never watch an ad for a dead-end board.
     */
    fun prepareAutoFill(onReady: (Pair<Int, Int>) -> Unit) {
        val state = _uiState.value
        if (state.isGenerating || state.activePour != null || state.isSolvingHint || state.isCelebratingWin || state.showWinDialog) return
        val level = state.currentLevel ?: return
        val snapshotBottles = state.bottles
        _uiState.update { it.copy(isSolvingHint = true, selectedBottleIndex = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                PuzzleSolver.getHint(
                    bottles = snapshotBottles,
                    capacity = level.capacity,
                    initialBottles = state.initialBottles,
                    storedSolution = level.solution
                )
            }
            val latest = _uiState.value
            if (latest.bottles != snapshotBottles || latest.currentLevel?.id != level.id || latest.showWinDialog) {
                _uiState.update { it.copy(isSolvingHint = false) }
                return@launch
            }
            _uiState.update { it.copy(isSolvingHint = false) }
            when (result) {
                is HintResult.Move -> {
                    val src = latest.bottles.getOrNull(result.from)
                    val dst = latest.bottles.getOrNull(result.to)
                    if (src != null && dst != null && GameRules.canPour(src, dst, level.capacity)) {
                        onReady(result.from to result.to)
                    } else {
                        audio.playInvalid()
                        haptics.invalid()
                        showToast("No move found — try Undo or Tube+1")
                    }
                }
                HintResult.DeadEnd -> {
                    audio.playInvalid()
                    haptics.invalid()
                    showToast("No winning move found — try Undo or Tube+1")
                }
            }
        }
    }

    /**
     * Executes an Auto-Fill move only after a rewarded ad confirmed completion.
     * Falls back to re-solving if the board changed unexpectedly.
     */
    fun executeAutoFillMove(from: Int, to: Int) {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        if (state.isGenerating || state.activePour != null || state.isCelebratingWin || state.showWinDialog) return
        val src = state.bottles.getOrNull(from)
        val dst = state.bottles.getOrNull(to)
        val amount = if (src != null && dst != null) GameRules.pourAmount(src, dst, level.capacity) else 0
        if (src != null && amount > 0) {
            audio.playAutoFill()
            _uiState.update { it.copy(selectedBottleIndex = null, hintMove = null) }
            executePour(from, to, src.last(), amount, level.capacity)
        } else {
            onAutoFill()
        }
    }

    fun onAutoFill() {
        val state = _uiState.value
        if (state.isGenerating || state.activePour != null || state.isSolvingHint || state.isCelebratingWin || state.showWinDialog) return
        val level = state.currentLevel ?: return
        _uiState.update { it.copy(isSolvingHint = true, selectedBottleIndex = null, hintMove = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                PuzzleSolver.getHint(
                    bottles = state.bottles,
                    capacity = level.capacity,
                    initialBottles = state.initialBottles,
                    storedSolution = level.solution
                )
            }
            _uiState.update { it.copy(isSolvingHint = false) }
            when (result) {
                is HintResult.Move -> {
                    val latest = _uiState.value
                    val src = latest.bottles.getOrNull(result.from) ?: return@launch
                    val dst = latest.bottles.getOrNull(result.to) ?: return@launch
                    val amount = GameRules.pourAmount(src, dst, level.capacity)
                    if (amount > 0) {
                        audio.playAutoFill()
                        executePour(result.from, result.to, src.last(), amount, level.capacity)
                    } else {
                        showToast("No move found — try Undo or Tube+1")
                    }
                }
                HintResult.DeadEnd -> {
                    audio.playInvalid()
                    haptics.invalid()
                    showToast("No winning move found — try Undo or Tube+1")
                }
            }
        }
    }

    fun canAddExtraTube(): Boolean {
        val state = _uiState.value
        if (state.isGenerating || state.activePour != null || state.isCelebratingWin || state.showWinDialog) return false
        if (state.extraTubesUsed >= GameConstants.MAX_EXTRA_TUBES) {
            showToast("Max 2 extra tubes per level")
            return false
        }
        return true
    }

    fun onAddExtraTube() {
        if (!canAddExtraTube()) return
        audio.playAddTube()
        haptics.extraTube()
        _uiState.update {
            it.copy(
                bottles = it.bottles + listOf(emptyList()),
                extraTubesUsed = it.extraTubesUsed + 1,
                hintMove = null
            )
        }
        viewModelScope.launch { progressRepo.consumeFaucet() }
        scheduleActiveBoardSave()
    }

    fun canSkipLevel(): Boolean {
        val state = _uiState.value
        return !state.isGenerating && state.activePour == null && !state.isCelebratingWin && !state.showWinDialog
    }

    fun onSkipLevel() {
        if (!canSkipLevel()) return
        val state = _uiState.value
        val nextLevel = (state.currentLevel?.levelNumber ?: state.progress.currentLevel) + 1
        audio.playSkip()
        haptics.tick()
        viewModelScope.launch {
            progressRepo.consumeSkip(nextLevel)
            loadLevel(nextLevel, tryHydrate = false)
        }
    }

    fun onRefillBoosters() {
        audio.playHint()
        haptics.tick()
        viewModelScope.launch {
            progressRepo.refillBoosters()
            showToast("Boosters refilled!")
        }
    }

    fun onNextLevel() {
        val next = (uiState.value.currentLevel?.levelNumber ?: uiState.value.progress.currentLevel) + 1
        audio.playGameStart()
        haptics.tick()
        loadLevel(next, tryHydrate = false)
    }

    fun onReplayLevel() {
        onRestart()
    }

    fun setSettingsSheetOpen(open: Boolean) {
        audio.playToggle()
        _uiState.update { it.copy(showSettingsSheet = open) }
    }

    fun setThemePickerSheetOpen(open: Boolean) {
        audio.playToggle()
        _uiState.update {
            it.copy(
                showThemePickerSheet = open,
                showSettingsSheet = if (open) false else it.showSettingsSheet
            )
        }
    }

    fun setProfileSheetOpen(open: Boolean) {
        audio.playToggle()
        _uiState.update { it.copy(showProfileSheet = open) }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        audio.playToggle()
        haptics.tick()
        viewModelScope.launch { settingsRepo.updateSettings(transform) }
    }

    fun saveProfile(username: String, avatarId: String, serverUrl: String) {
        audio.playToggle()
        haptics.tick()
        viewModelScope.launch {
            settingsRepo.updateProfile(username, avatarId, serverUrl)
            _uiState.update { it.copy(showProfileSheet = false) }
            showToast("Profile updated")
        }
    }

    fun resetAllProgress() {
        winDialogJob?.cancel()
        audio.playRestart()
        haptics.invalid()
        viewModelScope.launch {
            progressRepo.resetAll()
            _uiState.update {
                it.copy(
                    showSettingsSheet = false,
                    isCelebratingWin = false,
                    showWinDialog = false,
                    currentLevel = null,
                    bottles = emptyList(),
                    initialBottles = emptyList(),
                    history = emptyList(),
                    moves = 0,
                    extraTubesUsed = 0
                )
            }
            if (_uiState.value.screen == AppScreen.GAME) {
                loadLevel(1, tryHydrate = false)
            }
            showToast("Progress reset to Level 1")
        }
    }

    fun onKeyShortcut(keyChar: Char?, isBackspaceOrEsc: String? = null) {
        val state = _uiState.value
        if (state.screen != AppScreen.GAME) return
        when {
            isBackspaceOrEsc == "BACKSPACE" -> onUndo()
            isBackspaceOrEsc == "ESC" -> _uiState.update { it.copy(selectedBottleIndex = null) }
            keyChar == 'z' || keyChar == 'Z' -> onUndo()
            keyChar == 'r' || keyChar == 'R' -> onRestart()
            keyChar == 'h' || keyChar == 'H' -> onHint()
            keyChar != null && keyChar in '1'..'9' -> onBottleTapped(keyChar - '1')
        }
    }

    fun dismissToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showMessage(message: String, durationMs: Long = 2600L) {
        showToast(message, durationMs)
    }

    private fun showToast(message: String, durationMs: Long = 2400L) {
        _uiState.update { it.copy(toastMessage = message) }
        toastClearJob?.cancel()
        toastClearJob = viewModelScope.launch {
            delay(durationMs)
            _uiState.update { s -> if (s.toastMessage == message) s.copy(toastMessage = null) else s }
        }
    }

    private fun scheduleActiveBoardSave() {
        saveBoardJob?.cancel()
        saveBoardJob = viewModelScope.launch {
            delay(550L)
            flushActiveBoardSave()
        }
    }

    fun flushActiveBoardSave() {
        val state = _uiState.value
        val level = state.currentLevel ?: return
        if (state.showWinDialog || state.bottles.isEmpty()) return
        val snapshot = ActiveBoardSnapshot(
            levelId = level.id,
            levelNumber = level.levelNumber,
            initialBottles = state.initialBottles,
            bottles = state.bottles,
            history = state.history,
            moves = state.moves,
            extraTubesUsed = state.extraTubesUsed,
            savedAt = ProgressRepository.isoNow()
        )
        viewModelScope.launch {
            progressRepo.saveActiveBoard(snapshot)
        }
    }

    override fun onCleared() {
        saveBoardJob?.cancel()
        pourCommitJob?.cancel()
        winDialogJob?.cancel()
        hintClearJob?.cancel()
        toastClearJob?.cancel()
        audio.release()
        super.onCleared()
    }
}
