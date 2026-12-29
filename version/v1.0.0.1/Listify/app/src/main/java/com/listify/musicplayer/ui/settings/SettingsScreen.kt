package com.listify.musicplayer.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.listify.musicplayer.BuildConfig
import com.listify.musicplayer.data.entities.ExcludedFolderEntity
import com.listify.musicplayer.data.entities.ScanFolderEntity
import com.listify.musicplayer.data.entities.SkippedFileEntity
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.data.entities.UserSettingsEntity
import com.listify.musicplayer.domain.models.AccentColorOption
import com.listify.musicplayer.domain.models.AppThemeMode
import com.listify.musicplayer.domain.models.DuplicateGroup
import com.listify.musicplayer.domain.models.RepeatModeOption
import com.listify.musicplayer.domain.models.ScanProgress
import com.listify.musicplayer.util.Constants
import com.listify.musicplayer.util.FormatUtils

@Composable
fun SettingsScreen(
    settings: UserSettingsEntity,
    totalLibrarySize: Long,
    artworkCacheSize: Long,
    skippedCount: Int,
    missingCount: Int,
    scanProgress: ScanProgress,
    onSetTheme: (AppThemeMode) -> Unit,
    onSetAccent: (AccentColorOption) -> Unit,
    onToggleArtworkColors: (Boolean) -> Unit,
    onOpenManageFolders: () -> Unit,
    onOpenSkippedFiles: () -> Unit,
    onOpenFileManager: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onManualImportFile: () -> Unit,
    onRescan: () -> Unit,
    onUpdateSettings: (UserSettingsEntity.() -> UserSettingsEntity) -> Unit,
    onClearArtworkCache: () -> Unit,
    onBackupNow: () -> Unit,
    onChooseBackupFolder: () -> Unit,
    onRestoreLatest: () -> Unit,
    onRestoreFromFile: () -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    val currentTheme = runCatching { AppThemeMode.valueOf(settings.themeMode) }.getOrDefault(AppThemeMode.DARK)
    val currentAccent = AccentColorOption.fromKey(settings.accentColorKey)
    val currentRepeat = runCatching { RepeatModeOption.valueOf(settings.defaultRepeatMode) }.getOrDefault(RepeatModeOption.OFF)

    var showAboutDialog by remember { mutableStateOf(false) }
    var showHiosDialog by remember { mutableStateOf(false) }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Listify") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Listify v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold)
                    Text(Constants.TAGLINE, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "100% offline Android music player. Zero INTERNET permission, zero accounts, zero cloud, zero ads. Your files never leave your device.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Built with Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer, Room, Coil, Coroutines, Palette, Gson and WorkManager.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Close") } }
        )
    }

    if (showHiosDialog) {
        AlertDialog(
            onDismissRequest = { showHiosDialog = false },
            title = { Text("Tecno Camon 40 Pro / HiOS Tips") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("To keep background playback uninterrupted when the screen turns off on HiOS:", style = MaterialTheme.typography.bodyMedium)
                    Text("• Phone Settings → Battery → App Power Management → Listify → Set to Unrestricted / Don't Optimize.")
                    Text("• Lock Listify in the Recent Apps switcher so HiOS doesn't close it during idle cleanup.")
                    Text("• Notifications: Allow notifications so lock-screen controls stay visible.")
                    Text(
                        "Note: Dynamic Port visibility is controlled by HiOS system policy. Listify publishes standard Media3 MediaSession metadata and notifications so supported players can surface it automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showHiosDialog = false }) { Text("Got it") } }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = contentBottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp)
            )
        }

        // APPEARANCE
        item { SettingsSectionTitle("Appearance") }
        item {
            SettingsCard {
                Text("Theme", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mode == currentTheme,
                            onClick = { onSetTheme(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Accent Color", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentColorOption.entries.forEach { opt ->
                        val selected = opt == currentAccent
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(opt.hex))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onSetAccent(opt) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                SettingsSwitchRow(
                    title = "Artwork-based player colors",
                    subtitle = "Tint the full player backdrop from current album art",
                    checked = settings.useArtworkColors,
                    onCheckedChange = onToggleArtworkColors
                )
            }
        }

        // LIBRARY & SCANNER
        item { SettingsSectionTitle("Library & Safe Scanning") }
        item {
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Folder,
                    title = "Manage Scan Folders & Exclusions",
                    subtitle = "Whitelist only — WhatsApp & recordings always blocked",
                    onClick = onOpenManageFolders
                )
                SettingsNavRow(
                    icon = Icons.Rounded.Refresh,
                    title = if (scanProgress.isScanning) "Scanning…" else "Rescan Music Library",
                    subtitle = "Last scan: ${FormatUtils.formatRelativeDate(settings.lastScanAt)}",
                    onClick = onRescan
                )
                SettingsNavRow(
                    icon = Icons.Rounded.WarningAmber,
                    title = "Skipped Files ($skippedCount)",
                    subtitle = "Short clips or blocked formats you can add manually",
                    onClick = onOpenSkippedFiles
                )
                SettingsNavRow(
                    icon = Icons.Rounded.UploadFile,
                    title = "Manual File Import",
                    subtitle = "Pick a single audio file (or MP4 audio track)",
                    onClick = onManualImportFile
                )
                SettingsNavRow(
                    icon = Icons.Rounded.CleaningServices,
                    title = "Duplicate & Storage Cleaner",
                    subtitle = "Find identical files by content hash before deleting",
                    onClick = onOpenDuplicates
                )
                Spacer(Modifier.height(6.dp))
                Text("Minimum track length: ${settings.minDurationSeconds}s", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 60).forEach { secs ->
                        FilterChip(
                            selected = settings.minDurationSeconds == secs,
                            onClick = { onUpdateSettings { copy(minDurationSeconds = secs) } },
                            label = { Text(if (secs == 0) "Off" else "${secs}s") }
                        )
                    }
                }
                SettingsSwitchRow(
                    title = "Automatic background scan",
                    subtitle = "Refresh whitelist folders periodically",
                    checked = settings.autoScanEnabled,
                    onCheckedChange = { onUpdateSettings { copy(autoScanEnabled = it) } }
                )
                SettingsSwitchRow(
                    title = "Duplicate detection",
                    subtitle = "Hash files to spot copies and relink moved songs",
                    checked = settings.duplicateDetectionEnabled,
                    onCheckedChange = { onUpdateSettings { copy(duplicateDetectionEnabled = it) } }
                )
            }
        }

        // PLAYBACK
        item { SettingsSectionTitle("Playback") }
        item {
            SettingsCard {
                SettingsSwitchRow(
                    title = "Default shuffle",
                    subtitle = "Start new playback contexts shuffled",
                    checked = settings.defaultShuffle,
                    onCheckedChange = { onUpdateSettings { copy(defaultShuffle = it) } }
                )
                Spacer(Modifier.height(6.dp))
                Text("Default repeat mode", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepeatModeOption.entries.forEach { mode ->
                        FilterChip(
                            selected = mode == currentRepeat,
                            onClick = { onUpdateSettings { copy(defaultRepeatMode = mode.name) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
                SettingsSwitchRow(
                    title = "Resume last session",
                    subtitle = "Remember queue and track position across restarts",
                    checked = settings.resumeLastSession,
                    onCheckedChange = { onUpdateSettings { copy(resumeLastSession = it) } }
                )
                SettingsSwitchRow(
                    title = "Pause on headphone disconnect",
                    subtitle = "Automatically pause when earbuds or Bluetooth unplug",
                    checked = settings.pauseOnHeadsetDisconnect,
                    onCheckedChange = { onUpdateSettings { copy(pauseOnHeadsetDisconnect = it) } }
                )
                SettingsSwitchRow(
                    title = "Pause on audio focus loss",
                    subtitle = "Respect incoming calls and other media apps",
                    checked = settings.pauseOnFocusLoss,
                    onCheckedChange = { onUpdateSettings { copy(pauseOnFocusLoss = it) } }
                )
            }
        }

        // STORAGE & BACKUP
        item { SettingsSectionTitle("Storage & Backups") }
        item {
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Storage,
                    title = "File Manager",
                    subtitle = "Library: ${FormatUtils.formatFileSize(totalLibrarySize)}" +
                        (if (missingCount > 0) " • $missingCount missing" else ""),
                    onClick = onOpenFileManager
                )
                SettingsNavRow(
                    icon = Icons.Rounded.Palette,
                    title = "Clear Artwork Cache",
                    subtitle = "Cached thumbnails: ${FormatUtils.formatFileSize(artworkCacheSize)}",
                    onClick = onClearArtworkCache
                )
                SettingsSwitchRow(
                    title = "Automatic playlist backup",
                    subtitle = "Last backup: ${FormatUtils.formatRelativeDate(settings.lastBackupAt)}",
                    checked = settings.autoBackupEnabled,
                    onCheckedChange = { onUpdateSettings { copy(autoBackupEnabled = it) } }
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onBackupNow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Backup Now")
                    }
                    OutlinedButton(
                        onClick = onRestoreLatest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onChooseBackupFolder,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(if (settings.backupFolderUri != null) "Change Backup Folder" else "Set Backup Folder") }
                    OutlinedButton(
                        onClick = onRestoreFromFile,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Restore File") }
                }
                Text(
                    "Tip: Select a SAF backup folder (e.g. Music/Listify/Backups) so playlists & favourites can be restored cleanly after reinstalling.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        // DEVICE & ABOUT
        item { SettingsSectionTitle("Device & Privacy") }
        item {
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Rounded.BatterySaver,
                    title = "Tecno Camon 40 Pro / HiOS Setup",
                    subtitle = "Prevent background playback from being killed",
                    onClick = { showHiosDialog = true }
                )
                SettingsNavRow(
                    icon = Icons.Rounded.Shield,
                    title = "100% Offline Privacy Guarantee",
                    subtitle = "No INTERNET permission is declared in this app",
                    onClick = { showAboutDialog = true }
                )
                SettingsNavRow(
                    icon = Icons.Rounded.Info,
                    title = "About Listify",
                    subtitle = "Version ${BuildConfig.VERSION_NAME} • Licences & info",
                    onClick = { showAboutDialog = true }
                )
            }
        }
    }
}

@Composable
fun ManageFoldersScreen(
    scanFolders: List<ScanFolderEntity>,
    excludedFolders: List<ExcludedFolderEntity>,
    lastScanAt: Long,
    isScanning: Boolean,
    onBack: () -> Unit,
    onAddScanFolder: () -> Unit,
    onToggleScanFolder: (ScanFolderEntity) -> Unit,
    onRemoveScanFolder: (ScanFolderEntity) -> Unit,
    onAddExcludedFolderName: (String) -> Unit,
    onRemoveExcludedFolder: (ExcludedFolderEntity) -> Unit,
    onRescan: () -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    var showAddExclusion by remember { mutableStateOf(false) }
    var exclusionName by remember { mutableStateOf("") }

    if (showAddExclusion) {
        AlertDialog(
            onDismissRequest = { showAddExclusion = false },
            title = { Text("Exclude Folder Name") },
            text = {
                OutlinedTextField(
                    value = exclusionName,
                    onValueChange = { exclusionName = it },
                    label = { Text("Folder name or path fragment") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddExcludedFolderName(exclusionName)
                    exclusionName = ""
                    showAddExclusion = false
                }) { Text("Exclude") }
            },
            dismissButton = { TextButton(onClick = { showAddExclusion = false }) { Text("Cancel") } }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Column(modifier = Modifier.weight(1f)) {
                Text("Scan Folders", style = MaterialTheme.typography.titleLarge)
                Text("Last scan: ${FormatUtils.formatDateTime(lastScanAt)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRescan, enabled = !isScanning) {
                Icon(Icons.Rounded.Refresh, "Rescan")
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Button(
                    onClick = onAddScanFolder,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Music Folder (SAF)")
                }
            }
            item { SettingsSectionTitle("Permitted Folders (Whitelist)") }
            items(scanFolders, key = { "sf_${it.id}" }) { folder ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (folder.isPermissionRevoked) Icons.Rounded.WarningAmber else Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = if (folder.isPermissionRevoked) Color(0xFFFFB020) else MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(folder.displayName, style = MaterialTheme.typography.titleMedium)
                            val meta = if (folder.isPermissionRevoked) {
                                "Permission revoked — re-add this folder"
                            } else {
                                "${folder.songCount} songs • ${folder.relativePath}"
                            }
                            Text(meta, style = MaterialTheme.typography.bodyMedium, color = if (folder.isPermissionRevoked) Color(0xFFFFB020) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = folder.isEnabled, onCheckedChange = { onToggleScanFolder(folder) })
                        if (folder.sourceType == "SAF_TREE") {
                            IconButton(onClick = { onRemoveScanFolder(folder) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsSectionTitle("Excluded Folders (Never Scanned)")
                    TextButton(onClick = { showAddExclusion = true }) { Text("+ Exclude") }
                }
            }
            items(excludedFolders, key = { "ex_${it.id}" }) { ex ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FolderOff, null, tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ex.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (ex.isSystemDefault) "Protected by system rule" else "Custom user exclusion",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!ex.isSystemDefault) {
                            IconButton(onClick = { onRemoveExcludedFolder(ex) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Remove exclusion")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SkippedFilesScreen(
    skippedFiles: List<SkippedFileEntity>,
    onBack: () -> Unit,
    onAddManually: (SkippedFileEntity) -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text("Skipped Files (${skippedFiles.size})", style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (skippedFiles.isEmpty()) {
                item {
                    Text(
                        "No skipped files from your last scan.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                items(skippedFiles, key = { it.uriString }) { file ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${file.reason} • ${FormatUtils.formatDuration(file.durationMs)} • ${FormatUtils.formatFileSize(file.sizeBytes)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onAddManually(file) }) { Text("Add") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FileManagerScreen(
    songs: List<SongEntity>,
    onBack: () -> Unit,
    onRename: (SongEntity, String) -> Unit,
    onDelete: (SongEntity) -> Unit,
    onLocateMissing: (SongEntity) -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    var renameTarget by remember { mutableStateOf<SongEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    if (renameTarget != null) {
        val target = renameTarget!!
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New file name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRename(target, renameText)
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text("File Manager (${songs.size})", style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(songs, key = { "fm_${it.id}" }) { song ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (song.isAvailable) MaterialTheme.colorScheme.onSurface else Color(0xFFFFB020),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${song.folderPath} • ${FormatUtils.formatFileSize(song.sizeBytes)}" +
                                    (if (!song.isAvailable) " • MISSING" else ""),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!song.isAvailable) {
                            TextButton(onClick = { onLocateMissing(song) }) { Text("Locate") }
                        } else {
                            IconButton(onClick = {
                                renameText = song.displayName.substringBeforeLast('.')
                                renameTarget = song
                            }) { Icon(Icons.Rounded.Edit, "Rename") }
                        }
                        IconButton(onClick = { onDelete(song) }) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DuplicateCleanerScreen(
    groups: List<DuplicateGroup>,
    onBack: () -> Unit,
    onDeleteSong: (SongEntity) -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    val totalWasted = groups.sumOf { it.wastedBytes }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Column {
                Text("Duplicate Cleaner", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (groups.isEmpty()) "No duplicates found" else "${groups.size} groups • ${FormatUtils.formatFileSize(totalWasted)} reclaimable",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (groups.isEmpty()) {
                item {
                    Text(
                        "Your library has no duplicate audio files based on content hashes.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                items(groups, key = { it.contentHash }) { group ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "${group.songs.first().title} (${group.songs.size} copies • ${FormatUtils.formatFileSize(group.wastedBytes)} extra)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            group.songs.forEach { copy ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(copy.displayName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${copy.folderPath} • ${FormatUtils.formatFileSize(copy.sizeBytes)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onDeleteSong(copy) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Delete copy", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
