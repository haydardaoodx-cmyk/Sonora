package com.example.feature.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.designsystem.SonoraTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sleek Google-app-style (Gmail / YouTube Music) cold-start splash on pure black:
 * The sculpted musical note emblem matches the launcher icon exactly, lands with
 * a crisp spring pop + subtle rotation, sweeps a soft sheen highlight, then reveals
 * the rounded wordmark before dissolving smoothly into the player.
 */
@Composable
fun SplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = SonoraTheme.tokens.motion
    val iconScale = remember { Animatable(0.56f) }
    val iconAlpha = remember { Animatable(0f) }
    val iconTilt = remember { Animatable(-10f) }
    val shimmerX = remember { Animatable(-0.6f) }
    val wordmarkProgress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    LaunchedEffect(motion.reduceMotion) {
        if (motion.reduceMotion) {
            iconScale.snapTo(1f)
            iconAlpha.snapTo(1f)
            iconTilt.snapTo(0f)
            wordmarkProgress.snapTo(1f)
            delay(260L)
            onFinished()
        } else {
            launch {
                iconAlpha.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing))
            }
            launch {
                iconScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.62f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                iconTilt.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.68f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            delay(160L)
            launch {
                shimmerX.animateTo(
                    targetValue = 1.6f,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                )
            }
            launch {
                wordmarkProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
            delay(620L)
            exitAlpha.animateTo(0f, animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
            onFinished()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(exitAlpha.value)
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .testTag("splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                        rotationZ = iconTilt.value
                        alpha = iconAlpha.value
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        val sx = shimmerX.value * size.width
                        if (sx > -size.width * 0.5f && sx < size.width * 1.5f) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.34f),
                                        Color.Transparent
                                    ),
                                    start = Offset(sx - size.width * 0.25f, 0f),
                                    end = Offset(sx + size.width * 0.25f, size.height)
                                ),
                                blendMode = BlendMode.SrcAtop
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_sonora_note_fg),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp
                ),
                color = Color.White,
                modifier = Modifier.graphicsLayer {
                    val p = wordmarkProgress.value
                    alpha = p
                    translationY = (1f - p) * 18f
                }
            )
        }
    }
}
