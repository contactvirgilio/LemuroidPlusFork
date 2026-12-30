package com.swordfish.lemuroid.app.mobile.feature.settings.general

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.shared.ui.CenterCards
import com.swordfish.lemuroid.app.shared.backup.BackupAmount
import com.swordfish.lemuroid.app.shared.backup.BackupPart
import com.swordfish.lemuroid.app.shared.backup.SaveFileImporter
import com.swordfish.lemuroid.app.shared.backup.SavesBackupManager
import com.swordfish.lemuroid.app.utils.android.settings.LemuroidCardSettingsGroup
import com.swordfish.lemuroid.app.utils.android.settings.LemuroidSettingsMenuLink
import com.swordfish.lemuroid.lib.library.GameSystem
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.launch
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Backup" section of the settings: Export puts the chosen parts in a zip file, and Import accepts such
 * zips (asking which parts) as well as single in-game save files (.sav/.srm) from other emulators.
 */
@Composable
fun BackupSettings(
    retrogradeDb: RetrogradeDatabase,
    // Lemuroid Plus: the card is shared with the other System rows, added after the backup ones.
    title: @Composable () -> Unit = { Text(text = stringResource(id = R.string.settings_category_backup)) },
    accent: androidx.compose.ui.graphics.Color? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    extra: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backupManager = remember { SavesBackupManager(context.applicationContext, retrogradeDb) }
    val saveFileImporter = remember { SaveFileImporter(context.applicationContext, retrogradeDb) }

    var busy by remember { mutableStateOf(false) }

    // Export progress as (files done, total files), or null when no export is running.
    var exportProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    // Choosing what to export; the choice outlives Android's own screen for naming the file.
    var choosingExport by remember { mutableStateOf(false) }
    var exportAmounts by remember { mutableStateOf<Map<BackupPart, BackupAmount>>(emptyMap()) }
    var exportChoice by rememberSaveable { mutableStateOf("") }

    // Backup zips waiting for the choice, and the save files picked together with them.
    var pendingZips by remember { mutableStateOf<List<SaveFileImporter.PickedFile>>(emptyList()) }
    var pendingContents by remember { mutableStateOf<SavesBackupManager.Contents?>(null) }
    var pendingSaveFiles by remember { mutableStateOf<List<SaveFileImporter.PickedFile>>(emptyList()) }

    // Save files that could not be matched to a game by name, waiting for the user to pick one.
    var unmatchedFiles by remember { mutableStateOf<List<SaveFileImporter.PickedFile>>(emptyList()) }
    var allGames by remember { mutableStateOf<List<Game>>(emptyList()) }
    var importedFiles by remember { mutableStateOf(0) }

    // Saves inside a zip whose names did not match any game (only matched by name, no picker).
    var skippedFiles by remember { mutableStateOf(0) }

    fun toast(
        title: String,
        value: String,
    ) = CenterCards.show(title, value.take(120), 2200L)

    // What came back from the zips. New settings are read when the app starts, so then it restarts.
    var importedParts by remember { mutableStateOf<Set<BackupPart>>(emptySet()) }

    fun finishImport() {
        when {
            skippedFiles > 0 ->
                toast(
                    context.getString(R.string.backup_card_import_title),
                    context.getString(R.string.backup_card_import_skipped, importedFiles, skippedFiles),
                )
            importedParts.isNotEmpty() ->
                toast(
                    context.getString(R.string.backup_card_import_title),
                    importedParts.sorted().joinToString(" · ") { context.getString(it.title) },
                )
            importedFiles > 0 ->
                toast(
                    context.getString(R.string.backup_card_import_title),
                    context.getString(R.string.backup_card_imported, importedFiles),
                )
        }
        importedFiles = 0
        skippedFiles = 0
        if (BackupPart.SETTINGS in importedParts) {
            // Also when you leave this screen. Stays busy until then.
            val app = context.applicationContext
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ restartApp(app) }, 1800)
        } else {
            busy = false
        }
        importedParts = emptySet()
    }

    /** Restores the confirmed zips, then imports the save files (asking for unmatched ones). */
    fun runImport(
        zips: List<SaveFileImporter.PickedFile>,
        parts: Set<BackupPart>,
        saveFiles: List<SaveFileImporter.PickedFile>,
    ) {
        busy = true
        scope.launch {
            zips.forEach { zip ->
                runCatching {
                    val result = backupManager.import(zip.uri, parts)
                    val (imported, skipped) = saveFileImporter.importLooseSaves(result.looseSaves)
                    skipped.forEach { Timber.i("No game matches save file: $it") }
                    importedFiles += result.files + imported
                    skippedFiles += skipped.size
                    importedParts = importedParts + result.parts + (if (imported > 0) setOf(BackupPart.SAVES) else emptySet())
                }
                    .onFailure {
                        Timber.e(it, "Backup import failed for ${zip.name}")
                        toast(context.getString(R.string.backup_card_import_failed_title), "${zip.name}: ${it.message ?: ""}")
                    }
            }

            if (saveFiles.isNotEmpty()) {
                runCatching {
                    val plan = saveFileImporter.plan(saveFiles)
                    plan.matched.forEach { (file, game) ->
                        runCatching { saveFileImporter.import(file, game) }
                            .onSuccess { importedFiles++ }
                            .onFailure { Timber.e(it, "Failed to import ${file.name}") }
                    }
                    allGames = plan.games
                    unmatchedFiles = plan.unmatched
                }.onFailure {
                    Timber.e(it, "Save files import failed")
                    toast(context.getString(R.string.backup_card_import_failed_title), it.message ?: "")
                }
            }

            if (unmatchedFiles.isEmpty()) finishImport()
        }
    }

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            busy = true
            exportProgress = 0 to 0
            scope.launch {
                runCatching {
                    val parts = BackupPart.entries.filter { it.name in exportChoice.split(',') }.toSet()
                    backupManager.export(uri, parts) { done, total ->
                        scope.launch { if (exportProgress != null) exportProgress = done to total }
                    }
                }
                    .onSuccess { toast(
                            context.getString(R.string.backup_card_export_title),
                            context.getString(R.string.backup_card_exported, it.files),
                        ) }
                    .onFailure {
                        Timber.e(it, "Backup export failed")
                        toast(context.getString(R.string.backup_card_export_failed_title), it.message ?: "")
                    }
                exportProgress = null
                busy = false
            }
        }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isEmpty()) return@rememberLauncherForActivityResult
            busy = true
            scope.launch {
                val files = saveFileImporter.describe(uris)
                val (zips, saveFiles) = files.partition { it.isBackupZip }
                if (zips.isEmpty()) {
                    runImport(emptyList(), emptySet(), saveFiles)
                } else {
                    // Says what is in there and asks what to bring back.
                    val read =
                        zips.mapNotNull { zip ->
                            runCatching { zip to backupManager.contents(zip.uri) }
                                .onFailure {
                                    Timber.e(it, "Cannot read ${zip.name}")
                                    toast(context.getString(R.string.backup_card_import_failed_title), "${zip.name}: ${it.message ?: ""}")
                                }.getOrNull()
                        }
                    busy = false
                    if (read.isEmpty()) {
                        if (saveFiles.isNotEmpty()) runImport(emptyList(), emptySet(), saveFiles)
                    } else {
                        val all = LinkedHashMap<BackupPart, BackupAmount>()
                        read.forEach { (_, contents) ->
                            contents.parts.forEach { (part, amount) -> all[part] = (all[part] ?: BackupAmount()) + amount }
                        }
                        pendingSaveFiles = saveFiles
                        pendingZips = read.map { it.first }
                        pendingContents = SavesBackupManager.Contents(all, read.singleOrNull()?.second?.date)
                    }
                }
            }
        }

    LemuroidCardSettingsGroup(title = title, accent = accent, icon = icon) {
        val progress = exportProgress
        if (progress != null) {
            ExportProgressRow(done = progress.first, total = progress.second)
        } else {
            LemuroidSettingsMenuLink(
                title = { Text(text = stringResource(id = R.string.settings_title_backup_export)) },
                subtitle = { Text(text = stringResource(id = R.string.settings_description_backup_export)) },
                enabled = !busy,
                onClick = {
                    choosingExport = true
                    scope.launch { exportAmounts = backupManager.amounts() }
                },
            )
        }
        LemuroidSettingsMenuLink(
            title = { Text(text = stringResource(id = R.string.settings_title_backup_import)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_backup_import)) },
            enabled = !busy,
            onClick = { importLauncher.launch(arrayOf("*/*")) },
        )
        extra()
    }

    if (choosingExport) {
        BackupPartsDialog(
            title = stringResource(id = R.string.settings_title_backup_export),
            subtitle = null,
            available = BackupPart.entries.toSet(),
            amounts = exportAmounts,
            chosenAtFirst = BackupPart.entries.filter { it.onAtFirst }.toSet(),
            importing = false,
            accent = accent,
            onDismiss = { choosingExport = false },
            onConfirm = { parts ->
                choosingExport = false
                exportChoice = parts.joinToString(",") { it.name }
                exportLauncher.launch(defaultBackupName())
            },
        )
    }

    val contents = pendingContents
    if (contents != null) {
        val close = {
            pendingZips = emptyList()
            pendingSaveFiles = emptyList()
            pendingContents = null
        }
        BackupPartsDialog(
            title = stringResource(id = R.string.settings_title_backup_import),
            subtitle =
                contents.date?.let {
                    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMM")
                    stringResource(id = R.string.backup_import_date, SimpleDateFormat(pattern, locale).format(Date(it)))
                },
            available = contents.parts.keys,
            amounts = contents.parts,
            chosenAtFirst = contents.parts.keys,
            importing = true,
            accent = accent,
            onDismiss = close,
            onConfirm = { parts ->
                val zips = pendingZips
                val saveFiles = pendingSaveFiles
                close()
                runImport(zips, parts, saveFiles)
            },
        )
    }

    val currentFile = unmatchedFiles.firstOrNull()
    if (currentFile != null) {
        GamePickerDialog(
            fileName = currentFile.name,
            games = allGames,
            onGameSelected = { game ->
                unmatchedFiles = unmatchedFiles.drop(1)
                scope.launch {
                    runCatching { saveFileImporter.import(currentFile, game) }
                        .onSuccess { importedFiles++ }
                        .onFailure {
                            Timber.e(it, "Failed to import ${currentFile.name}")
                            toast(context.getString(R.string.backup_card_import_failed_title), it.message ?: "")
                        }
                    if (unmatchedFiles.isEmpty()) finishImport()
                }
            },
            onSkip = {
                unmatchedFiles = unmatchedFiles.drop(1)
                if (unmatchedFiles.isEmpty()) finishImport()
            },
        )
    }
}

