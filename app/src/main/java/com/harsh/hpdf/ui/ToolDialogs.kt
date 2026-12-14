package com.harsh.hpdf.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.MainViewModel
import com.harsh.hpdf.UiState
import com.harsh.hpdf.data.LibraryFolder
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.pdf.PdfProcessor

sealed interface ToolDialog {
    data class Rotate(val doc: PdfDoc) : ToolDialog
    data class Reorder(val doc: PdfDoc) : ToolDialog
    data class Split(val doc: PdfDoc) : ToolDialog
    data class Compress(val doc: PdfDoc) : ToolDialog
    data class Watermark(val doc: PdfDoc) : ToolDialog
    data class PageNumbers(val doc: PdfDoc) : ToolDialog
    data class Sign(val doc: PdfDoc) : ToolDialog
    data class Form(val doc: PdfDoc, val fields: List<PdfProcessor.FormField>) : ToolDialog
    data object NewFolder : ToolDialog
    data class RenameFolder(val folder: LibraryFolder) : ToolDialog
    data object CreatePdf : ToolDialog
    data class Move(val docs: List<PdfDoc>) : ToolDialog
    data class ScanPrompt(val pages: Int) : ToolDialog
}

@Composable
fun ToolDialogs(
    d: DialogState, state: UiState, vm: MainViewModel,
    onScanMore: () -> Unit, onScanFinish: () -> Unit, onScanDiscard: () -> Unit,
) {
    val close = { d.tool = null }
    when (val t = d.tool) {
        null -> {}

        is ToolDialog.Rotate -> {
            var angle by remember { mutableIntStateOf(90) }
            var spec by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = close, title = { Text("Rotate pages") },
                text = {
                    Column {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(90 to "90° right", 180 to "180°", 270 to "90° left").forEach { (a, l) -> HChip(l, angle == a, { angle = a }) }
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(spec, { spec = it }, singleLine = true, label = { Text("Pages (empty = all)") }, placeholder = { Text("e.g. 1-3, 7") })
                    }
                },
                confirmButton = { TextButton(onClick = { vm.rotate(t.doc, spec, angle); close() }) { Text("Rotate") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        is ToolDialog.Reorder -> {
            var spec by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = close, title = { Text("Reorder pages") },
                text = {
                    Column {
                        Text("Type the pages that should come first, in the order you want. All other pages follow in their original order.", fontSize = 14.sp)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(spec, { spec = it }, singleLine = true, label = { Text("New order") }, placeholder = { Text("e.g. 3, 1, 5-7") })
                    }
                },
                confirmButton = { TextButton(enabled = spec.isNotBlank(), onClick = { vm.reorder(t.doc, spec); close() }) { Text("Reorder") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        is ToolDialog.Split -> {
            var n by remember { mutableStateOf("5") }
            AlertDialog(
                onDismissRequest = close, title = { Text("Split PDF") },
                text = {
                    Column {
                        Text("Creates several PDFs with this many pages each (the last one may be shorter).", fontSize = 14.sp)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            n, { n = it.filter(Char::isDigit).take(4) }, singleLine = true, label = { Text("Pages per part") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                },
                confirmButton = { TextButton(enabled = (n.toIntOrNull() ?: 0) >= 1, onClick = { vm.split(t.doc, n.toInt()); close() }) { Text("Split") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        is ToolDialog.Compress -> {
            var level by remember { mutableIntStateOf(1) }
            val levels = listOf(Triple("Best quality", 0.85f, 1600), Triple("Balanced", 0.7f, 1240), Triple("Smallest", 0.5f, 900))
            AlertDialog(
                onDismissRequest = close, title = { Text("Compress PDF") },
                text = {
                    Column {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            levels.forEachIndexed { i, (l, _, _) -> HChip(l, level == i, { level = i }) }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Each page is re-saved as a compressed image, so text can no longer be selected or searched. " +
                                "A copy is only saved if it is clearly smaller than the original.",
                            fontSize = 14.sp,
                        )
                    }
                },
                confirmButton = { TextButton(onClick = { vm.compress(t.doc, levels[level].second, levels[level].third); close() }) { Text("Compress") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        is ToolDialog.Watermark -> {
            var text by remember { mutableStateOf("CONFIDENTIAL") }
            var op by remember { mutableIntStateOf(1) }
            val opacities = listOf("Light" to 0.18f, "Medium" to 0.32f, "Strong" to 0.55f)
            AlertDialog(
                onDismissRequest = close, title = { Text("Add watermark") },
                text = {
                    Column {
                        OutlinedTextField(text, { text = it.take(40) }, singleLine = true, label = { Text("Text") })
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            opacities.forEachIndexed { i, (l, _) -> HChip(l, op == i, { op = i }) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Latin letters, digits and common symbols are supported.", fontSize = 12.sp)
                    }
                },
                confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { vm.watermark(t.doc, text.trim(), opacities[op].second); close() }) { Text("Add") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        is ToolDialog.PageNumbers -> {
            var pos by remember { mutableIntStateOf(0) }
            var total by remember { mutableStateOf(false) }
            var start by remember { mutableStateOf("1") }
            AlertDialog(
                onDismissRequest = close, title = { Text("Page numbers") },
                text = {
                    Column {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Centre", "Right", "Left").forEachIndexed { i, l -> HChip(l, pos == i, { pos = i }) }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HChip("1", !total, { total = false }); HChip("1 / N", total, { total = true })
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            start, { start = it.filter(Char::isDigit).take(5) }, singleLine = true, label = { Text("Start at") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                },
                confirmButton = { TextButton(enabled = start.isNotEmpty(), onClick = { vm.pageNumbers(t.doc, pos, total, start.toInt()); close() }) { Text("Add") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        is ToolDialog.Sign -> SignDialog(t.doc, vm, close)

        is ToolDialog.Form -> {
            val values = remember(t) { mutableStateMapOf<String, String>().apply { t.fields.forEach { put(it.name, it.value) } } }
            AlertDialog(
                onDismissRequest = close, title = { Text("Fill form") },
                text = {
                    LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(t.fields, key = { it.name }) { f ->
                            when (f.kind) {
                                PdfProcessor.FieldKind.Text -> OutlinedTextField(
                                    values[f.name] ?: "", { values[f.name] = it }, label = { Text(f.name, maxLines = 1) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                PdfProcessor.FieldKind.Check -> Row(
                                    Modifier.fillMaxWidth().clickable { values[f.name] = if (values[f.name] == "true") "false" else "true" },
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                ) {
                                    Checkbox(values[f.name] == "true", { values[f.name] = if (it) "true" else "false" })
                                    Text(f.name, fontSize = 15.sp)
                                }
                                PdfProcessor.FieldKind.Choice -> Column {
                                    Text(f.name, fontSize = 13.sp, color = HColors.InkSoft)
                                    Spacer(Modifier.height(4.dp))
                                    Column(Modifier.horizontalScrollCompat(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        f.options.take(24).forEach { o -> HChip(o, values[f.name] == o, { values[f.name] = o }) }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { vm.fillForm(t.doc, values.toMap()); close() }) { Text("Save copy") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        ToolDialog.NewFolder -> {
            var name by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = close, title = { Text("New folder") },
                text = { OutlinedTextField(name, { name = it.take(60) }, singleLine = true, label = { Text("Folder name") }) },
                confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { vm.createFolder(name); close() }) { Text("Create") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        is ToolDialog.RenameFolder -> {
            var name by remember(t.folder.uri) { mutableStateOf(t.folder.name) }
            AlertDialog(
                onDismissRequest = close, title = { Text("Rename folder") },
                text = { OutlinedTextField(name, { name = it.take(60) }, singleLine = true, label = { Text("Name") }) },
                confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { vm.renameFolder(t.folder.uri, name); close() }) { Text("Rename") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        ToolDialog.CreatePdf -> {
            var title by remember { mutableStateOf("") }
            var body by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = close, title = { Text("Create PDF") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        OutlinedTextField(title, { title = it.take(100) }, singleLine = true, label = { Text("Title (optional)") })
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(body, { body = it }, label = { Text("Text") }, minLines = 6, maxLines = 12, modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = { TextButton(enabled = title.isNotBlank() || body.isNotBlank(), onClick = { vm.textToPdf(title, body); close() }) { Text("Create") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }

        is ToolDialog.Move -> {
            val virtual = state.folders.filter { it.isVirtual }
            AlertDialog(
                onDismissRequest = close, title = { Text("Move to folder") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (virtual.isEmpty()) Text("You have no folders created in H PDF yet. Use + then New folder first.", fontSize = 14.sp)
                        virtual.forEach { f ->
                            Text(
                                f.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = HColors.Ink,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.moveDocs(t.docs, f.uri); close() }.padding(vertical = 12.dp, horizontal = 8.dp),
                            )
                        }
                        if (virtual.isNotEmpty()) Text(
                            "No folder", fontSize = 16.sp, color = HColors.InkSoft,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.moveDocs(t.docs, null); close() }.padding(vertical = 12.dp, horizontal = 8.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("Moving organises PDFs inside H PDF. The files stay where they are on your device.", fontSize = 12.sp, color = HColors.InkSoft)
                    }
                },
                confirmButton = { TextButton(onClick = close) { Text("Close") } },
            )
        }

        is ToolDialog.ScanPrompt -> {
            AlertDialog(
                onDismissRequest = onScanDiscard, title = { Text("${t.pages} page${if (t.pages == 1) "" else "s"} scanned") },
                text = { Text("Add another page, or turn the photos into one PDF.") },
                confirmButton = { TextButton(onClick = onScanFinish) { Text("Create PDF") } },
                dismissButton = {
                    Row {
                        TextButton(onClick = onScanDiscard) { Text("Discard", color = HColors.Danger) }
                        TextButton(onClick = onScanMore) { Text("Add page") }
                    }
                },
            )
        }
    }
}

private fun Modifier.horizontalScrollCompat(): Modifier = this

@Composable
private fun SignDialog(doc: PdfDoc, vm: MainViewModel, close: () -> Unit) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var padW by remember { mutableIntStateOf(1) }
    var padH by remember { mutableIntStateOf(1) }
    var pos by remember { mutableIntStateOf(0) }
    var page by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close, title = { Text("Sign PDF") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Draw your signature. It is placed on the page as an image (a visual signature, not a certified digital one).", fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)
                        .border(1.dp, HColors.PillBorder, RoundedCornerShape(14.dp))
                        .onSizeChanged { padW = it.width.coerceAtLeast(1); padH = it.height.coerceAtLeast(1) }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { current = listOf(it) },
                                onDrag = { change, _ -> change.consume(); current = current + change.position },
                                onDragEnd = { if (current.size > 1) strokes.add(current); current = emptyList() },
                                onDragCancel = { current = emptyList() },
                            )
                        }
                        .drawBehind {
                            (strokes + listOf(current)).forEach { s ->
                                for (i in 1 until s.size) drawLine(Color.Black, s[i - 1], s[i], strokeWidth = 5f, cap = StrokeCap.Round)
                            }
                        },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { strokes.clear(); current = emptyList() }) { Text("Clear") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Right", "Centre", "Left").forEachIndexed { i, l -> HChip(l, pos == i, { pos = i }) }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    page, { page = it.filter(Char::isDigit).take(5) }, singleLine = true,
                    label = { Text("Page (empty = last page)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = strokes.isNotEmpty(),
                onClick = {
                    val outW = 900
                    val scale = outW.toFloat() / padW
                    val bmp = Bitmap.createBitmap(outW, (padH * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                    val c = Canvas(bmp)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 5f * scale
                        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                    }
                    strokes.forEach { s ->
                        val path = Path()
                        s.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x * scale, o.y * scale) else path.lineTo(o.x * scale, o.y * scale) }
                        c.drawPath(path, paint)
                    }
                    val trimmed = trimTransparent(bmp)
                    vm.sign(doc, (page.toIntOrNull() ?: 0) - 1, trimmed, pos)
                    close()
                },
            ) { Text("Sign") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
    )
}

/** Crops empty margins so the signature is sized by its ink, not by the drawing pad. */
private fun trimTransparent(src: Bitmap): Bitmap {
    var minX = src.width; var minY = src.height; var maxX = -1; var maxY = -1
    val px = IntArray(src.width)
    for (y in 0 until src.height) {
        src.getPixels(px, 0, src.width, 0, y, src.width, 1)
        for (x in 0 until src.width) if ((px[x] ushr 24) != 0) {
            if (x < minX) minX = x; if (x > maxX) maxX = x; if (y < minY) minY = y; if (y > maxY) maxY = y
        }
    }
    if (maxX < 0) return src
    val pad = 8
    val l = (minX - pad).coerceAtLeast(0); val t = (minY - pad).coerceAtLeast(0)
    val r = (maxX + pad).coerceAtMost(src.width - 1); val b = (maxY + pad).coerceAtMost(src.height - 1)
    return Bitmap.createBitmap(src, l, t, r - l + 1, b - t + 1)
}
