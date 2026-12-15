package com.yingge.frame.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * 全局资产库。索引存在 filesDir/yingge/assets/index.json。
 *
 * 画布生成结果默认只登记引用（storage=project），不复制文件；
 * 用户点「存入资产库」时才复制到 library，之后删除来源作品也不会丢。
 */
class AssetRepository(
    private val store: ProjectStore,
    private val scope: CoroutineScope
) {

    private val _assets = MutableStateFlow<List<AssetItem>>(emptyList())
    val assets: StateFlow<List<AssetItem>> = _assets.asStateFlow()

    private val mutex = Mutex()
    private var loaded = false

    /** 官方 CosyVoice 试听音色，作为资产库里的固定音频资产。 */
    val builtinAudio: List<AssetItem> = BUILTIN_AUDIO_ASSETS.mapIndexed { index, audio ->
        AssetItem(
            id = "builtin-audio-$index",
            kind = AssetKind.AUDIO,
            name = "${audio.name} · ${audio.tag}",
            storage = "url",
            mediaUrl = audio.url,
            builtin = true,
            source = "builtin",
            projectName = "百炼 CosyVoice",
            createdAt = 0L,
            updatedAt = 0L
        )
    }

    init {
        scope.launch { ensureLoaded() }
    }

    suspend fun refresh() {
        ensureLoaded()
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            val raw = store.readAssetIndex()
            val parsed = raw?.let { parseIndex(it) }
            val validIndex = raw != null && parsed != null && (parsed.isNotEmpty() || raw.contains("\"assets\""))
            val items = if (validIndex) parsed!! else migrate()
            if (!validIndex) persist(items)
            _assets.value = sort(items)
            loaded = true
        }
    }

    // ---------------- 写入 ----------------

    fun recordToolOutput(
        file: File,
        kind: AssetKind,
        name: String,
        model: String = "",
        prompt: String = "",
        size: String = "",
        resolution: String = "",
        duration: Int = 0,
        voice: String = "",
        text: String = ""
    ) {
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val existing = _assets.value.firstOrNull {
                    it.storage == "library" && it.fileName == file.name && it.source == "tool"
                }
                val now = System.currentTimeMillis()
                val item = (existing ?: AssetItem(
                    kind = kind,
                    name = name.ifBlank { file.nameWithoutExtension },
                    storage = "library",
                    fileName = file.name,
                    source = "tool",
                    createdAt = file.lastModified().takeIf { it > 0 } ?: now
                )).copy(
                    kind = kind,
                    name = existing?.name ?: name.ifBlank { file.nameWithoutExtension },
                    fileName = file.name,
                    model = model,
                    prompt = prompt,
                    size = size,
                    resolution = resolution,
                    duration = duration,
                    voice = voice,
                    text = text,
                    updatedAt = now
                )
                commit(replaceOrAdd(_assets.value, item))
            }
        }
    }

    fun recordImported(file: File, kind: AssetKind, name: String) {
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val now = System.currentTimeMillis()
                val item = AssetItem(
                    kind = kind,
                    name = name.ifBlank { file.nameWithoutExtension },
                    storage = "library",
                    fileName = file.name,
                    source = "import",
                    createdAt = file.lastModified().takeIf { it > 0 } ?: now,
                    updatedAt = now
                )
                commit(replaceOrAdd(_assets.value, item))
            }
        }
    }

    fun recordImportedText(name: String, text: String) {
        if (text.isBlank()) return
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val item = AssetItem(
                    kind = AssetKind.TEXT,
                    name = name.ifBlank { text.trim().take(18) },
                    storage = "text",
                    text = text,
                    source = "import"
                )
                commit(_assets.value + item)
            }
        }
    }

    /** 原子工具转写出来的文本。 */
    fun recordToolText(name: String, text: String, model: String = "") {
        if (text.isBlank()) return
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val item = AssetItem(
                    kind = AssetKind.TEXT,
                    name = name.ifBlank { text.trim().take(18) },
                    storage = "text",
                    text = text,
                    source = "tool",
                    model = model
                )
                commit(_assets.value + item)
            }
        }
    }

    /**
     * 登记一个画布节点版本。
     * copyToLibrary=true 时复制一份到资产库，作为手动保存，来源作品删除后仍保留。
     */
    fun recordCanvasVersion(
        projectId: String,
        projectName: String,
        nodeId: String,
        nodeType: NodeType,
        nodeTitle: String,
        version: NodeAssetVersion,
        copyToLibrary: Boolean = false
    ) {
        val kind = AssetKind.fromNodeType(nodeType) ?: return
        if (version.mediaName.isNullOrBlank() && version.mediaUrl.isNullOrBlank() && kind != AssetKind.TEXT) return
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val existing = _assets.value.firstOrNull {
                    it.projectId == projectId && it.originVersionId == version.id
                }
                val now = System.currentTimeMillis()
                var storage = when {
                    !version.mediaName.isNullOrBlank() -> "project"
                    !version.mediaUrl.isNullOrBlank() -> "url"
                    else -> "text"
                }
                var fileName = version.mediaName
                var mediaUrl = version.mediaUrl

                if (copyToLibrary && existing?.storage != "library" && version.mediaName != null) {
                    val src = store.mediaFile(projectId, version.mediaName)
                    if (src?.exists() == true) {
                        val copiedName = "asset-${UUID.randomUUID().toString().take(8)}-${src.name}"
                        store.saveLibrary(copiedName, src.readBytes())
                        storage = "library"
                        fileName = copiedName
                        mediaUrl = null
                    }
                } else if (existing?.storage == "library") {
                    storage = "library"
                    fileName = existing.fileName
                    mediaUrl = null
                } else if (copyToLibrary && kind == AssetKind.TEXT) {
                    storage = "text"
                }

                val item = (existing ?: AssetItem(
                    kind = kind,
                    name = canvasName(nodeTitle, version.prompt, version.mediaName),
                    storage = storage,
                    fileName = fileName,
                    projectId = projectId,
                    projectName = projectName,
                    mediaUrl = if (storage == "url") mediaUrl else null,
                    text = version.text,
                    source = "canvas",
                    originNodeId = nodeId,
                    originVersionId = version.id,
                    createdAt = version.createdAt.takeIf { it > 0 } ?: now
                )).copy(
                    kind = kind,
                    storage = storage,
                    fileName = fileName,
                    projectId = projectId,
                    projectName = projectName,
                    mediaUrl = if (storage == "url") mediaUrl else null,
                    text = version.text,
                    source = "canvas",
                    originNodeId = nodeId,
                    originVersionId = version.id,
                    updatedAt = now,
                    model = version.model,
                    prompt = version.prompt,
                    size = version.size,
                    resolution = version.resolution,
                    duration = version.duration,
                    voice = version.voice
                )
                commit(replaceOrAdd(_assets.value, item))
            }
        }
    }

    /** 登记画布文本节点 / 转写结果；同一节点只保留一条文本资产。 */
    fun recordCanvasText(
        projectId: String,
        projectName: String,
        nodeId: String,
        nodeTitle: String,
        text: String,
        model: String = "",
        copyToLibrary: Boolean = false
    ) {
        if (text.isBlank()) return
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val existing = _assets.value.firstOrNull {
                    it.projectId == projectId && it.originNodeId == nodeId && it.kind == AssetKind.TEXT
                }
                val now = System.currentTimeMillis()
                val storage = if (copyToLibrary || existing?.storage == "text") "text" else "project"
                val item = (existing ?: AssetItem(
                    kind = AssetKind.TEXT,
                    name = canvasName(nodeTitle, text, null),
                    storage = storage,
                    projectId = projectId,
                    projectName = projectName,
                    text = text,
                    source = "canvas",
                    originNodeId = nodeId,
                    createdAt = now
                )).copy(
                    kind = AssetKind.TEXT,
                    storage = storage,
                    projectId = projectId,
                    projectName = projectName,
                    text = text,
                    source = "canvas",
                    originNodeId = nodeId,
                    updatedAt = now,
                    model = model.ifBlank { existing?.model.orEmpty() }
                )
                commit(replaceOrAdd(_assets.value, item))
            }
        }
    }

    /** 画布里直接导入的素材也登记进资产库，但仍引用作品本地文件。 */
    fun recordProjectFile(
        projectId: String,
        projectName: String,
        kind: AssetKind,
        nodeId: String,
        nodeTitle: String,
        fileName: String,
        source: String = "import"
    ) {
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val existing = _assets.value.firstOrNull {
                    it.storage == "project" && it.projectId == projectId && it.fileName == fileName
                }
                val now = System.currentTimeMillis()
                val item = (existing ?: AssetItem(
                    kind = kind,
                    name = nodeTitle.ifBlank { fileName.substringBeforeLast('.') },
                    storage = "project",
                    fileName = fileName,
                    projectId = projectId,
                    projectName = projectName,
                    source = source,
                    originNodeId = nodeId,
                    createdAt = now
                )).copy(
                    kind = kind,
                    storage = "project",
                    fileName = fileName,
                    projectId = projectId,
                    projectName = projectName,
                    source = source,
                    originNodeId = nodeId,
                    updatedAt = now
                )
                commit(replaceOrAdd(_assets.value, item))
            }
        }
    }

    fun touch(id: String) {
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val now = System.currentTimeMillis()
                val items = _assets.value.map {
                    if (it.id == id) it.copy(updatedAt = now) else it
                }
                commit(items)
            }
        }
    }

    fun toggleFavorite(id: String) {
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val now = System.currentTimeMillis()
                val items = _assets.value.map {
                    if (it.id == id) it.copy(favorite = !it.favorite, updatedAt = now) else it
                }
                commit(items)
            }
        }
    }

    fun rename(id: String, name: String) {
        if (name.isBlank()) return
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val now = System.currentTimeMillis()
                val items = _assets.value.map {
                    if (it.id == id) it.copy(name = name.trim(), updatedAt = now) else it
                }
                commit(items)
            }
        }
    }

    fun delete(id: String) {
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val item = _assets.value.firstOrNull { it.id == id } ?: return@withLock
                val remaining = _assets.value.filterNot { it.id == id }
                if (item.storage == "library" && !item.builtin && item.fileName != null) {
                    val stillUsed = remaining.any {
                        it.storage == "library" && it.fileName == item.fileName
                    }
                    if (!stillUsed) store.deleteLibraryFile(item.fileName)
                }
                commit(remaining)
            }
        }
    }

    /** 删除作品时清掉仅引用该作品的资产；已手动复制到资产库的副本保留。 */
    fun removeProjectAssets(projectId: String) {
        scope.launch {
            ensureLoaded()
            mutex.withLock {
                val remaining = _assets.value.filterNot {
                    it.storage == "project" && it.projectId == projectId
                }
                if (remaining.size != _assets.value.size) commit(remaining)
            }
        }
    }

    // ---------------- 内部 ----------------

    private suspend fun commit(items: List<AssetItem>) {
        val sorted = sort(dedupe(items))
        _assets.value = sorted
        persist(sorted)
    }

    private suspend fun persist(items: List<AssetItem>) {
        val arr = JSONArray().also { array -> items.forEach { array.put(it.toJson()) } }
        store.writeAssetIndex(
            JSONObject()
                .put("version", 1)
                .put("assets", arr)
                .toString()
        )
    }

    private fun parseIndex(raw: String): List<AssetItem>? {
        return runCatching<List<AssetItem>?> {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("assets") ?: return@runCatching null
            val list = mutableListOf<AssetItem>()
            for (i in 0 until arr.length()) {
                runCatching { AssetItem.fromJson(arr.getJSONObject(i)) }
                    .getOrNull()?.let { list.add(it) }
            }
            list
        }.getOrNull()
    }

    /** 首次启用资产库：把已有工具产物、作品节点版本和文本脚本补录进来。 */
    private suspend fun migrate(): List<AssetItem> {
        val out = mutableListOf<AssetItem>()

        store.libraryFiles().forEach { file ->
            val kind = AssetKind.fromFileName(file.name) ?: return@forEach
            out.add(
                AssetItem(
                    kind = kind,
                    name = file.nameWithoutExtension,
                    storage = "library",
                    fileName = file.name,
                    source = "tool",
                    createdAt = file.lastModified().takeIf { it > 0 } ?: System.currentTimeMillis(),
                    updatedAt = file.lastModified().takeIf { it > 0 } ?: System.currentTimeMillis()
                )
            )
        }

        store.listProjects().forEach { project ->
            project.nodes.forEach { node ->
                val kind = AssetKind.fromNodeType(node.type)
                if (node.versions.isNotEmpty()) {
                    node.versions.forEach versionLoop@{ version ->
                        val hasFile = version.mediaName != null &&
                            store.mediaFile(project.id, version.mediaName)?.exists() == true
                        val hasUrl = !version.mediaUrl.isNullOrBlank()
                        if (!hasFile && !hasUrl) return@versionLoop
                        out.add(
                            AssetItem(
                                kind = kind ?: AssetKind.IMAGE,
                                name = canvasName(node.title, version.prompt, version.mediaName),
                                storage = if (hasFile) "project" else "url",
                                fileName = if (hasFile) version.mediaName else null,
                                projectId = project.id,
                                projectName = project.name,
                                mediaUrl = if (hasFile) null else version.mediaUrl,
                                text = version.text,
                                source = "canvas",
                                originNodeId = node.id,
                                originVersionId = version.id,
                                createdAt = version.createdAt,
                                updatedAt = version.createdAt,
                                model = version.model,
                                prompt = version.prompt,
                                size = version.size,
                                resolution = version.resolution,
                                duration = version.duration,
                                voice = version.voice
                            )
                        )
                    }
                }
                if (kind == AssetKind.TEXT) {
                    val text = node.text.ifBlank { node.prompt }
                    if (text.isNotBlank()) {
                        out.add(
                            AssetItem(
                                kind = AssetKind.TEXT,
                                name = canvasName(node.title, text, null),
                                storage = "project",
                                projectId = project.id,
                                projectName = project.name,
                                text = text,
                                source = "canvas",
                                originNodeId = node.id,
                                createdAt = node.createdAt,
                                updatedAt = node.createdAt
                            )
                        )
                    }
                }
            }
        }

        return out
    }

    private fun sort(items: List<AssetItem>): List<AssetItem> =
        items.sortedWith(
            compareByDescending<AssetItem> { it.favorite }
                .thenByDescending { it.updatedAt }
        )

    private fun dedupe(items: List<AssetItem>): List<AssetItem> =
        items.distinctBy {
            listOf(
                it.storage,
                it.projectId.orEmpty(),
                it.fileName.orEmpty(),
                it.mediaUrl.orEmpty(),
                it.originVersionId.orEmpty(),
                it.originNodeId.orEmpty(),
                if (it.kind == AssetKind.TEXT) it.text.take(48) else ""
            ).joinToString("|")
        }

    private fun replaceOrAdd(items: List<AssetItem>, item: AssetItem): List<AssetItem> {
        val idx = items.indexOfFirst { it.id == item.id }
        return if (idx >= 0) {
            items.toMutableList().also { it[idx] = item }
        } else {
            items + item
        }
    }

    private fun canvasName(title: String, prompt: String, fileName: String?): String =
        title.trim().ifBlank { prompt.trim().take(22) }
            .ifBlank { fileName?.substringBeforeLast('.') ?: "画布素材" }
}
