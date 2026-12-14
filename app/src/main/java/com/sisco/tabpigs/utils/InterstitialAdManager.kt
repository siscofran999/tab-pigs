package com.sisco.tabpigs.utils

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.sisco.tabpigs.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class InterstitialAdManager(private val context: Context) {
    private var mInterstitialAd: InterstitialAd? = null
    private var cachedAppId: String? = null
    private var cachedAdUnitId: String? = null
    private var isSdkInitialized: Boolean = false
    private var isLoading: Boolean = false

    fun loadAd(appId: String, adUnitId: String) {
        cachedAppId = appId
        cachedAdUnitId = adUnitId

        if (mInterstitialAd != null || isLoading) return
        isLoading = true

        val backgroundScope = CoroutineScope(Dispatchers.IO)
        backgroundScope.launch {
            if (isSdkInitialized) {
                requestInterstitial(adUnitId)
            } else {
                MobileAds.initialize(
                    context,
                    InitializationConfig.Builder(appId).build()
                ) {
                    isSdkInitialized = true
                    requestInterstitial(adUnitId)
                }
            }
        }
    }

    private fun requestInterstitial(adUnitId: String) {
        InterstitialAd.load(
            AdRequest.Builder(adUnitId).build(),
            object : AdLoadCallback<InterstitialAd> {

                override fun onAdLoaded(ad: InterstitialAd) {
                    isLoading = false
                    mInterstitialAd = ad
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.e("TAG", "onAdFailedToLoad: $adError")
                    isLoading = false
                    mInterstitialAd = null
                }
            }
        )
    }

    private fun reloadAd() {
        val appId = cachedAppId ?: return
        val adUnitId = cachedAdUnitId ?: return
        loadAd(appId, adUnitId)
    }

    fun showAd(activity: Activity, onAdDismiss: () -> Unit) {
        val ad = mInterstitialAd
        if (ad != null) {
            ad.adEventCallback = object : InterstitialAdEventCallback {
                override fun onAdDismissedFullScreenContent() {
                    Log.d("AdMobHelper", "Ad was dismissed.")
                    mInterstitialAd = null
                    reloadAd()
                    onAdDismiss()
                }

                override fun onAdFailedToShowFullScreenContent(error: FullScreenContentError) {
                    Log.e("AdMobHelper", "Ad failed to show: $error")
                    mInterstitialAd = null
                    reloadAd()
                    onAdDismiss()
                }

                override fun onAdShowedFullScreenContent() {}
                override fun onAdImpression() {}
                override fun onAdClicked() {}
            }
            ad.show(activity)
        } else {
            reloadAd()
            onAdDismiss()
        }
    }

    companion object {
        private const val NEXT_LEVEL_AD_INTERVAL = 2
        private var completedLevelCount = 0

        /**
         * Mengembalikan true setiap 2 kali pemain berhasil naik level (Next Level).
         */
        fun shouldShowAdOnNextLevel(): Boolean {
            completedLevelCount += 1
            return completedLevelCount % NEXT_LEVEL_AD_INTERVAL == 0
        }
    }
}

@Composable
fun rememberInterstitialAd(): InterstitialAdManager {
    val context = LocalContext.current
    val adManager = remember { InterstitialAdManager(context) }

    val appId = stringResource(id = R.string.ads_app_id)
    val adsUnitId = stringResource(id = R.string.ads_unit_id)

    LaunchedEffect(Unit) {
        adManager.loadAd(appId, adsUnitId)
    }
    return adManager
}
