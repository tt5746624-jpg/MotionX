package com.motionx.editor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motionx.editor.engine.AnimationEngine
import com.motionx.editor.model.*
import com.motionx.editor.ui.theme.*

@Composable
fun InspectorPanel(
    layer: Layer,
    currentTimeMs: Long,
    onSetProperty: (TransformPropertyType, Float) -> Unit,
    onToggleKeyframe: (TransformPropertyType) -> Unit,
    onUpdateEasing: (TransformPropertyType, CubicBezier) -> Unit,
    onAddEffect: (EffectType) -> Unit,
    onRemoveEffect: (String) -> Unit,
    onToggleEffect: (String) -> Unit,
    onUpdateEffectParam: (String, String, Float) -> Unit,
    onUpdateLayer: ((Layer) -> Layer) -> Unit,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Transform, 1=Effects, 2=Blend/Mask, 3=Layer
    var selectedProp by remember { mutableStateOf(TransformPropertyType.POS_X) }
    var showGraph by remember { mutableStateOf(false) }

    val localMs = (currentTimeMs - layer.startMs).coerceAtLeast(0L)

    fun getAnimatedProp(type: TransformPropertyType): AnimatedProperty = when (type) {
        TransformPropertyType.POS_X -> layer.transform.posX
        TransformPropertyType.POS_Y -> layer.transform.posY
        TransformPropertyType.SCALE_X -> layer.transform.scaleX
        TransformPropertyType.SCALE_Y -> layer.transform.scaleY
        TransformPropertyType.ROTATION -> layer.transform.rotation
        TransformPropertyType.OPACITY -> layer.transform.opacity
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PanelDark)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Tab selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Transform", "Effects (${layer.effects.size})", "Blend/Mask", "Layer").forEachIndexed { idx, title ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(title, fontSize = 11.sp) },
                    modifier = Modifier.height(30.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 135.dp, max = 220.dp)
                .verticalScroll(rememberScrollState())
        ) {
            when (activeTab) {
                0 -> {
                    // Transform + Keyframe + Bezier Graph
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TransformPropertyType.entries) { propType ->
                            FilterChip(
                                selected = selectedProp == propType,
                                onClick = { selectedProp = propType },
                                label = { Text(propType.label, fontSize = 11.sp) }
                            )
                        }
                    }

                    val animProp = getAnimatedProp(selectedProp)
                    val currentVal = AnimationEngine.evaluateProperty(animProp, localMs)
                    val hasKfHere = animProp.keyframes.any { kotlin.math.abs(it.timeMs - localMs) < 50L }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedProp.label}: ${"%.2f".format(currentVal)}",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onToggleKeyframe(selectedProp) }) {
                            Icon(
                                imageVector = Icons.Filled.Diamond,
                                contentDescription = "Toggle Keyframe",
                                tint = if (hasKfHere) AccentMint else TextMuted
                            )
                        }
                        IconButton(onClick = { showGraph = !showGraph }) {
                            Icon(
                                imageVector = Icons.Filled.ShowChart,
                                contentDescription = "Easing Graph",
                                tint = if (showGraph) AccentCyan else TextMuted
                            )
                        }
                    }

                    Slider(
                        value = currentVal.coerceIn(selectedProp.min, selectedProp.max),
                        onValueChange = { onSetProperty(selectedProp, it) },
                        valueRange = selectedProp.min..selectedProp.max,
                        colors = SliderDefaults.colors(thumbColor = AccentMint, activeTrackColor = AccentMint)
                    )

                    if (showGraph) {
                        val activeBezier = animProp.keyframes
                            .sortedBy { it.timeMs }
                            .lastOrNull { it.timeMs <= localMs }
                            ?.easing ?: CubicBezier.EASE_IN_OUT

                        BezierGraphEditor(
                            bezier = activeBezier,
                            onBezierChange = { onUpdateEasing(selectedProp, it) }
                        )
                    }
                }

                1 -> {
                    // GLSL Effects Rack
                    Text("Add Shader Effect:", color = TextMuted, fontSize = 11.sp)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        items(EffectType.entries) { effectType ->
                            AssistChip(
                                onClick = { onAddEffect(effectType) },
                                label = { Text("+ ${effectType.label}", fontSize = 11.sp) }
                            )
                        }
                    }

                    layer.effects.forEach { effect ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(CardDark, RoundedCornerShape(10.dp))
                                .padding(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = effect.type.label,
                                    color = AccentMint,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = effect.enabled,
                                    onCheckedChange = { onToggleEffect(effect.id) }
                                )
                                IconButton(onClick = { onRemoveEffect(effect.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = TextMuted)
                                }
                            }
                            effect.params.forEach { (key, value) ->
                                val range = when (key) {
                                    "crop" -> 1.0f..4.0f
                                    "mirror" -> 0.0f..1.0f
                                    "frequency" -> 0.5f..15.0f
                                    "magnitude" -> 0.0f..120.0f
                                    "angle" -> 0.0f..360.0f
                                    "shift" -> 0.0f..0.06f
                                    "exposure" -> -1.5f..1.5f
                                    "gamma" -> 0.3f..2.5f
                                    else -> 0.0f..1.5f
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("$key: ${"%.2f".format(value)}", color = TextPrimary, fontSize = 11.sp, modifier = Modifier.width(100.dp))
                                    Slider(
                                        value = value.coerceIn(range.start, range.endInclusive),
                                        onValueChange = { onUpdateEffectParam(effect.id, key, it) },
                                        valueRange = range,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Blend Mode & Masking
                    Text("Blend Mode", color = TextMuted, fontSize = 11.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BlendMode.entries) { mode ->
                            FilterChip(
                                selected = layer.blendMode == mode,
                                onClick = { onUpdateLayer { it.copy(blendMode = mode) } },
                                label = { Text(mode.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Masking", color = TextMuted, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MaskMode.entries.forEach { m ->
                            FilterChip(
                                selected = layer.maskMode == m,
                                onClick = { onUpdateLayer { it.copy(maskMode = m) } },
                                label = { Text(m.label, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                3 -> {
                    // Layer Text/Shape/Trim Controls
                    if (layer.type == LayerType.TEXT) {
                        OutlinedTextField(
                            value = layer.textContent,
                            onValueChange = { txt -> onUpdateLayer { it.copy(textContent = txt) } },
                            label = { Text("Text Content") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (layer.type == LayerType.SHAPE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShapeType.entries.forEach { st ->
                                FilterChip(
                                    selected = layer.shapeType == st,
                                    onClick = { onUpdateLayer { it.copy(shapeType = st) } },
                                    label = { Text(st.label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onSplit) {
                            Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Split", fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = onDuplicate) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Duplicate", fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
