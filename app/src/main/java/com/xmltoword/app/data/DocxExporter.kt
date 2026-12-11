package com.xmltoword.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.xmltoword.app.model.ExportResult
import com.xmltoword.app.model.PendingAttachment
import com.xmltoword.app.render.AndroidIconRenderer
import com.xmltoword.docx.AttachmentFileNames
import com.xmltoword.docx.AttachmentItem
import com.xmltoword.docx.DocxAttachmentPacker
import com.xmltoword.docx.DocxPackOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

class DocxExporter(
    private val context: Context
) {

    private val packer = DocxAttachmentPacker(AndroidIconRenderer())

    suspend fun export(
        attachments: List<PendingAttachment>,
        requestedDocxName: String,
        includeTitle: Boolean
    ): ExportResult = withContext(Dispatchers.IO) {
        val finalDocxName = normalizeDocxFileName(requestedDocxName)
        val title = if (includeTitle) finalDocxName.removeSuffix(".docx") else null

        val items = attachments.map {
            AttachmentItem(
                fileName = it.fileName,
                content = it.bytes,
                displayLabel = it.fileName
            )
        }

        val docxBytes = ByteArrayOutputStream(items.sumOf { it.content.size } + 16384).apply {
            packer.pack(
                attachments = items,
                output = this,
                options = DocxPackOptions(documentTitle = title)
            )
        }.toByteArray()

        // Always keep a clean FileProvider-backed copy in cache for rock-solid sharing (WeChat/QQ/DingTalk)
        val shareDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val shareFile = File(shareDir, finalDocxName)
        shareFile.writeBytes(docxBytes)
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile
        )

        val displayLocation = savePublicCopy(finalDocxName, docxBytes)

        ExportResult(
            outputFileName = finalDocxName,
            displayLocation = displayLocation,
            shareUri = shareUri,
            attachmentCount = attachments.size,
            docxBytes = docxBytes
        )
    }

    suspend fun saveToCustomUri(uri: Uri, docxBytes: ByteArray) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(docxBytes)
            out.flush()
        } ?: throw IOException("无法写入目标位置")
    }

    private fun savePublicCopy(fileName: String, docxBytes: ByteArray): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/XmlToWord"
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, DOCX_MIME_TYPE)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val insertedUri = resolver.insert(collection, values)
            if (insertedUri != null) {
                try {
                    resolver.openOutputStream(insertedUri)?.use { out ->
                        out.write(docxBytes)
                        out.flush()
                    } ?: throw IOException("MediaStore 输出流打开失败")

                    val done = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(insertedUri, done, null, null)
                    return "Download/XmlToWord/$fileName"
                } catch (e: Exception) {
                    resolver.delete(insertedUri, null, null)
                    throw e
                }
            }
        }

        // Fallback for Android 8-9 (API 26-28) without requiring WRITE_EXTERNAL_STORAGE
        val appExternalDir = context.getExternalFilesDir("XmlToWord")
            ?: File(context.filesDir, "XmlToWord")
        appExternalDir.mkdirs()
        val outFile = File(appExternalDir, fileName)
        outFile.writeBytes(docxBytes)
        return outFile.absolutePath
    }

    private fun normalizeDocxFileName(raw: String): String {
        val base = raw.trim().ifBlank { "xml_attachments" }
        val withoutExt = if (base.endsWith(".docx", ignoreCase = true)) {
            base.dropLast(5)
        } else {
            base
        }
        val sanitized = AttachmentFileNames.sanitize(withoutExt, "")
            .trimEnd('.')
            .ifBlank { "xml_attachments" }
        return "$sanitized.docx"
    }

    companion object {
        const val DOCX_MIME_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    }
}
