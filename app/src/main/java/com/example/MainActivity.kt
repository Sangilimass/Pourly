package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.unityads.RewardedAction
import com.example.unityads.UnityAdsManager
import com.example.unityads.UnityRewardResult
import com.example.ui.AppScreen
import com.example.ui.PourlyViewModel
import com.example.ui.components.PourlyBackdrop
import com.example.ui.game.CelebrationEmitter
import com.example.ui.game.CelebrationParticlesOverlay
import com.example.ui.game.GameScreen
import com.example.ui.game.SaveProgressDialog
import com.example.ui.game.WinDialog
import com.example.ui.home.HomeScreen
import com.example.ui.profile.ProfileSheet
import com.example.ui.settings.SettingsSheet
import com.example.ui.settings.ThemePickerSheet
import com.example.ui.splash.SplashScreen
import com.example.ui.theme.PourlyTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PourlyViewModel by viewModels()
    private val unityAdsManager: UnityAdsManager by lazy { UnityAdsManager.getInstance() }
    private var isRewardedAdInFlight: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        unityAdsManager.initialize(this)
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            var showSplash by rememberSaveable { mutableStateOf(true) }

            PourlyTheme(themeMode = state.settings.themeMode) {
                PourlyBackdrop(
                    backdropStyle = state.settings.backdropStyle,
                    modifier = Modifier
                        .fillMaxSize()
                        .onPreviewKeyEvent { event ->
                            if (!showSplash && event.type == KeyEventType.KeyDown) {
                                when (event.key) {
                                    Key.Backspace -> {
                                        viewModel.onKeyShortcut(null, "BACKSPACE")
                                        true
                                    }
                                    Key.Escape -> {
                                        viewModel.onKeyShortcut(null, "ESC")
                                        true
                                    }
                                    else -> {
                                        val ch = event.utf16CodePoint.toChar()
                                        if (ch in listOf('z', 'Z', 'r', 'R', 'h', 'H') || ch in '1'..'9') {
                                            viewModel.onKeyShortcut(ch, null)
                                            true
                                        } else false
                                    }
                                }
                            } else false
                        }
                ) {
                    Crossfade(
                        targetState = showSplash,
                        animationSpec = tween(durationMillis = if (viewModel.isMotionReduced) 180 else 340),
                        label = "splash_crossfade"
                    ) { isSplashing ->
                        if (isSplashing) {
                            SplashScreen(
                                tubeSkin = state.settings.tubeSkin,
                                liquidPalette = state.settings.liquidPalette,
                                colorblindMode = state.settings.colorblindMode,
                                reduceMotion = viewModel.isMotionReduced,
                                onFinished = { showSplash = false }
                            )
                        } else {
                            when (state.screen) {
                                AppScreen.HOME -> {
                                    HomeScreen(
                                        settings = state.settings,
                                        profile = state.profile,
                                        progress = state.progress,
                                        reduceMotion = viewModel.isMotionReduced,
                                        onPlay = viewModel::onPlayClicked,
                                        onOpenProfile = { viewModel.setProfileSheetOpen(true) },
                                        onOpenSettings = { viewModel.setSettingsSheetOpen(true) }
                                    )
                                }
                                AppScreen.GAME -> {
                                    BackHandler {
                                        viewModel.onRequestHome()
                                    }
                                    GameScreen(
                                        state = state,
                                        reduceMotion = viewModel.isMotionReduced,
                                        onHome = viewModel::onRequestHome,
                                        onOpenSettings = { viewModel.setSettingsSheetOpen(true) },
                                        onOpenThemes = { viewModel.setThemePickerSheetOpen(true) },
                                        onBottleTap = viewModel::onBottleTapped,
                                        onUndo = viewModel::onUndo,
                                        onRestart = viewModel::onRestart,
                                        onHint = {
                                            if (!isRewardedAdInFlight) {
                                                viewModel.prepareHint { move ->
                                                    showUnityRewardedForAction(
                                                        action = RewardedAction.HINT,
                                                        rewardLabel = getString(R.string.reward_label_hint)
                                                    ) {
                                                        viewModel.applyHintMove(move.first, move.second)
                                                    }
                                                }
                                            }
                                        },
                                        onAutoFill = {
                                            if (!isRewardedAdInFlight) {
                                                viewModel.prepareAutoFill { move ->
                                                    showUnityRewardedForAction(
                                                        action = RewardedAction.AUTO_FILL,
                                                        rewardLabel = getString(R.string.reward_label_auto_fill)
                                                    ) {
                                                        viewModel.executeAutoFillMove(move.first, move.second)
                                                    }
                                                }
                                            }
                                        },
                                        onAddTube = {
                                            if (!isRewardedAdInFlight && viewModel.canAddExtraTube()) {
                                                showUnityRewardedForAction(
                                                    action = RewardedAction.ADD_TUBE,
                                                    rewardLabel = getString(R.string.reward_label_add_tube)
                                                ) {
                                                    viewModel.onAddExtraTube()
                                                }
                                            }
                                        },
                                        onSkip = {
                                            if (!isRewardedAdInFlight && viewModel.canSkipLevel()) {
                                                showUnityRewardedForAction(
                                                    action = RewardedAction.SKIP,
                                                    rewardLabel = getString(R.string.reward_label_skip)
                                                ) {
                                                    viewModel.onSkipLevel()
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (!showSplash && state.isCelebratingWin && !state.showWinDialog && state.currentLevel != null) {
                        val stageScene = remember(
                            state.winCelebrationToken,
                            state.currentLevel!!.isMilestone,
                            state.settings.liquidPalette
                        ) {
                            CelebrationEmitter.createStageBurst(
                                seed = state.winCelebrationToken,
                                isMilestone = state.currentLevel!!.isMilestone,
                                liquidPalette = state.settings.liquidPalette
                            )
                        }
                        CelebrationParticlesOverlay(
                            scene = stageScene,
                            playKey = state.winCelebrationToken,
                            loopAmbient = false,
                            showCenterGlow = true,
                            reduceMotion = viewModel.isMotionReduced,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (!showSplash && state.showWinDialog && state.currentLevel != null) {
                        WinDialog(
                            levelNumber = state.currentLevel!!.levelNumber,
                            stars = state.lastWinStars,
                            isMilestone = state.currentLevel!!.isMilestone,
                            hideStars = state.settings.relaxMode,
                            reduceMotion = viewModel.isMotionReduced,
                            liquidPalette = state.settings.liquidPalette,
                            onNextLevel = viewModel::onNextLevel,
                            onHome = viewModel::onRequestHome,
                            onReplay = viewModel::onReplayLevel
                        )
                    }

                    if (!showSplash && state.showSaveProgressDialog) {
                        SaveProgressDialog(
                            onLogin = viewModel::openAccountFromSavePrompt,
                            onCreateAccount = viewModel::openAccountFromSavePrompt,
                            onContinueGuest = viewModel::navigateHome,
                            onDismiss = viewModel::dismissSaveProgressDialog
                        )
                    }

                    if (!showSplash && state.showSettingsSheet) {
                        SettingsSheet(
                            settings = state.settings,
                            onUpdate = viewModel::updateSettings,
                            onOpenThemePicker = { viewModel.setThemePickerSheetOpen(true) },
                            onResetProgress = viewModel::resetAllProgress,
                            onDismiss = { viewModel.setSettingsSheetOpen(false) }
                        )
                    }

                    if (!showSplash && state.showThemePickerSheet) {
                        ThemePickerSheet(
                            settings = state.settings,
                            onUpdate = viewModel::updateSettings,
                            onDismiss = { viewModel.setThemePickerSheetOpen(false) }
                        )
                    }

                    if (!showSplash && state.showProfileSheet) {
                        ProfileSheet(
                            profile = state.profile,
                            progress = state.progress,
                            onSave = viewModel::saveProfile,
                            onDismiss = { viewModel.setProfileSheetOpen(false) }
                        )
                    }
                }
            }
        }
    }

    private fun showUnityRewardedForAction(
        action: RewardedAction,
        rewardLabel: String,
        onRewardEarned: () -> Unit
    ) {
        if (isRewardedAdInFlight) return
        isRewardedAdInFlight = true
        unityAdsManager.showRewardedAd(
            activity = this,
            action = action,
            onLoadingChanged = { loading ->
                runOnUiThread {
                    viewModel.setAdLoading(loading)
                }
            },
            onFinished = { result ->
                runOnUiThread {
                    isRewardedAdInFlight = false
                    viewModel.setAdLoading(false)
                    when (result) {
                        UnityRewardResult.Completed -> onRewardEarned()
                        UnityRewardResult.SkippedOrIncomplete -> {
                            viewModel.showMessage(getString(R.string.ad_dismissed_no_reward, rewardLabel))
                        }
                        UnityRewardResult.AdNotReady -> {
                            viewModel.showMessage(getString(R.string.ad_loading_message))
                        }
                        UnityRewardResult.SdkUnavailable -> {
                            viewModel.showMessage(getString(R.string.ad_unavailable_message))
                        }
                        is UnityRewardResult.FailedToShow -> {
                            viewModel.showMessage(getString(R.string.ad_failed_to_show))
                        }
                    }
                }
            }
        )
    }

    override fun onStop() {
        viewModel.flushActiveBoardSave()
        super.onStop()
    }
}
