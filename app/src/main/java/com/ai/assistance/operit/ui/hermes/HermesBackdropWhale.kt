package com.ai.assistance.operit.ui.hermes

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.ai.assistance.operit.R

/**
 * The large, blurred whale that sits behind the boot sequence
 * (welcome page / onboarding / key entry).
 *
 * Uses the pre-blurred `whale_blur` drawable: the device is Android 11 (API 30),
 * and `Modifier.blur` / `RenderEffect` require API 31, so real-time blur is not
 * available here.
 *
 * Boot sequence only. Once the chat page is up the background is plain black.
 */
@Composable
fun HermesBackdropWhale(alpha: Float = 0.075f) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.whale_blur),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize(0.92f)
                .graphicsLayer { this.alpha = alpha }
        )
    }
}
