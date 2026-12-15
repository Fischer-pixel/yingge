package com.yingge.frame.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.Stroke
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary

/**
 * 轻量 Markdown 渲染：标题、粗斜体、删除线、行内代码、代码块、列表、引用、链接、分割线、表格。
 * 不引入第三方 markdown 库，保证离线与包体积。
 */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = TextPrimary,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    val blocks = rememberMarkdownBlocks(text)
    Column(modifier) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Code -> {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0B0C10))
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            block.text,
                            style = style.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            ),
                            color = Color(0xFFB6F3E8)
                        )
                    }
                }

                is MdBlock.Heading -> {
                    Spacer(Modifier.height(if (block.level == 1) 10.dp else 6.dp))
                    Text(
                        inlineMarkdown(block.text, color),
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.titleLarge
                            2 -> MaterialTheme.typography.titleMedium
                            else -> MaterialTheme.typography.titleSmall
                        },
                        color = color
                    )
                }

                is MdBlock.Bullet -> {
                    Row(Modifier.padding(vertical = 1.dp)) {
                        Text("•", style = style, color = Cyan, modifier = Modifier.width(14.dp))
                        Text(inlineMarkdown(block.text, color), style = style, color = color)
                    }
                }

                is MdBlock.Numbered -> {
                    Row(Modifier.padding(vertical = 1.dp)) {
                        Text(
                            "${block.number}.",
                            style = style,
                            color = Cyan,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(inlineMarkdown(block.text, color), style = style, color = color)
                    }
                }

                is MdBlock.Quote -> {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Spacer(
                            Modifier
                                .width(2.dp)
                                .height(18.dp)
                                .background(Cyan.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            inlineMarkdown(block.text, TextSecondary),
                            style = style.copy(fontStyle = FontStyle.Italic),
                            color = TextSecondary
                        )
                    }
                }

                is MdBlock.Table -> MarkdownTableBlock(block, style, color)

                is MdBlock.Divider -> Spacer(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .height(1.dp)
                        .background(Surface2)
                )

                is MdBlock.Paragraph -> Text(
                    inlineMarkdown(block.text, color),
                    style = style,
                    color = color
                )
            }
        }
    }
}

@Composable
private fun MarkdownTableBlock(block: MdBlock.Table, style: TextStyle, color: Color) {
    val widths = tableColumnWidths(block)
    val totalWidth = widths.fold(0.dp) { acc, w -> acc + w }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .horizontalScroll(rememberScrollState())
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, Stroke.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                .background(Surface2.copy(alpha = 0.35f))
        ) {
            MarkdownTableRow(block.header, block.aligns, widths, style, color, header = true)
            block.rows.forEach { row ->
                Spacer(
                    Modifier
                        .width(totalWidth)
                        .height(1.dp)
                        .background(Stroke.copy(alpha = 0.45f))
                )
                MarkdownTableRow(row, block.aligns, widths, style, color, header = false)
            }
        }
    }
}

@Composable
private fun MarkdownTableRow(
    cells: List<String>,
    aligns: List<MdBlock.Align>,
    widths: List<Dp>,
    style: TextStyle,
    color: Color,
    header: Boolean
) {
    Row(
        Modifier.background(if (header) Surface2.copy(alpha = 0.65f) else Color.Transparent),
        verticalAlignment = Alignment.Top
    ) {
        widths.forEachIndexed { i, width ->
            val cellColor = if (header) TextPrimary else color
            Text(
                inlineMarkdown(cells.getOrElse(i) { "" }, cellColor),
                style = if (header) style.copy(fontWeight = FontWeight.SemiBold) else style,
                color = cellColor,
                textAlign = when (aligns.getOrNull(i) ?: MdBlock.Align.Left) {
                    MdBlock.Align.Left -> TextAlign.Start
                    MdBlock.Align.Center -> TextAlign.Center
                    MdBlock.Align.Right -> TextAlign.End
                },
                modifier = Modifier
                    .width(width)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
}

private fun tableColumnWidths(block: MdBlock.Table): List<Dp> =
    List(block.header.size) { c ->
        var units = tableCellUnits(block.header.getOrElse(c) { "" })
        block.rows.forEach { row -> units = maxOf(units, tableCellUnits(row.getOrElse(c) { "" })) }
        (units * 7.4f + 24f).coerceIn(72f, 220f).dp
    }

private fun tableCellUnits(raw: String): Int {
    val text = raw.replace("**", "").replace("~~", "").replace("`", "")
    var units = 0
    text.forEach { ch -> units += if (ch.code >= 0x2E80) 2 else 1 }
    return units.coerceAtLeast(1)
}

private sealed class MdBlock {
    data class Paragraph(val text: String) : MdBlock()
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Bullet(val text: String) : MdBlock()
    data class Numbered(val number: String, val text: String) : MdBlock()
    data class Quote(val text: String) : MdBlock()
    data class Code(val text: String) : MdBlock()
    data class Table(
        val header: List<String>,
        val aligns: List<Align>,
        val rows: List<List<String>>
    ) : MdBlock()
    enum class Align { Left, Center, Right }
    data object Divider : MdBlock()
}

private fun rememberMarkdownBlocks(text: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = mutableListOf<String>()
    val lines = text.replace("\r\n", "\n").split("\n")
    var i = 0

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(paragraph.joinToString("\n").trim()))
            paragraph.clear()
        }
    }

    while (i < lines.size) {
        val line = lines[i].trimEnd()
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            flushParagraph()
            val code = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                code.add(lines[i].trimEnd())
                i++
            }
            if (i < lines.size) i++
            blocks.add(MdBlock.Code(code.joinToString("\n")))
            continue
        }
        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }
        if (trimmed.contains("|") && i + 1 < lines.size) {
            val headerCells = splitTableRow(trimmed)
            val aligns = parseTableSeparator(lines[i + 1])
            if (aligns != null && aligns.size == headerCells.size && aligns.isNotEmpty()) {
                flushParagraph()
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size) {
                    val rowRaw = lines[i].trim()
                    if (rowRaw.isEmpty() || !rowRaw.contains("|")) break
                    if (rowRaw.startsWith("```")) break
                    if (parseTableSeparator(rowRaw) != null) {
                        i++
                        continue
                    }
                    rows.add(splitTableRow(rowRaw))
                    i++
                }
                blocks.add(MdBlock.Table(headerCells, aligns, rows))
                continue
            }
        }
        when {
            trimmed == "---" || trimmed == "***" -> {
                flushParagraph()
                blocks.add(MdBlock.Divider)
            }
            trimmed.startsWith("#") -> {
                flushParagraph()
                val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 4)
                blocks.add(MdBlock.Heading(level, trimmed.drop(level).trim()))
            }
            trimmed.startsWith("> ") -> {
                flushParagraph()
                blocks.add(MdBlock.Quote(trimmed.removePrefix("> ").trim()))
            }
            Regex("^[-*+]\\s+").containsMatchIn(trimmed) -> {
                flushParagraph()
                blocks.add(MdBlock.Bullet(trimmed.replaceFirst(Regex("^[-*+]\\s+"), "")))
            }
            Regex("^\\d+[.)]\\s+").containsMatchIn(trimmed) -> {
                flushParagraph()
                val m = Regex("^(\\d+)[.)]\\s+(.*)$").find(trimmed)
                if (m != null) blocks.add(MdBlock.Numbered(m.groupValues[1], m.groupValues[2]))
            }
            else -> paragraph.add(line.trim())
        }
        i++
    }
    flushParagraph()
    if (blocks.isEmpty() && text.isNotBlank()) blocks.add(MdBlock.Paragraph(text.trim()))
    return blocks
}

