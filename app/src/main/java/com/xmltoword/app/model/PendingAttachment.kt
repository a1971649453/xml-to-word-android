package com.xmltoword.app.model

import android.net.Uri
import java.util.UUID

enum class AttachmentSourceType {
    LOCAL_FILE,
    PUBLIC_URL
}

data class PendingAttachment(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val bytes: ByteArray,
    val sourceType: AttachmentSourceType,
    val sourceSummary: String
) {
    val sizeBytes: Long get() = bytes.size.toLong()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PendingAttachment) return false
        return id == other.id &&
            fileName == other.fileName &&
            sourceType == other.sourceType &&
            sourceSummary == other.sourceSummary &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + fileName.hashCode()
        result = 31 * result + sourceType.hashCode()
        result = 31 * result + sourceSummary.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

data class ExportResult(
    val outputFileName: String,
    val displayLocation: String,
    val shareUri: Uri,
    val attachmentCount: Int,
    val docxBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ExportResult) return false
        return outputFileName == other.outputFileName &&
            displayLocation == other.displayLocation &&
            shareUri == other.shareUri &&
            attachmentCount == other.attachmentCount &&
            docxBytes.contentEquals(other.docxBytes)
    }

    override fun hashCode(): Int {
        var result = outputFileName.hashCode()
        result = 31 * result + displayLocation.hashCode()
        result = 31 * result + shareUri.hashCode()
        result = 31 * result + attachmentCount
        result = 31 * result + docxBytes.contentHashCode()
        return result
    }
}
