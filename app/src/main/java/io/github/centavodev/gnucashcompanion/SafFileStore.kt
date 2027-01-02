package io.github.centavodev.gnucashcompanion

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Zero-setup access to a single book file picked via ACTION_OPEN_DOCUMENT
 * (Google Drive app, Dropbox, OneDrive, local). The provider app handles
 * login and sync; writes go back to the same cloud file. Drive does not
 * offer folder picking or sibling-file creation to other apps, so
 * timestamped backups are kept in the app's external files folder
 * (visible in Files > Android/data/io.github.centavodev.gnucashcompanion/files/backups).
 */
class SafFileStore(private val ctx: Context, private val uri: Uri, private val displayName: String) : CloudStore {
    override val label = "Picked file"

    private val file = CloudFile(uri.toString(), displayName, "", "", 0, "")

    override suspend fun listBooks(): List<CloudFile> = listOf(file)

    override suspend fun revision(f: CloudFile): String? = withContext(Dispatchers.IO) {
        DocumentFile.fromSingleUri(ctx, uri)?.let { "${it.lastModified()}-${it.length()}" }
    }

    override suspend fun listBackups(f: CloudFile): List<CloudFile> = withContext(Dispatchers.IO) {
        val dir = File(ctx.getExternalFilesDir(null), "backups")
        val prefix = f.name.removeSuffix(".gnucash") + ".backup-"
        dir.listFiles()?.filter { it.name.startsWith(prefix) }
            ?.sortedByDescending { it.name }
            ?.map { CloudFile(it.absolutePath, it.name, it.absolutePath,
                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                    .format(java.util.Date(it.lastModified())), it.length()) }
            ?: emptyList()
    }

    override suspend fun download(f: CloudFile): Pair<ByteArray, String?> = withContext(Dispatchers.IO) {
        // Backup history entries are local files in app external storage.
        if (f.id.startsWith("/") && f.name.contains(".backup-")) {
            val file = File(f.id)
            return@withContext file.readBytes() to "${file.lastModified()}-${file.length()}"
        }
        // Ask the provider (Drive app) to refresh its cached copy first;
        // without this, openInputStream can hand back a stale local copy
        // and Refresh looks like it did nothing. Best-effort: some
        // providers ignore/throw, the fresh stream below is what counts.
        try { ctx.contentResolver.refresh(uri, null, null) } catch (e: Exception) { }
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw Exception("Couldn't open $displayName. Pick it again in the Cloud tab.")
        bytes to revision(f)
    }

    override suspend fun upload(f: CloudFile, bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
            ?: throw Exception("Couldn't write $displayName. Is the Drive app signed in?")
        revision(f)
    }

    override suspend fun backup(f: CloudFile, bytes: ByteArray, keep: Int): String = withContext(Dispatchers.IO) {
        val dir = File(ctx.getExternalFilesDir(null), "backups").apply { mkdirs() }
        val name = backupName(f.name)
        File(dir, name).writeBytes(bytes)
        val prefix = f.name.removeSuffix(".gnucash") + ".backup-"
        dir.listFiles()?.filter { it.name.startsWith(prefix) }
            ?.sortedByDescending { it.name }?.drop(keep)?.forEach { it.delete() }
        name
    }
}
