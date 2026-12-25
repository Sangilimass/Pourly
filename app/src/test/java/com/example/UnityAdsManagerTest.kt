package com.example

import com.example.unityads.RewardedAction
import com.example.unityads.UnityAdsConfig
import com.example.unityads.UnityRewardGuard
import com.example.unityads.UnityRewardResult
import com.unity3d.ads.UnityAds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnityAdsManagerTest {

    @Test
    fun configuredUnityAdsUsesExpectedGameIdPlacementAndTestMode() {
        assertEquals("5764788", UnityAdsConfig.gameId)
        assertEquals("Rewarded_Android", UnityAdsConfig.rewardedPlacementId)
        assertTrue(UnityAdsConfig.testMode)
        assertTrue(UnityAdsConfig.isUsingTestConfig)
    }

    @Test
    fun allFourRewardedButtonsMapToConfiguredPlacement() {
        val actions = listOf(
            RewardedAction.HINT,
            RewardedAction.AUTO_FILL,
            RewardedAction.ADD_TUBE,
            RewardedAction.SKIP
        )
        assertEquals(4, actions.size)
        actions.forEach { action ->
            assertEquals(UnityAdsConfig.rewardedPlacementId, action.placementId)
            assertTrue(action.placementId.isNotBlank())
        }
    }

    @Test
    fun rewardGuardGrantsRewardStrictlyOnCompletedState() {
        assertEquals(
            UnityRewardResult.Completed,
            UnityRewardGuard.resolveShowCompletion(UnityAds.UnityAdsShowCompletionState.COMPLETED)
        )
        assertEquals(
            UnityRewardResult.SkippedOrIncomplete,
            UnityRewardGuard.resolveShowCompletion(UnityAds.UnityAdsShowCompletionState.SKIPPED)
        )
        assertEquals(
            UnityRewardResult.FailedToShow("NO_CONNECTION", "Offline"),
            UnityRewardGuard.resolveShowFailure("NO_CONNECTION", "Offline")
        )
    }
}
