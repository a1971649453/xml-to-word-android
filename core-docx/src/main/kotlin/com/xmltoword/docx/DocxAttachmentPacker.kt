package com.xmltoword.docx

import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Lightweight OOXML (.docx) generator that embeds one or multiple attachments as OLE Package objects.
 * Uses JDK ZipOutputStream directly without poi-ooxml or xmlbeans.
 */
class DocxAttachmentPacker(
    private val iconRenderer: IconRenderer = FallbackIconRenderer
) {

    fun pack(
        attachments: List<AttachmentItem>,
        output: OutputStream,
        options: DocxPackOptions = DocxPackOptions()
    ) {
        require(attachments.isNotEmpty()) { "At least one attachment is required." }

        val uniqueNames = AttachmentFileNames.deduplicate(attachments.map { it.fileName })
        val normalized = attachments.mapIndexed { index, item ->
            val uniqueName = uniqueNames[index]
            val label = if (item.displayLabel == item.fileName) uniqueName else item.displayLabel
            item.copy(fileName = uniqueName, displayLabel = label)
        }

        val entries = normalized.mapIndexed { idx, item ->
            val ordinal = idx + 1
            val ext = item.fileName.substringAfterLast('.', "xml").uppercase()
            val iconPng = iconRenderer.renderPng(item.displayLabel, ext)
            val oleBin = OlePackageBuilder.buildOleObjectBin(
                fileName = item.fileName,
                content = item.content,
                displayLabel = item.displayLabel
            )
            PreparedAttachment(
                ordinal = ordinal,
                item = item,
                imageRelId = "rIdImg$ordinal",
                oleRelId = "rIdOle$ordinal",
                imageTarget = "media/icon$ordinal.png",
                oleTarget = "embeddings/oleObject$ordinal.bin",
                shapeId = "_x0000_i${1024 + ordinal}",
                objectId = "_${1800000000 + ordinal}",
                iconPng = iconPng,
                oleBin = oleBin
            )
        }

        ZipOutputStream(output).use { zip ->
            writeUtf8Entry(zip, "[Content_Types].xml", buildContentTypesXml())
            writeUtf8Entry(zip, "_rels/.rels", buildRootRelsXml())
            writeUtf8Entry(zip, "word/_rels/document.xml.rels", buildDocumentRelsXml(entries))
            writeUtf8Entry(zip, "word/document.xml", buildDocumentXml(entries, options))

            for (entry in entries) {
                writeBinaryEntry(zip, "word/${entry.imageTarget}", entry.iconPng)
                writeBinaryEntry(zip, "word/${entry.oleTarget}", entry.oleBin)
            }
        }
    }

    private fun buildContentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Default Extension="bin" ContentType="application/vnd.openxmlformats-officedocument.oleObject"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>
""".trimIndent()

    private fun buildRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>
""".trimIndent()

    private fun buildDocumentRelsXml(entries: List<PreparedAttachment>): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.appendLine("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (entry in entries) {
            sb.appendLine(
                """  <Relationship Id="${entry.imageRelId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="${entry.imageTarget}"/>"""
            )
            sb.appendLine(
                """  <Relationship Id="${entry.oleRelId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/oleObject" Target="${entry.oleTarget}"/>"""
            )
        }
        sb.appendLine("</Relationships>")
        return sb.toString()
    }

    private fun buildDocumentXml(
        entries: List<PreparedAttachment>,
        options: DocxPackOptions
    ): String {
        val dxaOrig = options.iconWidthPt * 20
        val dyaOrig = options.iconHeightPt * 20

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.appendLine(
            """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """ +
                """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """ +
                """xmlns:v="urn:schemas-microsoft-com:vml" """ +
                """xmlns:o="urn:schemas-microsoft-com:office:office">"""
        )
        sb.appendLine("  <w:body>")

        if (!options.documentTitle.isNullOrBlank()) {
            sb.appendLine("    <w:p>")
            sb.appendLine("      <w:pPr><w:spacing w:after=\"200\"/></w:pPr>")
            sb.appendLine("      <w:r>")
            sb.appendLine("        <w:rPr><w:b/><w:sz w:val=\"28\"/><w:szCs w:val=\"28\"/></w:rPr>")
            sb.appendLine("        <w:t>${escapeXml(options.documentTitle)}</w:t>")
            sb.appendLine("      </w:r>")
            sb.appendLine("    </w:p>")
        }

        entries.forEachIndexed { index, entry ->
            sb.appendLine("    <w:p>")
            sb.appendLine("      <w:pPr><w:spacing w:after=\"160\"/></w:pPr>")
            sb.appendLine("      <w:r>")
            sb.appendLine("        <w:object w:dxaOrig=\"$dxaOrig\" w:dyaOrig=\"$dyaOrig\">")
            if (index == 0) {
                sb.appendLine(
                    """          <v:shapetype id="_x0000_t75" coordsize="21600,21600" o:spt="75" o:preferrelative="t" path="m@4@5l@4@11@9@11@9@5xe" filled="f" stroked="f">"""
                )
                sb.appendLine("""            <v:stroke joinstyle="miter"/>""")
                sb.appendLine("""            <v:path o:extrusionok="f" gradientshapeok="t" o:connecttype="rect"/>""")
                sb.appendLine("""            <o:lock v:ext="edit" aspectratio="t"/>""")
                sb.appendLine("""          </v:shapetype>""")
            }
            sb.appendLine(
                """          <v:shape id="${entry.shapeId}" type="#_x0000_t75" style="width:${options.iconWidthPt}pt;height:${options.iconHeightPt}pt" o:ole="">"""
            )
            sb.appendLine("""            <v:imagedata r:id="${entry.imageRelId}" o:title=""/>""")
            sb.appendLine("""          </v:shape>""")
            sb.appendLine(
                """          <o:OLEObject Type="Embed" ProgID="Package" ShapeID="${entry.shapeId}" DrawAspect="Icon" ObjectID="${entry.objectId}" r:id="${entry.oleRelId}"/>"""
            )
            sb.appendLine("        </w:object>")
            sb.appendLine("      </w:r>")
            sb.appendLine("    </w:p>")
        }

        sb.appendLine("    <w:sectPr>")
        sb.appendLine("""      <w:pgSz w:w="11906" w:h="16838"/>""")
        sb.appendLine("""      <w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="720" w:footer="720" w:gutter="0"/>""")
        sb.appendLine("    </w:sectPr>")
        sb.appendLine("  </w:body>")
        sb.appendLine("</w:document>")
        return sb.toString()
    }

    private fun writeUtf8Entry(zip: ZipOutputStream, name: String, content: String) {
        writeBinaryEntry(zip, name, content.toByteArray(StandardCharsets.UTF_8))
    }

    private fun writeBinaryEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun escapeXml(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private data class PreparedAttachment(
        val ordinal: Int,
        val item: AttachmentItem,
        val imageRelId: String,
        val oleRelId: String,
        val imageTarget: String,
        val oleTarget: String,
        val shapeId: String,
        val objectId: String,
        val iconPng: ByteArray,
        val oleBin: ByteArray
    )
}
