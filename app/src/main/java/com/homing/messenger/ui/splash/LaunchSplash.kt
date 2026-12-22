package com.homing.messenger.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.homing.messenger.R
import com.homing.messenger.ui.theme.HomingTheme
import com.homing.messenger.ui.theme.PureWhite
import com.homing.messenger.ui.theme.SecondaryText
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

const val SPLASH_EXIT_MS = 260

private const val FORM_MS = 1000
private const val FLAP_MS = 150
private const val FLY_MS = 700

private const val EMBLEM_W = 687f
private const val EMBLEM_H = 524f

/**
 * One piece of the emblem, cut out of the full logo by [outline] (emblem pixel coordinates).
 * It starts displaced by ([fromX], [fromY]) and joins the others after [delay] (0..1).
 */
private class LogoPart(
    val fromX: Float,
    val fromY: Float,
    val fromRotation: Float,
    val delay: Float,
    /** +1 or -1 for a wing, 0 for the rest of the bird. */
    val flapSign: Float,
    val pivot: Offset,
    vararg val outline: Pair<Int, Int>,
)

private val logoParts = listOf(
    LogoPart(0f, 320f, 0f, 0f, 0f, Offset(344f, 390f),
        230 to 325, 312 to 256, 336 to 252, 344 to 262, 352 to 252, 376 to 256, 458 to 325, 458 to 524, 230 to 524),
    LogoPart(-260f, 0f, -90f, 0.12f, 0f, Offset(270f, 250f),
        230 to 175, 312 to 251, 312 to 256, 230 to 325),
    LogoPart(260f, 0f, 90f, 0.12f, 0f, Offset(418f, 250f),
        458 to 175, 376 to 251, 376 to 256, 458 to 325),
    LogoPart(0f, -320f, 0f, 0.24f, 0f, Offset(344f, 130f),
        230 to 0, 458 to 0, 458 to 175, 352 to 269, 336 to 269, 230 to 175),
    LogoPart(-420f, -80f, -60f, 0.4f, 1f, Offset(225f, 250f),
        0 to 0, 229 to 0, 229 to 345, 0 to 345),
    LogoPart(420f, -80f, 60f, 0.4f, -1f, Offset(462f, 250f),
        459 to 0, 687 to 0, 687 to 345, 459 to 345),
)

/**
 * Launch splash shown once when the app opens: the logo assembles from its pieces,
 * the bird flaps its wings, then flies off the top of the screen.
 */
@Composable
fun LaunchSplash(modifier: Modifier = Modifier, onFinished: () -> Unit = {}) {
    val form = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }
    val flap = remember { Animatable(0f) }
    val fly = remember { Animatable(0f) }
    val finished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        form.animateTo(1f, tween(FORM_MS, easing = LinearEasing))
        words.animateTo(1f, tween(300))
        repeat(2) {
            flap.animateTo(18f, tween(FLAP_MS))
            flap.animateTo(-10f, tween(FLAP_MS))
        }
        coroutineScope {
            launch { fly.animateTo(1f, tween(FLY_MS, easing = FastOutLinearInEasing)) }
            launch {
                repeat(2) {
                    flap.animateTo(24f, tween(FLAP_MS))
                    flap.animateTo(-16f, tween(FLAP_MS))
                }
            }
        }
        finished()
    }

    val emblem = ImageBitmap.imageResource(R.drawable.img_homing_emblem)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(
            modifier = Modifier
                .width(200.dp)
                .aspectRatio(EMBLEM_W / EMBLEM_H)
                .graphicsLayer {
                    translationY = -fly.value * screenHeight.toPx()
                    val shrink = 1f - 0.45f * fly.value
                    scaleX = shrink
                    scaleY = shrink
                }
                .semantics { contentDescription = "Homing logo" },
        ) {
            drawFormingLogo(emblem, form.value, flap.value)
        }
        Spacer(Modifier.height(24.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                alpha = words.value * (1f - fly.value)
                translationY = (1f - words.value) * 12.dp.toPx()
            },
        ) {
            Image(
                painter = painterResource(R.drawable.img_homing_wordmark),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.width(112.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Every message finds its way.",
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Draws the emblem scaled to the canvas, with each piece placed according to [form] and [flap]. */
private fun DrawScope.drawFormingLogo(emblem: ImageBitmap, form: Float, flap: Float) {
    val unit = size.width / EMBLEM_W
    scale(unit, pivot = Offset.Zero) {
        logoParts.forEach { part ->
            val local = ((form - part.delay) / (1f - part.delay)).coerceIn(0f, 1f)
            val eased = FastOutSlowInEasing.transform(local)
            val away = 1f - eased
            val path = Path().apply {
                part.outline.forEachIndexed { i, (x, y) ->
                    if (i == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat())
                }
                close()
            }
            withTransform({
                translate(part.fromX * away, part.fromY * away)
                rotate(part.fromRotation * away + part.flapSign * flap, part.pivot)
                clipPath(path)
            }) {
                drawImage(emblem, alpha = eased)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360, heightDp = 740)
@Composable
private fun LaunchSplashPreview() {
    HomingTheme {
        LaunchSplash()
    }
}
