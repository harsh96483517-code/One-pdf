package com.harsh.hpdf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.R
import com.harsh.hpdf.data.PdfOp

class SheetItem(val icon: Int, val title: String, val subtitle: String, val onClick: () -> Unit)

class ToolInfo(val op: PdfOp, val title: String, val icon: Int)

/** Every tool that is actually implemented. Nothing is listed here unless it works. */
val ToolCatalog = listOf(
    ToolInfo(PdfOp.Merge, "Merge PDFs", R.drawable.ic_merge),
    ToolInfo(PdfOp.Split, "Split", R.drawable.ic_split),
    ToolInfo(PdfOp.Compress, "Compress", R.drawable.ic_compress),
    ToolInfo(PdfOp.Extract, "Extract pages", R.drawable.ic_extract),
    ToolInfo(PdfOp.DeletePages, "Delete pages", R.drawable.ic_delete),
    ToolInfo(PdfOp.Reorder, "Reorder pages", R.drawable.ic_swap_vert),
    ToolInfo(PdfOp.Rotate, "Rotate pages", R.drawable.ic_rotate),
    ToolInfo(PdfOp.Reverse, "Reverse order", R.drawable.ic_swap_vert),
    ToolInfo(PdfOp.Protect, "Add password", R.drawable.ic_lock),
    ToolInfo(PdfOp.Unlock, "Remove password", R.drawable.ic_unlock),
    ToolInfo(PdfOp.ExportPng, "PDF to PNG", R.drawable.ic_image),
    ToolInfo(PdfOp.ExportJpeg, "PDF to JPEG", R.drawable.ic_image),
    ToolInfo(PdfOp.Watermark, "Watermark", R.drawable.ic_watermark),
    ToolInfo(PdfOp.PageNumbers, "Page numbers", R.drawable.ic_numbering),
    ToolInfo(PdfOp.Sign, "Sign", R.drawable.ic_sign),
    ToolInfo(PdfOp.FillForm, "Fill form", R.drawable.ic_form),
    ToolInfo(PdfOp.Print, "Print", R.drawable.ic_print),
    ToolInfo(PdfOp.Duplicate, "Duplicate", R.drawable.ic_copy),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = HColors.Background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).width(38.dp).height(5.dp).clip(RoundedCornerShape(50)).background(HColors.PillBorder))
        },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) {
            content()
        }
    }
}

/** The + button's sheet. */
@Composable
fun PlusSheet(items: List<SheetItem>, onDismiss: () -> Unit) {
    HSheet(onDismiss) {
        Text("Add", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = HColors.Ink, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
        items.forEach { item ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).pressScale(0.97f).clip(RoundedCornerShape(18.dp)).background(HColors.PillBg)
                    .clickable(onClick = item.onClick).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(HColors.Accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    VIcon(item.icon, HColors.Accent, size = 22)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = HColors.Ink)
                    Text(item.subtitle, fontSize = 13.sp, color = HColors.InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** All PDF tools. [targetTitle] is set when the tools were opened from one specific document. */
@Composable
fun ToolsSheet(targetTitle: String?, onPick: (PdfOp) -> Unit, onDismiss: () -> Unit) {
    HSheet(onDismiss) {
        Text("PDF tools", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = HColors.Ink, modifier = Modifier.padding(start = 4.dp))
        Text(
            if (targetTitle != null) targetTitle else "Pick a tool, then choose the file. Results are saved as new files in Downloads/H PDF.",
            fontSize = 13.sp, color = HColors.InkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 14.dp),
        )
        ToolCatalog.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t ->
                    Row(
                        Modifier.weight(1f).pressScale(0.96f).clip(RoundedCornerShape(16.dp)).background(HColors.PillBg)
                            .clickable { onPick(t.op) }.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VIcon(t.icon, HColors.Accent, size = 22)
                        Spacer(Modifier.width(10.dp))
                        Text(t.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = HColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
