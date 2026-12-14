package com.harsh.hpdf.data

enum class SortMode { Name, Date, Size }

/** Order matches the toolbar icons: folder, bookmark outline, book, pause, check, block. */
enum class FilterMode { All, Bookmarked, Opened, InProgress, Finished, Unread }

enum class PdfOp {
    Extract, DeletePages, Reverse, Merge, Protect, ExportPng, ExportJpeg,
    Rotate, Reorder, Split, Compress, Unlock, Watermark, PageNumbers, Sign, FillForm, Duplicate, Print,
}

data class PdfDoc(
    val uri: String,
    val name: String,
    val size: Long = 0,
    val modified: Long = 0,
    val pageCount: Int = 0,
    val bookmarked: Boolean = false,
    val lastOpened: Long = 0,
    val lastPage: Int = 0,
    val folderUri: String? = null,
    val added: Long = 0,
) {
    val title: String get() = name.removeSuffix(".pdf").removeSuffix(".PDF")
    val finished: Boolean get() = lastOpened > 0 && pageCount > 1 && lastPage >= pageCount - 1
    val inProgress: Boolean get() = lastOpened > 0 && lastPage > 0 && !finished
}

/** [uri] is a SAF tree for imported folders, or "hpdf:<id>" for folders created inside the app. */
data class LibraryFolder(val uri: String, val name: String) {
    val isVirtual: Boolean get() = uri.startsWith(VIRTUAL_PREFIX)
    companion object { const val VIRTUAL_PREFIX = "hpdf:" }
}

fun PdfDoc.matches(filter: FilterMode): Boolean = when (filter) {
    FilterMode.All -> true
    FilterMode.Bookmarked -> bookmarked
    FilterMode.Opened -> lastOpened > 0
    FilterMode.InProgress -> inProgress
    FilterMode.Finished -> finished
    FilterMode.Unread -> lastOpened == 0L
}

fun List<PdfDoc>.applySort(sort: SortMode, ascending: Boolean): List<PdfDoc> {
    val cmp: Comparator<PdfDoc> = when (sort) {
        SortMode.Name -> compareBy<PdfDoc, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortMode.Date -> compareBy<PdfDoc> { if (it.modified > 0) it.modified else it.added }
        SortMode.Size -> compareBy<PdfDoc> { it.size }
    }
    return sortedWith(if (ascending) cmp else cmp.reversed())
}
