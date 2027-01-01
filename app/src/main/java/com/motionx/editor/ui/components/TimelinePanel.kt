package com.motionx.editor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motionx.editor.model.Layer
import com.motionx.editor.model.LayerType
import com.motionx.editor.model.MotionProject
import com.motionx.editor.ui.theme.*

@Composable
fun TimelinePanel(
    project: MotionProject,
    selectedLayerId: String?,
    currentTimeMs: Long,
    onSeek: (Long) -> Unit,
    onSelectLayer: (String) -> Unit,
    onToggleVisibility: (Layer) -> Unit,
    onToggleLock: (Layer) -> Unit,
    modifier: Modifier = Modifier
) {
    val dur = project.durationMs.coerceAtLeast(1000L)
    val timelineWidthDp = 360.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PanelDark)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        // Scrubber + Beat Markers
        Box(modifier = Modifier.fillMaxWidth()) {
            Slider(
                value = currentTimeMs.toFloat(),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..dur.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = AccentMint,
                    activeTrackColor = AccentMint,
                    inactiveTrackColor = CardDark
                ),
                modifier = Modifier.fillMaxWidth().height(32.dp)
            )
            // Beat marker pins overlay
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .align(Alignment.TopCenter)
            ) {
                project.beatMarkers.forEach { marker ->
                    val frac = (marker.timeMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    val x = frac * size.width
                    drawCircle(AccentAmber, radius = 5f, center = Offset(x, 5f))
                }
            }
        }

        // Layer Tracks + Audio Tracks
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(project.layers.sortedByDescending { it.zIndex }, key = { it.id }) { layer ->
                val isSelected = layer.id == selectedLayerId
                val trackColor = when (layer.type) {
                    LayerType.VIDEO -> Color(0xFF2D5BFF)
                    LayerType.IMAGE -> Color(0xFF009688)
                    LayerType.TEXT -> Color(0xFF8A5CFF)
                    LayerType.SHAPE -> Color(0xFFE91E63)
                    LayerType.GROUP -> Color(0xFFFF9800)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(
                            if (isSelected) CardDark else BgDark,
                            RoundedCornerShape(8.dp)
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 0.5.dp,
                            color = if (isSelected) AccentMint else Color(0xFF262B38),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelectLayer(layer.id) }
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onToggleVisibility(layer) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (layer.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = "Visible",
                            tint = if (layer.visible) TextPrimary else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { onToggleLock(layer) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (layer.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = "Lock",
                            tint = if (layer.locked) AccentAmber else TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    // Layer Bar with Keyframe Diamonds
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(vertical = 6.dp)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        val startFrac = (layer.startMs.toFloat() / dur).coerceIn(0f, 1f)
                        val spanFrac = ((layer.endMs - layer.startMs).toFloat() / dur).coerceIn(0.05f, 1f)
                        val barStart = timelineWidthDp * startFrac
                        val barWidth = timelineWidthDp * spanFrac

                        Box(
                            modifier = Modifier
                                .width(timelineWidthDp)
                                .fillMaxHeight()
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = barStart)
                                    .width(barWidth)
                                    .fillMaxHeight()
                                    .background(trackColor.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "${layer.name} (${layer.effects.size} FX)",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Draw keyframe diamonds on the track
                            val allKfTimes = (
                                layer.transform.posX.keyframes +
                                layer.transform.posY.keyframes +
                                layer.transform.scaleX.keyframes +
                                layer.transform.rotation.keyframes +
                                layer.transform.opacity.keyframes
                            ).map { layer.startMs + it.timeMs }.distinct()

                            Canvas(modifier = Modifier.fillMaxSize()) {
                                allKfTimes.forEach { tMs ->
                                    val x = (tMs.toFloat() / dur).coerceIn(0f, 1f) * size.width
                                    drawCircle(AccentMint, radius = 4.5f, center = Offset(x, size.height - 5f))
                                }
                                // Playhead line
                                val px = (currentTimeMs.toFloat() / dur).coerceIn(0f, 1f) * size.width
                                drawLine(AccentMint, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2.5f)
                            }
                        }
                    }
                }
            }

            // Audio Tracks with Waveform
            items(project.audioTracks, key = { it.id }) { audio ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .background(Color(0xFF132620), RoundedCornerShape(8.dp))
                        .border(0.5.dp, AccentMint.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = audio.name,
                        color = AccentMint,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(88.dp)
                    )
                    Canvas(modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = 6.dp)) {
                        val peaks = audio.waveformPeaks
                        val step = size.width / peaks.size.coerceAtLeast(1)
                        peaks.forEachIndexed { idx, amp ->
                            val x = idx * step + step / 2f
                            val h = (amp * size.height).coerceAtLeast(4f)
                            val y0 = (size.height - h) / 2f
                            drawLine(AccentMint, Offset(x, y0), Offset(x, y0 + h), strokeWidth = 3f)
                        }
                    }
                }
            }
        }
    }
}
