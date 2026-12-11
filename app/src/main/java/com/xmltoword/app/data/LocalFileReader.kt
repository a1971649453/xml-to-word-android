package com.xmltoword.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.xmltoword.app.model.AttachmentSourceType
import com.xmltoword.app.model.PendingAttachment
import com.xmltoword.docx.AttachmentFileNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class LocalFileReader(
    private val context: Context
) {

    suspend fun read(uri: Uri): PendingAttachment = withContext(Dispatchers.IO) {
        val rawName = queryDisplayName(uri)
            ?: decodeFallbackSegment(uri.lastPathSegment)
            ?: "local.xml"
        val safeName = AttachmentFileNames.sanitize(rawName, ".xml")

        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > XmlLinkDownloader.MAX_FILE_BYTES) {
                    throw IOException("文件「$safeName」超过 20MB 限制")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw IOException("无法读取所选文件: $safeName")

        if (bytes.isEmpty()) {
            throw IOException("所选文件「$safeName」内容为空")
        }

        PendingAttachment(
            fileName = safeName,
            bytes = bytes,
            sourceType = AttachmentSourceType.LOCAL_FILE,
            sourceSummary = "本地文件"
        )
    }

    private fun decodeFallbackSegment(segment: String?): String? {
        if (segment.isNullOrBlank()) return null
        val tail = segment.substringAfterLast('/').substringAfterLast(':')
        if (tail.isBlank()) return null
        return runCatching {
            URLDecoder.decode(tail, StandardCharsets.UTF_8.name())
        }.getOrDefault(tail)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}
