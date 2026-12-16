package com.yingge.frame.ui.canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yingge.frame.FrameApp
import com.yingge.frame.data.Project
import com.yingge.frame.ui.components.GlassCard
import com.yingge.frame.ui.components.NeonButton
import com.yingge.frame.ui.components.NewProjectDialog
import com.yingge.frame.ui.components.ProjectCard
import com.yingge.frame.ui.components.RenameDialog
import com.yingge.frame.ui.theme.GradPrimary
import com.yingge.frame.ui.theme.Ink
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import kotlinx.coroutines.launch

/** 底部「画布」Tab：项目集合，可新建画布或点开任意作品进入编辑器。 */
@Composable
fun CanvasListScreen(onOpenCanvas: () -> Unit) {
    val app = LocalContext.current.applicationContext as FrameApp
    val projects by app.repo.projects.collectAsStateWithLifecycle()
    val current by app.repo.current.collectAsStateWithLifecycle()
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
                Column(Modifier.weight(1f)) {
                    Text(
                        "画布",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "${projects.size} 个画布 · 点开即可继续编排",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(GradPrimary))
                        .clickable { showNew = true }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Add, null, tint = Ink, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "新建画布",
                        style = MaterialTheme.typography.labelLarge,
                        color = Ink,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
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
                        Text("还没有画布", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "新建一块画布，把文字、画面和声音连起来",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary
                        )
                        Spacer(Modifier.height(16.dp))
                        NeonButton("新建画布", icon = Icons.Outlined.Add, modifier = Modifier.width(180.dp)) {
                            showNew = true
                        }
                    }
                }
            }
        } else {
            items(projects, key = { it.id }) { project ->
                ProjectCard(
                    project = project,
                    coverFile = app.repo.mediaFile(project.id, project.coverName),
                    isCurrent = current?.id == project.id,
                    onClick = {
                        scope.launch {
                            app.repo.openProject(project.id)
                            onOpenCanvas()
                        }
                    },
                    onRename = { renameTarget = project },
                    onDuplicate = { scope.launch { app.repo.duplicateProject(project.id) } },
                    onDelete = { deleteTarget = project }
                )
            }
        }
    }

    if (showNew) {
        NewProjectDialog(
            defaultName = "画布 ${projects.size + 1}",
            title = "新建画布",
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
            title = { Text("删除画布？", color = TextPrimary) },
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
