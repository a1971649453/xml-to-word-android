package com.xmltoword.docx

import org.apache.poi.hpsf.ClassIDPredefined
import org.apache.poi.poifs.filesystem.Ole10Native
import org.apache.poi.poifs.filesystem.POIFSFileSystem
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Wraps raw attachment bytes into a Windows-compatible OLE2 Compound Binary File (oleObject*.bin)
 * using ProgID="Package" (OLE_V1_PACKAGE) + \u0001Ole10Native + \u0001Ole marker.
 *
 * Double-clicking the icon in desktop Microsoft Word or WPS extracts and opens the exact original bytes.
 */
object OlePackageBuilder {

    fun buildOleObjectBin(
        fileName: String,
        content: ByteArray,
        displayLabel: String = fileName
    ): ByteArray {
        val safeName = AttachmentFileNames.sanitize(fileName)
        val safeLabel = displayLabel.ifBlank { safeName }
        val asciiFallbackName = toAsciiFallbackFileName(safeName)

        // Legacy ANSI fields must stay strictly ASCII to avoid Apache POI 5.2.5 Ole10Native.writeOut()
        // byte-length mismatch (length() vs UTF-8 bytes) on non-ASCII characters.
        // Modern Windows Packager / Word / WPS read the UTF-16LE trailing fields (command2/label2/fileName2)
        // to preserve full Unicode / Chinese filenames losslessly.
        val ole10Native = Ole10Native(asciiFallbackName, asciiFallbackName, asciiFallbackName, content).apply {
            setCommand2(safeName)
            setLabel2(safeLabel)
            setFileName2(safeName)
        }

        val nativePayload = ByteArrayOutputStream(content.size + 512).apply {
            ole10Native.writeOut(this)
        }.toByteArray()

        val result = ByteArrayOutputStream(nativePayload.size + 2048)
        POIFSFileSystem().use { poifs ->
            val root = poifs.root
            root.createDocument(Ole10Native.OLE10_NATIVE, ByteArrayInputStream(nativePayload))
            Ole10Native.createOleMarkerEntry(poifs)
            root.storageClsid = ClassIDPredefined.OLE_V1_PACKAGE.classID
            poifs.writeFilesystem(result)
        }
        return result.toByteArray()
    }

    private fun toAsciiFallbackFileName(fileName: String): String {
        if (fileName.all { it.code in 0x20..0x7E }) {
            return fileName
        }
        val dotIndex = fileName.lastIndexOf('.')
        val ext = if (dotIndex > 0) {
            fileName.substring(dotIndex).filter { it.code in 0x21..0x7E }.ifBlank { ".xml" }
        } else {
            ".xml"
        }
        val stem = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        val asciiStem = stem.map { ch ->
            if (ch.code in 0x21..0x7E && ch !in "\\/:*?\"<>|") ch else '_'
        }.joinToString("").trim('_')
        val hash = (fileName.hashCode().toUInt()).toString(16).padStart(8, '0')
        val prefix = if (asciiStem.isNotEmpty()) "${asciiStem}_$hash" else "file_$hash"
        return "$prefix$ext"
    }
}
