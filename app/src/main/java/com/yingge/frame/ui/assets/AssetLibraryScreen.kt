package com.yingge.frame.ui.assets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.yingge.frame.FrameApp
import com.yingge.frame.data.AssetItem
import com.yingge.frame.data.AssetKind
import com.yingge.frame.data.Project
import com.yingge.frame.ui.components.AudioPlayerBar
import com.yingge.frame.ui.components.AudioUrlPlayerBar
import com.yingge.frame.ui.components.GhostButton
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SelectChip
import com.yingge.frame.ui.components.VideoPreview
import com.yingge.frame.ui.components.VideoThumb
import com.yingge.frame.ui.components.VideoUrlPreview
import com.yingge.frame.ui.components.YinggeTextField
import com.yingge.frame.ui.theme.Amber
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.Ink
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Stroke
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AssetLibraryScreen(onOpenCanvas: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    val assets by app.assets.assets.collectAsStateWithLifecycle()
    val projects by app.repo.projects.collectAsStateWithLifecycle()
    val currentProject by app.repo.current.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val builtin = app.assets.builtinAudio

    var query by rememberSaveable { mutableStateOf("") }
    var kindFilter by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<AssetItem?>(null) }
    var deleteTarget by remember { mutableStateOf<AssetItem?>(null) }
    var pendingAdd by remember { mutableStateOf<AssetItem?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { importFromUri(context, app, uri) }
                    .onSuccess { toast(it) }
                    .onFailure { toast(it.message ?: "导入失败") }
            }
        }
    }

    LaunchedEffect(Unit) {
        app.assets.refresh()
        app.repo.refreshProjects()
    }

    val all = remember(assets, builtin) { assets + builtin }
    val selected = selectedId?.let { id -> all.firstOrNull { it.id == id } }
    val selectedFile = selected?.let { remember(it.id, it.storage, it.fileName) { it.resolveFile(app.store) } }
    val selectedProjectName = selected?.let { item ->
        projects.firstOrNull { it.id == item.projectId }?.name ?: item.projectName
    }

    val kind = AssetKind.entries.firstOrNull { it.name == kindFilter }
    fun matches(item: AssetItem): Boolean {
        if (kind != null && item.kind != kind) return false
        if (favoritesOnly && !item.favorite) return false
        val q = query.trim()
        if (q.isEmpty()) return true
        return item.name.contains(q, ignoreCase = true) ||
            item.prompt.contains(q, ignoreCase = true) ||
            item.text.contains(q, ignoreCase = true) ||
            item.projectName.contains(q, ignoreCase = true)
    }

    val filteredAssets = assets.filter { matches(it) }
    val filteredBuiltin = if (favoritesOnly || (kind != null && kind != AssetKind.AUDIO)) {
        emptyList()
    } else {
        builtin.filter { matches(it) }
    }

    fun addToCurrent(item: AssetItem) {
        val project = app.repo.current.value
        if (project == null) {
            pendingAdd = item
            return
        }
        scope.launch {
            val node = app.repo.addAssetToCurrentCanvas(item)
            if (node == null) {
                toast("素材文件不可用，无法加入画布")
            } else {
                toast("已加入「${project.name}」画布")
                selectedId = null
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Violet.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.PermMedia, null, tint = Violet, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("资产库", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text(
                        "${assets.size} 个素材 · ${builtin.size} 个官方音色 · 全部保存在本机",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
                GhostButton(
                    "导入",
                    icon = Icons.Outlined.UploadFile,
                    height = 38.dp
                ) { importLauncher.launch("*/*") }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                AssetSearchField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectChip("全部", kindFilter.isEmpty()) { kindFilter = "" }
                    AssetKind.entries.forEach { k ->
                        SelectChip(k.label, kindFilter == k.name) { kindFilter = k.name }
                    }
                    SelectChip("收藏", favoritesOnly) { favoritesOnly = !favoritesOnly }
                }
            }
        }

        if (filteredBuiltin.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("官方音色", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "百炼 CosyVoice · 可直接作参考音频",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredBuiltin, key = { it.id }) { item ->
                            BuiltinAudioCard(item) { selectedId = item.id }
                        }
                    }
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        favoritesOnly -> "收藏素材"
                        kind != null -> kind.label
                        else -> "全部素材"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${filteredAssets.size} 个",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
                Spacer(Modifier.weight(1f))
                if (assets.isNotEmpty()) {
                    Text(
                        "工具产物自动入库",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }

        if (filteredAssets.isEmpty() && filteredBuiltin.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                GlassCard(corner = 20.dp) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Outlined.PermMedia, null, tint = Violet, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (assets.isEmpty()) "资产库还是空的" else "没有匹配的素材",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "工具生成会自动入库；画布节点里也可以点「存入资产库」。",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary
                        )
                        Spacer(Modifier.height(14.dp))
                        GhostButton(
                            "导入本地素材",
                            icon = Icons.Outlined.UploadFile,
                            modifier = Modifier.width(180.dp)
                        ) { importLauncher.launch("*/*") }
                    }
                }
            }
        } else {
            items(filteredAssets, key = { it.id }) { item ->
                val file = remember(item.id, item.storage, item.fileName) {
                    item.resolveFile(app.store)
                }
                val source = sourceLabel(item, projects)
                AssetCard(
                    item = item,
                    file = file,
                    source = source,
                    onClick = { selectedId = item.id },
                    onFavorite = { app.assets.toggleFavorite(item.id) }
                )
            }
        }
    }

    if (selected != null) {
        AssetDetailSheet(
            item = selected,
            file = selectedFile,
            source = selectedProjectName.orEmpty().ifBlank { sourceLabel(selected, projects) },
            currentProjectName = currentProject?.name,
            onDismiss = { selectedId = null },
            onAdd = { addToCurrent(selected) },
            onToggleFavorite = { app.assets.toggleFavorite(selected.id) },
            onRename = { renameTarget = selected },
            onDelete = { deleteTarget = selected }
        )
    }

    renameTarget?.let { target ->
        RenameAssetDialog(
            initial = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                app.assets.rename(target.id, name)
                renameTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        DeleteAssetDialog(
            item = target,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                app.assets.delete(target.id)
                if (selectedId == target.id) selectedId = null
                deleteTarget = null
            }
        )
    }

    pendingAdd?.let { item ->
        ProjectPickerDialog(
            item = item,
            projects = projects,
            onDismiss = { pendingAdd = null },
            onPick = { project ->
                scope.launch {
                    app.repo.openProject(project.id)
                    val node = app.repo.addAssetToCurrentCanvas(item)
                    pendingAdd = null
                    selectedId = null
                    if (node == null) {
                        toast("素材文件不可用，无法加入画布")
                    } else {
                        toast("已加入「${project.name}」画布")
                        onOpenCanvas()
                    }
                }
            },
            onCreate = {
                scope.launch {
                    val project = app.repo.createProject("资产项目")
                    val node = app.repo.addAssetToCurrentCanvas(item)
                    pendingAdd = null
                    selectedId = null
                    if (node == null) {
                        toast("素材文件不可用，无法加入画布")
                    } else {
                        toast("已加入「${project.name}」画布")
                        onOpenCanvas()
                    }
                }
            }
        )
    }
}

