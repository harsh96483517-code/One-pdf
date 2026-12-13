# H PDF (Liquid Glass)

Compose PDF manager built to match the H PDF screenshots, using the supplied Liquid Glass Kit.

## Build
- GitHub: push the repo, the `Build H PDF APK` workflow uploads `HPDF-debug-apk`.
- Android Studio: open the folder (AGP 9.1, Gradle 9.3.1, JDK 17, compileSdk 36, minSdk 29).

## Where things are
- `glass/` - original kit (package renamed; optional sizing params added). Originals + examples: `docs/kit_original/`.
- `ui/` LibraryScreen, PdfGrid, PdfThumbnail, LibraryHeader, FilterToolbar, BottomGlassNavigation, PdfOverflowMenu, FolderScreen, SearchScreen, PdfViewerScreen, PageSelectScreen, Dialogs.
- `data/PdfFileManager.kt` SAF/MediaStore access, `pdf/PdfProcessor.kt` PdfBox + native PDF operations.

## Behaviour notes
- Every edit (extract, delete pages, reverse, merge, protect, images->PDF) writes a NEW file to Downloads/H PDF; PNG/JPEG go to Pictures/H PDF.
- The round "+" button and the top-right round button open the same 9-item glass menu. Operations use the single selected PDF (long-press) or ask you to pick one.
- Sorting (name/date/size) is in the Search screen and applies everywhere.
- Previewing password-protected PDFs needs Android 15+; processing them works on all versions after entering the password.
