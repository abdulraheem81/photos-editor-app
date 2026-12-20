@file:Suppress("DEPRECATION") // Classic Unity Ads API: deprecated in 4.19, supported until 5.0.

package com.example.photoeditor3dlut.ads

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions

/** Unity Ads configuration (from the Unity / LevelPlay dashboard). */
object AdConfig {
    const val GAME_ID = "800545271"
    const val REWARDED = "BP_Rewarded_Android"
    const val INTERSTITIAL = "BP_Interstitial_Android"
    const val BANNER = "BP_Banner_Android"

    /** Minimum time between two interstitials (shown after exports). */
    const val INTERSTITIAL_COOLDOWN_MS = 3 * 60_000L

    /** A rewarded video unlocks the 100 subject ("Pro") looks for this long. */
    const val PRO_UNLOCK_MS = 24 * 60 * 60_000L

    /** Set to false to make every look free (rewarded ads then go unused). */
    const val LOCK_PRO_LOOKS = true
}

/**
 * Initializes Unity Ads, preloads interstitial + rewarded ads and keeps the
 * "Pro looks" unlock state. Debug builds automatically use test ads.
 */
class AdsManager(private val app: Application) {

    private val prefs = app.getSharedPreferences("lut_studio_ads", Context.MODE_PRIVATE)
    private val testMode = (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    var initialized by mutableStateOf(false)
        private set
    var rewardedReady by mutableStateOf(false)
        private set
    private var interstitialReady = false
    private var lastInterstitialAt = 0L

    /** Epoch millis until which Pro looks are unlocked (observable from Compose). */
    var proUnlockedUntil by mutableLongStateOf(prefs.getLong(KEY_PRO_UNTIL, 0L))
        private set

    val isProUnlocked: Boolean
        get() = !AdConfig.LOCK_PRO_LOOKS || System.currentTimeMillis() < proUnlockedUntil

    fun initialize() {
        if (UnityAds.isInitialized) {
            initialized = true
            preload()
            return
        }
        UnityAds.initialize(app, AdConfig.GAME_ID, testMode, object : IUnityAdsInitializationListener {
            override fun onInitializationComplete() {
                initialized = true
                preload()
            }

            override fun onInitializationFailed(error: UnityAds.UnityAdsInitializationError?, message: String?) {
                Log.w(TAG, "Unity Ads init failed: $error $message")
            }
        })
    }

    private fun preload() {
        loadInterstitial()
        loadRewarded()
    }

    private fun loadInterstitial() {
        UnityAds.load(AdConfig.INTERSTITIAL, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String?) {
                interstitialReady = true
            }

            override fun onUnityAdsFailedToLoad(placementId: String?, error: UnityAds.UnityAdsLoadError?, message: String?) {
                interstitialReady = false
                Log.w(TAG, "Interstitial load failed: $error $message")
            }
        })
    }

    private fun loadRewarded() {
        UnityAds.load(AdConfig.REWARDED, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String?) {
                rewardedReady = true
            }

            override fun onUnityAdsFailedToLoad(placementId: String?, error: UnityAds.UnityAdsLoadError?, message: String?) {
                rewardedReady = false
                Log.w(TAG, "Rewarded load failed: $error $message")
            }
        })
    }

    /** Shows an interstitial if one is loaded and the cooldown has passed (call after exports). */
    fun maybeShowInterstitial(activity: Activity) {
        val now = System.currentTimeMillis()
        if (!initialized || !interstitialReady || now - lastInterstitialAt < AdConfig.INTERSTITIAL_COOLDOWN_MS) return
        interstitialReady = false
        lastInterstitialAt = now
        UnityAds.show(activity, AdConfig.INTERSTITIAL, UnityAdsShowOptions(), object : IUnityAdsShowListener {
            override fun onUnityAdsShowFailure(placementId: String?, error: UnityAds.UnityAdsShowError?, message: String?) {
                loadInterstitial()
            }

            override fun onUnityAdsShowStart(placementId: String?) = Unit
            override fun onUnityAdsShowClick(placementId: String?) = Unit
            override fun onUnityAdsShowComplete(placementId: String?, state: UnityAds.UnityAdsShowCompletionState?) {
                loadInterstitial()
            }
        })
    }

    /**
     * Shows a rewarded video. [onResult] gets true when Pro looks were unlocked.
     * If no ad can be shown (offline, no fill), Pro looks are unlocked anyway so users are never stuck.
     */
    fun showRewarded(activity: Activity, onResult: (unlocked: Boolean, watchedAd: Boolean) -> Unit) {
        if (!initialized || !rewardedReady) {
            grantPro()
            onResult(true, false)
            if (initialized) loadRewarded()
            return
        }
        rewardedReady = false
        UnityAds.show(activity, AdConfig.REWARDED, UnityAdsShowOptions(), object : IUnityAdsShowListener {
            override fun onUnityAdsShowFailure(placementId: String?, error: UnityAds.UnityAdsShowError?, message: String?) {
                Log.w(TAG, "Rewarded show failed: $error $message")
                grantPro()
                onResult(true, false)
                loadRewarded()
            }

            override fun onUnityAdsShowStart(placementId: String?) = Unit
            override fun onUnityAdsShowClick(placementId: String?) = Unit
            override fun onUnityAdsShowComplete(placementId: String?, state: UnityAds.UnityAdsShowCompletionState?) {
                val completed = state == UnityAds.UnityAdsShowCompletionState.COMPLETED
                if (completed) grantPro()
                onResult(completed, true)
                loadRewarded()
            }
        })
    }

    private fun grantPro() {
        val until = System.currentTimeMillis() + AdConfig.PRO_UNLOCK_MS
        proUnlockedUntil = until
        prefs.edit().putLong(KEY_PRO_UNTIL, until).apply()
    }

    private companion object {
        const val TAG = "LutStudioAds"
        const val KEY_PRO_UNTIL = "pro_unlocked_until"
    }
}

/** Walks the context chain to the hosting Activity. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
