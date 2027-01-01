package com.motionx.editor.ui.screens

import android.opengl.GLSurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.motionx.editor.export.ExportSettings
import com.motionx.editor.gl.MotionGLRenderer
import com.motionx.editor.model.LayerType
import com.motionx.editor.model.ShapeType
import com.motionx.editor.ui.components.InspectorPanel
import com.motionx.editor.ui.components.TimelinePanel
import com.motionx.editor.ui.theme.*
import com.motionx.editor.viewmodel.EditorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit
) {
    val project by viewModel.activeProject.collectAsState()
    val selectedLayerId by viewModel.selectedLayerId.collectAsState()
    val currentTimeMs by viewModel.currentTimeMs.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val exportProgress by viewModel.exportProgress.collectAsState()
    val exportMessage by viewModel.exportResultMessage.collectAsState()

    val currentProject = project ?: return
    val selectedLayer = currentProject.layers.firstOrNull { it.id == selectedLayerId }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var showAddMenu by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showPresetDialog by remember { mutableStateOf(false) }
    var presetText by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.addMediaLayer(LayerType.IMAGE, it.toString(), "Image") }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.addMediaLayer(LayerType.VIDEO, it.toString(), "Video Clip") }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.addAudioTrack(it.toString(), "Audio Track") }
    }

    val renderer = remember { MotionGLRenderer(context) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    LaunchedEffect(currentProject, currentTimeMs) {
        renderer.project = currentProject
        renderer.currentTimeMs = currentTimeMs
        glViewRef?.requestRender()
    }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PanelDark),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                title = {
                    Text(
                        text = currentProject.name,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.undo() }) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = TextPrimary)
                    }
                    IconButton(onClick = { viewModel.redo() }) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = TextPrimary)
                    }
                    IconButton(onClick = {
                        presetText = viewModel.exportSelectedLayerPresetJson() ?: ""
                        showPresetDialog = true
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = "Presets", tint = AccentCyan)
                    }
                    Button(
                        onClick = { showExportDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = BgDark),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 6.dp).height(34.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // 1. OpenGL ES 3.0 Real-time Preview Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f)
                    .background(BgDark)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                val aspect = (currentProject.width.toFloat() / currentProject.height.toFloat()).coerceIn(0.4f, 2.2f)
                AndroidView(
                    factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            setEGLContextClientVersion(3)
                            setRenderer(renderer)
                            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                            glViewRef = this
                        }
                    },
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(aspect)
                )
            }

            // 2. Transport & Quick Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardDark)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.togglePlayback() }) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = AccentMint
                    )
                }
                Text(
                    text = "${formatTime(currentTimeMs)} / ${formatTime(currentProject.durationMs)}",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { viewModel.addBeatMarker() }) {
                    Icon(Icons.Filled.Flag, contentDescription = "Beat Marker", tint = AccentAmber)
                }
                IconButton(onClick = { viewModel.groupAllVisibleLayers() }) {
                    Icon(Icons.Filled.GroupWork, contentDescription = "Group", tint = AccentViolet)
                }
                Box {
                    FilledTonalButton(
                        onClick = { showAddMenu = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Layer", fontSize = 12.sp)
                    }
                    DropdownMenu(
                        expanded = showAddMenu,
                        onDismissRequest = { showAddMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Video Clip") },
                            leadingIcon = { Icon(Icons.Filled.Movie, null) },
                            onClick = { showAddMenu = false; videoPicker.launch("video/*") }
                        )
                        DropdownMenuItem(
                            text = { Text("Image") },
                            leadingIcon = { Icon(Icons.Filled.Image, null) },
                            onClick = { showAddMenu = false; imagePicker.launch("image/*") }
                        )
                        DropdownMenuItem(
                            text = { Text("Text Layer") },
                            leadingIcon = { Icon(Icons.Filled.Title, null) },
                            onClick = { showAddMenu = false; viewModel.addTextLayer() }
                        )
                        DropdownMenuItem(
                            text = { Text("Shape (Star/Rect/Circle)") },
                            leadingIcon = { Icon(Icons.Filled.Category, null) },
                            onClick = { showAddMenu = false; viewModel.addShapeLayer(ShapeType.STAR) }
                        )
                        DropdownMenuItem(
                            text = { Text("Audio Track") },
                            leadingIcon = { Icon(Icons.Filled.MusicNote, null) },
                            onClick = { showAddMenu = false; audioPicker.launch("audio/*") }
                        )
                    }
                }
            }

            // 3. Multi-Layer Timeline
            TimelinePanel(
                project = currentProject,
                selectedLayerId = selectedLayerId,
                currentTimeMs = currentTimeMs,
                onSeek = { viewModel.seekTo(it) },
                onSelectLayer = { viewModel.selectLayer(it) },
                onToggleVisibility = { l ->
                    viewModel.selectLayer(l.id)
                    viewModel.updateSelectedLayer { it.copy(visible = !it.visible) }
                },
                onToggleLock = { l ->
                    viewModel.selectLayer(l.id)
                    viewModel.updateSelectedLayer { it.copy(locked = !it.locked) }
                },
                modifier = Modifier.weight(0.28f)
            )

            // 4. Inspector (Transform, Keyframes, Bezier Graph, GLSL Effects, Blend/Mask)
            if (selectedLayer != null) {
                InspectorPanel(
                    layer = selectedLayer,
                    currentTimeMs = currentTimeMs,
                    onSetProperty = { p, v -> viewModel.setPropertyValue(p, v) },
                    onToggleKeyframe = { p -> viewModel.toggleKeyframe(p) },
                    onUpdateEasing = { p, b -> viewModel.updateActiveEasing(p, b) },
                    onAddEffect = { viewModel.addEffect(it) },
                    onRemoveEffect = { viewModel.removeEffect(it) },
                    onToggleEffect = { viewModel.toggleEffect(it) },
                    onUpdateEffectParam = { id, k, v -> viewModel.updateEffectParam(id, k, v) },
                    onUpdateLayer = { viewModel.updateSelectedLayer(it) },
                    onSplit = { viewModel.splitSelectedLayerAtPlayhead() },
                    onDuplicate = { viewModel.duplicateSelectedLayer() },
                    onDelete = { viewModel.deleteSelectedLayer() },
                    modifier = Modifier.weight(0.30f)
                )
            }
        }
    }

    // Export MP4 Dialog
    if (showExportDialog) {
        var exportFps by remember { mutableIntStateOf(currentProject.fps) }
        var scaleFull by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { if (exportProgress == null) showExportDialog = false },
            containerColor = PanelDark,
            title = { Text("Export MP4 Video", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (exportProgress != null) {
                        Text("Rendering GPU shaders & encoding H.264...", color = TextMuted, fontSize = 12.sp)
                        LinearProgressIndicator(
                            progress = { exportProgress ?: 0f },
                            modifier = Modifier.fillMaxWidth(),
                            color = AccentMint
                        )
                        Text("${((exportProgress ?: 0f) * 100).toInt()}%", color = AccentMint, fontWeight = FontWeight.Bold)
                    } else {
                        Text("Resolution", color = TextMuted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = scaleFull,
                                onClick = { scaleFull = true },
                                label = { Text("${currentProject.width}x${currentProject.height}") }
                            )
                            FilterChip(
                                selected = !scaleFull,
                                onClick = { scaleFull = false },
                                label = { Text("720p Fast") }
                            )
                        }
                        Text("FPS", color = TextMuted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60).forEach { f ->
                                FilterChip(
                                    selected = exportFps == f,
                                    onClick = { exportFps = f },
                                    label = { Text("$f FPS") }
                                )
                            }
                        }
                    }
                    exportMessage?.let { msg ->
                        Text(msg, color = AccentMint, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                if (exportProgress == null) {
                    Button(
                        onClick = {
                            val w = if (scaleFull) currentProject.width else (currentProject.width * 0.65f).toInt()
                            val h = if (scaleFull) currentProject.height else (currentProject.height * 0.65f).toInt()
                            viewModel.startExport(ExportSettings(width = w, height = h, fps = exportFps))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = BgDark)
                    ) {
                        Text("Start Export", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                if (exportProgress == null) {
                    TextButton(onClick = {
                        viewModel.clearExportMessage()
                        showExportDialog = false
                    }) { Text("Close") }
                }
            }
        )
    }

    // JSON Preset Import / Export Dialog
    if (showPresetDialog) {
        AlertDialog(
            onDismissRequest = { showPresetDialog = false },
            containerColor = PanelDark,
            title = { Text("MotionX JSON Preset", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Copy this JSON to share effects + keyframes, or paste a preset below:", color = TextMuted, fontSize = 12.sp)
                    OutlinedTextField(
                        value = presetText,
                        onValueChange = { presetText = it },
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        textStyle = LocalTextStyle.current.copy(fontSize = 11.sp)
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(presetText))
                    }) { Text("Copy") }
                    Button(
                        onClick = {
                            viewModel.importPresetJsonToSelectedLayer(presetText)
                            showPresetDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = BgDark)
                    ) { Text("Apply Preset") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showPresetDialog = false }) { Text("Close") }
            }
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    val cs = (ms % 1000) / 10
    return "%02d:%02d.%02d".format(min, sec, cs)
}
