package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.ConversionResult
import com.example.ui.radial.RadialConverterOverlay
import com.example.ui.theme.FileRingTheme
import com.example.ui.util.FileActions
import com.example.ui.viewmodel.ConverterViewModel
import com.example.ui.viewmodel.WheelUiState
import java.io.File

class ShareActivity : ComponentActivity() {

    private val viewModel: ConverterViewModel by viewModels {
        val app = application as FileRingApp
        ConverterViewModel.Factory(app, app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sharedUri = extractSharedUri(intent)
        if (sharedUri == null) {
            Toast.makeText(this, getString(R.string.error_no_file), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        viewModel.inspectUri(sharedUri)

        setContent {
            FileRingTheme {
                val context = LocalContext.current
                val wheelState by viewModel.wheelState.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                var pendingSaveFile by remember { mutableStateOf<File?>(null) }
                var pendingZipFiles by remember { mutableStateOf<List<File>?>(null) }
                var pendingFolderBatch by remember { mutableStateOf<ConversionResult?>(null) }

                val saveLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("*/*")
                ) { destUri ->
                    val single = pendingSaveFile
                    val zipList = pendingZipFiles
                    pendingSaveFile = null
                    pendingZipFiles = null
                    if (destUri != null) {
                        when {
                            zipList != null -> {
                                if (FileActions.zipFilesToUri(context, zipList, destUri)) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.saved_toast, "archive.zip"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            single != null && single.exists() -> {
                                if (FileActions.copyFileToUri(context, single, destUri)) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.saved_toast, single.name),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }
                }

                val folderLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { treeUri ->
                    val batch = pendingFolderBatch
                    pendingFolderBatch = null
                    if (treeUri != null && batch != null) {
                        val count = FileActions.copyFilesToTreeUri(
                            context,
                            batch.outputFiles,
                            batch.targetFormat.mimeType,
                            treeUri
                        )
                        if (count > 0) Toast.makeText(
                            context,
                            context.getString(R.string.saved_folder_toast, count),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                LaunchedEffect(wheelState) {
                    if (wheelState is WheelUiState.Idle) finishOverlay()
                }

                BackHandler { finishOverlay() }

                RadialConverterOverlay(
                    state = wheelState,
                    haptics = viewModel.haptics,
                    hapticsEnabled = settings.hapticsEnabled,
                    isSystemShareOverlay = true,
                    onHoverSlice = viewModel::updateHoveredSlice,
                    onCommitTarget = viewModel::convertToTarget,
                    onShareResult = { result ->
                        FileActions.shareFiles(context, result.outputUris, result.targetFormat.mimeType)
                    },
                    onSaveSingle = { result ->
                        pendingSaveFile = result.outputFile
                        saveLauncher.launch(result.outputFile.name)
                    },
                    onSaveFolder = { result ->
                        pendingFolderBatch = result
                        folderLauncher.launch(null)
                    },
                    onSaveZip = { result ->
                        pendingZipFiles = result.outputFiles
                        val base = result.sourceName.substringBeforeLast('.')
                        saveLauncher.launch("${base}_${result.targetFormat.extension}_pages.zip")
                    },
                    onOpenPage = { result, idx ->
                        val uri = result.outputUris.getOrNull(idx) ?: return@RadialConverterOverlay
                        FileActions.openFile(context, uri, result.targetFormat.mimeType)
                    },
                    onConvertAgain = viewModel::resetToReady,
                    onDismiss = { finishOverlay() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractSharedUri(intent)?.let { viewModel.inspectUri(it) }
    }

    private fun extractSharedUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                } ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list?.firstOrNull() ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            }
            else -> intent.data
        }
    }

    private fun finishOverlay() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
