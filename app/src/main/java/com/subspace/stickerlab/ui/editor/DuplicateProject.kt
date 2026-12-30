package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.LabStore

/** Asks for the suffix of a variant and saves the project as it is now under that name; the editor stays in this one. */
@Composable
internal fun DuplicateProjectDialog(title: String, vm: EditorViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var suffix by remember { mutableStateOf(LabStore.freeSuffix(ctx, title)) }
    val name = LabStore.variantName(title, suffix)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Save as duplicate") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                com.subspace.stickerlab.ui.common.SelectAllField(suffix, { suffix = it }, open = true, onSubmit = { onClose(); vm.launchDuplicate(name) }, placeholder = { Text("Suffix of the variant") })
                Text("Saved as \"$name\"", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                Text(
                    "A project of its own with everything as it is now. You keep working in this one, and it does not change.",
                    fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onClose(); vm.launchDuplicate(name) }) { Text("Save duplicate") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}
