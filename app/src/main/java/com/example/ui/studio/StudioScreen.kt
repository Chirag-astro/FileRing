package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ConversionRecord
import com.example.data.local.ConverterSettings
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberText
import com.example.ui.theme.BorderLight
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CobaltSoft
import com.example.ui.theme.DividerLight
import com.example.ui.theme.GreenSoft
import com.example.ui.theme.GreenText
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.IndigoText
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.SurfaceCanvas
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.FileActions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    recentRecords: List<ConversionRecord>,
    settings: ConverterSettings,
    onPickDocument: () -> Unit,
    onPickPhoto: () -> Unit,
    onShareRecord: (ConversionRecord) -> Unit,
    onSaveRecord: (ConversionRecord) -> Unit,
    onOpenRecord: (ConversionRecord) -> Unit,
    onDeleteRecord: (ConversionRecord) -> Unit,
    onClearHistory: () -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onChangeQuality: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = SurfaceCanvas,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Crisp native Android top header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayLarge,
                        color = TextPrimary
                    )
                    IconButton(
                        onClick = { showSettings = true },
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Clean side-by-side functional action tiles
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PickerTile(
                        title = stringResource(R.string.pick_file),
                        subtitle = stringResource(R.string.pick_file_sub),
                        icon = Icons.Rounded.UploadFile,
                        containerColor = CobaltPrimary,
                        contentColor = SurfaceCard,
                        subColor = SurfaceCard.copy(alpha = 0.80f),
                        border = null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_file_button"),
                        onClick = onPickDocument
                    )
                    PickerTile(
                        title = stringResource(R.string.pick_photo),
                        subtitle = stringResource(R.string.pick_photo_sub),
                        icon = Icons.Rounded.PhotoLibrary,
                        containerColor = SurfaceCard,
                        contentColor = TextPrimary,
                        subColor = TextSecondary,
                        border = BorderStroke(1.dp, DividerLight),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_photo_button"),
                        onClick = onPickPhoto
                    )
                }
            }

            // Subtle, single-row Share sheet tip
            item {
                Surface(
                    color = CobaltSoft.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.IosShare,
                            contentDescription = null,
                            tint = CobaltPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.share_tip),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Recent section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.recent_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        if (recentRecords.isNotEmpty()) {
                            Surface(
                                color = Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Button, onClick = onClearHistory)
                                    .testTag("clear_history_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.clear_all),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CobaltPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    if (recentRecords.isEmpty()) {
                        EmptyHistoryState()
                    } else {
                        Surface(
                            color = SurfaceCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, DividerLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                recentRecords.forEachIndexed { idx, record ->
                                    HistoryRow(
                                        record = record,
                                        onShare = { onShareRecord(record) },
                                        onSave = { onSaveRecord(record) },
                                        onOpen = { onOpenRecord(record) },
                                        onDelete = { onDeleteRecord(record) }
                                    )
                                    if (idx < recentRecords.lastIndex) {
                                        HorizontalDivider(
                                            color = DividerLight,
                                            modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showSettings) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = sheetState,
            containerColor = SurfaceCard,
            contentColor = TextPrimary
        ) {
            SettingsSheet(
                settings = settings,
                onToggleHaptics = onToggleHaptics,
                onChangeQuality = onChangeQuality
            )
        }
    }
}

@Composable
private fun PickerTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    subColor: Color,
    border: BorderStroke?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(18.dp),
        border = border,
        modifier = modifier
            .height(116.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(26.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subColor
                )
            }
        }
    }
}

@Composable
private fun EmptyHistoryState() {
    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, DividerLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 44.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SurfaceSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = stringResource(R.string.empty_recent),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = stringResource(R.string.empty_recent_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun HistoryRow(
    record: ConversionRecord,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val existing = remember(record.outputPathsJoined) { record.existingFiles() }
    val isBatch = record.pageCount > 1
    var menuExpanded by remember { mutableStateOf(false) }
    val (badgeBg, badgeFg) = formatBadgeColors(record.targetFormat)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = existing.isNotEmpty(), onClick = onOpen)
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .testTag("history_item_${record.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Rounded format badge tile
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = record.targetFormat.take(4),
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = badgeFg
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = record.sourceName,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val pagesText = if (isBatch) " · ${record.pageCount} pages" else ""
            val delta = FileActions.formatDelta(record.sourceSizeBytes, record.outputSizeBytes)
            Text(
                text = "${record.sourceFormat} to ${record.targetFormat}$pagesText · ${FileActions.formatBytes(record.outputSizeBytes)}${if (delta.isNotEmpty()) " ($delta)" else ""}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (existing.isNotEmpty()) {
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.cd_share_item),
                    tint = TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_more_options),
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SurfaceCard
            ) {
                if (existing.isNotEmpty()) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.open_action), color = TextPrimary) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = TextSecondary) },
                        onClick = {
                            menuExpanded = false
                            onOpen()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (isBatch) stringResource(R.string.save_zip_action) else stringResource(R.string.save_action),
                                color = TextPrimary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (isBatch) Icons.Rounded.FolderZip else Icons.Rounded.SaveAlt,
                                null,
                                tint = TextSecondary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onSave()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete_action), color = TextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = TextSecondary) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

private fun formatBadgeColors(ext: String): Pair<Color, Color> = when (ext.uppercase()) {
    "JPG", "JPEG", "PNG", "WEBP", "BMP", "ICO" -> GreenSoft to GreenText
    "PDF", "DOCX", "HTML", "MD", "TXT" -> CobaltSoft to CobaltPrimary
    "JSON", "CSV", "XML" -> AmberSoft to AmberText
    else -> IndigoSoft to IndigoText
}

@Composable
private fun SettingsSheet(
    settings: ConverterSettings,
    onToggleHaptics: (Boolean) -> Unit,
    onChangeQuality: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.haptics_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Vibrate lightly as you move across formats",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Switch(
                checked = settings.hapticsEnabled,
                onCheckedChange = onToggleHaptics,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = SurfaceCard,
                    checkedTrackColor = CobaltPrimary,
                    uncheckedTrackColor = SurfaceSubtle
                ),
                modifier = Modifier.testTag("haptics_switch")
            )
        }

        HorizontalDivider(color = DividerLight)

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.quality_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "${settings.lossyQuality}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = CobaltPrimary
                )
            }
            Slider(
                value = settings.lossyQuality.toFloat(),
                onValueChange = { onChangeQuality(it.toInt()) },
                valueRange = 40f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = CobaltPrimary,
                    activeTrackColor = CobaltPrimary,
                    inactiveTrackColor = BorderLight
                ),
                modifier = Modifier.testTag("quality_slider")
            )
            Text(
                text = "Used for JPG and WebP exports. 98% or higher saves WebP losslessly on Android 11+.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}
