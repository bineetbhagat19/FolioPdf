package com.example.ui.monetization

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.monetization.BillingManager
import com.example.monetization.BillingUiState
import com.example.monetization.RewardedAdStatus
import com.example.monetization.RewardedAdUiState
import com.example.ui.theme.FolioAmber
import com.example.ui.theme.FolioCyan
import com.example.ui.theme.FolioEmerald
import com.example.ui.theme.FolioPrimary
import com.example.ui.theme.UploadHeroEnd
import com.example.ui.theme.UploadHeroMid
import com.example.ui.theme.UploadHeroStart

tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoveAdsBottomSheet(
  isAdFree: Boolean,
  rewardedCredits: Int,
  billingState: BillingUiState,
  rewardedAdState: RewardedAdUiState,
  onDismiss: () -> Unit,
  onPurchaseRemoveAds: () -> Unit,
  onRestorePurchases: () -> Unit,
  onWatchTestRewardedAd: () -> Unit,
  onReloadRewardedAd: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Header Gradient Banner
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.horizontalGradient(
                listOf(UploadHeroStart, UploadHeroMid, UploadHeroEnd)
              )
            )
            .padding(20.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Box(
              modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (isAdFree) Icons.Rounded.CheckCircle else Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(30.dp)
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isAdFree) "Ad-Free Pro Unlocked" else "Remove Ads Forever",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
              Text(
                text = if (isAdFree) {
                  "All exports & shares are unlocked with zero ads."
                } else {
                  "One-time Google Play purchase • No subscriptions"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f)
              )
            }
          }
        }
      }

      if (isAdFree) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = FolioEmerald.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, FolioEmerald.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = FolioEmerald)
            Text(
              text = "Thank you for supporting FolioPDF! Rewarded ads are permanently disabled.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }
      } else {
        // Play Billing Purchase Card
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(Icons.Rounded.Block, contentDescription = null, tint = FolioPrimary)
                Text(
                  text = billingState.productTitle,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold
                )
              }
              Surface(
                shape = CircleShape,
                color = FolioPrimary.copy(alpha = 0.16f)
              ) {
                Text(
                  text = billingState.formattedPrice ?: "One-Time IAP",
                  style = MaterialTheme.typography.labelMedium,
                  color = FolioPrimary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
              }
            }

            Text(
              text = billingState.productDescription,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
              text = "Play Console SKU: ${BillingManager.PRODUCT_ID_REMOVE_ADS}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
              onClick = onPurchaseRemoveAds,
              enabled = !billingState.isPurchasing,
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(containerColor = FolioPrimary),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("purchase_remove_ads_button")
            ) {
              if (billingState.isPurchasing) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = Color.White,
                  strokeWidth = 2.dp
                )
              } else {
                Text(
                  text = if (billingState.formattedPrice != null) {
                    "Remove Ads • ${billingState.formattedPrice}"
                  } else {
                    "Purchase Remove Ads"
                  },
                  style = MaterialTheme.typography.labelLarge
                )
              }
            }

            OutlinedButton(
              onClick = onRestorePurchases,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .testTag("restore_purchases_button")
            ) {
              Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Restore Google Play Purchase", style = MaterialTheme.typography.labelLarge)
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Test Rewarded Ad Section
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "AdMob Test Rewarded Ad",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
              )
              Surface(
                shape = CircleShape,
                color = when (rewardedAdState.status) {
                  RewardedAdStatus.READY -> FolioEmerald.copy(alpha = 0.16f)
                  RewardedAdStatus.LOADING -> FolioAmber.copy(alpha = 0.16f)
                  else -> MaterialTheme.colorScheme.surface
                }
              ) {
                Text(
                  text = rewardedAdState.status.name,
                  style = MaterialTheme.typography.labelSmall,
                  color = when (rewardedAdState.status) {
                    RewardedAdStatus.READY -> FolioEmerald
                    RewardedAdStatus.LOADING -> FolioAmber
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  },
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }

            Text(
              text = "Export credits available: $rewardedCredits • Watch a short test rewarded ad to earn +1 free export credit.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = onWatchTestRewardedAd,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FolioCyan),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("watch_test_rewarded_ad_button")
              ) {
                Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Watch Test Ad", color = Color.White, style = MaterialTheme.typography.labelLarge)
              }

              if (rewardedAdState.status != RewardedAdStatus.READY) {
                OutlinedButton(
                  onClick = onReloadRewardedAd,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.height(48.dp)
                ) {
                  Text("Reload")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun ExportRewardGateDialog(
  rewardedAdState: RewardedAdUiState,
  onDismiss: () -> Unit,
  onWatchRewardedAd: () -> Unit,
  onOpenRemoveAds: () -> Unit,
  onContinueOfflineFallback: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text("Unlock PDF Export", fontWeight = FontWeight.Bold)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Watch a short rewarded ad to export or share this PDF for free, or remove all ads permanently.",
          style = MaterialTheme.typography.bodyMedium
        )
        if (rewardedAdState.status == RewardedAdStatus.FAILED) {
          Text(
            text = "Ad unavailable (offline or test fill error). You can still export offline.",
            style = MaterialTheme.typography.labelSmall,
            color = FolioAmber
          )
        }
      }
    },
    confirmButton = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Button(
          onClick = onWatchRewardedAd,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = FolioCyan),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_watch_rewarded_ad")
        ) {
          Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Watch Ad & Export Free", color = Color.White)
        }

        Button(
          onClick = onOpenRemoveAds,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = FolioPrimary),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_remove_ads")
        ) {
          Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Remove Ads Forever", color = Color.White)
        }

        if (rewardedAdState.status != RewardedAdStatus.READY) {
          TextButton(
            onClick = onContinueOfflineFallback,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text("Continue Offline Export")
          }
        }

        TextButton(
          onClick = onDismiss,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("Cancel")
        }
      }
    }
  )
}
