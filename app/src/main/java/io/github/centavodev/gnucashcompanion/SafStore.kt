package io.github.centavodev.gnucashcompanion

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Zero-setup cloud access via Android's Storage Access Framework.
 * The user picks a folder in the Google Drive app (or Dropbox/OneDrive app,
 * or any DocumentsProvider) once; Android persists the grant. The book stays
 * in the cloud — the provider app handles login, sync and upload.
 */
class SafStore(private val ctx: Context, private val treeUri: Uri) : CloudStore {
    override val label = "Drive app folder"

    private fun doc(uri: String): DocumentFile? =
        DocumentFile.fromSingleUri(ctx, Uri.parse(uri))

    private fun tree(): DocumentFile? = DocumentFile.fromTreeUri(ctx, treeUri)

    override suspend fun listBooks(): List<CloudFile> = withContext(Dispatchers.IO) {
        val out = mutableListOf<CloudFile>()
        fun walk(dir: DocumentFile, depth: Int) {
            if (depth > 3) return
            for (child in dir.listFiles()) {
                when {
                    child.isDirectory -> walk(child, depth + 1)
                    child.isFile && child.name?.endsWith(".gnucash") == true &&
                        child.name?.contains(".backup-") != true ->
                        out.add(CloudFile(
                            id = child.uri.toString(),
                            name = child.name ?: "book.gnucash",
                            path = dir.name ?: "",
                            modified = "",
                            size = child.length(),
                            parentId = dir.uri.toString()))
                }
            }
        }
        tree()?.let { walk(it, 0) }
        out.sortedBy { it.name }
    }

    override suspend fun revision(f: CloudFile): String? = withContext(Dispatchers.IO) {
        doc(f.id)?.let { "${it.lastModified()}-${it.length()}" }
    }

    override suspend fun download(f: CloudFile): Pair<ByteArray, String?> = withContext(Dispatchers.IO) {
        // Ask the provider to refresh its cached copy first (see
        // SafFileStore); best-effort, fresh stream below is what counts.
        try { ctx.contentResolver.refresh(Uri.parse(f.id), null, null) } catch (e: Exception) { }
        val bytes = ctx.contentResolver.openInputStream(Uri.parse(f.id))?.use { it.readBytes() }
            ?: throw Exception("Couldn't open ${f.name}. Re-pick the folder in the Cloud tab.")
        bytes to revision(f)
    }

    override suspend fun upload(f: CloudFile, bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        ctx.contentResolver.openOutputStream(Uri.parse(f.id), "wt")?.use { it.write(bytes) }
            ?: throw Exception("Couldn't write ${f.name}. Is the Drive app signed in?")
        revision(f)
    }

    override suspend fun listBackups(f: CloudFile): List<CloudFile> = withContext(Dispatchers.IO) {
        val parent = DocumentFile.fromTreeUri(ctx, Uri.parse(f.parentId)) ?: tree()
        val prefix = f.name.removeSuffix(".gnucash") + ".backup-"
        parent?.listFiles()
            ?.filter { it.name?.startsWith(prefix) == true }
            ?.sortedByDescending { it.name }
            ?.map { CloudFile(it.uri.toString(), it.name ?: "", "",
                "", it.length(), f.parentId) }
            ?: emptyList()
    }

    override suspend fun backup(f: CloudFile, bytes: ByteArray, keep: Int): String = withContext(Dispatchers.IO) {
        val name = backupName(f.name)
        val parent = DocumentFile.fromTreeUri(ctx, Uri.parse(f.parentId))
            ?: tree() ?: throw Exception("Backup folder not accessible")
        val backup = parent.createFile("application/octet-stream", name)
            ?: throw Exception("Couldn't create backup in that folder")
        ctx.contentResolver.openOutputStream(backup.uri, "wt")?.use { it.write(bytes) }
            ?: throw Exception("Couldn't write backup")
        // prune old backups of this book
        try {
            val prefix = f.name.removeSuffix(".gnucash") + ".backup-"
            val backups = parent.listFiles()
                .filter { it.name?.startsWith(prefix) == true }
                .sortedByDescending { it.name }
            backups.drop(keep).forEach { it.delete() }
        } catch (e: Exception) { /* best effort */ }
        name
    }
}
