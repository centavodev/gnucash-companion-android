package io.github.centavodev.gnucashcompanion

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CloudFile(val id: String, val name: String, val path: String = "", val modified: String = "", val size: Long = 0, val parentId: String = "")

interface CloudStore {
    val label: String
    suspend fun listBooks(): List<CloudFile>
    /** returns bytes to revision/etag */
    suspend fun download(f: CloudFile): Pair<ByteArray, String?>
    suspend fun revision(f: CloudFile): String?
    /** overwrite, returns new revision */
    suspend fun upload(f: CloudFile, bytes: ByteArray): String?
    /** create timestamped backup next to the book (or backup folder), prune to keep, return backup name */
    suspend fun backup(f: CloudFile, bytes: ByteArray, keep: Int): String
    /** Backups of this book, newest first. Empty = listing unsupported/none. */
    suspend fun listBackups(f: CloudFile): List<CloudFile> = emptyList()
}

fun backupName(bookName: String): String {
    val ts = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val base = bookName.removeSuffix(".gnucash")
    return "$base.backup-$ts.gnucash"
}

object Http {
    data class Resp(val code: Int, val bytes: ByteArray, val headers: Map<String, String>) {
        val text get() = bytes.toString(Charsets.UTF_8)
        fun json() = JSONObject(text)
    }
    suspend fun req(method: String, url: String, headers: Map<String, String> = emptyMap(),
                    body: ByteArray? = null, contentType: String? = null): Resp = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 30000; c.readTimeout = 120000
        c.instanceFollowRedirects = true
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        if (contentType != null) c.setRequestProperty("Content-Type", contentType)
        if (body != null) {
            c.doOutput = true
            c.setFixedLengthStreamingMode(body.size)
            c.outputStream.use { it.write(body) }
        }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val bytes = stream?.readBytes() ?: ByteArray(0)
        val hdrs = c.headerFields.entries.mapNotNull { (k, v) -> if (k == null) null else k.lowercase() to (v.firstOrNull() ?: "") }.toMap()
        if (code !in 200..299) throw Exception("HTTP $code: ${bytes.toString(Charsets.UTF_8).take(400)}")
        Resp(code, bytes, hdrs)
    }
    fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    fun form(params: Map<String, String>) = params.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
        .toByteArray(Charsets.UTF_8)
}

