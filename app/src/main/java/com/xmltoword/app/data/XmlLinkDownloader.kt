package com.xmltoword.app.data

import com.xmltoword.app.model.AttachmentSourceType
import com.xmltoword.app.model.PendingAttachment
import com.xmltoword.docx.AttachmentFileNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class XmlLinkDownloader(
    private val client: OkHttpClient = defaultClient()
) {

    suspend fun download(url: String): PendingAttachment = withContext(Dispatchers.IO) {
        val trimmedUrl = url.trim()
        require(trimmedUrl.startsWith("http://", ignoreCase = true) || trimmedUrl.startsWith("https://", ignoreCase = true)) {
            "仅支持 http:// 或 https:// 公开链接"
        }

        val request = Request.Builder()
            .url(trimmedUrl)
            .header("Accept", "application/xml, text/xml, */*;q=0.8")
            .header("User-Agent", "XmlToWord-Android/1.0")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("下载失败（HTTP ${response.code}）: $trimmedUrl")
            }

            val body = response.body ?: throw IOException("响应内容为空: $trimmedUrl")
            val contentLength = body.contentLength()
            if (contentLength > MAX_FILE_BYTES) {
                throw IOException("文件超过 20MB 限制: $trimmedUrl")
            }

            val bytes = readBoundedBytes(body.byteStream(), MAX_FILE_BYTES)
            if (bytes.isEmpty()) {
                throw IOException("下载的文件内容为空: $trimmedUrl")
            }

            val rawName = resolveFileName(
                contentDisposition = response.header("Content-Disposition"),
                finalUrlPathSegments = response.request.url.pathSegments
            )
            val safeName = AttachmentFileNames.sanitize(rawName, ".xml")

            PendingAttachment(
                fileName = safeName,
                bytes = bytes,
                sourceType = AttachmentSourceType.PUBLIC_URL,
                sourceSummary = trimmedUrl
            )
        }
    }

    private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IOException("文件体积超过 ${maxBytes / (1024 * 1024)}MB 限制")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun resolveFileName(
        contentDisposition: String?,
        finalUrlPathSegments: List<String>
    ): String {
        if (!contentDisposition.isNullOrBlank()) {
            // RFC 5987: filename*=UTF-8''encoded-name.xml
            val utf8Match = Regex("filename\\*\\s*=\\s*[^']*''([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
                .find(contentDisposition)
            if (utf8Match != null) {
                val decoded = runCatching {
                    URLDecoder.decode(utf8Match.groupValues[1].trim().trim('"'), StandardCharsets.UTF_8.name())
                }.getOrNull()
                if (!decoded.isNullOrBlank()) return decoded
            }

            // Standard: filename="name.xml" or filename=name.xml
            val plainMatch = Regex("filename\\s*=\\s*\"?([^\";\\r\\n]+)\"?", RegexOption.IGNORE_CASE)
                .find(contentDisposition)
            if (plainMatch != null) {
                val value = plainMatch.groupValues[1].trim()
                if (value.isNotBlank()) return value
            }
        }

        val segment = finalUrlPathSegments.lastOrNull { it.isNotBlank() }
        if (!segment.isNullOrBlank()) {
            val decoded = runCatching {
                URLDecoder.decode(segment, StandardCharsets.UTF_8.name())
            }.getOrDefault(segment)
            if (decoded.isNotBlank()) return decoded
        }

        return "download.xml"
    }

    companion object {
        const val MAX_FILE_BYTES: Long = 20L * 1024L * 1024L

        private val URL_REGEX = Regex("https?://[^\\s<>\"'\\u4e00-\\u9fa5]+", RegexOption.IGNORE_CASE)

        fun extractUrls(rawText: String): List<String> {
            return URL_REGEX.findAll(rawText)
                .map { it.value.trimEnd(',', '.', ';', ')', ']', '}') }
                .distinct()
                .toList()
        }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
