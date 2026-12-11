package com.xmltoword.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xmltoword.app.data.DocxExporter
import com.xmltoword.app.data.LocalFileReader
import com.xmltoword.app.data.XmlLinkDownloader
import com.xmltoword.app.model.ExportResult
import com.xmltoword.app.model.PendingAttachment
import com.xmltoword.docx.AttachmentFileNames
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class MainUiState(
    val attachments: List<PendingAttachment> = emptyList(),
    val outputFileName: String = "",
    val includeDocumentTitle: Boolean = false,
    val isBusy: Boolean = false,
    val busyMessage: String = "",
    val latestExport: ExportResult? = null,
    val userMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val localReader = LocalFileReader(application)
    private val linkDownloader = XmlLinkDownloader()
    private val docxExporter = DocxExporter(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun addLocalFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "正在读取本地文件...") }
            val loaded = mutableListOf<PendingAttachment>()
            val failures = mutableListOf<String>()

            for (uri in uris) {
                runCatching { localReader.read(uri) }
                    .onSuccess { loaded.add(it) }
                    .onFailure { failures.add(it.message ?: "读取失败") }
            }

            appendLoadedAttachments(loaded, failures)
        }
    }

    fun addXmlLinks(rawInput: String) {
        val urls = XmlLinkDownloader.extractUrls(rawInput)
        if (urls.isEmpty()) {
            _uiState.update { it.copy(userMessage = "未识别到有效的 http:// 或 https:// 链接") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyMessage = "正在下载 ${urls.size} 个 XML 链接..."
                )
            }

            val results = urls.map { url ->
                async {
                    runCatching { linkDownloader.download(url) }
                }
            }.awaitAll()

            val loaded = mutableListOf<PendingAttachment>()
            val failures = mutableListOf<String>()
            results.forEach { result ->
                result.onSuccess { loaded.add(it) }
                    .onFailure { failures.add(it.message ?: "下载失败") }
            }

            appendLoadedAttachments(loaded, failures)
        }
    }

    fun removeAttachment(id: String) {
        _uiState.update { state ->
            state.copy(attachments = state.attachments.filterNot { it.id == id })
        }
    }

    fun renameAttachment(id: String, newName: String) {
        val safeName = AttachmentFileNames.sanitize(newName, ".xml")
        _uiState.update { state ->
            state.copy(
                attachments = state.attachments.map { item ->
                    if (item.id == id) item.copy(fileName = safeName) else item
                }
            )
        }
    }

    fun clearAll() {
        _uiState.update {
            it.copy(
                attachments = emptyList(),
                outputFileName = "",
                latestExport = null
            )
        }
    }

    fun updateOutputFileName(name: String) {
        _uiState.update { it.copy(outputFileName = name) }
    }

    fun updateIncludeTitle(include: Boolean) {
        _uiState.update { it.copy(includeDocumentTitle = include) }
    }

    fun generateWord() {
        val current = _uiState.value
        if (current.attachments.isEmpty()) {
            _uiState.update { it.copy(userMessage = "请先添加至少 1 个 XML 文件或链接") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "正在打包生成 Word 文档...") }
            val targetName = current.outputFileName.ifBlank { suggestDocxName(current.attachments) }

            runCatching {
                docxExporter.export(
                    attachments = current.attachments,
                    requestedDocxName = targetName,
                    includeTitle = current.includeDocumentTitle
                )
            }.onSuccess { result ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        latestExport = result
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = "",
                        userMessage = "生成失败：${error.message ?: "未知错误"}"
                    )
                }
            }
        }
    }

    fun saveLatestExportToUri(uri: Uri) {
        val export = _uiState.value.latestExport ?: return
        viewModelScope.launch {
            runCatching { docxExporter.saveToCustomUri(uri, export.docxBytes) }
                .onSuccess {
                    _uiState.update { it.copy(userMessage = "已另存为：${export.outputFileName}") }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(userMessage = "另存为失败：${error.message ?: "未知错误"}") }
                }
        }
    }

    fun dismissExportDialog() {
        _uiState.update { it.copy(latestExport = null) }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }

    private fun appendLoadedAttachments(
        loaded: List<PendingAttachment>,
        failures: List<String>
    ) {
        _uiState.update { state ->
            val merged = state.attachments + loaded
            val suggestedName = if (state.outputFileName.isBlank() && merged.isNotEmpty()) {
                suggestDocxName(merged)
            } else {
                state.outputFileName
            }
            val msg = when {
                loaded.isNotEmpty() && failures.isEmpty() -> "已添加 ${loaded.size} 个附件"
                loaded.isNotEmpty() && failures.isNotEmpty() ->
                    "成功 ${loaded.size} 个，失败 ${failures.size} 个：${failures.first()}"
                failures.isNotEmpty() -> failures.first()
                else -> null
            }
            state.copy(
                attachments = merged,
                outputFileName = suggestedName,
                isBusy = false,
                busyMessage = "",
                userMessage = msg
            )
        }
    }

    private fun suggestDocxName(attachments: List<PendingAttachment>): String {
        return if (attachments.size == 1) {
            attachments.first().fileName.substringBeforeLast('.', attachments.first().fileName)
        } else {
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
            "XML附件合集_$stamp"
        }
    }
}
