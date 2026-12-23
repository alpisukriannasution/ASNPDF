package com.asnproject.asnpdf.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.ui.theme.Motion
import kotlin.math.hypot

/**
 * Masked reveal saat pembukaan pertama: konten tersingkap lewat lingkaran yang membesar, sementara
 * logo splash memudar. Progres hanya dibaca di fase draw, jadi tidak ada rekomposisi per frame.
 */
@Composable
fun RevealHost(play: Boolean, content: @Composable () -> Unit) {
    val progress = remember { Animatable(if (play) 0f else 1f) }
    var done by remember { mutableStateOf(!play) }
    val mask = remember { Path() }

    LaunchedEffect(Unit) {
        if (!done) {
            progress.animateTo(1f, tween(Motion.REVEAL_MS, easing = Motion.EaseSoft))
            done = true
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().drawWithContent {
                val fraction = progress.value
                if (fraction >= 1f) {
                    drawContent()
                } else {
                    mask.reset()
                    mask.addOval(Rect(center, hypot(size.width, size.height) / 2f * fraction))
                    clipPath(mask) { this@drawWithContent.drawContent() }
                }
            }
        ) { content() }

        if (!done) {
            Image(
                painter = painterResource(R.drawable.splash_logo),
                contentDescription = null,
                modifier = Modifier.size(288.dp).graphicsLayer {
                    alpha = (1f - progress.value * 2f).coerceIn(0f, 1f)
                }
            )
        }
    }
}
