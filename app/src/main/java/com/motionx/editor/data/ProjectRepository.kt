package com.motionx.editor.data

import android.content.Context
import com.motionx.editor.model.MotionProject
import com.motionx.editor.model.PresetPackage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class ProjectRepository(context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val projectsDir = File(context.filesDir, "motionx_projects").apply { mkdirs() }

    fun loadAllProjects(): List<MotionProject> {
        return projectsDir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { file ->
                try {
                    json.decodeFromString<MotionProject>(file.readText())
                } catch (_: Exception) {
                    null
                }
            }
            ?.sortedByDescending { it.lastModifiedMs }
            ?: emptyList()
    }

    fun saveProject(project: MotionProject) {
        val updated = project.copy(lastModifiedMs = System.currentTimeMillis())
        val file = File(projectsDir, "${updated.id}.json")
        file.writeText(json.encodeToString(updated))
    }

    fun deleteProject(projectId: String) {
        File(projectsDir, "$projectId.json").delete()
    }

    fun encodePreset(preset: PresetPackage): String = json.encodeToString(preset)

    fun decodePreset(raw: String): PresetPackage? {
        return try {
            json.decodeFromString<PresetPackage>(raw)
        } catch (_: Exception) {
            null
        }
    }
}
