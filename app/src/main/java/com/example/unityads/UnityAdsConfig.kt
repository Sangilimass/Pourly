package com.example.unityads

import com.example.BuildConfig
import com.unity3d.ads.UnityAds

/**
 * Centralized Unity Ads configuration backed by Gradle BuildConfig fields.
 * Defaults to Unity's official Android test Game ID ("14851"), its matching
 * "rewardedVideo" placement, and testMode = true during development.
 */
object UnityAdsConfig {
    const val OFFICIAL_TEST_GAME_ID = "14851"
    const val DEFAULT_TEST_PLACEMENT_ID = "rewardedVideo"

    val gameId: String
        get() = BuildConfig.UNITY_GAME_ID

    val rewardedPlacementId: String
        get() = BuildConfig.UNITY_REWARDED_PLACEMENT_ID

    val testMode: Boolean
        get() = BuildConfig.UNITY_TEST_MODE

    val isUsingTestConfig: Boolean
        get() = testMode || gameId == OFFICIAL_TEST_GAME_ID
}

/**
 * Game actions gated by Unity rewarded video ads.
 * All default to [UnityAdsConfig.rewardedPlacementId] and can later be split into
 * separate Unity dashboard placements without changing gameplay callers.
 */
enum class RewardedAction(val placementId: String) {
    HINT(UnityAdsConfig.rewardedPlacementId),
    AUTO_FILL(UnityAdsConfig.rewardedPlacementId),
    ADD_TUBE(UnityAdsConfig.rewardedPlacementId),
    SKIP(UnityAdsConfig.rewardedPlacementId)
}

/**
 * Observable lifecycle state of the Unity rewarded ad placement.
 */
sealed interface UnityAdState {
    data object Idle : UnityAdState
    data object Initializing : UnityAdState
    data object Loading : UnityAdState
    data object Ready : UnityAdState
    data object Showing : UnityAdState
    data class Failed(val error: String, val message: String) : UnityAdState
    data object Unsupported : UnityAdState
}

/**
 * Final outcome reported after attempting to show a Unity rewarded video ad.
 */
sealed interface UnityRewardResult {
    data object Completed : UnityRewardResult
    data object SkippedOrIncomplete : UnityRewardResult
    data class FailedToShow(val error: String, val message: String) : UnityRewardResult
    data object AdNotReady : UnityRewardResult
    data object SdkUnavailable : UnityRewardResult
}

/**
 * Pure reward-confirmation helper so reward gating can be unit-tested on the JVM.
 * Rewards are strictly granted ONLY when Unity Ads reports [UnityAds.UnityAdsShowCompletionState.COMPLETED].
 */
internal object UnityRewardGuard {
    fun resolveShowCompletion(
        completionState: UnityAds.UnityAdsShowCompletionState
    ): UnityRewardResult = when (completionState) {
        UnityAds.UnityAdsShowCompletionState.COMPLETED -> UnityRewardResult.Completed
        UnityAds.UnityAdsShowCompletionState.SKIPPED -> UnityRewardResult.SkippedOrIncomplete
    }

    fun resolveShowFailure(errorName: String, message: String): UnityRewardResult =
        UnityRewardResult.FailedToShow(error = errorName, message = message)
}
