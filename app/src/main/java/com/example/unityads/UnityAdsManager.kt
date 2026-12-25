package com.example.unityads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsLoadOptions
import com.unity3d.ads.UnityAdsShowOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Centralized Unity Ads manager for Pourly.
 *
 * Responsibilities:
 * - Initializes Unity Ads SDK once using configurable BuildConfig values (test mode by default).
 * - Preloads rewarded placements off the critical UI path with bounded exponential retry backoff.
 * - Coordinates short non-blocking wait-for-load when a player taps a rewarded button early.
 * - Grants rewards strictly when Unity Ads reports UnityAdsShowCompletionState.COMPLETED.
 */
class UnityAdsManager private constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initStarted = AtomicBoolean(false)
    private val isShowingAd = AtomicBoolean(false)

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _adState = MutableStateFlow<UnityAdState>(UnityAdState.Idle)
    val adState: StateFlow<UnityAdState> = _adState.asStateFlow()

    private val loadedPlacements = ConcurrentHashMap.newKeySet<String>()
    private val loadingPlacements = ConcurrentHashMap.newKeySet<String>()
    private val retryCounts = ConcurrentHashMap<String, Int>()
    private val retryJobs = ConcurrentHashMap<String, Job>()

    private var appContext: Context? = null

    /**
     * Call once from MainActivity.onCreate(). Safe to invoke repeatedly.
     */
    fun initialize(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx

        if (!UnityAds.isSupported) {
            Log.w(TAG, "Unity Ads is not supported on this device.")
            _adState.value = UnityAdState.Unsupported
            return
        }

        if (UnityAds.isInitialized) {
            _isInitialized.value = true
            loadRewardedAd(UnityAdsConfig.rewardedPlacementId)
            return
        }

        if (!initStarted.compareAndSet(false, true)) return

        _adState.value = UnityAdState.Initializing
        Log.d(
            TAG,
            "Initializing Unity Ads (testMode=${UnityAdsConfig.testMode}, testConfig=${UnityAdsConfig.isUsingTestConfig})."
        )

        runCatching {
            UnityAds.initialize(
                ctx,
                UnityAdsConfig.gameId,
                UnityAdsConfig.testMode,
                object : IUnityAdsInitializationListener {
                    override fun onInitializationComplete() {
                        _isInitialized.value = true
                        Log.d(TAG, "Unity Ads initialization complete.")
                        loadRewardedAd(UnityAdsConfig.rewardedPlacementId)
                    }

                    override fun onInitializationFailed(
                        error: UnityAds.UnityAdsInitializationError,
                        message: String
                    ) {
                        initStarted.set(false)
                        _isInitialized.value = false
                        _adState.value = UnityAdState.Failed(error.name, message)
                        Log.w(TAG, "Unity Ads initialization failed ($error): $message")
                    }
                }
            )
        }.onFailure { throwable ->
            initStarted.set(false)
            _isInitialized.value = false
            _adState.value = UnityAdState.Failed("INIT_EXCEPTION", throwable.message ?: "Unknown error")
            Log.e(TAG, "Unity Ads initialize threw: ${throwable.message}", throwable)
        }
    }

    /**
     * Returns true when the given [placementId] has a loaded rewarded ad ready to display.
     */
    fun isRewardedAdReady(placementId: String = UnityAdsConfig.rewardedPlacementId): Boolean =
        _isInitialized.value && loadedPlacements.contains(placementId)

    /**
     * Loads a Unity rewarded ad for [placementId]. Concurrent calls for the same placement are deduplicated.
     */
    fun loadRewardedAd(placementId: String = UnityAdsConfig.rewardedPlacementId) {
        if (!UnityAds.isSupported) {
            _adState.value = UnityAdState.Unsupported
            return
        }
        if (!_isInitialized.value) {
            appContext?.let { initialize(it) }
            return
        }
        if (loadedPlacements.contains(placementId)) {
            if (placementId == UnityAdsConfig.rewardedPlacementId) {
                _adState.value = UnityAdState.Ready
            }
            return
        }
        if (!loadingPlacements.add(placementId)) {
            return
        }

        retryJobs.remove(placementId)?.cancel()
        if (placementId == UnityAdsConfig.rewardedPlacementId) {
            _adState.value = UnityAdState.Loading
        }

        runCatching {
            UnityAds.load(
                placementId,
                UnityAdsLoadOptions(),
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(loadedId: String) {
                        loadingPlacements.remove(loadedId)
                        retryCounts.remove(loadedId)
                        loadedPlacements.add(loadedId)
                        if (loadedId == UnityAdsConfig.rewardedPlacementId) {
                            _adState.value = UnityAdState.Ready
                        }
                        Log.d(TAG, "Unity rewarded ad loaded: $loadedId")
                    }

                    override fun onUnityAdsFailedToLoad(
                        failedId: String,
                        error: UnityAds.UnityAdsLoadError,
                        message: String
                    ) {
                        loadingPlacements.remove(failedId)
                        loadedPlacements.remove(failedId)
                        if (failedId == UnityAdsConfig.rewardedPlacementId) {
                            _adState.value = UnityAdState.Failed(error.name, message)
                        }
                        Log.w(TAG, "Unity rewarded ad failed to load ($failedId, $error): $message")
                        scheduleRetry(failedId)
                    }
                }
            )
        }.onFailure { throwable ->
            loadingPlacements.remove(placementId)
            loadedPlacements.remove(placementId)
            if (placementId == UnityAdsConfig.rewardedPlacementId) {
                _adState.value = UnityAdState.Failed("LOAD_EXCEPTION", throwable.message ?: "Unknown error")
            }
            Log.e(TAG, "UnityAds.load threw: ${throwable.message}", throwable)
            scheduleRetry(placementId)
        }
    }

    /**
     * Shows a rewarded ad for [action]. If the ad is still initializing or loading,
     * briefly waits up to [waitTimeoutMs] while invoking [onLoadingChanged] so the UI can
     * display a clean loading indicator before falling back gracefully.
     */
    fun showRewardedAd(
        activity: Activity,
        action: RewardedAction,
        waitTimeoutMs: Long = DEFAULT_WAIT_TIMEOUT_MS,
        onLoadingChanged: (isLoading: Boolean) -> Unit,
        onFinished: (UnityRewardResult) -> Unit
    ) {
        if (!UnityAds.isSupported) {
            onFinished(UnityRewardResult.SdkUnavailable)
            return
        }
        if (isShowingAd.get()) {
            return
        }

        val placementId = action.placementId
        if (isRewardedAdReady(placementId)) {
            presentLoadedAd(activity, placementId, onFinished)
            return
        }

        // Kick off initialization/load if not already running and wait briefly with a loading indicator
        if (!_isInitialized.value) {
            initialize(activity.applicationContext)
        } else {
            loadRewardedAd(placementId)
        }

        onLoadingChanged(true)
        scope.launch {
            val outcomeState = withTimeoutOrNull(waitTimeoutMs) {
                _adState.first { st ->
                    (st is UnityAdState.Ready && loadedPlacements.contains(placementId)) ||
                        st is UnityAdState.Failed ||
                        st is UnityAdState.Unsupported
                }
            }
            onLoadingChanged(false)

            if (outcomeState is UnityAdState.Ready && isRewardedAdReady(placementId)) {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    presentLoadedAd(activity, placementId, onFinished)
                } else {
                    onFinished(UnityRewardResult.FailedToShow("ACTIVITY_CLOSED", "Activity is no longer active"))
                }
            } else if (outcomeState is UnityAdState.Unsupported) {
                onFinished(UnityRewardResult.SdkUnavailable)
            } else {
                // Ensure a fresh retry is queued for the next attempt
                loadRewardedAd(placementId)
                onFinished(UnityRewardResult.AdNotReady)
            }
        }
    }

    private fun presentLoadedAd(
        activity: Activity,
        placementId: String,
        onFinished: (UnityRewardResult) -> Unit
    ) {
        if (!isShowingAd.compareAndSet(false, true)) return
        loadedPlacements.remove(placementId)

        val finishedDelivered = AtomicBoolean(false)
        fun finishOnce(result: UnityRewardResult) {
            if (finishedDelivered.compareAndSet(false, true)) {
                isShowingAd.set(false)
                if (placementId == UnityAdsConfig.rewardedPlacementId) {
                    _adState.value = UnityAdState.Idle
                }
                onFinished(result)
                loadRewardedAd(placementId)
            }
        }

        activity.runOnUiThread {
            if (activity.isFinishing || activity.isDestroyed) {
                finishOnce(UnityRewardResult.FailedToShow("ACTIVITY_CLOSED", "Activity is no longer active"))
                return@runOnUiThread
            }

            if (placementId == UnityAdsConfig.rewardedPlacementId) {
                _adState.value = UnityAdState.Showing
            }

            runCatching {
                UnityAds.show(
                    activity,
                    placementId,
                    UnityAdsShowOptions(),
                    object : IUnityAdsShowListener {
                        override fun onUnityAdsShowStart(startedId: String) {
                            Log.d(TAG, "Unity rewarded ad started: $startedId")
                        }

                        override fun onUnityAdsShowClick(clickedId: String) {
                            Log.d(TAG, "Unity rewarded ad clicked: $clickedId")
                        }

                        override fun onUnityAdsShowComplete(
                            completedId: String,
                            state: UnityAds.UnityAdsShowCompletionState
                        ) {
                            Log.d(TAG, "Unity rewarded ad completed ($completedId): state=$state")
                            finishOnce(UnityRewardGuard.resolveShowCompletion(state))
                        }

                        override fun onUnityAdsShowFailure(
                            failedId: String,
                            error: UnityAds.UnityAdsShowError,
                            message: String
                        ) {
                            Log.w(TAG, "Unity rewarded ad failed to show ($failedId, $error): $message")
                            finishOnce(UnityRewardGuard.resolveShowFailure(error.name, message))
                        }
                    }
                )
            }.onFailure { throwable ->
                Log.e(TAG, "UnityAds.show threw: ${throwable.message}", throwable)
                finishOnce(UnityRewardGuard.resolveShowFailure("SHOW_EXCEPTION", throwable.message ?: "Unknown error"))
            }
        }
    }

    private fun scheduleRetry(placementId: String) {
        val attempt = (retryCounts[placementId] ?: 0) + 1
        if (attempt > MAX_RETRY_ATTEMPTS) {
            Log.d(TAG, "Reached max retry attempts ($MAX_RETRY_ATTEMPTS) for $placementId.")
            return
        }
        retryCounts[placementId] = attempt
        val backoffMs = INITIAL_RETRY_DELAY_MS * (1L shl (attempt - 1))

        retryJobs[placementId]?.cancel()
        retryJobs[placementId] = scope.launch {
            delay(backoffMs)
            loadRewardedAd(placementId)
        }
    }

    companion object {
        private const val TAG = "UnityAdsManager"
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val INITIAL_RETRY_DELAY_MS = 5_000L
        private const val DEFAULT_WAIT_TIMEOUT_MS = 6_000L

        @Volatile
        private var instance: UnityAdsManager? = null

        fun getInstance(): UnityAdsManager =
            instance ?: synchronized(this) {
                instance ?: UnityAdsManager().also { instance = it }
            }
    }
}
