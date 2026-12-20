package com.example.photoeditor3dlut.ads

import android.app.Activity
import android.content.Context
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

object UnityAdsManager {
    const val GAME_ID = "800545271"
    const val BANNER_ID = "BP_Banner_Android"
    const val INTERSTITIAL_ID = "BP_Interstitial_Android"
    const val REWARDED_ID = "BP_Rewarded_Android"

    fun init(context: Context, testMode: Boolean = false) {
        if (UnityAds.isInitialized) return
        UnityAds.initialize(
            context.applicationContext,
            GAME_ID,
            testMode,
            object : IUnityAdsInitializationListener {
                override fun onInitializationComplete() {}
                override fun onInitializationFailed(error: UnityAds.UnityAdsInitializationError?, message: String?) {}
            }
        )
    }

    fun createBanner(activity: Activity): BannerView {
        return BannerView(activity, BANNER_ID, UnityBannerSize(320, 50)).apply {
            load()
        }
    }

    fun showInterstitial(activity: Activity) {
        UnityAds.load(INTERSTITIAL_ID, object : IUnityAdsLoadListener {
            override fun onUnityAdsAdLoaded(placementId: String) {
                UnityAds.show(activity, placementId, UnityAdsShowOptions(), object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(placementId: String, error: UnityAds.UnityAdsShowError, message: String) {}
                    override fun onUnityAdsShowStart(placementId: String) {}
                    override fun onUnityAdsShowClick(placementId: String) {}
                    override fun onUnityAdsShowComplete(placementId: String, state: UnityAds.UnityAdsShowCompletionState) {}
                })
            }
            override fun onUnityAdsFailedToLoad(placementId: String, error: UnityAds.UnityAdsLoadError, message: String) {}
        })
    }
}
