package com.xmltoword.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xmltoword.app.data.DocxExporter
import com.xmltoword.app.data.XmlLinkDownloader
import com.xmltoword.app.model.ExportResult
import com.xmltoword.app.ui.MainScreen
import com.xmltoword.app.ui.MainViewModel
import com.xmltoword.app.ui.theme.XmlToWordTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val pickXmlFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.addLocalFiles(uris)
        }
    }

    private val saveAsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument(DocxExporter.DOCX_MIME_TYPE)
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.saveLatestExportToUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIncomingIntent(intent)

        setContent {
            XmlToWordTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                MainScreen(
                    state = state,
                    onPickFiles = {
                        pickXmlFilesLauncher.launch(
                            arrayOf("text/xml", "application/xml", "*/*")
                        )
                    },
                    onAddLinks = { raw -> viewModel.addXmlLinks(raw) },
                    onRemoveAttachment = { id -> viewModel.removeAttachment(id) },
                    onRenameAttachment = { id, newName -> viewModel.renameAttachment(id, newName) },
                    onClearAll = { viewModel.clearAll() },
                    onOutputNameChange = { name -> viewModel.updateOutputFileName(name) },
                    onIncludeTitleChange = { include -> viewModel.updateIncludeTitle(include) },
                    onGenerateWord = { viewModel.generateWord() },
                    onShareExport = { export -> shareDocx(export) },
                    onOpenExport = { export -> openDocx(export) },
                    onSaveAsExport = { export -> saveAsLauncher.launch(export.outputFileName) },
                    onDismissExport = { viewModel.dismissExportDialog() },
                    onConsumeMessage = { viewModel.consumeMessage() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uris = linkedSetOf<Uri>()
                intent.data?.let { uris.add(it) }
                intent.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) {
                        clip.getItemAt(i).uri?.let { uris.add(it) }
                    }
                }
                if (uris.isNotEmpty()) {
                    viewModel.addLocalFiles(uris.toList())
                }
            }

            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                when {
                    streamUri != null -> viewModel.addLocalFiles(listOf(streamUri))
                    !sharedText.isNullOrBlank() && XmlLinkDownloader.extractUrls(sharedText).isNotEmpty() -> {
                        viewModel.addXmlLinks(sharedText)
                    }
                }
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = IntentCompat.getParcelableArrayListExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
                if (!uris.isNullOrEmpty()) {
                    viewModel.addLocalFiles(uris)
                }
            }
        }
    }

    private fun shareDocx(export: ExportResult) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = DocxExporter.DOCX_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, export.shareUri)
            putExtra(Intent.EXTRA_SUBJECT, export.outputFileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            startActivity(Intent.createChooser(shareIntent, "分享 Word 文件"))
        }.onFailure {
            Toast.makeText(this, "未找到可分享的目标应用", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openDocx(export: ExportResult) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(export.shareUri, DocxExporter.DOCX_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            startActivity(Intent.createChooser(viewIntent, "打开 Word 文件"))
        }.onFailure {
            Toast.makeText(this, "本机未安装可打开 .docx 的应用", Toast.LENGTH_SHORT).show()
        }
    }
}
