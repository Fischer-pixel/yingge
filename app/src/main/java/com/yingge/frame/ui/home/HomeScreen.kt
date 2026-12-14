package com.yingge.frame.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.yingge.frame.FrameApp
import com.yingge.frame.data.Project
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.SectionHeader
import com.yingge.frame.ui.components.SelectChip
import com.yingge.frame.ui.components.YinggeTextField
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.GradPrimary
import com.yingge.frame.ui.theme.GradWarm
import com.yingge.frame.ui.theme.Ink
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Template(val id: String, val name: String, val desc: String, val accent: Color)

private val templates = listOf(
    Template("storyboard", "短剧分镜", "梗概 → 画面 → 视频", Violet),
    Template("character", "角色三视图", "一致性角色设定", Cyan),
    Template("talking", "口播视频", "文案 → 配音", Pink)
)

@Composable
fun HomeScreen(
    onOpenCanvas: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val app = LocalContext.current.applicationContext as FrameApp
    val projects by app.repo.projects.collectAsStateWithLifecycle()
    val skills by app.skills.skills.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showNew by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Project?>(null) }
    var deleteTarget by remember { mutableStateOf<Project?>(null) }

    LaunchedEffect(Unit) { app.repo.refreshProjects() }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(GradPrimary)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("影", color = Ink, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "影格",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Black
                    )
                    Text("一格一镜，一画成片", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
                IconButton(onClick = onOpenSkills) {
                    Icon(Icons.Outlined.Extension, "技能", tint = TextSecondary)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, "设置", tint = TextSecondary)
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            HeroCard(
                onNew = { showNew = true },
                onAgent = onOpenAgent
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                SectionHeader("从模板开始", "点一下就能得到一条可运行的画布链路")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    templates.forEach { t ->
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            corner = 16.dp,
                            onClick = {
                                scope.launch {
                                    app.repo.createProject(t.name, t.id)
                                    onOpenCanvas()
                                }
                            }
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Box(
                                    Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(t.accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (t.id == "talking") Icons.Outlined.ChatBubbleOutline else Icons.Outlined.Widgets,
                                        null, tint = t.accent, modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(t.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text(t.desc, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                            }
                        }
                    }
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            GlassCard(corner = 18.dp, onClick = onOpenSkills) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Violet.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Extension, null, tint = Violet, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Agent 技能库", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            "已安装 ${skills.count { it.installed }} 个 · 支持导入自定义技能",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                    Text("管理", style = MaterialTheme.typography.labelMedium, color = Violet)
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionHeader(
                "我的作品",
                "${projects.size} 个本地作品 · 素材只存在这台设备"
            )
        }

        if (projects.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                GlassCard(corner = 20.dp) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Outlined.Widgets, null, tint = Violet, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("还没有作品", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "新建一块画布，把文字、画面、声音连成一条片子",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary
                        )
                        Spacer(Modifier.height(16.dp))
                        NeonButton("新建作品", icon = Icons.Outlined.Add, modifier = Modifier.width(180.dp)) {
                            showNew = true
                        }
                    }
                }
            }
        } else {
            items(projects, key = { it.id }) { p ->
                ProjectCard(
                    project = p,
                    coverFile = app.repo.mediaFile(p.id, p.coverName),
                    onClick = {
                        scope.launch {
                            app.repo.openProject(p.id)
                            onOpenCanvas()
                        }
                    },
                    onRename = { renameTarget = p },
                    onDuplicate = { scope.launch { app.repo.duplicateProject(p.id) } },
                    onDelete = { deleteTarget = p }
                )
            }
        }
    }

    if (showNew) {
        NewProjectDialog(
            defaultName = "作品 ${projects.size + 1}",
            onDismiss = { showNew = false },
            onCreate = { name, template ->
                showNew = false
                scope.launch {
                    app.repo.createProject(name, template)
                    onOpenCanvas()
                }
            }
        )
    }

    renameTarget?.let { target ->
        RenameDialog(
            initial = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                scope.launch { app.repo.renameProject(target.id, name) }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = Surface1,
            title = { Text("删除作品？", color = TextPrimary) },
            text = {
                Text(
                    "「${target.name}」及其本地素材会一并删除，无法恢复。",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch { app.repo.deleteProject(target.id) }
                }) { Text("删除", color = Pink) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun HeroCard(onNew: () -> Unit, onAgent: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF241A4D), Color(0xFF10202E), Color(0xFF16101F))))
            .padding(20.dp)
    ) {
        Box(
            Modifier
                .size(140.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(listOf(Color(0x558B5CF6), Color.Transparent)),
                    CircleShape
                )
        )
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("MOBILE AI STUDIO", style = MaterialTheme.typography.labelSmall, color = Cyan)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "把一句话\n变成一部短剧",
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "节点画布 · Agent 编排 · 生图生视频配音转写，全部在一个手机 App 里",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeonButton("新建作品", icon = Icons.Outlined.Add, modifier = Modifier.weight(1f), onClick = onNew)
                Box(
                    Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onAgent),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, null, tint = Cyan, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("让 Agent 来", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: Project,
    coverFile: java.io.File?,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 18.dp, onClick = onClick) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1B1730), Color(0xFF101A24))
                        )
                    )
            ) {
                if (coverFile != null) {
                    AsyncImage(
                        model = coverFile,
                        contentDescription = project.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Outlined.Widgets, null,
                        tint = Violet.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(32.dp)
                            .align(Alignment.Center)
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Outlined.MoreVert, "更多",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menu,
                        onDismissRequest = { menu = false },
                        containerColor = Surface2
                    ) {
                        DropdownMenuItem(
                            text = { Text("重命名", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = TextSecondary) },
                            onClick = { menu = false; onRename() }
                        )
                        DropdownMenuItem(
                            text = { Text("复制", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.Widgets, null, tint = TextSecondary) },
                            onClick = { menu = false; onDuplicate() }
                        )
                        DropdownMenuItem(
                            text = { Text("删除", color = Pink) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = Pink) },
                            onClick = { menu = false; onDelete() }
                        )
                    }
                }
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        "${project.nodes.size} 节点",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
            Column(Modifier.padding(12.dp)) {
                Text(
                    project.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    formatTime(project.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun NewProjectDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var template by remember { mutableStateOf("blank") }
    val options = listOf(
        "blank" to "空白画布",
        "storyboard" to "短剧分镜",
        "character" to "角色三视图",
        "talking" to "口播视频"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("新建作品", color = TextPrimary) },
        text = {
            Column {
                YinggeTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "作品名",
                    placeholder = "给这部片子起个名字",
                    singleLine = true
                )
                Spacer(Modifier.height(14.dp))
                Text("起始模板", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (id, label) ->
                                SelectChip(label, template == id, Modifier.weight(1f)) { template = id }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name.ifBlank { defaultName }, template) }) {
                Text("创建并打开", color = Violet)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = TextSecondary) }
        }
    )
}

@Composable
private fun RenameDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("重命名", color = TextPrimary) },
        text = {
            YinggeTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = "作品名",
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

private fun formatTime(ts: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ts))
