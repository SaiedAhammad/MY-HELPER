package com.myhelper.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.myhelper.app.R
import com.myhelper.app.ui.theme.AccentCyan

@Composable
fun AnimatedRobotBadge(
    contentDescription: String,
    isWorking: Boolean,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val infinite = rememberInfiniteTransition(label = "robotWorking")

    val swayAngle by infinite.animateFloat(
        initialValue = -3.6f,
        targetValue = 3.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robotSway"
    )
    val bobY by infinite.animateFloat(
        initialValue = 1.5f,
        targetValue = -1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robotBob"
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robotGlow"
    )
    val sparkRise by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "robotSparkRise"
    )
    val sparkAlpha by infinite.animateFloat(
        initialValue = 0.95f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "robotSparkAlpha"
    )

    val activeScale by animateFloatAsState(
        targetValue = if (isWorking) 1.05f else 1f,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "robotScale"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (isWorking) {
            Box(
                modifier = Modifier
                    .size(size + 10.dp)
                    .alpha(glowAlpha)
                    .clip(RoundedCornerShape(18.dp))
                    .background(accent.copy(alpha = 0.34f))
            )
        }

        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = activeScale
                    scaleY = activeScale
                    rotationZ = if (isWorking) swayAngle else 0f
                    translationY = if (isWorking) bobY * density else 0f
                    transformOrigin = TransformOrigin(0.5f, 0.78f)
                }
                .shadow(8.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (isWorking) 1.8.dp else 1.dp,
                    color = if (isWorking) accent else accent.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Crossfade(
                targetState = isWorking,
                animationSpec = tween(420),
                label = "robotPoseCrossfade"
            ) { working ->
                Image(
                    painter = painterResource(
                        if (working) R.drawable.robot_helper_working else R.drawable.robot_helper
                    ),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (isWorking) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = sparkRise.dp)
                    .size(7.dp)
                    .alpha(sparkAlpha)
                    .clip(CircleShape)
                    .background(AccentCyan)
            )
        }
    }
}
