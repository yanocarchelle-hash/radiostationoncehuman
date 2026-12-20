package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AnomalyCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StardustTeal
import com.example.ui.theme.StardustTealBright
import com.example.ui.theme.StardustTealGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmbientTint
import java.util.Locale

@Composable
fun OnceHumanBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        // Base obsidian canvas with subtle warm ambient tint on the far right (matches reference screenshot)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    ObsidianVoid,
                    Color(0xFF121715),
                    WarmAmbientTint.copy(alpha = 0.72f)
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height * 0.45f)
            )
        )

        // Top-left eerie Stardust Teal mist glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    StardustTealGlow.copy(alpha = 0.85f),
                    StardustTeal.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.08f, size.height * 0.06f),
                radius = size.maxDimension * 0.55f
            ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.08f, size.height * 0.06f)
        )

        // Faint crimson anomaly corner flare (matches top-left spark in screenshot)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AnomalyCrimson.copy(alpha = 0.55f),
                    AnomalyCrimson.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.02f, 0f),
                radius = size.minDimension * 0.24f
            ),
            radius = size.minDimension * 0.24f,
            center = Offset(size.width * 0.02f, 0f)
        )

        // Bottom-center teal luminescence radiating upward behind player bar
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    StardustTeal.copy(alpha = 0.24f),
                    StardustTealGlow.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.50f, size.height * 0.96f),
                radius = size.width * 0.48f
            ),
            radius = size.width * 0.48f,
            center = Offset(size.width * 0.50f, size.height * 0.96f)
        )

        // Subtle atmospheric vertical scan/dust lines at bottom
        val streaks = listOf(0.28f, 0.36f, 0.42f, 0.54f, 0.61f, 0.69f)
        streaks.forEachIndexed { idx, xFrac ->
            val x = size.width * xFrac
            val topY = size.height * (0.78f + (idx % 3) * 0.04f)
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, StardustTealBright.copy(alpha = 0.14f)),
                    startY = topY,
                    endY = size.height
                ),
                start = Offset(x, topY),
                end = Offset(x, size.height),
                strokeWidth = 1.5f
            )
        }
    }
}

/**
 * Angular faceted diamond heart icon matching the Once Human Music Library rows.
 */
@Composable
fun DiamondHeartIcon(
    filled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = if (filled) TextPrimary else TextSecondary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.86f)
            lineTo(w * 0.12f, h * 0.39f)
            lineTo(w * 0.28f, h * 0.18f)
            lineTo(w * 0.50f, h * 0.31f)
            lineTo(w * 0.72f, h * 0.18f)
            lineTo(w * 0.88f, h * 0.39f)
            close()
        }
        if (filled) {
            drawPath(path = path, color = tint)
        } else {
            drawPath(
                path = path,
                color = tint,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter)
            )
        }
    }
}

/**
 * Sharp diamond-accented X icon matching the top-right close symbol in Once Human.
 */
@Composable
fun StylizedCloseIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = TextPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val pad = w * 0.16f
        val stroke = 1.8.dp.toPx()
        drawLine(tint, Offset(pad, pad), Offset(w - pad, h - pad), strokeWidth = stroke, cap = StrokeCap.Square)
        drawLine(tint, Offset(w - pad, pad), Offset(pad, h - pad), strokeWidth = stroke, cap = StrokeCap.Square)
        drawLine(tint.copy(alpha = 0.55f), Offset(w * 0.5f, pad * 0.5f), Offset(w * 0.5f, h * 0.35f), strokeWidth = 1.dp.toPx())
    }
}

/**
 * Subtle diamond sort indicator next to column headers (Song ◇).
 */
@Composable
fun SortDiamondIndicator(
    active: Boolean,
    ascending: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val topPath = Path().apply {
            moveTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.82f, h * 0.44f)
            lineTo(w * 0.18f, h * 0.44f)
            close()
        }
        val bottomPath = Path().apply {
            moveTo(w * 0.5f, h * 0.88f)
            lineTo(w * 0.82f, h * 0.56f)
            lineTo(w * 0.18f, h * 0.56f)
            close()
        }
        val topColor = if (active && ascending) StardustTealBright else TextSecondary.copy(alpha = 0.55f)
        val bottomColor = if (active && !ascending) StardustTealBright else TextSecondary.copy(alpha = 0.55f)
        drawPath(topPath, color = topColor)
        drawPath(bottomPath, color = bottomColor)
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "--:--"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}