// ---------------- Google Drive ----------------
class DriveStore(private val token: String) : CloudStore {
    override val label = "Google Drive"
    private val auth get() = mapOf("Authorization" to "Bearer $token")
    override suspend fun listBooks(): List<CloudFile> {
        val q = Http.enc("name contains '.gnucash' and trashed = false")
        val r = Http.req("GET", "https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id,name,modifiedTime,size,parents)&orderBy=modifiedTime desc&pageSize=100", auth)
        val arr = r.json().optJSONArray("files") ?: JSONArray()
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            CloudFile(o.getString("id"), o.optString("name"), modified = o.optString("modifiedTime"),
                size = o.optString("size").toLongOrNull() ?: 0,
                parentId = o.optJSONArray("parents")?.optString(0) ?: "")
        }.filter { it.name.endsWith(".gnucash") && !it.name.contains(".backup-") }
    }
    override suspend fun revision(f: CloudFile): String? {
        val r = Http.req("GET", "https://www.googleapis.com/drive/v3/files/${f.id}?fields=md5Checksum,version,modifiedTime", auth)
        val o = r.json(); return o.optString("md5Checksum").ifBlank { o.optString("version") }
    }
    override suspend fun download(f: CloudFile): Pair<ByteArray, String?> {
        val rev = revision(f)
        val r = Http.req("GET", "https://www.googleapis.com/drive/v3/files/${f.id}?alt=media", auth)
        return r.bytes to rev
    }
    override suspend fun upload(f: CloudFile, bytes: ByteArray): String? {
        val r = Http.req("PATCH", "https://www.googleapis.com/upload/drive/v3/files/${f.id}?uploadType=media&fields=md5Checksum,version",
            auth, bytes, "application/octet-stream")
        val o = r.json(); return o.optString("md5Checksum").ifBlank { o.optString("version") }
    }
    override suspend fun backup(f: CloudFile, bytes: ByteArray, keep: Int): String {
        val name = backupName(f.name)
        val meta = JSONObject().put("name", name)
        if (f.parentId.isNotBlank()) meta.put("parents", JSONArray().put(f.parentId))
        val boundary = "gnucash" + System.currentTimeMillis()
        val body = ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray())
            write(meta.toString().toByteArray()); write("\r\n--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray())
            write(bytes); write("\r\n--$boundary--\r\n".toByteArray())
        }.toByteArray()
        Http.req("POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id",
            auth, body, "multipart/related; boundary=$boundary")
        prune(f, keep)
        return name
    }
    override suspend fun listBackups(f: CloudFile): List<CloudFile> {
        val prefix = f.name.removeSuffix(".gnucash") + ".backup-"
        val q = Http.enc("name contains '$prefix' and trashed = false")
        val r = Http.req("GET", "https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id,name,modifiedTime,size,parents)&orderBy=modifiedTime desc&pageSize=100", auth)
        val arr = r.json().optJSONArray("files") ?: JSONArray()
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            CloudFile(o.getString("id"), o.optString("name"), modified = o.optString("modifiedTime"),
                size = o.optString("size").toLongOrNull() ?: 0,
                parentId = o.optJSONArray("parents")?.optString(0) ?: "")
        }.filter { it.name.startsWith(prefix) }
    }
    private suspend fun prune(f: CloudFile, keep: Int) {
        try {
            val prefix = f.name.removeSuffix(".gnucash") + ".backup-"
            val q = Http.enc("name contains '$prefix' and trashed = false")
            val r = Http.req("GET", "https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id,name,createdTime)&orderBy=createdTime desc&pageSize=200", auth)
            val arr = r.json().optJSONArray("files") ?: return
            for (i in keep until arr.length()) {
                val id = arr.getJSONObject(i).getString("id")
                Http.req("DELETE", "https://www.googleapis.com/drive/v3/files/$id", auth)
            }
        } catch (e: Exception) { /* pruning is best-effort */ }
    }
}

