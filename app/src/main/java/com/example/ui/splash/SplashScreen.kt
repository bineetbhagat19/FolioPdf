package com.example.ui.splash

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FolioCyanBright
import com.example.ui.theme.FolioPrimary
import com.example.ui.theme.FolioPrimaryBright
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
  isDarkTheme: Boolean,
  onSplashFinished: () -> Unit
) {
  var revealed by remember { mutableStateOf(false) }
  val progressAnim = remember { Animatable(0f) }

  val cardScale by animateFloatAsState(
    targetValue = if (revealed) 1f else 0.88f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessLow
    ),
    label = "splash_card_scale"
  )
  val cardAlpha by animateFloatAsState(
    targetValue = if (revealed) 1f else 0f,
    animationSpec = tween(420),
    label = "splash_card_alpha"
  )

  LaunchedEffect(Unit) {
    revealed = true
    progressAnim.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 1550, easing = FastOutSlowInEasing)
    )
    delay(150L)
    onSplashFinished()
  }

  val bgColor = if (isDarkTheme) Color(0xFF060913) else Color(0xFFEEF2FF)
  val primaryText = if (isDarkTheme) Color(0xFFF8FAFC) else Color(0xFF0B1021)
  val mutedText = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
  val gridDotColor = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else FolioPrimary.copy(alpha = 0.12f)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bgColor)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onSplashFinished
      )
      .testTag("splash_screen")
  ) {
    // Subtle artwork backdrop
    Image(
      painter = painterResource(id = R.drawable.img_splash_editorial),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxSize()
        .alpha(if (isDarkTheme) 0.28f else 0.14f)
    )

    // Atmospheric Aurora Orbs + Architectural Dot Grid
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            FolioPrimaryBright.copy(alpha = if (isDarkTheme) 0.34f else 0.22f),
            Color.Transparent
          ),
          center = Offset(size.width * 0.2f, size.height * 0.25f),
          radius = size.width * 0.7f
        ),
        center = Offset(size.width * 0.2f, size.height * 0.25f),
        radius = size.width * 0.7f
      )

      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            FolioCyanBright.copy(alpha = if (isDarkTheme) 0.25f else 0.20f),
            Color.Transparent
          ),
          center = Offset(size.width * 0.85f, size.height * 0.78f),
          radius = size.width * 0.65f
        ),
        center = Offset(size.width * 0.85f, size.height * 0.78f),
        radius = size.width * 0.65f
      )

      val step = 34.dp.toPx()
      var x = step * 0.5f
      while (x < size.width) {
        var y = step * 0.5f
        while (y < size.height) {
          drawCircle(color = gridDotColor, radius = 1.4.dp.toPx(), center = Offset(x, y))
          y += step
        }
        x += step
      }
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .systemBarsPadding()
        .padding(horizontal = 28.dp, vertical = 36.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      AnimatedVisibility(
        visible = revealed,
        enter = fadeIn(tween(450)) + slideInVertically { -it / 2 }
      ) {
        Surface(
          shape = CircleShape,
          color = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f),
          border = BorderStroke(
            1.dp,
            if (isDarkTheme) Color.White.copy(alpha = 0.14f) else FolioPrimary.copy(alpha = 0.20f)
          )
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = FolioCyanBright,
              modifier = Modifier.size(15.dp)
            )
            Text(
              text = "AES-256 ENCRYPTED • OFFLINE STUDIO",
              style = MaterialTheme.typography.labelSmall,
              color = primaryText
            )
          }
        }
      }

      // Frosted Bento Centerpiece
      Surface(
        shape = RoundedCornerShape(34.dp),
        color = if (isDarkTheme) Color(0xFF0E1526).copy(alpha = 0.86f) else Color.White.copy(alpha = 0.90f),
        border = BorderStroke(
          1.dp,
          if (isDarkTheme) Color.White.copy(alpha = 0.14f) else Color.White
        ),
        shadowElevation = 18.dp,
        modifier = Modifier
          .scale(cardScale)
          .alpha(cardAlpha)
          .fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 28.dp, vertical = 36.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0E1A30),
            shadowElevation = 12.dp,
            border = BorderStroke(2.dp, FolioPrimaryBright.copy(alpha = 0.45f)),
            modifier = Modifier.size(116.dp)
          ) {
            Image(
              painter = painterResource(id = R.drawable.ic_folio_mark),
              contentDescription = stringResource(id = R.string.app_name),
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(28.dp))
            )
          }

          Spacer(modifier = Modifier.height(22.dp))

          Text(
            text = stringResource(id = R.string.app_name),
            style = MaterialTheme.typography.displayLarge,
            color = primaryText,
            textAlign = TextAlign.Center
          )

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = "Edit PDF text & images with zero cloud dependency",
            style = MaterialTheme.typography.bodyLarge,
            color = mutedText,
            textAlign = TextAlign.Center
          )

          Spacer(modifier = Modifier.height(24.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            FeatureChip("Text Rewrite", FolioPrimaryBright, isDarkTheme)
            FeatureChip("Image Replace", FolioCyanBright, isDarkTheme)
          }
        }
      }

      // Bottom Sweep Progress Bar
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(0.68f)
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(
              if (isDarkTheme) Color.White.copy(alpha = 0.12f) else FolioPrimary.copy(alpha = 0.12f)
            )
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(progressAnim.value)
              .fillMaxHeight()
              .clip(CircleShape)
              .background(
                Brush.horizontalGradient(
                  listOf(
                    com.example.ui.theme.UploadHeroStart,
                    com.example.ui.theme.UploadHeroMid,
                    com.example.ui.theme.UploadHeroEnd
                  )
                )
              )
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Bolt,
            contentDescription = null,
            tint = FolioPrimaryBright,
            modifier = Modifier.size(14.dp)
          )
          Text(
            text = "Unlocking local vault • Tap to skip",
            style = MaterialTheme.typography.labelMedium,
            color = mutedText,
            fontWeight = FontWeight.Medium
          )
        }
      }
    }
  }
}

@Composable
private fun FeatureChip(label: String, accent: Color, isDarkTheme: Boolean) {
  Surface(
    shape = CircleShape,
    color = accent.copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.32f))
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = if (isDarkTheme) Color.White else accent,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    )
  }
}