/** 拆分一行表格单元格：支持首尾省略竖线、转义竖线 \| 与行内代码里的竖线。 */
private fun splitTableRow(line: String): List<String> {
    var s = line.trim()
    if (s.startsWith("|")) s = s.substring(1)
    if (s.endsWith("|") && !s.endsWith("\\|")) s = s.dropLast(1)
    val cells = mutableListOf<String>()
    val sb = StringBuilder()
    var inCode = false
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '\\' && i + 1 < s.length && s[i + 1] == '|') {
            sb.append('|')
            i += 2
            continue
        }
        if (c == '`') {
            inCode = !inCode
            sb.append(c)
            i++
            continue
        }
        if (c == '|' && !inCode) {
            cells.add(sb.toString().trim())
            sb.clear()
            i++
            continue
        }
        sb.append(c)
        i++
    }
    cells.add(sb.toString().trim())
    return cells
}

/** 解析 | --- | :---: | ---: | 形式的分隔行，返回各列对齐方式；不是分隔行时返回 null。 */
private fun parseTableSeparator(line: String): List<MdBlock.Align>? {
    val trimmed = line.trim()
    if (!trimmed.contains("|") || !trimmed.contains("-")) return null
    val cells = splitTableRow(trimmed)
    if (cells.isEmpty()) return null
    val aligns = mutableListOf<MdBlock.Align>()
    for (cell in cells) {
        val t = cell.trim()
        if (!Regex("^:?-+:?$").matches(t)) return null
        val align = when {
            t.startsWith(":") && t.endsWith(":") -> MdBlock.Align.Center
            t.endsWith(":") -> MdBlock.Align.Right
            else -> MdBlock.Align.Left
        }
        aligns.add(align)
    }
    return aligns
}

private val inlinePattern = Regex(
    "(`[^`]+`|\\*\\*[^*]+\\*\\*|\\*[^*\\n]+\\*|~~[^~]+~~|\\[[^\\]]+]\\([^)]+\\))"
)

private fun inlineMarkdown(text: String, baseColor: Color): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    inlinePattern.findAll(text).forEach { match ->
        if (match.range.first > cursor) append(text.substring(cursor, match.range.first))
        val token = match.value
        when {
            token.startsWith("`") && token.endsWith("`") -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = Cyan,
                        background = Surface2
                    )
                ) { append(token.substring(1, token.length - 1)) }
            }
            token.startsWith("**") -> withStyle(
                SpanStyle(fontWeight = FontWeight.Bold, color = baseColor)
            ) { append(token.substring(2, token.length - 2)) }
            token.startsWith("~~") -> withStyle(
                SpanStyle(textDecoration = TextDecoration.LineThrough, color = TextSecondary)
            ) { append(token.substring(2, token.length - 2)) }
            token.startsWith("*") -> withStyle(
                SpanStyle(fontStyle = FontStyle.Italic, color = baseColor)
            ) { append(token.substring(1, token.length - 1)) }
            token.startsWith("[") -> {
                val close = token.indexOf("](")
                val label = token.substring(1, close)
                val url = token.substring(close + 2, token.length - 1)
                withLink(
                    LinkAnnotation.Url(
                        url,
                        TextLinkStyles(
                            style = SpanStyle(
                                color = Cyan,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    )
                ) { append(label) }
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) append(text.substring(cursor))
}
