package com.yingge.frame.ui.canvas

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yingge.frame.FrameApp
import com.yingge.frame.data.CanvasNode
import com.yingge.frame.data.NodeStatus
import com.yingge.frame.data.NodeType
import com.yingge.frame.data.Project
import com.yingge.frame.ui.components.EmptyHint
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.MediaPlaybackDialog
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SelectChip
import com.yingge.frame.ui.components.TypeIcon
import com.yingge.frame.ui.components.YinggeTextField
import com.yingge.frame.ui.components.tint
import com.yingge.frame.ui.theme.Amber
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.Ink
import com.yingge.frame.ui.theme.InkElevated
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Stroke
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanvasScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    val project by app.repo.current.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    if (project == null) {
        NoProjectCanvas(onBack = onBack)
        return
    }
    val p = project!!

    val density = LocalDensity.current
    var scale by remember(p.id) { mutableStateOf(1f) }
    var offset by remember(p.id) { mutableStateOf(Offset.Zero) }
    var selectedId by remember(p.id) { mutableStateOf<String?>(null) }
    var editingId by remember(p.id) { mutableStateOf<String?>(null) }
    var playNodeId by remember(p.id) { mutableStateOf<String?>(null) }
    var linkSourceId by remember(p.id) { mutableStateOf<String?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var addAt by remember { mutableStateOf(Offset(80f, 120f)) }
    var showMenu by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var pendingImportType by remember { mutableStateOf<NodeType?>(null) }
    var audioTargetId by remember { mutableStateOf<String?>(null) }
    var showFinalCut by remember(p.id) { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val type = pendingImportType
        pendingImportType = null
        if (uri != null && type != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri)
                val fallback = when (type) {
                    NodeType.IMAGE -> "jpg"
                    NodeType.VIDEO -> "mp4"
                    else -> "mp3"
                }
                app.repo.addAssetFromUri(type, uri, mediaExt(mime, fallback))
            }
        }
    }

    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val target = audioTargetId
        audioTargetId = null
        if (uri != null && target != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri)
                app.repo.attachMediaToNode(target, uri, mediaExt(mime, "mp3"))
            }
        }
    }

    var exportName by remember { mutableStateOf("yingge-project.json") }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val current = app.repo.current.value
            if (current != null) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(current.toJson().toString(2).toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    Toast.makeText(context, "项目 JSON 已导出（素材不包含在内）", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }
        val wDp = NODE_WIDTH_DP
        val anchorHDp = NODE_ANCHOR_HEIGHT_DP

        fun screenOf(node: CanvasNode): Offset = Offset(
            node.x * density.density * scale + offset.x,
            node.y * density.density * scale + offset.y
        )

        LaunchedEffect(p.id) {
            val minX = p.nodes.minOfOrNull { it.x } ?: 0f
            val minY = p.nodes.minOfOrNull { it.y } ?: 0f
            offset = Offset(
                with(density) { 24.dp.toPx() } - minX * density.density,
                with(density) { 132.dp.toPx() } - minY * density.density
            )
        }

        // 1. 背景：网格 + 手势
        Canvas(Modifier.fillMaxSize()) {
            val spacing = 28.dp.toPx() * scale
            if (spacing > 12f) {
                var x = ((offset.x % spacing) + spacing) % spacing
                while (x < size.width) {
                    drawLine(
                        Color.White.copy(alpha = 0.035f),
                        Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f
                    )
                    x += spacing
                }
                var y = ((offset.y % spacing) + spacing) % spacing
                while (y < size.height) {
                    drawLine(
                        Color.White.copy(alpha = 0.035f),
                        Offset(0f, y), Offset(size.width, y), strokeWidth = 1f
                    )
                    y += spacing
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(p.id) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(0.35f, 2.6f)
                        val focus = (centroid - offset) / scale
                        offset = centroid - focus * newScale + pan
                        scale = newScale
                    }
                }
                .pointerInput(p.id) {
                    detectTapGestures(
                        onTap = {
                            selectedId = null
                            linkSourceId = null
                        },
                        onDoubleTap = { tap ->
                            addAt = Offset(
                                (tap.x - offset.x) / (scale * density.density) - wDp / 2,
                                (tap.y - offset.y) / (scale * density.density) - 90f
                            )
                            showAddSheet = true
                        }
                    )
                }
        )

        // 2. 连线
        val selected = p.nodes.firstOrNull { it.id == selectedId }
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 1.4.dp.toPx()
            p.edges.forEach { edge ->
                val from = p.nodes.firstOrNull { it.id == edge.from } ?: return@forEach
                val to = p.nodes.firstOrNull { it.id == edge.to } ?: return@forEach
                val a = screenOf(from).let {
                    Offset(it.x + wDp * density.density * scale, it.y + anchorHDp / 2 * density.density * scale)
                }
                val b = screenOf(to).let {
                    Offset(it.x, it.y + anchorHDp / 2 * density.density * scale)
                }
                val highlight = edge.from == selectedId || edge.to == selectedId
                val color = if (highlight) Cyan else Color(0xFF8B5CF6).copy(alpha = 0.65f)
                val dx = max(60f * density.density, abs(b.x - a.x) * 0.45f)
                val path = Path().apply {
                    moveTo(a.x, a.y)
                    cubicTo(a.x + dx, a.y, b.x - dx, b.y, b.x, b.y)
                }
                drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = if (highlight) stroke * 1.6f else stroke,
                    cap = StrokeCap.Round
                ))
                drawCircle(color, radius = 3f * density.density, center = a)
                val arrow = Path().apply {
                    moveTo(b.x, b.y)
                    lineTo(b.x - 7f * density.density, b.y - 4f * density.density)
                    lineTo(b.x - 7f * density.density, b.y + 4f * density.density)
                    close()
                }
                drawPath(arrow, color)
            }
        }

        // 3. 节点层（整层缩放；只组合视口内节点）
        Box(Modifier.fillMaxSize().clipToBounds()) {
            Box(
                Modifier
                    .size(8000.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
            ) {
                val margin = 280f
                val leftCanvas = (-offset.x) / (scale * density.density) - margin
                val rightCanvas = (screenW - offset.x) / (scale * density.density) + margin
                val topCanvas = (-offset.y) / (scale * density.density) - margin
                val bottomCanvas = (screenH - offset.y) / (scale * density.density) + margin
                val visible = p.nodes
                    .filter { it.x in leftCanvas..rightCanvas && it.y in topCanvas..bottomCanvas }
                    .sortedBy { it.id == selectedId }

                visible.forEach { node ->
                    Box(
                        Modifier
                            .offset(x = node.x.dp, y = node.y.dp)
                            .pointerInput(node.id, scale) {
                                detectDragGestures(
                                    onDragStart = { selectedId = node.id },
                                    onDrag = { change, drag ->
                                        change.consume()
                                        val cur = app.repo.nodeById(node.id) ?: return@detectDragGestures
                                        app.repo.updateNode(
                                            cur.copy(
                                                x = cur.x + drag.x / (scale * density.density),
                                                y = cur.y + drag.y / (scale * density.density)
                                            )
                                        )
                                    }
                                )
                            }
                    ) {
                        CanvasNodeCard(
                            node = node,
                            selected = node.id == selectedId,
                            mediaFile = app.repo.mediaFile(p.id, node.mediaName),
                            linkMode = linkSourceId != null && linkSourceId != node.id,
                            onTap = {
                                if (linkSourceId != null) {
                                    val src = linkSourceId
                                    if (src != null && src != node.id) {
                                        app.repo.connect(src, node.id)
                                        linkSourceId = null
                                        selectedId = node.id
                                    }
                                } else {
                                    selectedId = node.id
                                }
                            },
                            onDoubleTap = {
                                selectedId = node.id
                                editingId = node.id
                            },
                            onPlay = { playNodeId = node.id },
                            onOpenVersions = {
                                selectedId = node.id
                                editingId = node.id
                            }
                        )
                    }
                }
            }
        }

        // 4. 顶部栏
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton(Icons.Outlined.ArrowBack, "返回", onClick = onBack)
            Spacer(Modifier.width(8.dp))
            GlassCard(
                modifier = Modifier.weight(1f),
                corner = 14.dp,
                onClick = { showRename = true }
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            p.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${p.nodes.size} 节点 · ${p.edges.size} 连线 · 本地保存",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                    Icon(Icons.Outlined.Edit, null, tint = TextTertiary, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            Box {
                RoundIconButton(Icons.Outlined.MoreVert, "菜单", onClick = { showMenu = true })
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = Surface2
                ) {
                    DropdownMenuItem(
                        text = { Text("重命名", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = TextSecondary) },
                        onClick = { showMenu = false; showRename = true }
                    )
                    DropdownMenuItem(
                        text = { Text("导入图片", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Upload, null, tint = TextSecondary) },
                        onClick = {
                            showMenu = false
                            pendingImportType = NodeType.IMAGE
                            importLauncher.launch("image/*")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("导入视频", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Upload, null, tint = TextSecondary) },
                        onClick = {
                            showMenu = false
                            pendingImportType = NodeType.VIDEO
                            importLauncher.launch("video/*")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("导入音频", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Upload, null, tint = TextSecondary) },
                        onClick = {
                            showMenu = false
                            pendingImportType = NodeType.AUDIO
                            importLauncher.launch("audio/*")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("自动整理", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.GridView, null, tint = TextSecondary) },
                        onClick = {
                            showMenu = false
                            autoLayout(p, app)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("合成成片", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Movie, null, tint = TextSecondary) },
                        onClick = {
                            showMenu = false
                            showFinalCut = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("导出项目 JSON", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Download, null, tint = TextSecondary) },
                        onClick = {
                            showMenu = false
                            exportName = "${p.name}.json"
                            exportLauncher.launch(exportName)
                        }
                    )
                }
            }
        }

        // 5. 右侧缩放
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ZoomButton("+") { scale = (scale * 1.25f).coerceAtMost(2.6f) }
            ZoomButton("−") { scale = (scale / 1.25f).coerceAtLeast(0.35f) }
            ZoomButton("⤢") {
                scope.launch {
                    if (p.nodes.isNotEmpty()) {
                        val minX = p.nodes.minOf { it.x }
                        val minY = p.nodes.minOf { it.y }
                        val maxX = p.nodes.maxOf { it.x } + wDp
                        val maxY = p.nodes.maxOf { it.y } + anchorHDp
                        val contentW = (maxX - minX) * density.density
                        val contentH = (maxY - minY) * density.density
                        val s = min(
                            (screenW - 48 * density.density) / max(contentW, 1f),
                            (screenH - 320 * density.density) / max(contentH, 1f)
                        ).coerceIn(0.4f, 1.1f)
                        scale = s
                        offset = Offset(
                            (screenW - contentW * s) / 2 - minX * density.density * s,
                            (screenH - contentH * s) / 2 - minY * density.density * s
                        )
                    } else {
                        scale = 1f
                        offset = Offset(with(density) { 24.dp.toPx() }, with(density) { 132.dp.toPx() })
                    }
                }
            }
        }

        // 6. 底部操作
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (linkSourceId != null) {
                GlassCard(corner = 12.dp) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(6.dp).background(Cyan, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "点击目标节点完成连线",
                            style = MaterialTheme.typography.labelMedium,
                            color = Cyan
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "取消",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier.clickable { linkSourceId = null }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (selected != null) {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selected.type.isGenerator) {
                        if (selected.status == NodeStatus.RUNNING) {
                            ActionChip(Icons.Outlined.Stop, "停止", Amber) {
                                app.repo.cancelNode(selected.id)
                            }
                        } else {
                            ActionChip(Icons.Outlined.PlayArrow, "运行", Cyan) {
                                app.repo.runNode(selected.id)
                            }
                        }
                    }
                    ActionChip(Icons.Outlined.Link, "连线", TextPrimary) {
                        linkSourceId = selected.id
                    }
                    ActionChip(Icons.Outlined.Edit, "编辑", TextPrimary) {
                        editingId = selected.id
                    }
                    ActionChip(Icons.Outlined.Delete, "删除", Pink) {
                        app.repo.removeNode(selected.id)
                        selectedId = null
                    }
                }
            }

            Row(
                Modifier
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val addNew: (NodeType) -> Unit = { type ->
                    val cx = (screenW / 2 - offset.x) / (scale * density.density) - wDp / 2
                    val cy = (screenH / 2 - offset.y) / (scale * density.density) - 90f
                    val node = CanvasNode(
                        type = type,
                        x = cx,
                        y = cy,
                        title = defaultTitleFor(type)
                    )
                    app.repo.addNode(node)
                    selectedId = node.id
                    editingId = node.id
                }
                AddChip(NodeType.TEXT, addNew)
                AddChip(NodeType.IMAGE_GEN, addNew)
                AddChip(NodeType.VIDEO_GEN, addNew)
                AddChip(NodeType.TTS, addNew)
                AddChip(NodeType.STT, addNew)
                AddChip(NodeType.AUDIO, addNew)
                Box(
                    Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(Cyan.copy(alpha = 0.9f), Violet.copy(alpha = 0.9f))))
                        .clickable { showFinalCut = true }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Movie, null, tint = Ink, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("合成成片", style = MaterialTheme.typography.labelMedium, color = Ink, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Surface1.copy(alpha = 0.9f))
                        .border(1.dp, Stroke, RoundedCornerShape(12.dp))
                        .clickable {
                            pendingImportType = NodeType.IMAGE
                            importLauncher.launch("image/*")
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Upload, null, tint = Violet, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("导入", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }
            }
        }

        // 空画布提示
        if (p.nodes.isEmpty()) {
            Box(Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
                EmptyHint(
                    title = "一块空画布",
                    desc = "双击画布添加节点，或点下方的类型；\n连接文字 → 画面 → 视频，就得到一条短片。",
                    icon = Icons.Outlined.Tune
                )
            }
        }

        if (editingId != null) {
            val editing = p.nodes.firstOrNull { it.id == editingId }
            if (editing != null) {
                NodeEditorSheet(
                    node = editing,
                    projectId = p.id,
                    onDismiss = { editingId = null },
                    onSave = { updated -> app.repo.updateNode(updated) },
                    onRun = {
                        app.repo.runNode(editing.id)
                    },
                    onStop = { app.repo.cancelNode(editing.id) },
                    onDelete = {
                        app.repo.removeNode(editing.id)
                        editingId = null
                        if (selectedId == editing.id) selectedId = null
                    },
                    onPickAudio = {
                        audioTargetId = editing.id
                        audioLauncher.launch("audio/*")
                    },
                    onSelectVersion = { vid -> app.repo.selectVersion(editing.id, vid) },
                    onSaveAsset = { updated ->
                        app.repo.updateNode(updated)
                        val ok = app.repo.saveNodeToLibrary(updated.id)
                        Toast.makeText(
                            context,
                            if (ok) "已存入资产库" else "当前节点还没有可保存的内容",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }

        playNodeId?.let { id ->
            val playing = p.nodes.firstOrNull { it.id == id }
            if (playing != null) {
                MediaPlaybackDialog(
                    title = playing.title,
                    video = playing.type == NodeType.VIDEO || playing.type == NodeType.VIDEO_GEN,
                    file = app.repo.mediaFile(p.id, playing.mediaName),
                    url = playing.mediaUrl,
                    onDismiss = { playNodeId = null }
                )
            }
        }

        if (showAddSheet) {
            val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showAddSheet = false },
                sheetState = addSheetState,
                containerColor = Surface1
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp)
                ) {
                    Text("添加节点", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "节点会放在你双击的位置",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    Spacer(Modifier.height(14.dp))
                    val options = listOf(
                        NodeType.TEXT to "写故事、分镜或提示词",
                        NodeType.IMAGE_GEN to "调用云端模型生成画面",
                        NodeType.VIDEO_GEN to "文生视频 / 图生视频",
                        NodeType.TTS to "文本合成语音",
                        NodeType.STT to "本地音频转文字"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { (type, desc) ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                corner = 14.dp,
                                onClick = {
                                    val node = CanvasNode(
                                        type = type,
                                        x = addAt.x,
                                        y = addAt.y,
                                        title = defaultTitleFor(type)
                                    )
                                    app.repo.addNode(node)
                                    showAddSheet = false
                                    selectedId = node.id
                                    editingId = node.id
                                }
                            ) {
                                Row(
                                    Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(type.tint().copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TypeIcon(type, size = 16.dp)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(type.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(desc, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showFinalCut) {
            FinalCutSheet(project = p, onDismiss = { showFinalCut = false })
        }

        if (showRename) {
            var name by remember { mutableStateOf(p.name) }
            AlertDialog(
                onDismissRequest = { showRename = false },
                containerColor = Surface1,
                title = { Text("重命名作品", color = TextPrimary) },
                text = {
                    YinggeTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "作品名",
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showRename = false
                        scope.launch { app.repo.renameProject(p.id, name) }
                    }) { Text("保存", color = Violet) }
                },
                dismissButton = {
                    TextButton(onClick = { showRename = false }) { Text("取消", color = TextSecondary) }
                }
            )
        }
    }
}

@Composable
private fun NoProjectCanvas(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.Outlined.ArrowBack, "返回", onClick = onBack)
        }
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EmptyHint(
                title = "还没有打开作品",
                desc = "先新建一块画布，把文字、画面和声音连起来。",
                icon = Icons.Outlined.GridView
            )
            NeonButton(
                "新建画布",
                icon = Icons.Outlined.Add,
                modifier = Modifier.width(180.dp)
            ) {
                scope.launch {
                    app.repo.createProject("未命名作品")
                }
            }
        }
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(InkElevated.copy(alpha = 0.9f))
            .border(1.dp, Stroke, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = TextPrimary, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun ZoomButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(InkElevated.copy(alpha = 0.9f))
            .border(1.dp, Stroke, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ActionChip(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Surface1.copy(alpha = 0.92f))
            .border(1.dp, Stroke, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
    }
}

@Composable
private fun AddChip(type: NodeType, onAdd: (NodeType) -> Unit) {
    Box(
        Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Surface1.copy(alpha = 0.9f))
            .border(1.dp, Stroke, RoundedCornerShape(12.dp))
            .clickable { onAdd(type) }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypeIcon(type, size = 14.dp)
            Spacer(Modifier.width(5.dp))
            Text(type.label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        }
    }
}

private fun autoLayout(project: Project, app: FrameApp) {
    val indeg = project.nodes.associate { n ->
        n.id to project.edges.count { it.to == n.id }
    }.toMutableMap()
    val level = mutableMapOf<String, Int>()
    val queue = ArrayDeque(project.nodes.filter { (indeg[it.id] ?: 0) == 0 }.map { it.id })
    queue.forEach { level[it] = 0 }
    while (queue.isNotEmpty()) {
        val id = queue.removeFirst()
        val l = level[id] ?: 0
        project.edges.filter { it.from == id }.forEach { e ->
            indeg[e.to] = (indeg[e.to] ?: 1) - 1
            level[e.to] = max(level[e.to] ?: 0, l + 1)
            if ((indeg[e.to] ?: 0) <= 0) queue.addLast(e.to)
        }
    }
    project.nodes.forEach { if (it.id !in level) level[it.id] = 0 }
    val counters = mutableMapOf<Int, Int>()
    project.nodes.forEach { node ->
        val l = level[node.id] ?: 0
        val row = counters.getOrDefault(l, 0)
        counters[l] = row + 1
        app.repo.updateNode(node.copy(x = 80f + l * 260f, y = 130f + row * 220f))
    }
}
