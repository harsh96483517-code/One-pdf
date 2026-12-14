package com.harsh.hpdf.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.harsh.hpdf.R
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.data.PdfOp

@Composable
fun PdfOverflowMenu(doc: PdfDoc, expanded: Boolean, onDismiss: () -> Unit, actions: DocActions) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = HColors.Card,
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
    ) {
        @Composable
        fun item(label: String, icon: Int, danger: Boolean = false, onClick: () -> Unit) = DropdownMenuItem(
            text = { Text(label, color = if (danger) HColors.Danger else HColors.Ink) },
            leadingIcon = { VIcon(icon, if (danger) HColors.Danger else HColors.Ink, size = 22) },
            onClick = { onDismiss(); onClick() },
        )
        item("Open", R.drawable.ic_book) { actions.onOpen(doc) }
        item(if (doc.bookmarked) "Remove bookmark" else "Bookmark", if (doc.bookmarked) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline) { actions.onBookmark(doc) }
        item("PDF tools", R.drawable.ic_tools) { actions.onTools(doc) }
        item("Share", R.drawable.ic_share) { actions.onShare(doc) }
        item("Print", R.drawable.ic_print) { actions.onOp(PdfOp.Print, doc) }
        item("Rename", R.drawable.ic_edit) { actions.onRename(doc) }
        item("Duplicate", R.drawable.ic_copy) { actions.onOp(PdfOp.Duplicate, doc) }
        item("Move to folder", R.drawable.ic_move) { actions.onMove(doc) }
        item("Document info", R.drawable.ic_info) { actions.onInfo(doc) }
        item("Delete", R.drawable.ic_delete, danger = true) { actions.onDelete(doc) }
    }
}
