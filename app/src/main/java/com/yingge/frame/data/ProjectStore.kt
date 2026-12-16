package com.yingge.frame.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 本地文件仓库：作品 JSON、项目素材、独立工具产物全部保存在应用私有目录。 */
class ProjectStore(context: Context) {

    private val root = File(context.filesDir, "yingge")
    private val projectsDir = File(root, "projects")
    private val mediaRoot = File(root, "media")
    private val libraryDir = File(root, "library")
    private val assetsDir = File(root, "assets")
    private val assetIndexFile = File(assetsDir, "index.json")
    private val prefs = context.getSharedPreferences("yingge_projects", Context.MODE_PRIVATE)

    init {
        projectsDir.mkdirs()
        mediaRoot.mkdirs()
        libraryDir.mkdirs()
        assetsDir.mkdirs()
    }

    fun projectFile(id: String) = File(projectsDir, "$id.json")

    /** 最后一次打开/新建的画布 id，用于冷启动后恢复当前画布（Home → Agent 对应它）。 */
    fun lastOpenedProjectId(): String? = prefs.getString("last_opened_project_id", null)

    fun setLastOpenedProjectId(id: String?) {
        prefs.edit().apply {
            if (id.isNullOrBlank()) remove("last_opened_project_id") else putString("last_opened_project_id", id)
        }.apply()
    }

    fun mediaDir(projectId: String) = File(mediaRoot, projectId).apply { mkdirs() }

    fun mediaFile(projectId: String, name: String?): File? =
        name?.takeIf { it.isNotBlank() }?.let { File(mediaDir(projectId), it) }

    fun libraryFile(name: String): File = File(libraryDir, name)

    fun libraryFiles(): List<File> =
        libraryDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun deleteLibraryFile(name: String): Boolean = File(libraryDir, name).delete()

    suspend fun readAssetIndex(): String? = withContext(Dispatchers.IO) {
        assetIndexFile.takeIf { it.exists() }?.readText()
    }

    suspend fun writeAssetIndex(text: String) = withContext(Dispatchers.IO) {
        val tmp = File(assetsDir, "index.tmp")
        tmp.writeText(text)
        tmp.renameTo(assetIndexFile)
    }

    suspend fun listProjects(): List<Project> = withContext(Dispatchers.IO) {
        projectsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.mapNotNull { runCatching { Project.fromJson(JSONObject(it.readText())) }.getOrNull() }
            ?.sortedByDescending { it.updatedAt }
            ?: emptyList()
    }

    suspend fun load(id: String): Project? = withContext(Dispatchers.IO) {
        val file = projectFile(id)
        if (!file.exists()) return@withContext null
        runCatching { Project.fromJson(JSONObject(file.readText())) }.getOrNull()
    }

    suspend fun save(project: Project) = withContext(Dispatchers.IO) {
        val tmp = File(projectsDir, "${project.id}.tmp")
        tmp.writeText(project.toJson().toString())
        tmp.renameTo(projectFile(project.id))
    }

    suspend fun delete(projectId: String) = withContext(Dispatchers.IO) {
        projectFile(projectId).delete()
        mediaDir(projectId).deleteRecursively()
    }

    suspend fun saveMedia(projectId: String, name: String, bytes: ByteArray): File =
        withContext(Dispatchers.IO) {
            val target = File(mediaDir(projectId), name)
            target.writeBytes(bytes)
            target
        }

    suspend fun copyMediaFromUri(projectId: String, uri: Uri, context: Context, ext: String): File =
        withContext(Dispatchers.IO) {
            val name = "${UUID.randomUUID().toString().take(8)}.$ext"
            val target = File(mediaDir(projectId), name)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            } ?: throw IllegalStateException("无法读取所选文件")
            target
        }

    suspend fun saveLibrary(name: String, bytes: ByteArray): File =
        withContext(Dispatchers.IO) {
            val target = File(libraryDir, name)
            target.writeBytes(bytes)
            target
        }

    suspend fun copyLibraryFromUri(uri: Uri, context: Context, ext: String): File =
        withContext(Dispatchers.IO) {
            val name = "${System.currentTimeMillis()}.$ext"
            val target = File(libraryDir, name)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            } ?: throw IllegalStateException("无法读取所选文件")
            target
        }
}