@Composable
private fun AssetSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .clip(shape)
            .background(Surface2.copy(alpha = 0.55f))
            .border(1.dp, Stroke.copy(alpha = 0.9f), shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, null, tint = TextTertiary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
            if (value.isEmpty()) {
                Text(
                    "搜索名称、提示词、转写文本或来源作品",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                cursorBrush = SolidColor(Cyan),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Outlined.Close, "清空", tint = TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun BuiltinAudioCard(item: AssetItem, onClick: () -> Unit) {
    GlassCard(modifier = Modifier.width(202.dp), corner = 14.dp, onClick = onClick) {
        Row(
            Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .background(Cyan.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.MusicNote, null, tint = Cyan, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "试听 · 加入画布",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun AssetCard(
    item: AssetItem,
    file: File?,
    source: String,
    onClick: () -> Unit,
    onFavorite: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 16.dp, onClick = onClick) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.12f)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1B1730), Color(0xFF101A24))
                        )
                    )
            ) {
                when (item.kind) {
                    AssetKind.IMAGE -> {
                        val model: Any? = file ?: item.mediaUrl
                        if (model != null) {
                            AsyncImage(
                                model = model,
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            AssetPlaceholder(Icons.Outlined.Image, item.kind.tint())
                        }
                    }

                    AssetKind.VIDEO -> {
                        if (file != null) {
                            VideoThumb(file, Modifier.fillMaxSize())
                        } else {
                            AssetPlaceholder(Icons.Outlined.Movie, item.kind.tint())
                            if (!item.mediaUrl.isNullOrBlank()) {
                                PlayBadge(Modifier.align(Alignment.Center))
                            }
                        }
                    }

                    AssetKind.AUDIO -> AudioArtwork(item)
                    AssetKind.TEXT -> TextArtwork(item.text)
                }

                KindBadge(item.kind, Modifier.align(Alignment.TopStart).padding(8.dp))
                if (!item.builtin) {
                    IconButton(
                        onClick = onFavorite,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(30.dp)
                            .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                    ) {
                        Icon(
                            if (item.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            if (item.favorite) "取消收藏" else "收藏",
                            tint = if (item.favorite) Amber else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                if (item.kind == AssetKind.VIDEO && item.duration > 0) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            "${item.duration}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
            Column(Modifier.padding(10.dp)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    source,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AssetPlaceholder(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint.copy(alpha = 0.65f), modifier = Modifier.size(34.dp))
    }
}

@Composable
private fun PlayBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(36.dp)
            .background(Color.Black.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Outlined.PlayArrow, "播放", tint = Color.White, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun AudioArtwork(item: AssetItem) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(42.dp)
                    .background(Amber.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.MusicNote, null, tint = Amber, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(7, 14, 20, 11, 24, 16, 9, 18, 26, 13, 8, 17).forEach { h ->
                    Box(
                        Modifier
                            .width(3.dp)
                            .height(h.dp)
                            .background(Amber.copy(alpha = 0.55f), RoundedCornerShape(2.dp))
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                if (item.text.isBlank()) "音频素材" else item.text.take(18),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

@Composable
private fun TextArtwork(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(16.dp)) {
            Icon(
                Icons.Outlined.Notes,
                null,
                tint = Violet.copy(alpha = 0.8f),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text.trim().ifBlank { "文本素材" },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun KindBadge(kind: AssetKind, modifier: Modifier = Modifier) {
    val tint = kind.tint()
    Row(
        modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color.Black.copy(alpha = 0.48f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            when (kind) {
                AssetKind.IMAGE -> Icons.Outlined.Image
                AssetKind.VIDEO -> Icons.Outlined.Movie
                AssetKind.AUDIO -> Icons.Outlined.MusicNote
                AssetKind.TEXT -> Icons.Outlined.Notes
            },
            null,
            tint = tint,
            modifier = Modifier.size(11.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(kind.label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

private fun AssetKind.tint(): Color = when (this) {
    AssetKind.IMAGE -> Cyan
    AssetKind.VIDEO -> Pink
    AssetKind.AUDIO -> Amber
    AssetKind.TEXT -> Violet
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssetDetailSheet(
    item: AssetItem,
    file: File?,
    source: String,
    currentProjectName: String?,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val canAdd = item.text.isNotBlank() || file != null || !item.mediaUrl.isNullOrBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Surface1,
        dragHandle = { Text("　", Modifier.padding(6.dp)) }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KindBadge(item.kind)
                Spacer(Modifier.weight(1f))
                if (!item.builtin) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (item.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            if (item.favorite) "取消收藏" else "收藏",
                            tint = if (item.favorite) Amber else TextSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, "关闭", tint = TextSecondary)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                item.name,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "${source.ifBlank { "资产库" }} · ${formatDate(item.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            Spacer(Modifier.height(14.dp))

            when (item.kind) {
                AssetKind.IMAGE -> {
                    val model: Any? = file ?: item.mediaUrl
                    if (model != null) {
                        AsyncImage(
                            model = model,
                            contentDescription = item.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black)
                        )
                    } else {
                        MissingMediaCard("图片文件已丢失")
                    }
                }

                AssetKind.VIDEO -> {
                    when {
                        file != null -> VideoPreview(
                            file = file,
                            modifier = Modifier.fillMaxWidth().height(220.dp)
                        )
                        !item.mediaUrl.isNullOrBlank() -> VideoUrlPreview(
                            url = item.mediaUrl,
                            modifier = Modifier.fillMaxWidth().height(220.dp)
                        )
                        else -> MissingMediaCard("视频文件已丢失")
                    }
                }

                AssetKind.AUDIO -> {
                    when {
                        file != null -> {
                            AudioPlayerBar(file = file, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "本地音频 · 可直接作为画布音频节点或参考音频",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                        !item.mediaUrl.isNullOrBlank() -> AudioUrlPlayerBar(
                            url = item.mediaUrl,
                            label = item.name,
                            modifier = Modifier.fillMaxWidth()
                        )
                        else -> MissingMediaCard("音频文件已丢失")
                    }
                }

                AssetKind.TEXT -> {
                    GlassCard(corner = 14.dp) {
                        SelectionContainer {
                            Text(
                                item.text.ifBlank { "（空文本）" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            val meta = buildList {
                add("来源" to source.ifBlank { "资产库" })
                add("创建时间" to formatDate(item.createdAt))
                if (item.model.isNotBlank()) add("模型" to item.model)
                if (item.size.isNotBlank()) add("尺寸" to item.size)
                if (item.resolution.isNotBlank()) add("分辨率" to item.resolution)
                if (item.duration > 0) add("时长" to "${item.duration} 秒")
                if (item.voice.isNotBlank()) add("音色" to item.voice)
            }
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Surface2.copy(alpha = 0.55f))
                        .padding(12.dp)
                ) {
                    meta.forEachIndexed { index, (label, value) ->
                        if (index > 0) Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary,
                                modifier = Modifier.width(76.dp)
                            )
                            Text(
                                value,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (item.prompt.isNotBlank() && item.kind != AssetKind.TEXT &&
                !(item.kind == AssetKind.AUDIO && item.text.isNotBlank() && item.prompt == item.text)
            ) {
                Spacer(Modifier.height(14.dp))
                CopyTextSection("提示词", item.prompt)
            }
            if (item.text.isNotBlank() && item.kind == AssetKind.AUDIO) {
                Spacer(Modifier.height(14.dp))
                CopyTextSection("配音文本", item.text)
            }

            Spacer(Modifier.height(18.dp))
            NeonButton(
                if (currentProjectName != null) "加入「$currentProjectName」画布" else "选择作品加入",
                icon = Icons.Outlined.Add,
                modifier = Modifier.fillMaxWidth(),
                enabled = canAdd,
                onClick = onAdd
            )
            if (!item.builtin) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(
                        if (item.favorite) "已收藏" else "收藏",
                        icon = if (item.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        modifier = Modifier.weight(1f)
                    ) { onToggleFavorite() }
                    GhostButton(
                        "重命名",
                        icon = Icons.Outlined.Edit,
                        modifier = Modifier.weight(1f)
                    ) { onRename() }
                }
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Delete, null, tint = Pink, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("从资产库删除", color = Pink)
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Text(
                    "官方音色资产，可直接加入画布作为参考音频使用。",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun CopyTextSection(title: String, text: String) {
    val context = LocalContext.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = {
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    cm.setPrimaryClip(ClipData.newPlainText("影格资产", text))
                    Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Outlined.ContentCopy, "复制", tint = TextTertiary, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        GlassCard(corner = 12.dp) {
            SelectionContainer {
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun MissingMediaCard(text: String) {
    GlassCard(corner = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.PermMedia, null, tint = TextTertiary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = TextTertiary)
        }
    }
}

@Composable
private fun RenameAssetDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("重命名素材", color = TextPrimary) },
        text = {
            YinggeTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = "素材名称",
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }) { Text("保存", color = Violet) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = TextSecondary) }
        }
    )
}

@Composable
private fun DeleteAssetDialog(
    item: AssetItem,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("从资产库删除？", color = TextPrimary) },
        text = {
            Text(
                when (item.storage) {
                    "library" -> "「${item.name}」的资产库文件副本会被删除；已经放进画布的素材不受影响。"
                    "project" -> "只移除资产库里的这条引用，不会删除来源作品中的原素材。"
                    else -> "只会删除资产库里的这条记录。"
                },
                color = TextSecondary
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("删除", color = Pink) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = TextSecondary) }
        }
    )
}

@Composable
private fun ProjectPickerDialog(
    item: AssetItem,
    projects: List<Project>,
    onDismiss: () -> Unit,
    onPick: (Project) -> Unit,
    onCreate: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("加入哪个作品？", color = TextPrimary) },
        text = {
            Column {
                Text(
                    "「${item.name}」会复制到所选作品的画布中。",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Column(
                    Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    projects.forEach { project ->
                        GlassCard(
                            corner = 12.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onPick(project) }
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.Widgets,
                                    null,
                                    tint = Violet,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        project.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${project.nodes.size} 个节点",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextTertiary
                                    )
                                }
                            }
                        }
                    }
                    if (projects.isEmpty()) {
                        Text(
                            "还没有作品，可以直接新建一个资产项目。",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCreate) {
                Icon(Icons.Outlined.Add, null, tint = Violet, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("新建作品并加入", color = Violet)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = TextSecondary) }
        }
    )
}

private fun sourceLabel(item: AssetItem, projects: List<Project>): String {
    if (item.builtin) return "官方音色"
    return when (item.source) {
        "tool" -> "原子工具"
        "import" -> "本地导入"
        "canvas" -> projects.firstOrNull { it.id == item.projectId }?.name
            ?: item.projectName.ifBlank { "画布生成" }
        else -> "素材"
    }
}

private fun formatDate(ts: Long): String {
    if (ts <= 0) return "官方素材"
    return SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ts))
}

private suspend fun importFromUri(
    context: Context,
    app: FrameApp,
    uri: Uri
): String {
    val mime = context.contentResolver.getType(uri)
    val display = displayName(context, uri)
    val kind = AssetKind.fromMime(mime) ?: AssetKind.fromFileName(display)
        ?: throw IllegalArgumentException("只支持图片、视频、音频或 txt 文本")

    if (kind == AssetKind.TEXT) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("无法读取文本")
        if (bytes.size > 2_000_000) throw IllegalArgumentException("文本不能超过 2MB")
        val text = bytes.toString(Charsets.UTF_8)
        if (text.isBlank()) throw IllegalArgumentException("文本内容为空")
        app.assets.recordImportedText(display.substringBeforeLast('.'), text)
        return "已导入文本资产"
    }

    val file = app.store.copyLibraryFromUri(uri, context, extensionOf(mime, kind))
    app.assets.recordImported(
        file = file,
        kind = kind,
        name = display.substringBeforeLast('.').ifBlank { file.nameWithoutExtension }
    )
    return "已导入资产库"
}

private fun displayName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) {
            val name = cursor.getString(idx)
            if (!name.isNullOrBlank()) return name
        }
    }
    return uri.lastPathSegment ?: "asset"
}

private fun extensionOf(mime: String?, kind: AssetKind): String {
    val m = mime?.lowercase().orEmpty()
    return when {
        m.contains("jpeg") -> "jpg"
        m.contains("png") -> "png"
        m.contains("webp") -> "webp"
        m.contains("quicktime") -> "mov"
        m.contains("mp4") -> "mp4"
        m.contains("mpeg") -> "mp3"
        m.contains("wav") -> "wav"
        m.contains("m4a") -> "m4a"
        m.contains("aac") -> "aac"
        m.contains("ogg") -> "ogg"
        else -> kind.defaultExtension
    }
}