/** Starts the app again: many settings are read once, when it starts. */
private fun restartApp(context: android.content.Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.component ?: return
    context.startActivity(android.content.Intent.makeRestartActivityTask(launch))
    Runtime.getRuntime().exit(0)
}

/** Shown in place of "Export" while an export runs: a live bar with a file count. */
@Composable
private fun ExportProgressRow(
    done: Int,
    total: Int,
) {
    val fraction = if (total > 0) done.toFloat() / total else 0f
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(
            text = stringResource(id = R.string.backup_exporting),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (total > 0) {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(
                text = if (total > 0) stringResource(id = R.string.backup_export_progress, done, total) else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (total > 0) "${(fraction * 100).toInt()}%" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Lets the user choose which game a save file belongs to, with a search box. */
@Composable
private fun GamePickerDialog(
    fileName: String,
    games: List<Game>,
    onGameSelected: (Game) -> Unit,
    onSkip: () -> Unit,
) {
    var query by remember(fileName) { mutableStateOf("") }
    val filtered =
        remember(query, games) {
            games.filter { query.isBlank() || it.displayName().contains(query.trim(), ignoreCase = true) }
        }

    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text(text = stringResource(id = R.string.backup_pick_game_title)) },
        text = {
            com.swordfish.lemuroid.app.mobile.shared.compose.ui.KeepStatusBarHidden()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(id = R.string.backup_pick_game_message, fileName),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(text = stringResource(id = R.string.backup_pick_game_search)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(filtered, key = { it.id }) { game ->
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onGameSelected(game) }
                                    .padding(vertical = 10.dp),
                        ) {
                            Text(
                                text = game.displayName(),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(id = GameSystem.findById(game.systemId).shortTitleResId),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onSkip) {
                Text(text = stringResource(id = R.string.backup_pick_game_skip))
            }
        },
    )
}

private fun defaultBackupName(): String {
    val date = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
    return "Lemuroid-backup-$date.zip"
}
