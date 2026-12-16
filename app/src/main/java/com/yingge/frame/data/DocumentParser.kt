package com.yingge.frame.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.yingge.frame.cloud.CloudAigc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import java.util.zip.ZipInputStream

/**
 * 上传文档解析：
 * - Markdown / TXT：本地读取并按 UTF-8 / UTF-16 / GB18030 解码；
 * - Word（.docx）：本地解压 word/document.xml，还原段落与表格为 Markdown；
 * - PDF：调用百炼 PDF 理解（Base64 直传）一次性解析为 Markdown（支持扫描件 OCR）。
 * 解析结果统一保存为本地 Markdown 文本，后续对话按文件读取注入模型，不重复上传。
 */
object DocumentParser {

    const val MAX_DOC_CHARS = 60_000
    const val MAX_RAW_DOC_BYTES = 25 * 1024 * 1024
    private const val MAX_LOCAL_TEXT_BYTES = 1024 * 1024
    private const val MAX_DOCX_ENTRY_BYTES = 24 * 1024 * 1024
    private const val MAX_PDF_BYTES = 10 * 1024 * 1024
    private const val MAX_PDF_PAGES = 60
    private const val PDF_PAGES_PER_REQUEST = 3

    data class FileMeta(
        val displayName: String,
        val mime: String,
        val ext: String
    )

    data class ParsedDocument(
        val displayName: String,
        val mime: String,
        val text: String,
        val truncated: Boolean
    )

