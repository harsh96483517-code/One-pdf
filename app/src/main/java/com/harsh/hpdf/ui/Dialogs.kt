package com.harsh.hpdf.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.MainViewModel
import com.harsh.hpdf.UiState
import com.harsh.hpdf.data.PdfDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DialogState {
    var rename by mutableStateOf<PdfDoc?>(null)
    var delete by mutableStateOf<List<PdfDoc>>(emptyList())
    var info by mutableStateOf<PdfDoc?>(null)
    var protect by mutableStateOf<PdfDoc?>(null)
    var tool by mutableStateOf<ToolDialog?>(null)
}

@Composable
fun HPdfDialogs(state: UiState, d: DialogState, vm: MainViewModel) {
    // Rename
    d.rename?.let { doc ->
        var text by remember(doc.uri) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { d.rename = null },
            title = { Text("Rename PDF") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, label = { Text("Name") }) },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = { vm.rename(doc, text.trim()); d.rename = null }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { d.rename = null }) { Text("Cancel") } },
        )
    }
    // Delete
    if (d.delete.isNotEmpty()) {
        val docs = d.delete
        AlertDialog(
            onDismissRequest = { d.delete = emptyList() },
            title = { Text(if (docs.size == 1) "Delete PDF?" else "Delete ${docs.size} PDFs?") },
            text = { Text("Delete removes the file from your device. \"Remove\" only takes it out of this library.") },
            confirmButton = { TextButton(onClick = { vm.deleteDocs(docs, true); d.delete = emptyList() }) { Text("Delete", color = Color(0xFFD32F2F)) } },
            dismissButton = {
                Row {
                    TextButton(onClick = { d.delete = emptyList() }) { Text("Cancel") }
                    TextButton(onClick = { vm.deleteDocs(docs, false); d.delete = emptyList() }) { Text("Remove") }
                }
            },
        )
    }
    // Document information
    d.info?.let { doc ->
        val live = state.docs.firstOrNull { it.uri == doc.uri } ?: doc
        val rows by produceState(emptyList<Pair<String, String>>(), live) { value = withContext(Dispatchers.IO) { vm.files.describe(live) } }
        AlertDialog(
            onDismissRequest = { d.info = null },
            title = { Text("Document information") },
            text = {
                Column {
                    rows.forEach { (k, v) ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Text(k, Modifier.width(96.dp), fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            Text(v, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { d.info = null }) { Text("Close") } },
        )
    }
    // Protect with password
    d.protect?.let { doc ->
        var pw by remember(doc.uri) { mutableStateOf("") }
        var pw2 by remember(doc.uri) { mutableStateOf("") }
        val ok = pw.isNotEmpty() && pw == pw2
        AlertDialog(
            onDismissRequest = { d.protect = null },
            title = { Text("Protect with password") },
            text = {
                Column {
                    OutlinedTextField(pw, { pw = it }, singleLine = true, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        pw2, { pw2 = it }, singleLine = true, label = { Text("Repeat password") },
                        visualTransformation = PasswordVisualTransformation(), isError = pw2.isNotEmpty() && pw != pw2,
                    )
                }
            },
            confirmButton = { TextButton(enabled = ok, onClick = { vm.protect(doc, pw); d.protect = null }) { Text("Protect") } },
            dismissButton = { TextButton(onClick = { d.protect = null }) { Text("Cancel") } },
        )
    }
    // A locked PDF was hit by a processing operation
    state.passwordRequest?.let { req ->
        var pw by remember(req) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { vm.dismissPasswordRequest() },
            title = { Text("Password required") },
            text = {
                OutlinedTextField(
                    pw, { pw = it }, singleLine = true, label = { Text("PDF password") },
                    visualTransformation = PasswordVisualTransformation(), isError = req.wrong,
                    supportingText = if (req.wrong) ({ Text("Wrong password, try again") }) else null,
                )
            },
            confirmButton = { TextButton(enabled = pw.isNotEmpty(), onClick = { vm.submitPassword(pw) }) { Text("Continue") } },
            dismissButton = { TextButton(onClick = { vm.dismissPasswordRequest() }) { Text("Cancel") } },
        )
    }
}

/** Blocks input and shows progress while a PDF operation runs. */
@Composable
fun BusyOverlay(text: String, progress: Float?) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.background(HColors.Card, RoundedCornerShape(24.dp)).padding(horizontal = 32.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (progress != null) LinearProgressIndicator(progress = { progress }, Modifier.width(180.dp))
            else CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Text(text, fontSize = 16.sp, color = HColors.Ink)
        }
    }
}