// ---------------- Dropbox ----------------
class DropboxStore(private val token: String) : CloudStore {
    override val label = "Dropbox"
    private val auth get() = mapOf("Authorization" to "Bearer $token")
    private suspend fun rpc(path: String, json: JSONObject): JSONObject =
        Http.req("POST", "https://api.dropboxapi.com/2/$path", auth, json.toString().toByteArray(), "application/json").json()
    override suspend fun listBooks(): List<CloudFile> {
        val body = JSONObject().put("query", ".gnucash")
            .put("options", JSONObject().put("max_results", 100).put("file_status", "active"))
        val r = rpc("files/search_v2", body)
        val matches = r.optJSONArray("matches") ?: JSONArray()
        val out = mutableListOf<CloudFile>()
        for (i in 0 until matches.length()) {
            val md = matches.getJSONObject(i).optJSONObject("metadata")?.optJSONObject("metadata") ?: continue
            val name = md.optString("name")
            if (name.endsWith(".gnucash") && !name.contains(".backup-"))
                out.add(CloudFile(md.optString("id"), name, md.optString("path_display"),
                    md.optString("server_modified"), md.optLong("size")))
        }
        return out
    }
    override suspend fun revision(f: CloudFile): String? =
        rpc("files/get_metadata", JSONObject().put("path", f.path)).optString("rev")
    override suspend fun download(f: CloudFile): Pair<ByteArray, String?> {
        val arg = JSONObject().put("path", f.path).toString()
        val r = Http.req("POST", "https://content.dropboxapi.com/2/files/download",
            auth + ("Dropbox-API-Arg" to arg))
        val rev = r.headers["dropbox-api-result"]?.let { JSONObject(it).optString("rev") }
        return r.bytes to rev
    }
    private suspend fun uploadPath(path: String, bytes: ByteArray, mode: JSONObject): String? {
        val arg = JSONObject().put("path", path).put("mode", mode).put("autorename", false).put("mute", true)
        val r = Http.req("POST", "https://content.dropboxapi.com/2/files/upload",
            auth + ("Dropbox-API-Arg" to arg.toString()), bytes, "application/octet-stream")
        return r.json().optString("rev")
    }
    override suspend fun upload(f: CloudFile, bytes: ByteArray): String? =
        uploadPath(f.path, bytes, JSONObject().put(".tag", "overwrite"))
    override suspend fun backup(f: CloudFile, bytes: ByteArray, keep: Int): String {
        val dir = f.path.substringBeforeLast('/', "") + "/GnuCash Backups"
        val name = backupName(f.name)
        uploadPath("$dir/$name", bytes, JSONObject().put(".tag", "add"))
        try {
            val list = rpc("files/list_folder", JSONObject().put("path", dir))
            val entries = list.optJSONArray("entries") ?: JSONArray()
            val backups = (0 until entries.length()).map { entries.getJSONObject(it) }
                .filter { it.optString("name").startsWith(f.name.removeSuffix(".gnucash") + ".backup-") }
                .sortedByDescending { it.optString("name") }
            backups.drop(keep).forEach { rpc("files/delete_v2", JSONObject().put("path", it.optString("path_display"))) }
        } catch (e: Exception) { }
        return name
    }
    override suspend fun listBackups(f: CloudFile): List<CloudFile> {
        val dir = f.path.substringBeforeLast('/', "") + "/GnuCash Backups"
        val list = rpc("files/list_folder", JSONObject().put("path", dir))
        val entries = list.optJSONArray("entries") ?: JSONArray()
        val prefix = f.name.removeSuffix(".gnucash") + ".backup-"
        return (0 until entries.length()).map { entries.getJSONObject(it) }
            .filter { it.optString("name").startsWith(prefix) }
            .map { CloudFile(it.optString("id"), it.optString("name"),
                it.optString("path_display"), it.optString("server_modified"),
                it.optLong("size")) }
            .sortedByDescending { it.name }
    }
}

// ---------------- OneDrive (Microsoft Graph) ----------------
class OneDriveStore(private val token: String) : CloudStore {
    override val label = "OneDrive"
    private val auth get() = mapOf("Authorization" to "Bearer $token")
    private val base = "https://graph.microsoft.com/v1.0/me/drive"
    override suspend fun listBooks(): List<CloudFile> {
        val r = Http.req("GET", "$base/root/search(q='.gnucash')?\$select=id,name,size,lastModifiedDateTime,parentReference&\$top=100", auth)
        val arr = r.json().optJSONArray("value") ?: JSONArray()
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            CloudFile(o.getString("id"), o.optString("name"),
                o.optJSONObject("parentReference")?.optString("path") ?: "",
                o.optString("lastModifiedDateTime"), o.optLong("size"),
                o.optJSONObject("parentReference")?.optString("id") ?: "")
        }.filter { it.name.endsWith(".gnucash") && !it.name.contains(".backup-") }
    }
    override suspend fun revision(f: CloudFile): String? =
        Http.req("GET", "$base/items/${f.id}?\$select=eTag", auth).json().optString("eTag")
    override suspend fun download(f: CloudFile): Pair<ByteArray, String?> {
        val rev = revision(f)
        val r = Http.req("GET", "$base/items/${f.id}/content", auth)
        return r.bytes to rev
    }
    override suspend fun upload(f: CloudFile, bytes: ByteArray): String? {
        val r = Http.req("PUT", "$base/items/${f.id}/content", auth, bytes, "application/octet-stream")
        return r.json().optString("eTag")
    }
    override suspend fun backup(f: CloudFile, bytes: ByteArray, keep: Int): String {
        val name = backupName(f.name)
        val parent = if (f.parentId.isNotBlank()) f.parentId else "root"
        Http.req("PUT", "$base/items/$parent:/${Http.enc(name).replace("+", "%20")}:/content",
            auth, bytes, "application/octet-stream")
        try {
            val r = Http.req("GET", "$base/items/$parent/children?\$select=id,name&\$top=200", auth)
            val arr = r.json().optJSONArray("value") ?: JSONArray()
            val backups = (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { it.optString("name").startsWith(f.name.removeSuffix(".gnucash") + ".backup-") }
                .sortedByDescending { it.optString("name") }
            backups.drop(keep).forEach { Http.req("DELETE", "$base/items/${it.getString("id")}", auth) }
        } catch (e: Exception) { }
        return name
    }
    override suspend fun listBackups(f: CloudFile): List<CloudFile> {
        val parent = if (f.parentId.isNotBlank()) f.parentId else "root"
        val r = Http.req("GET", "$base/items/$parent/children?\$select=id,name,size,lastModifiedDateTime&\$top=200", auth)
        val arr = r.json().optJSONArray("value") ?: JSONArray()
        val prefix = f.name.removeSuffix(".gnucash") + ".backup-"
        return (0 until arr.length()).map { arr.getJSONObject(it) }
            .filter { it.optString("name").startsWith(prefix) }
            .map { CloudFile(it.getString("id"), it.optString("name"), "",
                it.optString("lastModifiedDateTime"), it.optLong("size"), parent) }
            .sortedByDescending { it.name }
    }
}

