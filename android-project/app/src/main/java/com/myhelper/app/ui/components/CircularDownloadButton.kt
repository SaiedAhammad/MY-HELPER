package com.myhelper.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CircularDownloadButton(
    mode: String, // "idle", "downloading", "paused"
    progress: Float,
    label: String,
    sublabel: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f)
    val surface = MaterialTheme.colorScheme.surface
    val tickCount = 60
    val filledTicks = if (mode == "idle") 0 else (progress.coerceIn(0f, 1f) * tickCount).roundToInt()

    Box(
        modifier = modifier.size(248.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(248.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = trackColor,
                radius = 119.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = trackColor,
                radius = 89.dp.toPx(),
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            for (i in 0 until tickCount) {
                val angle = ((i * 360f / tickCount) - 90f) * (PI / 180.0)
                val isMajor = i % 5 == 0
                val innerR = 96.dp.toPx()
                val outerR = if (isMajor) 114.dp.toPx() else 110.dp.toPx()
                val start = Offset(
                    center.x + (cos(angle) * innerR).toFloat(),
                    center.y + (sin(angle) * innerR).toFloat()
                )
                val end = Offset(
                    center.x + (cos(angle) * outerR).toFloat(),
                    center.y + (sin(angle) * outerR).toFloat()
                )
                drawLine(
                    color = if (i < filledTicks) accent else trackColor,
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.4.dp.toPx() else 1.7.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Box(
            modifier = Modifier
                .size(156.dp)
                .shadow(
                    elevation = if (mode == "downloading") 22.dp else 14.dp,
                    shape = CircleShape,
                    ambientColor = accent.copy(alpha = 0.35f),
                    spotColor = accent.copy(alpha = 0.35f)
                )
                .clip(CircleShape)
                .background(surface)
                .border(1.5.dp, accent.copy(alpha = 0.35f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val icon = when (mode) {
                    "downloading" -> Icons.Rounded.Pause
                    "paused" -> Icons.Rounded.PlayArrow
                    else -> Icons.Rounded.ArrowDownward
                }
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (sublabel != null) {
                    Text(
                        text = sublabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = accent
                    )
                }
            }
        }
    }
}
