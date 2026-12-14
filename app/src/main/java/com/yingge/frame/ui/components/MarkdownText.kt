package com.yingge.frame.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.Surface2
import com.yingge.frame.ui.theme.TextPrimary
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary

/**
 * 轻量 Markdown 渲染：标题、粗斜体、删除线、行内代码、代码块、列表、引用、链接、分割线。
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

private sealed class MdBlock {
    data class Paragraph(val text: String) : MdBlock()
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Bullet(val text: String) : MdBlock()
    data class Numbered(val number: String, val text: String) : MdBlock()
    data class Quote(val text: String) : MdBlock()
    data class Code(val text: String) : MdBlock()
    data object Divider : MdBlock()
}

private fun rememberMarkdownBlocks(text: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = mutableListOf<String>()
    val code = mutableListOf<String>()
    var inCode = false
    var codeOpened = false

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(paragraph.joinToString("\n").trim()))
            paragraph.clear()
        }
    }

    text.replace("\r\n", "\n").lines().forEach { raw ->
        val line = raw.trimEnd()
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (!inCode) {
                flushParagraph()
                inCode = true
                codeOpened = true
                code.clear()
            } else {
                blocks.add(MdBlock.Code(code.joinToString("\n")))
                inCode = false
                codeOpened = false
            }
            return@forEach
        }
        if (inCode) {
            code.add(line)
            return@forEach
        }
        when {
            trimmed.isEmpty() -> flushParagraph()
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
    }
    if (codeOpened && code.isNotEmpty()) {
        blocks.add(MdBlock.Code(code.joinToString("\n")))
    }
    flushParagraph()
    if (blocks.isEmpty() && text.isNotBlank()) blocks.add(MdBlock.Paragraph(text.trim()))
    return blocks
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
