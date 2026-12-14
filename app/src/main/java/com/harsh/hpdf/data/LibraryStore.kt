package com.harsh.hpdf.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class LibrarySnapshot(
    val docs: List<PdfDoc>,
    val folders: List<LibraryFolder>,
    val sort: SortMode,
    val ascending: Boolean,
    val listView: Boolean = false,
)

/** Persists document URIs + metadata (bookmarks, progress, folders, sort) as one JSON file. */
class LibraryStore(context: Context) {
    private val file = File(context.filesDir, "library.json")

    @Synchronized
    fun load(): LibrarySnapshot {
        if (!file.exists()) return LibrarySnapshot(emptyList(), emptyList(), SortMode.Date, false)
        return try {
            val root = JSONObject(file.readText())
            val docs = root.optJSONArray("docs") ?: JSONArray()
            val folders = root.optJSONArray("folders") ?: JSONArray()
            LibrarySnapshot(
                docs = (0 until docs.length()).map { i ->
                    val o = docs.getJSONObject(i)
                    PdfDoc(
                        uri = o.getString("uri"),
                        name = o.optString("name", "document.pdf"),
                        size = o.optLong("size"),
                        modified = o.optLong("modified"),
                        pageCount = o.optInt("pageCount"),
                        bookmarked = o.optBoolean("bookmarked"),
                        lastOpened = o.optLong("lastOpened"),
                        lastPage = o.optInt("lastPage"),
                        folderUri = if (o.has("folderUri") && !o.isNull("folderUri")) o.getString("folderUri") else null,
                        added = o.optLong("added"),
                    )
                },
                folders = (0 until folders.length()).map { i ->
                    val o = folders.getJSONObject(i)
                    LibraryFolder(o.getString("uri"), o.optString("name", "Folder"))
                },
                sort = runCatching { SortMode.valueOf(root.optString("sort", "Date")) }.getOrDefault(SortMode.Date),
                ascending = root.optBoolean("ascending", false),
                listView = root.optBoolean("listView", false),
            )
        } catch (e: Exception) {
            LibrarySnapshot(emptyList(), emptyList(), SortMode.Date, false)
        }
    }

    @Synchronized
    fun save(s: LibrarySnapshot) {
        val root = JSONObject()
        root.put("sort", s.sort.name)
        root.put("ascending", s.ascending)
        root.put("listView", s.listView)
        root.put("docs", JSONArray().apply {
            s.docs.forEach { d ->
                put(JSONObject().apply {
                    put("uri", d.uri); put("name", d.name); put("size", d.size); put("modified", d.modified)
                    put("pageCount", d.pageCount); put("bookmarked", d.bookmarked)
                    put("lastOpened", d.lastOpened); put("lastPage", d.lastPage)
                    put("folderUri", d.folderUri ?: JSONObject.NULL); put("added", d.added)
                })
            }
        })
        root.put("folders", JSONArray().apply {
            s.folders.forEach { f -> put(JSONObject().apply { put("uri", f.uri); put("name", f.name) }) }
        })
        val tmp = File(file.parentFile, "library.json.tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(file)) { file.writeText(root.toString()); tmp.delete() }
    }
}
