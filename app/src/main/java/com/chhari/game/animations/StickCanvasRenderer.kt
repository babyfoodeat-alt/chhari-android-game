package com.chhari.game.animations

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.chhari.game.sticks.StickPose
import com.chhari.game.ui.ChhariColors
import kotlin.math.abs

/**
 * Interactive throwing tray displaying the 4 physical wooden Chhari sticks:
 * - Natural wood/straight side with subtle grain lines
 * - White/flat side in warm ivory-cream with soft edge shading
 * - Realistic ground shadow expanding & softening as stick elevation `z` rises
 * - Interactive tap to arrange/swap stick order while idle, or vertical flick up to throw!
 */
@Composable
fun ChhariSticksCanvas(
    poses: List<StickPose>,
    canArrange: Boolean,
    canThrow: Boolean,
    onStickTapped: (Int) -> Unit,
    onFlickThrow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .pointerInput(canArrange, poses) {
                detectTapGestures { tap ->
                    if (!canArrange) return@detectTapGestures
                    val w = size.width.toFloat()
                    var hit: Int? = null
                    var best = w * 0.16f
                    for (p in poses) {
                        val cx = w * 0.5f + p.x * (w * 0.42f)
                        val d = abs(tap.x - cx)
                        if (d < best) {
                            best = d
                            hit = p.stickIndex
                        }
                    }
                    if (hit != null) onStickTapped(hit)
                }
            }
            .pointerInput(canThrow) {
                if (!canThrow) return@pointerInput
                var draggedUp = 0f
                detectVerticalDragGestures(
                    onDragStart = { draggedUp = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount < 0f) draggedUp -= dragAmount
                    },
                    onDragEnd = {
                        if (draggedUp > 36f) onFlickThrow()
                    },
                )
            }
    ) {
        val w = size.width
        val h = size.height

        // Woven bamboo/felt wooden throwing tray
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF472816), Color(0xFF2E180C), Color(0xFF3A2011))
            ),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(20f),
        )
        drawRoundRect(
            color = ChhariColors.BrassGold.copy(alpha = 0.42f),
            topLeft = Offset(3f, 3f),
            size = Size(w - 6f, h - 6f),
            cornerRadius = CornerRadius(18f),
            style = Stroke(width = 2.2f),
        )

        val stickW = (w * 0.088f).coerceIn(22f, 44f)
        val stickH = h * 0.64f

        // Sort by z so higher sticks render on top cleanly
        poses.sortedBy { it.z }.forEach { pose ->
            val cx = w * 0.5f + pose.x * (w * 0.40f)
            val cy = h * 0.52f + pose.y * (h * 0.22f)
            val elevPx = pose.z * h * 0.28f
            val scaleX = abs(pose.flipCos).coerceAtLeast(0.18f)
            val drawW = stickW * scaleX
            val drawH = stickH * (1f + pose.z * 0.14f)

            // 1. Soft cast shadow on throwing surface
            withTransform({
                rotate(degrees = pose.yawDeg, pivot = Offset(cx + elevPx * 0.28f, cy + elevPx * 0.34f + 6f))
            }) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = (0.48f - pose.z * 0.18f).coerceIn(0.16f, 0.52f)),
                    topLeft = Offset(cx + elevPx * 0.28f - drawW * 0.5f, cy + elevPx * 0.34f + 6f - drawH * 0.5f),
                    size = Size(drawW * (1f + pose.z * 0.12f), drawH),
                    cornerRadius = CornerRadius(drawW * 0.42f),
                )
            }

            // 2. Physical wooden stick body lifted by elevPx
            val sx = cx
            val sy = cy - elevPx
            withTransform({
                rotate(degrees = pose.yawDeg, pivot = Offset(sx, sy))
            }) {
                val topLeft = Offset(sx - drawW * 0.5f, sy - drawH * 0.5f)
                val bodyBrush = if (pose.showingWhite) {
                    // White / flat inner split-bamboo side
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFFE3D5BC), ChhariColors.StickWhite, Color(0xFFD5C3A5)),
                        startX = topLeft.x,
                        endX = topLeft.x + drawW,
                    )
                } else {
                    // Natural wooden / rounded bark side
                    Brush.horizontalGradient(
                        colors = listOf(ChhariColors.StickWoodDark, ChhariColors.StickWood, Color(0xFF834D26)),
                        startX = topLeft.x,
                        endX = topLeft.x + drawW,
                    )
                }
                drawRoundRect(
                    brush = bodyBrush,
                    topLeft = topLeft,
                    size = Size(drawW, drawH),
                    cornerRadius = CornerRadius(drawW * 0.45f),
                )

                // Carved wood rim / bevel
                drawRoundRect(
                    color = if (pose.showingWhite) Color(0xAA7F5935) else Color(0xAA3B1E0D),
                    topLeft = topLeft,
                    size = Size(drawW, drawH),
                    cornerRadius = CornerRadius(drawW * 0.45f),
                    style = Stroke(width = 2.0f),
                )

                // Visual markings to make both faces unmistakably readable at a glance
                if (pose.showingWhite) {
                    // Subtle flat-face center seam + bright white highlight
                    drawLine(
                        color = Color(0x448E6D4B),
                        start = Offset(sx, topLeft.y + drawH * 0.14f),
                        end = Offset(sx, topLeft.y + drawH * 0.86f),
                        strokeWidth = 1.6f,
                    )
                    drawCircle(
                        color = Color(0x66B08E67),
                        radius = (drawW * 0.15f).coerceAtLeast(2f),
                        center = Offset(sx, sy),
                    )
                } else {
                    // Natural dark wood grain lines & bark bands
                    for (g in 1..4) {
                        val gy = topLeft.y + drawH * (g / 5f)
                        drawLine(
                            color = Color(0x552E1508),
                            start = Offset(topLeft.x + 3f, gy),
                            end = Offset(topLeft.x + drawW - 3f, gy + 2f),
                            strokeWidth = 1.8f,
                        )
                    }
                    // Highlight ridge along rounded wood side
                    drawLine(
                        color = Color(0x44E3A978),
                        start = Offset(sx - drawW * 0.15f, topLeft.y + drawH * 0.12f),
                        end = Offset(sx - drawW * 0.15f, topLeft.y + drawH * 0.88f),
                        strokeWidth = 2.0f,
                    )
                }
            }
        }
    }
}
