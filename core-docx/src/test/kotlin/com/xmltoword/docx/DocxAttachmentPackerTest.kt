package com.xmltoword.docx

import org.apache.poi.poifs.filesystem.Ole10Native
import org.apache.poi.poifs.filesystem.POIFSFileSystem
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

class DocxAttachmentPackerTest {

    @Test
    fun packsMultipleXmlAttachmentsWithLosslessOle10NativePayload() {
        val xml1 = """<?xml version="1.0" encoding="UTF-8"?><invoice><id>001</id></invoice>"""
            .toByteArray(StandardCharsets.UTF_8)
        val xml2 = """<?xml version="1.0" encoding="UTF-8"?><config name="中文配置"><flag>true</flag></config>"""
            .toByteArray(StandardCharsets.UTF_8)

        val packer = DocxAttachmentPacker()
        val docxOut = ByteArrayOutputStream()
        packer.pack(
            attachments = listOf(
                AttachmentItem(fileName = "invoice.xml", content = xml1),
                AttachmentItem(fileName = "电子发票_配置.xml", content = xml2)
            ),
            output = docxOut,
            options = DocxPackOptions(documentTitle = "XML 附件合集")
        )

        val docxBytes = docxOut.toByteArray()
        File("build/sample-output").apply { mkdirs() }
            .resolve("sample-multi-xml.docx")
            .writeBytes(docxBytes)

        val entries = readZipEntries(docxBytes)
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("word/document.xml"))
        assertTrue(entries.containsKey("word/_rels/document.xml.rels"))
        assertTrue(entries.containsKey("word/media/icon1.png"))
        assertTrue(entries.containsKey("word/media/icon2.png"))
        assertTrue(entries.containsKey("word/embeddings/oleObject1.bin"))
        assertTrue(entries.containsKey("word/embeddings/oleObject2.bin"))

        val documentXml = entries.getValue("word/document.xml").toString(StandardCharsets.UTF_8)
        assertTrue(documentXml.contains("""ProgID="Package""""))
        assertTrue(documentXml.contains("""r:id="rIdOle1""""))
        assertTrue(documentXml.contains("""r:id="rIdOle2""""))

        POIFSFileSystem(ByteArrayInputStream(entries.getValue("word/embeddings/oleObject1.bin"))).use { poifs ->
            val ole1 = Ole10Native.createFromEmbeddedOleObject(poifs)
            assertEquals("invoice.xml", ole1.fileName)
            assertEquals("invoice.xml", ole1.fileName2)
            assertArrayEquals(xml1, ole1.dataBuffer)
        }

        POIFSFileSystem(ByteArrayInputStream(entries.getValue("word/embeddings/oleObject2.bin"))).use { poifs ->
            val ole2 = Ole10Native.createFromEmbeddedOleObject(poifs)
            assertEquals("电子发票_配置.xml", ole2.fileName2)
            assertEquals("电子发票_配置.xml", ole2.label2)
            assertArrayEquals(xml2, ole2.dataBuffer)
        }
    }

    @Test
    fun deduplicatesIdenticalAttachmentNames() {
        val bytesA = "<a/>".toByteArray(StandardCharsets.UTF_8)
        val bytesB = "<b/>".toByteArray(StandardCharsets.UTF_8)

        val docxOut = ByteArrayOutputStream()
        DocxAttachmentPacker().pack(
            attachments = listOf(
                AttachmentItem(fileName = "data.xml", content = bytesA),
                AttachmentItem(fileName = "data.xml", content = bytesB)
            ),
            output = docxOut
        )

        val entries = readZipEntries(docxOut.toByteArray())
        POIFSFileSystem(ByteArrayInputStream(entries.getValue("word/embeddings/oleObject1.bin"))).use { poifs ->
            assertEquals("data.xml", Ole10Native.createFromEmbeddedOleObject(poifs).fileName)
        }
        POIFSFileSystem(ByteArrayInputStream(entries.getValue("word/embeddings/oleObject2.bin"))).use { poifs ->
            assertEquals("data (2).xml", Ole10Native.createFromEmbeddedOleObject(poifs).fileName)
        }
    }

    private fun readZipEntries(zipBytes: ByteArray): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                map[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }
}
