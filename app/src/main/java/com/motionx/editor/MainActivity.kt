package com.motionx.editor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.motionx.editor.ui.screens.EditorScreen
import com.motionx.editor.ui.screens.HomeScreen
import com.motionx.editor.ui.theme.MotionXTheme
import com.motionx.editor.viewmodel.EditorViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MotionXTheme {
                val activeProject by viewModel.activeProject.collectAsState()
                val projects by viewModel.projects.collectAsState()

                if (activeProject == null) {
                    HomeScreen(
                        projects = projects,
                        onCreateProject = { name, ratio, fps, bg ->
                            viewModel.createProject(name, ratio, fps, bg)
                        },
                        onOpenProject = { viewModel.openProject(it) },
                        onDeleteProject = { viewModel.deleteProject(it) }
                    )
                } else {
                    EditorScreen(
                        viewModel = viewModel,
                        onBack = { viewModel.closeProject() }
                    )
                }
            }
        }
    }
}