// ---------------- WebDAV (Nextcloud, ownCloud, etc.) ----------------
class WebDavStore(private val baseUrl: String, user: String, pass: String) : CloudStore {
    override val label = "WebDAV"
    private val auth = mapOf("Authorization" to "Basic " +
        Base64.encodeToString("$user:$pass".toByteArray(), Base64.NO_WRAP))
    private fun url(path: String) = baseUrl.trimEnd('/') + "/" + path.trimStart('/')
    override suspend fun listBooks(): List<CloudFile> {
        val out = mutableListOf<CloudFile>()
        suspend fun walk(path: String, depth: Int) {
            if (depth > 4) return
            val body = """<?xml version="1.0"?><d:propfind xmlns:d="DAV:"><d:prop><d:displayname/><d:getcontentlength/><d:getlastmodified/><d:resourcetype/></d:prop></d:propfind>"""
            val r = Http.req("PROPFIND", url(path), auth + ("Depth" to "1"), body.toByteArray(), "application/xml")
            val text = r.text
            val hrefs = Regex("<[^>]*href[^>]*>([^<]+)</[^>]*href>").findAll(text).map { it.groupValues[1] }.toList()
            for (href in hrefs) {
                val decoded = java.net.URLDecoder.decode(href, "UTF-8")
                val rel = decoded.removePrefix(java.net.URI(baseUrl).path.trimEnd('/')).trimStart('/')
                if (rel.isBlank() || rel == path.trim('/')) continue
                val name = rel.substringAfterLast('/')
                when {
                    name.endsWith(".gnucash") && !name.contains(".backup-") ->
                        out.add(CloudFile(rel, name, rel))
                    !name.contains('.') -> walk(rel, depth + 1)
                }
            }
        }
        walk("", 0)
        return out
    }
    override suspend fun revision(f: CloudFile): String? {
        val r = Http.req("HEAD", url(f.path), auth)
        return r.headers["etag"] ?: r.headers["last-modified"]
    }
    override suspend fun download(f: CloudFile): Pair<ByteArray, String?> {
        val r = Http.req("GET", url(f.path), auth)
        return r.bytes to (r.headers["etag"] ?: r.headers["last-modified"])
    }
    override suspend fun upload(f: CloudFile, bytes: ByteArray): String? {
        val r = Http.req("PUT", url(f.path), auth, bytes, "application/octet-stream")
        return r.headers["etag"]
    }
    override suspend fun backup(f: CloudFile, bytes: ByteArray, keep: Int): String {
        val dir = f.path.substringBeforeLast('/', "")
        val name = backupName(f.name)
        val path = if (dir.isBlank()) name else "$dir/$name"
        Http.req("PUT", url(path), auth, bytes, "application/octet-stream")
        return name
    }
    override suspend fun listBackups(f: CloudFile): List<CloudFile> {
        val dir = f.path.substringBeforeLast('/', "")
        val prefix = f.name.removeSuffix(".gnucash") + ".backup-"
        val body = "<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\"><d:prop><d:displayname/></d:prop></d:propfind>"
        val r = Http.req("PROPFIND", url(dir), auth + ("Depth" to "1"), body.toByteArray(), "application/xml")
        return Regex("<[^>]*href[^>]*>([^<]+)</[^>]*href>").findAll(r.text)
            .map { java.net.URLDecoder.decode(it.groupValues[1], "UTF-8") }
            .map { it.removePrefix(java.net.URI(baseUrl).path.trimEnd('/')).trimStart('/') }
            .filter { it.substringAfterLast('/').startsWith(prefix) }
            .map { CloudFile(it, it.substringAfterLast('/'), it) }
            .sortedByDescending { it.name }.toList()
    }
}

