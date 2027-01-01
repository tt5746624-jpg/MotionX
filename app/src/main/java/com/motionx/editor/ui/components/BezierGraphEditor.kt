package com.motionx.editor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motionx.editor.model.CubicBezier
import com.motionx.editor.ui.theme.*
import kotlin.math.hypot

@Composable
fun BezierGraphEditor(
    bezier: CubicBezier,
    onBezierChange: (CubicBezier) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeHandle by remember { mutableIntStateOf(0) } // 1 = P1, 2 = P2

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CardDark, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(
            text = "Easing Graph (Cubic Bezier)",
            color = TextPrimary,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .background(BgDark, RoundedCornerShape(10.dp))
                .pointerInput(bezier) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val pad = 28f
                            val p1 = Offset(pad + bezier.x1 * (w - pad * 2), h - pad - bezier.y1 * (h - pad * 2))
                            val p2 = Offset(pad + bezier.x2 * (w - pad * 2), h - pad - bezier.y2 * (h - pad * 2))
                            val d1 = hypot(pos.x - p1.x, pos.y - p1.y)
                            val d2 = hypot(pos.x - p2.x, pos.y - p2.y)
                            activeHandle = if (d1 <= d2) 1 else 2
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val pad = 28f
                            val nx = ((change.position.x - pad) / (w - pad * 2)).coerceIn(0f, 1f)
                            val ny = ((h - pad - change.position.y) / (h - pad * 2)).coerceIn(-0.4f, 1.4f)
                            if (activeHandle == 1) {
                                onBezierChange(bezier.copy(x1 = nx, y1 = ny))
                            } else if (activeHandle == 2) {
                                onBezierChange(bezier.copy(x2 = nx, y2 = ny))
                            }
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 28f
                val gw = size.width - pad * 2
                val gh = size.height - pad * 2

                // Grid lines
                for (i in 0..4) {
                    val gx = pad + gw * (i / 4f)
                    val gy = pad + gh * (i / 4f)
                    drawLine(Color(0xFF232836), Offset(gx, pad), Offset(gx, size.height - pad), 1f)
                    drawLine(Color(0xFF232836), Offset(pad, gy), Offset(size.width - pad, gy), 1f)
                }

                val start = Offset(pad, size.height - pad)
                val end = Offset(size.width - pad, pad)
                val p1 = Offset(pad + bezier.x1 * gw, size.height - pad - bezier.y1 * gh)
                val p2 = Offset(pad + bezier.x2 * gw, size.height - pad - bezier.y2 * gh)

                // Handle arms
                drawLine(AccentCyan.copy(alpha = 0.6f), start, p1, 3f)
                drawLine(AccentViolet.copy(alpha = 0.6f), end, p2, 3f)

                // Bezier curve
                val path = Path().apply {
                    moveTo(start.x, start.y)
                    cubicTo(p1.x, p1.y, p2.x, p2.y, end.x, end.y)
                }
                drawPath(path, color = AccentMint, style = Stroke(width = 5f, cap = StrokeCap.Round))

                // Endpoints & draggable handles
                drawCircle(TextPrimary, 7f, start)
                drawCircle(TextPrimary, 7f, end)
                drawCircle(AccentCyan, 13f, p1)
                drawCircle(AccentViolet, 13f, p2)
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                "Linear" to CubicBezier.LINEAR,
                "EaseIn" to CubicBezier.EASE_IN,
                "EaseOut" to CubicBezier.EASE_OUT,
                "InOut" to CubicBezier.EASE_IN_OUT,
                "Snap" to CubicBezier.SNAP,
                "Bounce" to CubicBezier.OVERSHOOT
            ).forEach { (label, preset) ->
                AssistChip(
                    onClick = { onBezierChange(preset) },
                    label = { Text(label, fontSize = 10.sp) },
                    modifier = Modifier.height(28.dp)
                )
            }
        }
    }
}