    fun inspect(context: Context, uri: Uri): FileMeta {
        var name: String? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = c.getString(idx)
                }
            }
        }
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val raw = name?.trim().orEmpty().ifBlank {
            uri.lastPathSegment?.let { Uri.decode(it) }?.trim().orEmpty()
        }.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[\\r\\n\\t\\u0000-\\u001F]"), " ")
            .trim()
            .take(120)
            .ifBlank { "未命名文档" }
        val ext = raw.substringAfterLast('.', "").lowercase().takeIf { it.length in 1..5 }
            ?: extFromMime(mime)
        return FileMeta(raw, mime, ext)
    }

    suspend fun parse(
        context: Context,
        uri: Uri,
        settings: AppSettings,
        meta: FileMeta = inspect(context, uri)
    ): ParsedDocument = withContext(Dispatchers.IO) {
        ensureSupported(meta)
        when (meta.ext) {
            "md", "markdown", "txt" -> parsePlainText(context, uri, meta)
            "docx" -> parseDocx(context, uri, meta)
            "pdf" -> parsePdf(context, uri, meta, settings)
            else -> throw IllegalArgumentException("仅支持 PDF、Word（.docx）、Markdown（.md）和纯文本（.txt）")
        }
    }

    fun ensureSupported(meta: FileMeta) {
        when (meta.ext) {
            "md", "markdown", "txt", "docx", "pdf" -> Unit
            "doc" -> throw IllegalArgumentException("暂不支持旧版 .doc，请用 Word 另存为 .docx 或导出 PDF 后再上传")
            else -> throw IllegalArgumentException("仅支持 PDF、Word（.docx）、Markdown（.md）和纯文本（.txt）")
        }
    }

    /** 把选中文档复制到应用私有目录（只复制原文件，不解析），限制原始文件大小。 */
    fun copyToFile(context: Context, uri: Uri, target: File, limit: Int = MAX_RAW_DOC_BYTES) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("无法读取所选文件")
        try {
            input.use { ins ->
                target.parentFile?.mkdirs()
                target.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    var total = 0
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > limit) {
                            throw IllegalArgumentException("文档过大（超过 ${limit / (1024 * 1024)}MB），请压缩或拆分后再上传")
                        }
                        out.write(buf, 0, n)
                    }
                }
            }
        } catch (e: Exception) {
            runCatching { target.delete() }
            throw e
        }
    }

    private fun parsePlainText(context: Context, uri: Uri, meta: FileMeta): ParsedDocument {
        val bytes = readUriPrefix(context, uri, MAX_LOCAL_TEXT_BYTES)
        if (bytes.isEmpty()) throw IllegalArgumentException("文件为空")
        val text = normalizeText(decodeText(bytes))
        if (text.isBlank()) throw IllegalArgumentException("文档内容为空")
        val (capped, truncated) = capText(text)
        return ParsedDocument(
            displayName = meta.displayName,
            mime = meta.mime.ifBlank { mimeForExt(meta.ext) },
            text = capped,
            truncated = truncated
        )
    }

    private fun parseDocx(context: Context, uri: Uri, meta: FileMeta): ParsedDocument {
        val xml = context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use zipUse@{ zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name == "word/document.xml") {
                        return@zipUse readZipEntry(zip, MAX_DOCX_ENTRY_BYTES)
                    }
                    entry = zip.nextEntry
                }
                throw IllegalArgumentException("不是有效的 .docx 文件（未找到正文），请确认文件未加密")
            }
        } ?: throw IllegalArgumentException("无法读取所选文件")
        val parsed = normalizeText(parseWordXml(xml))
        if (parsed.isBlank()) throw IllegalArgumentException("Word 文档中没有可提取的文本")
        val (capped, truncated) = capText(parsed)
        return ParsedDocument(
            displayName = meta.displayName,
            mime = meta.mime.ifBlank { mimeForExt("docx") },
            text = capped,
            truncated = truncated
        )
    }

    private suspend fun parsePdf(
        context: Context,
        uri: Uri,
        meta: FileMeta,
        settings: AppSettings
    ): ParsedDocument {
        val bytes = readUriBounded(
            context, uri, MAX_PDF_BYTES,
            "PDF 文件过大（超过 10MB），请压缩或拆分后再上传"
        )
        if (bytes.isEmpty()) throw IllegalArgumentException("文件为空")
        val pdfName = if (meta.displayName.lowercase().endsWith(".pdf")) {
            meta.displayName
        } else {
            meta.displayName + ".pdf"
        }
        val result = try {
            CloudAigc.parsePdfText(settings, bytes, pdfName)
        } catch (e: CloudAigc.ApiException) {
            if (!shouldTryPageVision(e.message.orEmpty())) throw e
            return parsePdfViaPages(context, bytes, meta, settings)
        }
        val cleaned = normalizeText(stripOuterFence(result.text))
        if (cleaned.isBlank()) throw IllegalArgumentException("PDF 未解析出文本内容")
        val (capped, truncated) = capText(cleaned, result.truncated)
        return ParsedDocument(
            displayName = meta.displayName,
            mime = "application/pdf",
            text = capped,
            truncated = truncated
        )
    }

    /** 百炼网关不支持 file 内容块时，用系统 PdfRenderer 逐页渲染并交给视觉模型。 */
    private fun shouldTryPageVision(message: String): Boolean {
        val m = message.lowercase()
        val hardStop = listOf(
            "api key", "apikey", "unauthorized", "authentication", "arrearage",
            "throttl", "429", "quota", "timeout", "timed out", "failed to connect", "unknownhost"
        )
        if (hardStop.any { m.contains(it) }) return false
        return m.contains("file") || m.contains("pdf") || m.contains("content") ||
            m.contains("invalidparameter") || m.contains("unsupported") ||
            m.contains("not support") || m.contains("不支持") ||
            m.contains("model_not_found") || m.contains("model not exist") ||
            m.contains("模型不存在")
    }

    private suspend fun parsePdfViaPages(
        context: Context,
        bytes: ByteArray,
        meta: FileMeta,
        settings: AppSettings
    ): ParsedDocument {
        val pages = renderPdfPages(context, bytes)
        if (pages.isEmpty()) throw IllegalArgumentException("PDF 没有可读取的页面")
        val sb = StringBuilder()
        var truncated = false
        var pageNo = 1
        for (chunk in pages.chunked(PDF_PAGES_PER_REQUEST)) {
            val res = CloudAigc.extractPdfPages(settings, chunk, pageNo)
            val piece = normalizeText(stripOuterFence(res.text))
            if (piece.isNotBlank()) {
                if (sb.isNotEmpty()) sb.append("\n\n")
                sb.append(piece)
            }
            if (res.truncated) truncated = true
            pageNo += chunk.size
        }
        val cleaned = normalizeText(sb.toString())
        if (cleaned.isBlank()) throw IllegalArgumentException("PDF 未解析出文本内容")
        val (capped, cappedFlag) = capText(cleaned, truncated)
        return ParsedDocument(
            displayName = meta.displayName,
            mime = "application/pdf",
            text = capped,
            truncated = cappedFlag
        )
    }

    private fun renderPdfPages(context: Context, bytes: ByteArray): List<String> {
        val tmp = File.createTempFile("yingge_pdf_", ".pdf", context.cacheDir)
        try {
            tmp.writeBytes(bytes)
            val pfd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val renderer = try {
                    PdfRenderer(pfd)
                } catch (e: Exception) {
                    throw IllegalArgumentException("PDF 已加密或格式异常，无法解析")
                }
                try {
                    val count = renderer.pageCount
                    if (count <= 0) throw IllegalArgumentException("PDF 没有可读取的页面")
                    if (count > MAX_PDF_PAGES) {
                        throw IllegalArgumentException("PDF 共 $count 页，超过 $MAX_PDF_PAGES 页上限，请拆分后再上传")
                    }
                    val images = ArrayList<String>(count)
                    for (i in 0 until count) {
                        val page = renderer.openPage(i)
                        try {
                            val ratio = page.height.toFloat() / page.width.coerceAtLeast(1)
                            var w = 1240
                            var h = (w * ratio).toInt().coerceAtLeast(1)
                            if (h > 2200) {
                                h = 2200
                                w = (h / ratio).toInt().coerceAtLeast(1)
                            }
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            try {
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                images.add(CloudAigc.chatImageDataUri(bmp))
                            } finally {
                                bmp.recycle()
                            }
                        } finally {
                            page.close()
                        }
                    }
                    return images
                } finally {
                    renderer.close()
                }
            } finally {
                pfd.close()
            }
        } finally {
            tmp.delete()
        }
    }

    // ---------------- DOCX XML → Markdown ----------------

    private fun parseWordXml(xml: ByteArray): String {
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(ByteArrayInputStream(xml), null)
        val out = StringBuilder()
        val para = StringBuilder()
        val cell = StringBuilder()
        val cells = mutableListOf<String>()
        var inCell = false
        var tableDepth = 0
        var headerWritten = false
        var collecting = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val name = parser.name?.substringAfter(':').orEmpty()
            when (event) {
                XmlPullParser.START_TAG -> when (name) {
                    "tbl" -> {
                        if (tableDepth == 0) headerWritten = false
                        tableDepth++
                    }
                    "tc" -> {
                        cell.setLength(0)
                        inCell = true
                    }
                    "p" -> para.setLength(0)
                    "t" -> collecting = true
                    "tab" -> para.append('\t')
                    "br", "cr" -> para.append('\n')
                    "noBreakHyphen" -> para.append('-')
                }
                XmlPullParser.TEXT -> if (collecting) para.append(parser.text ?: "")
                XmlPullParser.END_TAG -> when (name) {
                    "t" -> collecting = false
                    "p" -> {
                        val text = para.toString().trim()
                        if (inCell) {
                            if (text.isNotEmpty()) {
                                if (cell.isNotEmpty()) cell.append('\n')
                                cell.append(text)
                            }
                        } else if (text.isNotEmpty()) {
                            out.append(text).append('\n')
                        } else if (out.isNotEmpty() && !out.endsWith("\n\n")) {
                            out.append('\n')
                        }
                        para.setLength(0)
                    }
                    "tc" -> {
                        cells.add(cell.toString().trim())
                        cell.setLength(0)
                        inCell = false
                    }
                    "tr" -> {
                        if (cells.isNotEmpty()) {
                            out.append("| ")
                                .append(cells.joinToString(" | ") { escapeCell(it) })
                                .append(" |\n")
                            if (!headerWritten) {
                                out.append("| ")
                                    .append(cells.joinToString(" | ") { "---" })
                                    .append(" |\n")
                                headerWritten = true
                            }
                        }
                        cells.clear()
                    }
                    "tbl" -> {
                        if (tableDepth > 0) tableDepth--
                        if (tableDepth == 0) {
                            out.append('\n')
                            headerWritten = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return out.toString()
    }

    private fun escapeCell(text: String): String =
        if (text.isEmpty()) " " else text.replace("|", "\\|").replace("\n", "<br>")

    // ---------------- 文本处理 ----------------

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        val bad = utf8.count { it == '\uFFFD' }
        if (bad > 8 && bad * 50 > utf8.length) {
            val gb = runCatching { String(bytes, Charset.forName("GB18030")) }.getOrNull()
            if (gb != null && gb.count { it == '\uFFFD' } < bad) return gb
        }
        return utf8
    }

    private fun normalizeText(raw: String): String = raw
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()

    private fun capText(text: String, alreadyTruncated: Boolean = false): Pair<String, Boolean> {
        if (text.length <= MAX_DOC_CHARS) {
            return if (alreadyTruncated) {
                (text.trimEnd() + "\n\n…[文档过长，模型输出已截断]") to true
            } else {
                text to false
            }
        }
        var cut = MAX_DOC_CHARS
        if (cut > 0 && text[cut - 1].isHighSurrogate()) cut--
        val body = text.substring(0, cut).trimEnd() +
            "\n\n…[文档内容过长，仅保留前 $MAX_DOC_CHARS 字]"
        return body to true
    }

    private fun stripOuterFence(text: String): String {
        val trimmed = text.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNl = trimmed.indexOf('\n')
        if (firstNl < 0) return trimmed
        val body = trimmed.substring(firstNl + 1)
        val close = body.lastIndexOf("```")
        return if (close >= 0 && body.substring(close + 3).isBlank()) {
            body.substring(0, close).trim()
        } else {
            trimmed
        }
    }

    private fun readUriPrefix(context: Context, uri: Uri, limit: Int): ByteArray {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("无法读取所选文件")
        return input.use { readStreamPrefix(it, limit) }
    }

    private fun readUriBounded(context: Context, uri: Uri, limit: Int, tooLargeMessage: String): ByteArray {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("无法读取所选文件")
        return input.use { ins ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                total += n
                if (total > limit) throw IllegalArgumentException(tooLargeMessage)
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
    }

    private fun readStreamPrefix(input: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (total < limit) {
            val want = minOf(buf.size, limit - total)
            val n = input.read(buf, 0, want)
            if (n < 0) break
            total += n
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun readZipEntry(zip: ZipInputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = zip.read(buf)
            if (n < 0) break
            total += n
            if (total > limit) throw IllegalArgumentException("Word 文档正文过大，无法解析")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun extFromMime(mime: String): String = when {
        mime == "application/pdf" -> "pdf"
        mime.contains("wordprocessingml") -> "docx"
        mime == "application/msword" -> "doc"
        mime.contains("markdown") -> "md"
        mime == "text/plain" -> "txt"
        else -> ""
    }

    private fun mimeForExt(ext: String): String = when (ext) {
        "md", "markdown" -> "text/markdown"
        "txt" -> "text/plain"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "pdf" -> "application/pdf"
        "doc" -> "application/msword"
        else -> "application/octet-stream"
    }
}