// ---------------- OAuth PKCE helpers (Dropbox / OneDrive) ----------------
object OAuth {
    fun verifier(): String {
        val b = ByteArray(48); SecureRandom().nextBytes(b)
        return Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
    fun challenge(v: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest(v.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(d, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
    const val REDIRECT = "gnucashcompanion://oauth"
    fun dropboxAuthUrl(appKey: String, verifier: String) =
        "https://www.dropbox.com/oauth2/authorize?client_id=$appKey&response_type=code" +
        "&token_access_type=offline&redirect_uri=${Http.enc(REDIRECT)}" +
        "&code_challenge=${challenge(verifier)}&code_challenge_method=S256"
    fun oneDriveAuthUrl(clientId: String, verifier: String) =
        "https://login.microsoftonline.com/common/oauth2/v2.0/authorize?client_id=$clientId&response_type=code" +
        "&redirect_uri=${Http.enc(REDIRECT)}&scope=${Http.enc("Files.ReadWrite offline_access")}" +
        "&code_challenge=${challenge(verifier)}&code_challenge_method=S256"
    suspend fun exchangeDropbox(appKey: String, code: String, verifier: String): JSONObject =
        Http.req("POST", "https://api.dropboxapi.com/oauth2/token", emptyMap(),
            Http.form(mapOf("code" to code, "grant_type" to "authorization_code", "client_id" to appKey,
                "redirect_uri" to REDIRECT, "code_verifier" to verifier)),
            "application/x-www-form-urlencoded").json()
    suspend fun refreshDropbox(appKey: String, refresh: String): JSONObject =
        Http.req("POST", "https://api.dropboxapi.com/oauth2/token", emptyMap(),
            Http.form(mapOf("grant_type" to "refresh_token", "client_id" to appKey, "refresh_token" to refresh)),
            "application/x-www-form-urlencoded").json()
    suspend fun exchangeOneDrive(clientId: String, code: String, verifier: String): JSONObject =
        Http.req("POST", "https://login.microsoftonline.com/common/oauth2/v2.0/token", emptyMap(),
            Http.form(mapOf("code" to code, "grant_type" to "authorization_code", "client_id" to clientId,
                "redirect_uri" to REDIRECT, "code_verifier" to verifier,
                "scope" to "Files.ReadWrite offline_access")),
            "application/x-www-form-urlencoded").json()
    suspend fun refreshOneDrive(clientId: String, refresh: String): JSONObject =
        Http.req("POST", "https://login.microsoftonline.com/common/oauth2/v2.0/token", emptyMap(),
            Http.form(mapOf("grant_type" to "refresh_token", "client_id" to clientId, "refresh_token" to refresh,
                "scope" to "Files.ReadWrite offline_access")),
            "application/x-www-form-urlencoded").json()
}
