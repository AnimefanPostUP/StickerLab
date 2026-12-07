package com.subspace.stickerlab.ui.home

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.LabArchive
import com.subspace.stickerlab.data.LabBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Presets to / from a file, and a backup of the presets with the settings. */
@Composable
fun PresetTransferSetting() {
    val ctx = LocalContext.current
    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()
    fun run(what: String, f: () -> String) = runCatching(f).fold({ toast(it) }, { toast("$what failed: ${it.message}") })
    fun stamp() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { run("Export") { "Exported ${LabBackup.exportPrefabs(ctx, it)} presets" } }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { run("Import") { "Imported ${LabBackup.importPrefabs(ctx, it)} presets" } }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ export.launch("stickerlab-presets-${stamp()}.json") }, Modifier.weight(1f)) { Text("Export presets") }
        OutlinedButton({ import.launch(arrayOf("application/json", "application/octet-stream", "text/plain") + LabArchive.PICK_TYPES) }, Modifier.weight(1f)) {
            Text("Import presets")
        }
    }
    BackupNote("Your own presets (FX bundles, scenes, groups, particles, backgrounds) in one file, to share or move. Importing adds them; one with the same name and kind is replaced. A backup file can be imported here too (only its presets are taken).")

    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var withProjects by remember { mutableStateOf(false) }
    // a backup or restore with projects takes a while: it runs in the background, shown here
    var busy by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun runAsync(what: String, f: () -> String) {
        if (busy != null) return
        busy = "$what…"
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching(f) }
            busy = null
            r.fold({ toast(it) }, { toast("$what failed: ${it.message}") })
        }
    }
    fun backupTo(uri: Uri, projects: Boolean) = runAsync("Backup") {
        val (n, p) = LabBackup.exportBackup(ctx, uri, projects) { i, total -> busy = "Backing up project ${i + 1} of $total…" }
        "Backed up $n presets, the settings" + if (projects) " and $p projects" else ""
    }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { backupTo(it, false) }
    }
    val backupZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(LabArchive.MIME)) { uri ->
        uri?.let { backupTo(it, true) }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restoreUri = uri }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            {
                if (withProjects) backupZip.launch("stickerlab-backup-${stamp()}.zip")
                else backup.launch("stickerlab-backup-${stamp()}.json")
            },
            Modifier.weight(1f), enabled = busy == null,
        ) { Text("Backup") }
        OutlinedButton(
            { restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream") + LabArchive.PICK_TYPES) },
            Modifier.weight(1f), enabled = busy == null,
        ) { Text("Restore") }
    }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = busy == null) { withProjects = !withProjects },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(withProjects, { withProjects = it }, enabled = busy == null)
        Text("Include projects", fontSize = 14.sp)
    }
    busy?.let {
        Text(it, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(4.dp))
    }
    BackupNote(
        "A backup holds your presets and all settings. With projects, every project goes in too (one .zip file, can be big). " +
            "Restoring replaces the presets and settings; the backup's projects are added to the ones here.",
    )

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Restore backup?") },
            text = { Text("Your current presets are replaced by the backup's, and its settings replace the current ones. Projects in the backup are added as new projects.") },
            confirmButton = {
                TextButton({
                    restoreUri = null
                    runAsync("Restore") {
                        val r = LabBackup.restoreBackup(ctx, uri)
                        "Restored ${r.prefabs} presets" + (if (r.settings) " and the settings" else " (the file had no settings)") +
                            (if (r.projects > 0) ", ${r.projects} projects added" else "") +
                            (if (r.projectFailures.isNotEmpty()) ", ${r.projectFailures.size} projects failed: ${r.projectFailures.first()}" else "")
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton({ restoreUri = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BackupNote(text: String) {
    Text(text, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
}
