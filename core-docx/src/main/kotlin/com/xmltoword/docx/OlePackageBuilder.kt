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

        val ole10Native = Ole10Native(safeLabel, safeName, safeName, content)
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
}
