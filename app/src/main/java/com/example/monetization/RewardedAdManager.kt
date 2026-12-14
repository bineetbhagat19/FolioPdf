package com.example.monetization

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RewardedAdStatus {
  IDLE,
  LOADING,
  READY,
  FAILED
}

data class RewardedAdUiState(
  val status: RewardedAdStatus = RewardedAdStatus.IDLE,
  val errorMessage: String? = null
)

/**
 * Manages Google AdMob Rewarded Ads using Google's official Test Rewarded Ad Unit ID.
 * Preloads ads automatically and cleans up once the user owns the Remove Ads IAP.
 */
class RewardedAdManager(private val appContext: Context) {

  companion object {
    private const val TAG = "RewardedAdManager"
    const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
  }

  private val _uiState = MutableStateFlow(RewardedAdUiState())
  val uiState: StateFlow<RewardedAdUiState> = _uiState.asStateFlow()

  private var rewardedAd: RewardedAd? = null
  private var isInitialized = false
  private var adFreeDisabled = false

  fun initialize(isAdFree: Boolean) {
    adFreeDisabled = isAdFree
    if (isAdFree) {
      rewardedAd = null
      _uiState.value = RewardedAdUiState(RewardedAdStatus.IDLE)
      return
    }
    if (!isInitialized) {
      isInitialized = true
      runCatching {
        MobileAds.initialize(appContext) {
          loadRewardedAd()
        }
      }.onFailure { t ->
        Log.w(TAG, "MobileAds.initialize skipped: ${t.message}")
      }
    } else if (rewardedAd == null && _uiState.value.status != RewardedAdStatus.LOADING) {
      loadRewardedAd()
    }
  }

  fun setAdFree(isAdFree: Boolean) {
    adFreeDisabled = isAdFree
    if (isAdFree) {
      rewardedAd = null
      _uiState.value = RewardedAdUiState(RewardedAdStatus.IDLE)
    } else {
      initialize(false)
    }
  }

  fun loadRewardedAd() {
    if (adFreeDisabled) return
    if (rewardedAd != null || _uiState.value.status == RewardedAdStatus.LOADING) return

    _uiState.value = RewardedAdUiState(RewardedAdStatus.LOADING)
    val adRequest = AdRequest.Builder().build()

    RewardedAd.load(
      appContext,
      TEST_REWARDED_AD_UNIT_ID,
      adRequest,
      object : RewardedAdLoadCallback() {
        override fun onAdFailedToLoad(loadAdError: LoadAdError) {
          Log.w(TAG, "RewardedAd failed to load: ${loadAdError.message}")
          rewardedAd = null
          _uiState.value = RewardedAdUiState(
            status = RewardedAdStatus.FAILED,
            errorMessage = loadAdError.message
          )
        }

        override fun onAdLoaded(ad: RewardedAd) {
          Log.d(TAG, "Test RewardedAd loaded")
          rewardedAd = ad
          _uiState.value = RewardedAdUiState(status = RewardedAdStatus.READY)
        }
      }
    )
  }

  fun showRewardedAd(
    activity: Activity,
    onRewardEarned: (amount: Int, type: String) -> Unit,
    onDismissedWithoutReward: () -> Unit,
    onAdUnavailable: (String) -> Unit
  ) {
    if (adFreeDisabled) {
      onRewardEarned(1, "ad_free")
      return
    }

    val ad = rewardedAd
    if (ad == null) {
      loadRewardedAd()
      onAdUnavailable(
        _uiState.value.errorMessage
          ?: "Rewarded ad is still loading or offline. Try again in a moment."
      )
      return
    }

    var earned = false
    var earnedAmount = 1
    var earnedType = "export_credit"

    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
      override fun onAdShowedFullScreenContent() {
        rewardedAd = null
        _uiState.value = RewardedAdUiState(RewardedAdStatus.IDLE)
      }

      override fun onAdFailedToShowFullScreenContent(adError: AdError) {
        rewardedAd = null
        _uiState.value = RewardedAdUiState(RewardedAdStatus.FAILED, adError.message)
        loadRewardedAd()
        onAdUnavailable(adError.message)
      }

      override fun onAdDismissedFullScreenContent() {
        loadRewardedAd()
        if (earned) {
          onRewardEarned(earnedAmount, earnedType)
        } else {
          onDismissedWithoutReward()
        }
      }
    }

    ad.show(activity) { rewardItem ->
      earned = true
      earnedAmount = rewardItem.amount.coerceAtLeast(1)
      earnedType = rewardItem.type.ifBlank { "export_credit" }
    }
  }
}
