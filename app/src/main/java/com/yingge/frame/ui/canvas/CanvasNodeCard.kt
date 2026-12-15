package com.yingge.frame.ui.canvas

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yingge.frame.data.CanvasNode
import com.yingge.frame.data.NodeStatus
import com.yingge.frame.data.NodeType
import com.yingge.frame.ui.components.ImagePreview
import com.yingge.frame.ui.components.StatusPill
import com.yingge.frame.ui.components.TypeIcon
import com.yingge.frame.ui.components.VideoThumb
import com.yingge.frame.ui.components.tint
import com.yingge.frame.ui.theme.Amber
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.Green
import com.yingge.frame.ui.theme.Pink
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.Surface3
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import java.io.File

const val NODE_WIDTH_DP = 200f
const val NODE_ANCHOR_HEIGHT_DP = 196f

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CanvasNodeCard(
    node: CanvasNode,
    selected: Boolean,
    mediaFile: File?,
    linkMode: Boolean,
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onPlay: () -> Unit = {},
    onOpenVersions: () -> Unit = {}
) {
    val tint = node.type.tint()
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .width(NODE_WIDTH_DP.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Surface1.copy(alpha = 0.97f),
                        Color(0xFF0E0E16).copy(alpha = 0.97f)
                    )
                )
            )
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = when {
                    selected -> Violet
                    linkMode -> Cyan.copy(alpha = 0.6f)
                    else -> Surface3.copy(alpha = 0.9f)
                },
                shape = shape
            )
            .combinedClickable(onClick = onTap, onDoubleClick = onDoubleTap)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(tint.copy(alpha = 0.08f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(22.dp)
                    .background(tint.copy(alpha = 0.16f), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                TypeIcon(node.type, size = 13.dp, tint = tint)
            }
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    node.type.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    node.title.ifBlank { "未命名" },
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (node.versions.size > 1) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Cyan.copy(alpha = 0.12f))
                        .clickable(onClick = onOpenVersions)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        "素材版本 ${node.versions.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Cyan,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            when (node.status) {
                NodeStatus.RUNNING -> Box(Modifier.size(7.dp).background(Amber, CircleShape))
                NodeStatus.DONE -> Box(Modifier.size(7.dp).background(Green, CircleShape))
                NodeStatus.ERROR -> Box(Modifier.size(7.dp).background(Color(0xFFF87171), CircleShape))
                else -> Unit
            }
        }

        Box(Modifier.padding(10.dp)) {
            when (node.type) {
                NodeType.IMAGE, NodeType.IMAGE_GEN -> {
                    if (mediaFile != null && mediaFile.exists()) {
                        ImagePreview(
                            file = mediaFile,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Placeholder(
                            tint = tint,
                            text = node.prompt.ifBlank { if (node.type == NodeType.IMAGE_GEN) "双击编辑画面描述" else "空图片节点" },
                            generating = node.status == NodeStatus.RUNNING
                        )
                    }
                }

                NodeType.VIDEO, NodeType.VIDEO_GEN -> {
                    val hasVideo = (mediaFile != null && mediaFile.exists()) || !node.mediaUrl.isNullOrBlank()
                    if (hasVideo) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPlay() }
                        ) {
                            if (mediaFile != null && mediaFile.exists()) {
                                VideoThumb(file = mediaFile, modifier = Modifier.fillMaxSize())
                            } else {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(tint.copy(alpha = 0.10f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            Modifier
                                                .size(34.dp)
                                                .background(Color.Black.copy(alpha = 0.3f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Outlined.PlayArrow, "播放", tint = tint, modifier = Modifier.size(20.dp))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text("点击播放", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                                    }
                                }
                            }
                        }
                    } else {
                        Placeholder(
                            tint = tint,
                            text = node.prompt.ifBlank { if (node.type == NodeType.VIDEO_GEN) "双击编辑视频描述" else "空视频节点" },
                            generating = node.status == NodeStatus.RUNNING,
                            play = true
                        )
                    }
                }

                NodeType.AUDIO, NodeType.TTS -> {
                    val hasAudio = (mediaFile != null && mediaFile.exists()) || !node.mediaUrl.isNullOrBlank()
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(tint.copy(alpha = 0.07f))
                            .clickable(enabled = hasAudio) { onPlay() },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bars = listOf(8, 16, 26, 14, 32, 20, 10, 24, 34, 16, 26, 12, 20, 30, 9, 14)
                            bars.forEach { h ->
                                Box(
                                    Modifier
                                        .width(3.dp)
                                        .height(h.dp)
                                        .background(tint.copy(alpha = 0.65f), RoundedCornerShape(2.dp))
                                )
                            }
                        }
                        if (hasAudio) {
                            Box(
                                Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .size(18.dp)
                                    .background(Color.Black.copy(alpha = 0.35f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.PlayArrow, "播放", tint = tint, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                    if (node.text.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            node.text,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                else -> {
                    Text(
                        node.text.ifBlank { node.prompt }.ifBlank { "双击编辑内容" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (node.text.isBlank() && node.prompt.isBlank()) TextTertiary else TextPrimary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (node.text.isNotBlank() && node.prompt.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            node.prompt,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (node.status != NodeStatus.IDLE) {
                StatusPill(node.status, node.statusText.ifBlank { node.status.name })
            } else if (node.type.isGenerator) {
                Text(
                    node.model.ifBlank { if (node.type == NodeType.IMAGE_GEN) "Wan" else if (node.type == NodeType.VIDEO_GEN) "Wan Video" else "Qwen" },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 1
                )
            } else {
                Text("双击编辑", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            }
            Spacer(Modifier.weight(1f))
            if (node.type.isGenerator) {
                Box(
                    Modifier
                        .size(22.dp)
                        .background(
                            if (node.status == NodeStatus.RUNNING) Amber.copy(alpha = 0.18f) else tint.copy(alpha = 0.14f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        "运行",
                        tint = if (node.status == NodeStatus.RUNNING) Amber else tint,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        if (node.status == NodeStatus.RUNNING) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = Amber,
                trackColor = Surface2
            )
        }
    }
}

@Composable
private fun Placeholder(
    tint: Color,
    text: String,
    generating: Boolean,
    play: Boolean = false
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    listOf(tint.copy(alpha = 0.14f), Color(0xFF101019))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (play) {
            Box(
                Modifier
                    .size(34.dp)
                    .background(Color.Black.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.PlayArrow, null, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.55f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (generating) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LinearProgressIndicator(
                    modifier = Modifier.width(60.dp),
                    color = Amber,
                    trackColor = Color.White.copy(alpha = 0.1f)
                )
            }
        }
    }
}
