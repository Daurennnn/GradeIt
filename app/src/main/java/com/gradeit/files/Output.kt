package com.gradeit

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore

/** Where finished files go: the folder the person has chosen, or Pictures and Movies / GradeIt. A file that fails is removed again. */
class Output(private val ctx: Context, private val prefs: Prefs) {
    /** Creates [name] and lets [write] fill it. */
    fun <T> file(name: String, mime: String, write: (ParcelFileDescriptor) -> T): Pair<Uri, T> {
        val r = ctx.contentResolver; val tree = prefs.outTree
        if (tree != null) { val t = Uri.parse(tree); val parent = DocumentsContract.buildDocumentUriUsingTree(t, DocumentsContract.getTreeDocumentId(t))
            val u = runCatching { DocumentsContract.createDocument(r, parent, mime, name) }.getOrNull() ?: throw IllegalStateException("The chosen output folder can't be written to. Pick it again in the export window")
            try { return u to r.openFileDescriptor(u, "rw")!!.use(write) } catch (e: Throwable) { runCatching { DocumentsContract.deleteDocument(r, u) }; throw e } }
        val video = mime.startsWith("video/"); val image = mime.startsWith("image/"); val v = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, (if (video) "Movies" else if (image) "Pictures" else "Documents") + "/" + prefs.folder); put(MediaStore.MediaColumns.IS_PENDING, 1) }
        val base = if (video) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) else if (image) MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) else MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val u = r.insert(base, v) ?: throw IllegalStateException("Can't create $name")
        try { val x = r.openFileDescriptor(u, "rw")!!.use(write); v.clear(); v.put(MediaStore.MediaColumns.IS_PENDING, 0); r.update(u, v, null, null); return u to x } catch (e: Throwable) { runCatching { r.delete(u, null, null) }; throw e }
    }
    /** The folder in words. */
    fun label(): String = prefs.outTree?.let { Uri.parse(it).lastPathSegment?.substringAfter(':')?.ifEmpty { "chosen folder" } } ?: "Movies and Pictures / ${prefs.folder}"
}
