package com.homing.messenger.ui.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.homing.messenger.R
import com.homing.messenger.ui.theme.BrightMint
import com.homing.messenger.ui.theme.HomingTheme
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.SecondaryText

/** How long the launch splash stays fully visible before it fades into the app. */
const val SPLASH_HOLD_MS = 1500L
const val SPLASH_EXIT_MS = 260

/**
 * Launch splash shown once when the app opens.
 * The emblem settles in with a soft mint pulse, then the wordmark and tagline rise into place.
 * All motion uses alpha and scale only, so it stays smooth on entry-level phones.
 */
@Composable
fun LaunchSplash(modifier: Modifier = Modifier) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    val emblemAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "emblemAlpha",
    )
    val emblemScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.82f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "emblemScale",
    )
    val pulseScale by animateFloatAsState(
        targetValue = if (started) 1.6f else 0.55f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "pulseScale",
    )
    val pulseAlpha by animateFloatAsState(
        targetValue = if (started) 0f else 1f,
        animationSpec = if (started) {
            keyframes {
                durationMillis = 950
                0f at 0 using LinearEasing
                1f at 320
                0f at 900
            }
        } else {
            tween(durationMillis = 0)
        },
        label = "pulseAlpha",
    )
    val wordAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 380, delayMillis = 240, easing = FastOutSlowInEasing),
        label = "wordAlpha",
    )
    val wordOffset by animateDpAsState(
        targetValue = if (started) 0.dp else 12.dp,
        animationSpec = tween(durationMillis = 380, delayMillis = 240, easing = FastOutSlowInEasing),
        label = "wordOffset",
    )
    val taglineAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 380, delayMillis = 440, easing = FastOutSlowInEasing),
        label = "taglineAlpha",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = pulseAlpha
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                BrightMint.copy(alpha = 0.32f),
                                BrightMint.copy(alpha = 0f),
                            ),
                        ),
                    ),
            )
            Image(
                painter = painterResource(R.drawable.img_homing_emblem),
                contentDescription = "Homing logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(168.dp)
                    .graphicsLayer {
                        alpha = emblemAlpha
                        scaleX = emblemScale
                        scaleY = emblemScale
                    },
            )
        }
        Spacer(Modifier.height(14.dp))
        Image(
            painter = painterResource(R.drawable.img_homing_wordmark),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(112.dp)
                .offset(y = wordOffset)
                .graphicsLayer { alpha = wordAlpha },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Every message finds its way.",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = taglineAlpha },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360, heightDp = 740)
@Composable
private fun LaunchSplashPreview() {
    HomingTheme {
        LaunchSplash()
    }
}
