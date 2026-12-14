# H PDF – redesign build (UNCOMPILED – see below)

Written without an Android SDK/Gradle/network, so this source has NOT been compiled or run.
Push to GitHub: the existing workflow (.github/workflows) builds the debug APK. Send me the first compile errors and I will fix them.

## Changed
- Top glass chip removed. Floating dock: Recent / Library / Folders / Search + round + button. Search is a tab with the field at the bottom (rides above the keyboard).
- + opens a bottom sheet: Open PDF, Import multiple PDFs, Import folder, Create folder, Scan document, Create PDF, Import images, PDF tools.
- New Library (recent strip, filter/sort chips, grid/list switch, skeleton/empty states), Folders (in-app folders + imported storage folders), light/dark design tokens.
- Selection bar replaces dock while selecting (bookmark, share, move, merge, delete).
- Rendering: password PDFs now work on Android < 15 (PDFBox decrypts a private temp copy); non-seekable providers copy to cache; empty/corrupt file messages; per-page size cache; bitmap LRU cache; pixel cap against OOM; Retry on failure and per page.
- Viewer: scroll / page-by-page / swipe-sideways, fit width/page, light/dark/sepia, pinch + double-tap zoom, tap to show/hide controls, page slider, search in PDF, table of contents, copy page text, bookmark, share, print, remembered position.
- Tools: merge, split, compress, extract, delete, reorder, rotate, reverse, add/remove password, PDF->PNG/JPEG, images->PDF, watermark, page numbers, sign (drawn visual signature), fill AcroForm fields, print, share, rename, delete, duplicate, info, scan (camera photos -> PDF), create PDF from text.

## Known limits (honest)
- Not compiled/tested. Rendering still uses Android PdfRenderer (H-Pdf-build-18's pdfium needs an NDK build; not integrated).
- No free text selection on the page; "Copy page text" + search instead.
- Compress rasterizes pages (text no longer searchable). Sign is a visual signature, not cryptographic. Scan has no edge detection.
- "Move to folder" works for folders created in H PDF (files themselves are not moved on storage). Folder rename changes the label in H PDF only.
- PDFBox API names (JPEGFactory/LosslessFactory/PDExtendedGraphicsState) are from memory of 2.0.27: may need small fixes.
