package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.ConversionResult
import com.example.ui.radial.RadialConverterOverlay
import com.example.ui.studio.StudioScreen
import com.example.ui.theme.FileRingTheme
import com.example.ui.util.FileActions
import com.example.ui.viewmodel.ConverterViewModel
import com.example.ui.viewmodel.WheelUiState
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: ConverterViewModel by viewModels {
        val app = application as FileRingApp
        ConverterViewModel.Factory(app, app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FileRingTheme {
                val context = LocalContext.current
                val wheelState by viewModel.wheelState.collectAsStateWithLifecycle()
                val recentRecords by viewModel.recentRecords.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()

                var pendingSaveFile by remember { mutableStateOf<File?>(null) }
                var pendingZipFiles by remember { mutableStateOf<List<File>?>(null) }
                var pendingFolderBatch by remember { mutableStateOf<ConversionResult?>(null) }

                val openDocumentLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri -> if (uri != null) viewModel.inspectUri(uri) }

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri -> if (uri != null) viewModel.inspectUri(uri) }

                val saveSingleLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("*/*")
                ) { destUri ->
                    val single = pendingSaveFile
                    val zipList = pendingZipFiles
                    pendingSaveFile = null
                    pendingZipFiles = null
                    if (destUri != null) {
                        when {
                            zipList != null -> {
                                val ok = FileActions.zipFilesToUri(context, zipList, destUri)
                                if (ok) Toast.makeText(
                                    context,
                                    context.getString(R.string.saved_toast, "archive.zip"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            single != null && single.exists() -> {
                                val ok = FileActions.copyFileToUri(context, single, destUri)
                                if (ok) Toast.makeText(
                                    context,
                                    context.getString(R.string.saved_toast, single.name),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }

                val saveFolderLauncher = rememberLauncherForActivityResult(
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

                val wheelVisible = wheelState !is WheelUiState.Idle

                BackHandler(enabled = wheelVisible) {
                    if (wheelState !is WheelUiState.Converting) viewModel.dismissWheel()
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    StudioScreen(
                        recentRecords = recentRecords,
                        settings = settings,
                        onPickDocument = { openDocumentLauncher.launch(arrayOf("*/*")) },
                        onPickPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onShareRecord = { record ->
                            val files = record.existingFiles()
                            val uris = files.map { FileActions.uriForFile(context, it) }
                            FileActions.shareFiles(context, uris, record.outputMime)
                        },
                        onSaveRecord = { record ->
                            val files = record.existingFiles()
                            if (files.size > 1) {
                                pendingZipFiles = files
                                val base = record.sourceName.substringBeforeLast('.')
                                saveSingleLauncher.launch("${base}_${record.targetFormat.lowercase()}_pages.zip")
                            } else if (files.size == 1) {
                                pendingSaveFile = files.first()
                                saveSingleLauncher.launch(files.first().name)
                            }
                        },
                        onOpenRecord = { record ->
                            val first = record.existingFiles().firstOrNull()
                            if (first != null) {
                                FileActions.openFile(
                                    context,
                                    FileActions.uriForFile(context, first),
                                    record.outputMime
                                )
                            }
                        },
                        onDeleteRecord = viewModel::deleteRecord,
                        onClearHistory = viewModel::clearHistory,
                        onToggleHaptics = viewModel::setHapticsEnabled,
                        onChangeQuality = viewModel::setLossyQuality
                    )

                    AnimatedVisibility(
                        visible = wheelVisible,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(130))
                    ) {
                        RadialConverterOverlay(
                            state = wheelState,
                            haptics = viewModel.haptics,
                            hapticsEnabled = settings.hapticsEnabled,
                            isSystemShareOverlay = false,
                            onHoverSlice = viewModel::updateHoveredSlice,
                            onCommitTarget = viewModel::convertToTarget,
                            onShareResult = { result ->
                                FileActions.shareFiles(
                                    context,
                                    result.outputUris,
                                    result.targetFormat.mimeType
                                )
                            },
                            onSaveSingle = { result ->
                                pendingSaveFile = result.outputFile
                                saveSingleLauncher.launch(result.outputFile.name)
                            },
                            onSaveFolder = { result ->
                                pendingFolderBatch = result
                                saveFolderLauncher.launch(null)
                            },
                            onSaveZip = { result ->
                                pendingZipFiles = result.outputFiles
                                val base = result.sourceName.substringBeforeLast('.')
                                saveSingleLauncher.launch("${base}_${result.targetFormat.extension}_pages.zip")
                            },
                            onOpenPage = { result, pageIdx ->
                                val uri = result.outputUris.getOrNull(pageIdx) ?: return@RadialConverterOverlay
                                FileActions.openFile(context, uri, result.targetFormat.mimeType)
                            },
                            onConvertAgain = viewModel::resetToReady,
                            onDismiss = viewModel::dismissWheel
                        )
                    }
                }
            }
        }
    }
}
