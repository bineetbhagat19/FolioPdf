package com.example.ui.monetization

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FolioApplication
import com.example.monetization.BillingUiState
import com.example.monetization.RewardedAdUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MonetizationViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as FolioApplication
  private val preferences = app.themePreferences
  private val billingManager = app.billingManager
  private val rewardedAdManager = app.rewardedAdManager

  val isAdFree: StateFlow<Boolean> = preferences.isAdFree.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = false
  )

  val rewardedCredits: StateFlow<Int> = preferences.rewardedExportsRemaining.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = 0
  )

  val billingState: StateFlow<BillingUiState> = billingManager.uiState
  val rewardedAdState: StateFlow<RewardedAdUiState> = rewardedAdManager.uiState

  private val _monetizationToast = MutableStateFlow<String?>(null)
  val monetizationToast: StateFlow<String?> = _monetizationToast.asStateFlow()

  init {
    billingManager.startConnection()
    viewModelScope.launch {
      preferences.isAdFree.collect { adFree ->
        rewardedAdManager.setAdFree(adFree)
      }
    }
  }

  fun purchaseRemoveAds(activity: Activity) {
    billingManager.launchRemoveAdsPurchase(activity)
  }

  fun restorePurchases() {
    billingManager.restorePurchases()
  }

  fun reloadRewardedAd() {
    rewardedAdManager.loadRewardedAd()
  }

  fun watchRewardedAd(
    activity: Activity,
    grantCredit: Boolean = true,
    onRewarded: () -> Unit = {}
  ) {
    rewardedAdManager.showRewardedAd(
      activity = activity,
      onRewardEarned = { amount, _ ->
        viewModelScope.launch {
          if (grantCredit) {
            preferences.grantRewardedExportCredits(amount)
          }
          _monetizationToast.value = "Reward earned! +$amount ad-free export unlocked"
          onRewarded()
        }
      },
      onDismissedWithoutReward = {
        _monetizationToast.value = "Watch the full ad to earn the export reward."
      },
      onAdUnavailable = { reason ->
        _monetizationToast.value = reason
      }
    )
  }

  suspend fun consumeExportCreditIfNeeded(): Boolean {
    if (isAdFree.value) return true
    return preferences.consumeRewardedExportCredit()
  }

  fun clearMessages() {
    _monetizationToast.value = null
    billingManager.clearMessage()
  }
}
