package com.example.monetization

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.example.data.ThemePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillingUiState(
  val isPlayStoreAvailable: Boolean = false,
  val isConnecting: Boolean = false,
  val isPurchasing: Boolean = false,
  val productTitle: String = "Remove Ads Forever",
  val productDescription: String = "Eliminate all rewarded ads and unlock instant offline PDF exports.",
  val formattedPrice: String? = null,
  val isProductReady: Boolean = false,
  val statusMessage: String? = null
)

/**
 * Google Play Billing Manager for one-time non-consumable "Remove Ads" in-app purchase.
 */
class BillingManager(
  context: Context,
  private val preferences: ThemePreferences
) : PurchasesUpdatedListener {

  companion object {
    private const val TAG = "BillingManager"
    const val PRODUCT_ID_REMOVE_ADS = "foliopdf_remove_ads"
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val _uiState = MutableStateFlow(BillingUiState())
  val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

  private var removeAdsProductDetails: ProductDetails? = null

  private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
    .setListener(this)
    .enablePendingPurchases(
      PendingPurchasesParams.newBuilder()
        .enableOneTimeProducts()
        .build()
    )
    .build()

  fun startConnection() {
    if (billingClient.isReady || _uiState.value.isConnecting) {
      if (billingClient.isReady) {
        scope.launch {
          queryProduct()
          queryOwnedPurchases(showMessageIfNone = false)
        }
      }
      return
    }

    _uiState.update { it.copy(isConnecting = true) }
    billingClient.startConnection(object : BillingClientStateListener {
      override fun onBillingSetupFinished(billingResult: BillingResult) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
          _uiState.update { it.copy(isConnecting = false, isPlayStoreAvailable = true) }
          scope.launch {
            queryProduct()
            queryOwnedPurchases(showMessageIfNone = false)
          }
        } else {
          Log.w(TAG, "Billing setup failed: ${billingResult.debugMessage}")
          _uiState.update {
            it.copy(
              isConnecting = false,
              isPlayStoreAvailable = false
            )
          }
        }
      }

      override fun onBillingServiceDisconnected() {
        _uiState.update { it.copy(isConnecting = false) }
      }
    })
  }

  private suspend fun queryProduct() {
    val product = QueryProductDetailsParams.Product.newBuilder()
      .setProductId(PRODUCT_ID_REMOVE_ADS)
      .setProductType(BillingClient.ProductType.INAPP)
      .build()

    val params = QueryProductDetailsParams.newBuilder()
      .setProductList(listOf(product))
      .build()

    val result = billingClient.queryProductDetails(params)
    if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
      val details = result.productDetailsList?.firstOrNull()
      removeAdsProductDetails = details
      if (details != null) {
        val offer = details.oneTimePurchaseOfferDetails
        _uiState.update {
          it.copy(
            productTitle = details.name.ifBlank { "Remove Ads Forever" },
            productDescription = details.description.ifBlank { it.productDescription },
            formattedPrice = offer?.formattedPrice,
            isProductReady = true
          )
        }
      } else {
        _uiState.update {
          it.copy(isProductReady = false, formattedPrice = null)
        }
      }
    }
  }

  fun launchRemoveAdsPurchase(activity: Activity) {
    if (!billingClient.isReady) {
      startConnection()
      _uiState.update {
        it.copy(statusMessage = "Connecting to Google Play Store. Please try again.")
      }
      return
    }

    val details = removeAdsProductDetails
    if (details == null) {
      scope.launch { queryProduct() }
      _uiState.update {
        it.copy(
          statusMessage = "In-app product '$PRODUCT_ID_REMOVE_ADS' is not yet published in Google Play Console."
        )
      }
      return
    }

    val offerToken = details.oneTimePurchaseOfferDetails?.offerToken
    val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
      .setProductDetails(details)
      .apply {
        if (!offerToken.isNullOrEmpty()) {
          setOfferToken(offerToken)
        }
      }
      .build()

    val flowParams = BillingFlowParams.newBuilder()
      .setProductDetailsParamsList(listOf(productParams))
      .build()

    _uiState.update { it.copy(isPurchasing = true, statusMessage = null) }
    val launchResult = billingClient.launchBillingFlow(activity, flowParams)
    if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
      _uiState.update {
        it.copy(
          isPurchasing = false,
          statusMessage = "Could not open Play checkout: ${launchResult.debugMessage}"
        )
      }
    }
  }

  fun restorePurchases() {
    if (!billingClient.isReady) {
      startConnection()
      _uiState.update { it.copy(statusMessage = "Play Billing unavailable offline or without Play Store.") }
      return
    }
    scope.launch {
      queryOwnedPurchases(showMessageIfNone = true)
    }
  }

  private suspend fun queryOwnedPurchases(showMessageIfNone: Boolean) {
    val params = QueryPurchasesParams.newBuilder()
      .setProductType(BillingClient.ProductType.INAPP)
      .build()

    val result = billingClient.queryPurchasesAsync(params)
    if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
      var unlocked = false
      for (purchase in result.purchasesList) {
        if (purchase.products.contains(PRODUCT_ID_REMOVE_ADS) &&
          purchase.purchaseState == Purchase.PurchaseState.PURCHASED
        ) {
          acknowledgeIfNeeded(purchase)
          unlocked = true
        }
      }
      if (unlocked) {
        preferences.setAdFree(true)
        if (showMessageIfNone) {
          _uiState.update { it.copy(statusMessage = "Ad-free Pro status restored!") }
        }
      } else if (showMessageIfNone) {
        _uiState.update { it.copy(statusMessage = "No prior Remove Ads purchase found for this account.") }
      }
    }
  }

  override fun onPurchasesUpdated(
    billingResult: BillingResult,
    purchases: MutableList<Purchase>?
  ) {
    _uiState.update { it.copy(isPurchasing = false) }
    when (billingResult.responseCode) {
      BillingClient.BillingResponseCode.OK -> {
        if (purchases != null) {
          scope.launch {
            for (purchase in purchases) {
              handlePurchase(purchase)
            }
          }
        }
      }
      BillingClient.BillingResponseCode.USER_CANCELED -> {
        _uiState.update { it.copy(statusMessage = "Purchase canceled.") }
      }
      BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
        scope.launch {
          preferences.setAdFree(true)
          _uiState.update { it.copy(statusMessage = "Ads already removed on this Google account!") }
        }
      }
      else -> {
        _uiState.update {
          it.copy(statusMessage = "Billing error (${billingResult.responseCode}): ${billingResult.debugMessage}")
        }
      }
    }
  }

  private suspend fun handlePurchase(purchase: Purchase) {
    if (!purchase.products.contains(PRODUCT_ID_REMOVE_ADS)) return
    when (purchase.purchaseState) {
      Purchase.PurchaseState.PURCHASED -> {
        acknowledgeIfNeeded(purchase)
        preferences.setAdFree(true)
        _uiState.update { it.copy(statusMessage = "Thank you! Ads are now permanently removed.") }
      }
      Purchase.PurchaseState.PENDING -> {
        _uiState.update { it.copy(statusMessage = "Purchase is pending payment confirmation.") }
      }
      else -> Unit
    }
  }

  private suspend fun acknowledgeIfNeeded(purchase: Purchase) {
    if (!purchase.isAcknowledged) {
      val ackParams = AcknowledgePurchaseParams.newBuilder()
        .setPurchaseToken(purchase.purchaseToken)
        .build()
      billingClient.acknowledgePurchase(ackParams)
    }
  }

  fun clearMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }
}
