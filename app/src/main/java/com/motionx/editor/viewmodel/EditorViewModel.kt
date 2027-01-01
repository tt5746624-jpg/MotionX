package com.motionx.editor.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.motionx.editor.data.ProjectRepository
import com.motionx.editor.engine.AnimationEngine
import com.motionx.editor.export.ExportSettings
import com.motionx.editor.export.VideoExporter
import com.motionx.editor.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository(application)
    private val exporter = VideoExporter(application)

    private val _projects = MutableStateFlow<List<MotionProject>>(emptyList())
    val projects: StateFlow<List<MotionProject>> = _projects.asStateFlow()

    private val _activeProject = MutableStateFlow<MotionProject?>(null)
    val activeProject: StateFlow<MotionProject?> = _activeProject.asStateFlow()

    private val _selectedLayerId = MutableStateFlow<String?>(null)
    val selectedLayerId: StateFlow<String?> = _selectedLayerId.asStateFlow()

    private val _currentTimeMs = MutableStateFlow(0L)
    val currentTimeMs: StateFlow<Long> = _currentTimeMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _exportProgress = MutableStateFlow<Float?>(null)
    val exportProgress: StateFlow<Float?> = _exportProgress.asStateFlow()

    private val _exportResultMessage = MutableStateFlow<String?>(null)
    val exportResultMessage: StateFlow<String?> = _exportResultMessage.asStateFlow()

    private val undoStack = ArrayDeque<MotionProject>()
    private val redoStack = ArrayDeque<MotionProject>()
    private var playbackJob: Job? = null

    init {
        refreshProjects()
    }

    fun refreshProjects() {
        _projects.value = repository.loadAllProjects()
    }

    fun createProject(name: String, ratio: AspectRatioPreset, fps: Int, bgColor: Long) {
        val sampleText = Layer(
            name = "Title Text",
            type = LayerType.TEXT,
            startMs = 0L,
            endMs = 6000L,
            zIndex = 1,
            textContent = "MotionX",
            colorArgb = 0xFF00E5A0,
            transform = TransformTrack(
                scaleX = AnimatedProperty(
                    1f,
                    listOf(
                        Keyframe(timeMs = 0L, value = 0.5f, easing = CubicBezier.OVERSHOOT),
                        Keyframe(timeMs = 900L, value = 1.15f, easing = CubicBezier.EASE_IN_OUT)
                    )
                ),
                scaleY = AnimatedProperty(
                    1f,
                    listOf(
                        Keyframe(timeMs = 0L, value = 0.5f, easing = CubicBezier.OVERSHOOT),
                        Keyframe(timeMs = 900L, value = 1.15f, easing = CubicBezier.EASE_IN_OUT)
                    )
                )
            )
        )
        val project = MotionProject(
            name = name.ifBlank { "New MotionX" },
            width = ratio.width,
            height = ratio.height,
            fps = fps,
            durationMs = 8000L,
            backgroundColorArgb = bgColor,
            layers = listOf(sampleText)
        )
        repository.saveProject(project)
        refreshProjects()
        openProject(project)
    }

    fun openProject(project: MotionProject) {
        stopPlayback()
        undoStack.clear()
        redoStack.clear()
        _activeProject.value = project
        _selectedLayerId.value = project.layers.firstOrNull()?.id
        _currentTimeMs.value = 0L
    }

    fun closeProject() {
        stopPlayback()
        _activeProject.value?.let { repository.saveProject(it) }
        _activeProject.value = null
        refreshProjects()
    }

    fun deleteProject(projectId: String) {
        repository.deleteProject(projectId)
        refreshProjects()
    }

    private fun updateProject(recordUndo: Boolean = true, transform: (MotionProject) -> MotionProject) {
        val current = _activeProject.value ?: return
        if (recordUndo) {
            if (undoStack.size >= 30) undoStack.removeFirst()
            undoStack.addLast(current)
            redoStack.clear()
        }
        val next = transform(current)
        _activeProject.value = next
        repository.saveProject(next)
    }

    fun undo() {
        val current = _activeProject.value ?: return
        if (undoStack.isEmpty()) return
        redoStack.addLast(current)
        val prev = undoStack.removeLast()
        _activeProject.value = prev
        repository.saveProject(prev)
    }

    fun redo() {
        val current = _activeProject.value ?: return
        if (redoStack.isEmpty()) return
        undoStack.addLast(current)
        val next = redoStack.removeLast()
        _activeProject.value = next
        repository.saveProject(next)
    }

    fun selectLayer(layerId: String?) {
        _selectedLayerId.value = layerId
    }

    fun seekTo(timeMs: Long) {
        val dur = _activeProject.value?.durationMs ?: 8000L
        _currentTimeMs.value = timeMs.coerceIn(0L, dur)
    }

    fun togglePlayback() {
        if (_isPlaying.value) {
            stopPlayback()
        } else {
            val proj = _activeProject.value ?: return
            _isPlaying.value = true
            playbackJob?.cancel()
            playbackJob = viewModelScope.launch {
                val stepMs = (1000L / proj.fps.coerceAtLeast(15))
                while (_isPlaying.value) {
                    val next = _currentTimeMs.value + stepMs
                    if (next >= proj.durationMs) {
                        _currentTimeMs.value = 0L
                    } else {
                        _currentTimeMs.value = next
                    }
                    delay(stepMs)
                }
            }
        }
    }

    fun stopPlayback() {
        _isPlaying.value = false
        playbackJob?.cancel()
    }

    // --- Layer Operations ---
    fun addTextLayer(text: String = "MotionX") {
        val now = _currentTimeMs.value
        updateProject { proj ->
            val layer = Layer(
                name = "Text ${proj.layers.size + 1}",
                type = LayerType.TEXT,
                startMs = now,
                endMs = (now + 4000L).coerceAtMost(proj.durationMs),
                zIndex = (proj.layers.maxOfOrNull { it.zIndex } ?: 0) + 1,
                textContent = text
            )
            _selectedLayerId.value = layer.id
            proj.copy(layers = proj.layers + layer)
        }
    }

    fun addShapeLayer(shape: ShapeType = ShapeType.RECTANGLE) {
        val now = _currentTimeMs.value
        updateProject { proj ->
            val layer = Layer(
                name = "${shape.label} ${proj.layers.size + 1}",
                type = LayerType.SHAPE,
                shapeType = shape,
                colorArgb = 0xFF00C2FF,
                startMs = now,
                endMs = (now + 4000L).coerceAtMost(proj.durationMs),
                zIndex = (proj.layers.maxOfOrNull { it.zIndex } ?: 0) + 1
            )
            _selectedLayerId.value = layer.id
            proj.copy(layers = proj.layers + layer)
        }
    }

    fun addMediaLayer(type: LayerType, uri: String, label: String) {
        val now = _currentTimeMs.value
        updateProject { proj ->
            val layer = Layer(
                name = label,
                type = type,
                mediaUri = uri,
                startMs = now,
                endMs = (now + 5000L).coerceAtMost(proj.durationMs),
                zIndex = (proj.layers.maxOfOrNull { it.zIndex } ?: 0) + 1
            )
            _selectedLayerId.value = layer.id
            proj.copy(layers = proj.layers + layer)
        }
    }

    fun addAudioTrack(uri: String, name: String) {
        updateProject { proj ->
            val track = AudioTrack(
                name = name,
                uri = uri,
                startMs = 0L,
                endMs = proj.durationMs
            )
            proj.copy(audioTracks = proj.audioTracks + track)
        }
    }

    fun addBeatMarker() {
        val now = _currentTimeMs.value
        updateProject { proj ->
            val marker = BeatMarker(timeMs = now, label = "B${proj.beatMarkers.size + 1}")
            proj.copy(beatMarkers = (proj.beatMarkers + marker).sortedBy { it.timeMs })
        }
    }

    fun splitSelectedLayerAtPlayhead() {
        val targetId = _selectedLayerId.value ?: return
        val now = _currentTimeMs.value
        updateProject { proj ->
            val layer = proj.layers.firstOrNull { it.id == targetId } ?: return@updateProject proj
            if (now <= layer.startMs + 100L || now >= layer.endMs - 100L) return@updateProject proj
            val left = layer.copy(endMs = now)
            val right = layer.copy(
                id = UUID.randomUUID().toString(),
                name = "${layer.name} (2)",
                startMs = now
            )
            proj.copy(layers = proj.layers.map { if (it.id == targetId) left else it } + right)
        }
    }

    fun duplicateSelectedLayer() {
        val targetId = _selectedLayerId.value ?: return
        updateProject { proj ->
            val layer = proj.layers.firstOrNull { it.id == targetId } ?: return@updateProject proj
            val copy = layer.copy(
                id = UUID.randomUUID().toString(),
                name = "${layer.name} Copy",
                zIndex = (proj.layers.maxOfOrNull { it.zIndex } ?: 0) + 1
            )
            _selectedLayerId.value = copy.id
            proj.copy(layers = proj.layers + copy)
        }
    }

    fun deleteSelectedLayer() {
        val targetId = _selectedLayerId.value ?: return
        updateProject { proj ->
            val remaining = proj.layers.filterNot { it.id == targetId }
            _selectedLayerId.value = remaining.firstOrNull()?.id
            proj.copy(layers = remaining)
        }
    }

    fun groupAllVisibleLayers() {
        updateProject { proj ->
            val gid = UUID.randomUUID().toString()
            val groupLayer = Layer(
                id = gid,
                name = "Group ${proj.layers.count { it.type == LayerType.GROUP } + 1}",
                type = LayerType.GROUP,
                startMs = 0L,
                endMs = proj.durationMs,
                zIndex = (proj.layers.maxOfOrNull { it.zIndex } ?: 0) + 1
            )
            val updated = proj.layers.map { if (it.visible && it.groupId == null) it.copy(groupId = gid) else it }
            proj.copy(layers = updated + groupLayer)
        }
    }

    fun updateSelectedLayer(transform: (Layer) -> Layer) {
        val targetId = _selectedLayerId.value ?: return
        updateProject { proj ->
            proj.copy(layers = proj.layers.map { if (it.id == targetId) transform(it) else it })
        }
    }

    // --- Keyframe & Bezier Graph Operations ---
    fun setPropertyValue(propType: TransformPropertyType, value: Float) {
        val now = _currentTimeMs.value
        updateSelectedLayer { layer ->
            val localMs = (now - layer.startMs).coerceAtLeast(0L)
            fun updateAnim(prop: AnimatedProperty): AnimatedProperty {
                if (prop.keyframes.isEmpty()) return prop.copy(baseValue = value)
                val existing = prop.keyframes.indexOfFirst { kotlin.math.abs(it.timeMs - localMs) < 40L }
                return if (existing >= 0) {
                    val list = prop.keyframes.toMutableList()
                    list[existing] = list[existing].copy(value = value)
                    prop.copy(keyframes = list)
                } else {
                    prop.copy(keyframes = (prop.keyframes + Keyframe(timeMs = localMs, value = value)).sortedBy { it.timeMs })
                }
            }
            val t = layer.transform
            val nextT = when (propType) {
                TransformPropertyType.POS_X -> t.copy(posX = updateAnim(t.posX))
                TransformPropertyType.POS_Y -> t.copy(posY = updateAnim(t.posY))
                TransformPropertyType.SCALE_X -> t.copy(scaleX = updateAnim(t.scaleX))
                TransformPropertyType.SCALE_Y -> t.copy(scaleY = updateAnim(t.scaleY))
                TransformPropertyType.ROTATION -> t.copy(rotation = updateAnim(t.rotation))
                TransformPropertyType.OPACITY -> t.copy(opacity = updateAnim(t.opacity))
            }
            layer.copy(transform = nextT)
        }
    }

    fun toggleKeyframe(propType: TransformPropertyType) {
        val now = _currentTimeMs.value
        updateSelectedLayer { layer ->
            val localMs = (now - layer.startMs).coerceAtLeast(0L)
            fun toggleAnim(prop: AnimatedProperty): AnimatedProperty {
                val existing = prop.keyframes.indexOfFirst { kotlin.math.abs(it.timeMs - localMs) < 50L }
                return if (existing >= 0) {
                    prop.copy(keyframes = prop.keyframes.filterIndexed { i, _ -> i != existing })
                } else {
                    val currentVal = AnimationEngine.evaluateProperty(prop, localMs)
                    prop.copy(keyframes = (prop.keyframes + Keyframe(timeMs = localMs, value = currentVal)).sortedBy { it.timeMs })
                }
            }
            val t = layer.transform
            val nextT = when (propType) {
                TransformPropertyType.POS_X -> t.copy(posX = toggleAnim(t.posX))
                TransformPropertyType.POS_Y -> t.copy(posY = toggleAnim(t.posY))
                TransformPropertyType.SCALE_X -> t.copy(scaleX = toggleAnim(t.scaleX))
                TransformPropertyType.SCALE_Y -> t.copy(scaleY = toggleAnim(t.scaleY))
                TransformPropertyType.ROTATION -> t.copy(rotation = toggleAnim(t.rotation))
                TransformPropertyType.OPACITY -> t.copy(opacity = toggleAnim(t.opacity))
            }
            layer.copy(transform = nextT)
        }
    }

    fun updateActiveEasing(propType: TransformPropertyType, bezier: CubicBezier) {
        val now = _currentTimeMs.value
        updateSelectedLayer { layer ->
            val localMs = (now - layer.startMs).coerceAtLeast(0L)
            fun updateEase(prop: AnimatedProperty): AnimatedProperty {
                if (prop.keyframes.isEmpty()) return prop
                val sorted = prop.keyframes.sortedBy { it.timeMs }.toMutableList()
                val idx = sorted.indexOfLast { it.timeMs <= localMs }.coerceAtLeast(0)
                sorted[idx] = sorted[idx].copy(easing = bezier)
                return prop.copy(keyframes = sorted)
            }
            val t = layer.transform
            val nextT = when (propType) {
                TransformPropertyType.POS_X -> t.copy(posX = updateEase(t.posX))
                TransformPropertyType.POS_Y -> t.copy(posY = updateEase(t.posY))
                TransformPropertyType.SCALE_X -> t.copy(scaleX = updateEase(t.scaleX))
                TransformPropertyType.SCALE_Y -> t.copy(scaleY = updateEase(t.scaleY))
                TransformPropertyType.ROTATION -> t.copy(rotation = updateEase(t.rotation))
                TransformPropertyType.OPACITY -> t.copy(opacity = updateEase(t.opacity))
            }
            layer.copy(transform = nextT)
        }
    }

    // --- Effects & Presets ---
    fun addEffect(type: EffectType) {
        updateSelectedLayer { layer ->
            if (layer.effects.any { it.type == type }) return@updateSelectedLayer layer
            layer.copy(effects = layer.effects + LayerEffect(type = type))
        }
    }

    fun removeEffect(effectId: String) {
        updateSelectedLayer { layer ->
            layer.copy(effects = layer.effects.filterNot { it.id == effectId })
        }
    }

    fun toggleEffect(effectId: String) {
        updateSelectedLayer { layer ->
            layer.copy(effects = layer.effects.map { if (it.id == effectId) it.copy(enabled = !it.enabled) else it })
        }
    }

    fun updateEffectParam(effectId: String, key: String, value: Float) {
        updateSelectedLayer { layer ->
            layer.copy(
                effects = layer.effects.map { eff ->
                    if (eff.id == effectId) eff.copy(params = eff.params + (key to value)) else eff
                }
            )
        }
    }

    fun exportSelectedLayerPresetJson(): String? {
        val layer = _activeProject.value?.layers?.firstOrNull { it.id == _selectedLayerId.value } ?: return null
        val pkg = PresetPackage(
            presetName = "${layer.name} Preset",
            transform = layer.transform,
            effects = layer.effects,
            blendMode = layer.blendMode
        )
        return repository.encodePreset(pkg)
    }

    fun importPresetJsonToSelectedLayer(rawJson: String): Boolean {
        val preset = repository.decodePreset(rawJson) ?: return false
        updateSelectedLayer { layer ->
            layer.copy(
                transform = preset.transform,
                effects = preset.effects,
                blendMode = preset.blendMode
            )
        }
        return true
    }

    // --- Export MP4 ---
    fun startExport(settings: ExportSettings) {
        val proj = _activeProject.value ?: return
        stopPlayback()
        _exportProgress.value = 0f
        _exportResultMessage.value = null
        viewModelScope.launch {
            val result = exporter.exportToMp4(proj, settings) { p ->
                _exportProgress.value = p
            }
            _exportProgress.value = null
            _exportResultMessage.value = result.fold(
                onSuccess = { path -> "Exported successfully to: $path" },
                onFailure = { err -> "Export failed: ${err.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    fun clearExportMessage() {
        _exportResultMessage.value = null
    }
}
