package com.xmltoword.docx

/**
 * Generic attachment payload to be embedded into a Word (.docx) document as an OLE Package.
 * Designed to work for XML files today and easily extend to PDF, JSON, TXT, or any binary file later.
 */
data class AttachmentItem(
    val fileName: String,
    val content: ByteArray,
    val displayLabel: String = fileName
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AttachmentItem) return false
        return fileName == other.fileName &&
            displayLabel == other.displayLabel &&
            content.contentEquals(other.content)
    }

    override fun hashCode(): Int {
        var result = fileName.hashCode()
        result = 31 * result + displayLabel.hashCode()
        result = 31 * result + content.contentHashCode()
        return result
    }
}

data class DocxPackOptions(
    val documentTitle: String? = null,
    val iconWidthPt: Int = 120,
    val iconHeightPt: Int = 72
)

object AttachmentFileNames {
    private val ILLEGAL_CHARS = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

    /**
     * Sanitizes a filename for safe embedding in Windows OLE Package containers.
     */
    fun sanitize(rawName: String, defaultExtension: String = ".xml"): String {
        val trimmed = rawName.trim().substringAfterLast('/').substringAfterLast('\\')
        val cleaned = ILLEGAL_CHARS.replace(trimmed, "_")
            .trim('.')
            .trim()
        if (cleaned.isEmpty()) {
            return "attachment$defaultExtension"
        }
        return if (cleaned.contains('.')) cleaned else "$cleaned$defaultExtension"
    }

    /**
     * Deduplicates filenames within the same Word document so Windows temp extraction never overwrites siblings.
     */
    fun deduplicate(rawNames: List<String>, defaultExtension: String = ".xml"): List<String> {
        val usedLower = HashSet<String>()
        return rawNames.map { raw ->
            val baseSafe = sanitize(raw, defaultExtension)
            if (usedLower.add(baseSafe.lowercase())) {
                baseSafe
            } else {
                val dotIndex = baseSafe.lastIndexOf('.')
                val stem = if (dotIndex > 0) baseSafe.substring(0, dotIndex) else baseSafe
                val ext = if (dotIndex > 0) baseSafe.substring(dotIndex) else ""
                var counter = 2
                var candidate = "$stem ($counter)$ext"
                while (!usedLower.add(candidate.lowercase())) {
                    counter++
                    candidate = "$stem ($counter)$ext"
                }
                candidate
            }
        }
    }
}
