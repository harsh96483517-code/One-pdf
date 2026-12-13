package com.harsh.hpdf.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
        containerColor = Color(0xFFF8F8FC),
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
    ) {
        @Composable
        fun item(label: String, icon: Int, onClick: () -> Unit) = DropdownMenuItem(
            text = { Text(label) },
            leadingIcon = { VIcon(icon, HColors.Ink, size = 22) },
            onClick = { onDismiss(); onClick() },
        )
        item("Open", R.drawable.ic_folder_outline) { actions.onOpen(doc) }
        item(if (doc.bookmarked) "Remove bookmark" else "Bookmark", if (doc.bookmarked) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline) { actions.onBookmark(doc) }
        item("Rename", R.drawable.ic_edit) { actions.onRename(doc) }
        item("Share", R.drawable.ic_share) { actions.onShare(doc) }
        item("Document info", R.drawable.ic_info) { actions.onInfo(doc) }
        item("Extract pages", R.drawable.ic_extract) { actions.onOp(PdfOp.Extract, doc) }
        item("Delete pages", R.drawable.ic_delete) { actions.onOp(PdfOp.DeletePages, doc) }
        item("Reverse page order", R.drawable.ic_swap_vert) { actions.onOp(PdfOp.Reverse, doc) }
        item("Protect with password", R.drawable.ic_lock) { actions.onOp(PdfOp.Protect, doc) }
        item("Delete", R.drawable.ic_delete) { actions.onDelete(doc) }
    }
}
