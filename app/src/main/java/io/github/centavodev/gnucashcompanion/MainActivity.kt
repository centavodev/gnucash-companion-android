package io.github.centavodev.gnucashcompanion

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.*
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

/** Ledger Mint palette (reskin). Warm-paper light theme, deep green-ink
 *  dark theme; the mint accent is kept from the original identity. */
data class LedgerPalette(
    val background: Color, val surface: Color, val surfaceVariant: Color,
    val ink: Color, val muted: Color,
    val primary: Color, val onPrimary: Color,
    val primaryContainer: Color, val onPrimaryContainer: Color,
    val secondary: Color, val warning: Color, val warningContainer: Color,
    val danger: Color, val divider: Color
)
val LightLedger = LedgerPalette(
    background = Color(0xFFF7F5EF), surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEFEBE0), ink = Color(0xFF17211D),
    muted = Color(0xFF5C6B64), primary = Color(0xFF087F5B),
    onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFCFF3E2),
    onPrimaryContainer = Color(0xFF06402D), secondary = Color(0xFF3567C9),
    warning = Color(0xFF9A6200), warningContainer = Color(0xFFFFF0C2),
    danger = Color(0xFFB3261E), divider = Color(0xFFE3DED0)
)
val DarkLedger = LedgerPalette(
    background = Color(0xFF0E1513), surface = Color(0xFF17211E),
    surfaceVariant = Color(0xFF1E2B27), ink = Color(0xFFEAF3EF),
    muted = Color(0xFFA8BBB3), primary = Color(0xFF2DD4A7),
    onPrimary = Color(0xFF052E22), primaryContainer = Color(0xFF0C3B2E),
    onPrimaryContainer = Color(0xFFCFF3E2), secondary = Color(0xFF8FB2F5),
    warning = Color(0xFFF5C15C), warningContainer = Color(0xFF3A2E10),
    danger = Color(0xFFFF8A80), divider = Color(0xFF26332E)
)
val LocalLedger = staticCompositionLocalOf { DarkLedger }

// Theme-aware colour names kept from the original code so every screen
// follows the selected Ledger Mint theme without per-screen rewrites.
val Bg: Color @Composable get() = LocalLedger.current.background
val Card: Color @Composable get() = LocalLedger.current.surface
val Accent: Color @Composable get() = LocalLedger.current.primary
val OnAccent: Color @Composable get() = LocalLedger.current.onPrimary
val Accent2: Color @Composable get() = LocalLedger.current.secondary
val Danger: Color @Composable get() = LocalLedger.current.danger
val Muted: Color @Composable get() = LocalLedger.current.muted
val Warning: Color @Composable get() = LocalLedger.current.warning
val WarningContainer: Color @Composable get() = LocalLedger.current.warningContainer
val Tonal: Color @Composable get() = LocalLedger.current.surfaceVariant
val DividerColor: Color @Composable get() = LocalLedger.current.divider
val ChartColors = listOf(
    Color(0xFF2DD4A7), Color(0xFFF26D6D), Color(0xFF5B8DEF), Color(0xFFF5B84C),
    Color(0xFFB388FF), Color(0xFF4CD0E0), Color(0xFFFF8A65), Color(0xFFAED581),
    Color(0xFFF48FB1), Color(0xFF90A4AE), Color(0xFFFFD54F), Color(0xFF7986CB)
)

fun money(v: BigDecimal, currency: String = "PHP"): String {
    val sym = when (currency) { "PHP" -> "₱"; "BRL" -> "R$"; "USD" -> "$"; "EUR" -> "€"; else -> "$currency " }
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2; maximumFractionDigits = 2
    }
    val neg = v.signum() < 0
    return (if (neg) "-" else "") + sym + nf.format(v.abs())
}

/** Signed variant: sign is always shown, never colour alone. */
fun signedMoney(v: BigDecimal, currency: String = "PHP"): String =
    (if (v.signum() > 0) "+" else "") + money(v, currency)

fun currencySymbol(currency: String): String = when (currency) {
    "PHP" -> "₱"; "BRL" -> "R$"; "USD" -> "$"; "EUR" -> "€"; else -> currency
}

fun accountTypeLabel(type: String): String = when (type) {
    "BANK" -> "Bank"; "CASH" -> "Cash"; "ASSET" -> "Asset"
    "CREDIT" -> "Credit card"; "LIABILITY" -> "Liability"
    "INCOME" -> "Income"; "EXPENSE" -> "Expense"; "EQUITY" -> "Equity"
    "STOCK" -> "Investment"; "MUTUAL" -> "Mutual fund"
    else -> type.lowercase().replaceFirstChar { it.uppercase() }
}

/** Money figures with tabular numerals so columns never jitter. */
@Composable
fun MoneyText(text: String, modifier: Modifier = Modifier,
              color: Color = Color.Unspecified, fontWeight: FontWeight? = null,
              fontSize: TextUnit = TextUnit.Unspecified) {
    Text(text, modifier = modifier, color = color, fontWeight = fontWeight,
        fontSize = fontSize, style = TextStyle(fontFeatureSettings = "tnum"))
}

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("gnucash", Context.MODE_PRIVATE)
    fun get(k: String, def: String = "") = p.getString(k, def) ?: def
    fun put(k: String, v: String) = p.edit().putString(k, v).apply()
    fun getInt(k: String, def: Int) = p.getInt(k, def)
    fun putInt(k: String, v: Int) = p.edit().putInt(k, v).apply()
    fun getBool(k: String, def: Boolean) = p.getBoolean(k, def)
    fun putBool(k: String, v: Boolean) = p.edit().putBoolean(k, v).apply()
}

class AppState(val prefs: Prefs) {
    var book by mutableStateOf<Book?>(null)
    var store by mutableStateOf<CloudStore?>(null)
    var file by mutableStateOf<CloudFile?>(null)
    var revision by mutableStateOf<String?>(null)
    var status by mutableStateOf("")
    var busy by mutableStateOf(false)
    var version by mutableStateOf(0) // bump to recompose after edits
    var lastBackup by mutableStateOf("")
    val accountsListState = androidx.compose.foundation.lazy.LazyListState()
    var accountsQuery by mutableStateOf("")
    var accountsExpanded by mutableStateOf<Set<String>?>(null)
    var accountsShowHidden by mutableStateOf(prefs.getBool("showHidden", false))
    /** Appearance: "system" (default), "light" or "dark". */
    var themeMode by mutableStateOf(prefs.get("themeMode").ifBlank { "system" })
    fun updateThemeMode(mode: String) { themeMode = mode; prefs.put("themeMode", mode) }
    var appHidden by mutableStateOf(prefs.get("appHiddenIds").split(",").filter { it.isNotBlank() }.toSet())
    fun setAppHidden(ids: Collection<String>, hide: Boolean) {
        appHidden = if (hide) appHidden + ids else appHidden - ids.toSet()
        prefs.put("appHiddenIds", appHidden.joinToString(","))
        touch()
    }
    val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var autosaveJob: Job? = null
    /** Set when a save is requested while another save/open is in flight;
     *  drained when that operation finishes instead of being dropped. */
    private var pendingSave = false
    private var saveRetries = 0
    /** Cloud version moved since open; UI shows the reload/force dialog. */
    var conflict by mutableStateOf(false)
    /** Last save attempt failed or conflicted; banner must not claim "autosaving". */
    var saveFailed by mutableStateOf(false)
    /** SHA-256 of the book bytes currently open (or last uploaded by us).
     *  A refresh whose download hashes identically is already up to date:
     *  skip the re-parse entirely instead of rebuilding a 10 MB DOM. */
    private var openHash: String? = null

    fun touch() { version++ }

    private fun hashOf(bytes: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    /** Refresh = re-open the current file. Feedback even when busy, so a
     *  tap during a save never looks like "refresh does nothing". */
    fun refresh() {
        val s = store; val f = file
        if (s == null || f == null) { status = "No book open to refresh."; return }
        if (busy) { status = "Wait — a save/open is still in progress, then tap Refresh again."; return }
        openBook(s, f, refreshing = true)
    }

    fun openBook(store: CloudStore, f: CloudFile, refreshing: Boolean = false) {
        if (busy) {
            status = "Wait — a save/open is still in progress, then try again."
            return
        }
        autosaveJob?.cancel(); pendingSave = false
        busy = true
        status = if (refreshing) "Refreshing ${f.name} from ${store.label}…"
                 else "Downloading ${f.name} from ${store.label}…"
        scope.launch {
            try {
                // Download first, while the old book is still usable if the
                // provider fails; only release it once we must parse.
                val (bytes, rev) = store.download(f)
                val hash = withContext(Dispatchers.Default) { hashOf(bytes) }
                val sameFile = this@AppState.file?.id == f.id &&
                    this@AppState.store?.label == store.label
                if (refreshing && sameFile && book != null && hash == openHash && !book!!.dirty) {
                    revision = rev; conflict = false; saveFailed = false
                    status = "Already up to date — ${store.label} returned the same version. " +
                        "If you just changed the book elsewhere, the Drive app may not have " +
                        "synced it to this phone yet; wait a moment and tap Refresh again."
                    touch()
                    return@launch
                }
                // Release the old DOM before parsing the new one: holding
                // both (each tens of MB of DOM for a real book) is what
                // OOM-crashed refresh; after a force-close only one copy
                // was parsed, which is why it "refreshed after the crash".
                book = null
                val b = try {
                    withContext(Dispatchers.Default) { Book.parse(bytes) }
                } catch (oom: OutOfMemoryError) {
                    System.gc()
                    withContext(Dispatchers.Default) { Book.parse(bytes) }
                }
                this@AppState.store = store; file = f; book = b; revision = rev
                openHash = hash
                conflict = false; saveFailed = false; saveRetries = 0
                prefs.put("lastProvider", store.label); prefs.put("lastFileId", f.id)
                prefs.put("lastFileName", f.name); prefs.put("lastFilePath", f.path)
                prefs.put("lastFileParent", f.parentId)
                status = (if (refreshing) "Refreshed" else "Opened") +
                    " ${f.name} · ${b.accounts.size} accounts · ${b.txns.size} transactions"
                touch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Throwable, not Exception: OutOfMemoryError used to escape
                // this handler and crash the app on refresh.
                status = (if (refreshing) "Refresh" else "Open") +
                    " failed: ${e.message ?: e.javaClass.simpleName}. " +
                    if (book == null) "Tap Refresh to try again — your book file is untouched."
                    else "Still showing the previous version."
            } finally {
                busy = false
            }
        }
    }

    /** Every save: check remote revision, upload a timestamped backup of the CURRENT remote
     *  version first, then overwrite. Never overwrites a version we haven't backed up.
     *
     *  Dirty-flag lifecycle (the stuck orange banner): a save requested while
     *  busy is queued, not dropped; a conflict/failure surfaces (dialog /
     *  banner state + bounded retry) instead of leaving "autosaving" up
     *  forever with nothing scheduled; success clears dirty only for the
     *  edit generation actually uploaded. */
    fun save(reason: String, force: Boolean = false) {
        val b = book ?: return; val s = store ?: return; val f = file ?: return
        if (busy) { pendingSave = true; return }
        if (!force && !b.dirty) { status = "Already saved in ${s.label}."; return }
        busy = true; status = "Saving ($reason)…"
        scope.launch {
            var succeeded = false
            try {
                val remoteRev = s.revision(f)
                if (!force && revision != null && remoteRev != null && remoteRev != revision) {
                    saveFailed = true; conflict = true
                    status = "⚠ Book changed in ${s.label} since you opened it. Not saved."
                    return@launch
                }
                // 1) backup the version currently in the cloud
                val (remoteBytes, _) = s.download(f)
                val keep = prefs.getInt("backupKeep", 50)
                val backup = s.backup(f, remoteBytes, keep)
                lastBackup = backup
                // 2) upload the edited book (snapshot generation first)
                val generation = b.editGeneration
                val bytes = withContext(Dispatchers.Default) { b.serialize() }
                val newRevision = s.upload(f, bytes) ?: s.revision(f)
                if (book === b) {
                    revision = newRevision
                    openHash = hashOf(bytes)
                    b.markSaved(generation)
                    saveFailed = false; saveRetries = 0; succeeded = true
                    status = if (b.dirty) "Saved to ${s.label} · newer edits still unsaved"
                             else "Saved to ${s.label} · backup: $backup"
                    touch()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                saveFailed = true
                status = "Save failed: ${e.message ?: e.javaClass.simpleName}. Your edits are still in the app — try Save again."
                // Bounded retry for transient failures (e.g. Drive sync lag);
                // conflicts are not retried, they need the dialog choice.
                if (prefs.getBool("autosave", true) && saveRetries < 3 && book === b && b.dirty) {
                    saveRetries++
                    scheduleAutosave(15_000)
                }
            } finally {
                busy = false
                if (succeeded && book === b && b.dirty) scheduleAutosave(1_000)
                if (pendingSave) {
                    pendingSave = false
                    if (succeeded && book?.dirty == true) save("autosave")
                }
            }
        }
    }

    private fun scheduleAutosave(delayMs: Long) {
        autosaveJob?.cancel()
        autosaveJob = scope.launch {
            delay(delayMs)
            if (book?.dirty == true) save("autosave")
        }
    }

    fun edited() {
        touch()
        saveRetries = 0
        if (prefs.getBool("autosave", true)) scheduleAutosave(4_000)
    }
}

class OpenBookDocument : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
}

class MainActivity : ComponentActivity() {
    private lateinit var state: AppState
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = AppState(Prefs(this))
        handleOAuthRedirect(intent)
        setContent {
            val dark = when (state.themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            val palette = if (dark) DarkLedger else LightLedger
            val scheme = if (dark) darkColorScheme(
                primary = palette.primary, onPrimary = palette.onPrimary,
                primaryContainer = palette.primaryContainer,
                onPrimaryContainer = palette.onPrimaryContainer,
                secondary = palette.secondary, background = palette.background,
                onBackground = palette.ink, surface = palette.surface,
                onSurface = palette.ink, surfaceVariant = palette.surfaceVariant,
                onSurfaceVariant = palette.muted, error = palette.danger,
                outlineVariant = palette.divider
            ) else lightColorScheme(
                primary = palette.primary, onPrimary = palette.onPrimary,
                primaryContainer = palette.primaryContainer,
                onPrimaryContainer = palette.onPrimaryContainer,
                secondary = palette.secondary, background = palette.background,
                onBackground = palette.ink, surface = palette.surface,
                onSurface = palette.ink, surfaceVariant = palette.surfaceVariant,
                onSurfaceVariant = palette.muted, error = palette.danger,
                outlineVariant = palette.divider
            )
            CompositionLocalProvider(LocalLedger provides palette) {
                MaterialTheme(
                    colorScheme = scheme,
                    shapes = Shapes(
                        extraSmall = RoundedCornerShape(8.dp),
                        small = RoundedCornerShape(12.dp),
                        medium = RoundedCornerShape(16.dp),
                        large = RoundedCornerShape(20.dp),
                        extraLarge = RoundedCornerShape(24.dp)
                    )
                ) { Surface(color = palette.background) { App(state) } }
            }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOAuthRedirect(intent)
    }
    private fun handleOAuthRedirect(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "gnucashcompanion") return
        val code = uri.getQueryParameter("code") ?: return
        val provider = state.prefs.get("oauthProvider")
        val verifier = state.prefs.get("oauthVerifier")
        state.busy = true; state.status = "Finishing $provider sign-in…"
        state.scope.launch {
            try {
                when (provider) {
                    "Dropbox" -> {
                        val j = OAuth.exchangeDropbox(state.prefs.get("dropboxKey"), code, verifier)
                        state.prefs.put("dropboxToken", j.getString("access_token"))
                        j.optString("refresh_token").takeIf { it.isNotBlank() }
                            ?.let { state.prefs.put("dropboxRefresh", it) }
                        state.status = "Dropbox connected. Pick your book below."
                    }
                    "OneDrive" -> {
                        val j = OAuth.exchangeOneDrive(state.prefs.get("onedriveClient"), code, verifier)
                        state.prefs.put("onedriveToken", j.getString("access_token"))
                        j.optString("refresh_token").takeIf { it.isNotBlank() }
                            ?.let { state.prefs.put("onedriveRefresh", it) }
                        state.status = "OneDrive connected. Pick your book below."
                    }
                }
                state.touch()
            } catch (e: Exception) { state.status = "Sign-in failed: ${e.message}" }
            state.busy = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(state: AppState) {
    var tab by remember { mutableStateOf(0) }
    var selectedAccount by remember { mutableStateOf<String?>(null) }
    var editTxn by remember { mutableStateOf<Txn?>(null) }
    var newTxnFor by remember { mutableStateOf<String?>(null) } // account id or "" for generic
    var showNewTxn by remember { mutableStateOf(false) }
    var confirmReload by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val book = state.book
    BackHandler(enabled = editTxn != null || showNewTxn || showAbout || showSettings ||
        selectedAccount != null || tab != 0) {
        when {
            editTxn != null -> editTxn = null
            showNewTxn -> showNewTxn = false
            showAbout -> showAbout = false
            showSettings -> showSettings = false
            selectedAccount != null -> selectedAccount = null
            tab != 0 -> tab = 0
        }
    }
    val ctx = LocalContext.current
    // A refreshed book is a new object graph: drop any editor holding
    // transaction objects from the previous copy. selectedAccount is a
    // GUID, stable across refresh, so navigation position is kept.
    LaunchedEffect(state.book) { editTxn = null; showNewTxn = false }
    LaunchedEffect(Unit) {
        if (state.book == null) {
            val uri = state.prefs.get("safFileUri")
            if (uri.isNotBlank()) {
                val name = state.prefs.get("safFileName").ifBlank { "book.gnucash" }
                state.openBook(SafFileStore(ctx, Uri.parse(uri), name),
                    CloudFile(uri, name, "", "", 0, ""))
            }
        }
    }
    // read version so edits recompose
    @Suppress("UNUSED_EXPRESSION") state.version

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.file?.name ?: "GnuCash Companion", fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 17.sp)
                        // Sync status pill: icon + words, amber only when
                        // the book needs attention (unsaved/conflict/failed).
                        val needsAttention = book?.dirty == true
                        Surface(shape = RoundedCornerShape(50),
                            color = if (needsAttention) WarningContainer else Tonal,
                            modifier = Modifier.padding(top = 3.dp)) {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(when {
                                    state.busy -> Icons.Filled.Sync
                                    needsAttention -> Icons.Filled.WarningAmber
                                    book == null -> Icons.Filled.Cloud
                                    else -> Icons.Filled.CloudDone
                                }, null, Modifier.size(13.dp),
                                    tint = if (needsAttention) Warning else Accent)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    when {
                                        state.busy -> "Working…"
                                        book == null -> "Open your book to get started"
                                        book.dirty && state.conflict -> "Unsaved · cloud version is newer"
                                        book.dirty && state.saveFailed -> "Unsaved · save failed — tap Save"
                                        book.dirty -> "Unsaved changes" + if (state.prefs.getBool("autosave", true)) " · autosaving" else ""
                                        else -> "Saved in ${state.store?.label ?: ""}" +
                                            if (state.lastBackup.isNotBlank()) " · backup ${state.lastBackup}" else ""
                                    },
                                    fontSize = 11.sp,
                                    color = if (needsAttention) Warning else Muted,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg),
                actions = {
                    if (book != null) {
                        // Manual save (labelled, highlighted when there are unsaved
                        // changes) and refresh/reload — not a rollback button.
                        TextButton(onClick = { state.save("manual") },
                            enabled = !state.busy) {
                            Icon(Icons.Filled.Save, "Save now (backs up first)",
                                tint = if (book.dirty) Warning else Accent,
                                modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save", color = if (book.dirty) Warning else Accent)
                        }
                        // Always enabled: a tap while busy gets a status
                        // explanation instead of silently doing nothing.
                        IconButton(onClick = {
                            if (book.dirty && !state.busy) confirmReload = true
                            else state.refresh()
                        }) { Icon(Icons.Filled.Refresh, "Refresh — reload book from cloud") }
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Settings, "Settings")
                    }
                }
            )
        },
        bottomBar = {
            if (book != null) NavigationBar(containerColor = Card) {
                listOf("Accounts" to Icons.Filled.AccountBalanceWallet,
                    "Transactions" to Icons.Filled.List,
                    "Reports" to Icons.Filled.BarChart,
                    "Book" to Icons.Filled.MenuBook).forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(selected = tab == i && !showSettings && !showAbout,
                        onClick = { tab = i; selectedAccount = null; showSettings = false; showAbout = false },
                        icon = { Icon(icon, label) }, label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = LocalLedger.current.onPrimaryContainer,
                            selectedTextColor = Accent,
                            indicatorColor = LocalLedger.current.primaryContainer,
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted))
                }
            }
        },
        floatingActionButton = {
            if (book != null && tab <= 1 && !showSettings && !showAbout) {
                ExtendedFloatingActionButton(
                    onClick = { showNewTxn = true; newTxnFor = selectedAccount ?: "" },
                    containerColor = Accent, contentColor = OnAccent,
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Transaction", fontWeight = FontWeight.SemiBold) })
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
            if (state.status.isNotBlank()) {
                Surface(shape = RoundedCornerShape(14.dp),
                    color = if (state.saveFailed || state.conflict) WarningContainer else Tonal,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(state.status, Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        fontSize = 13.sp,
                        color = if (state.saveFailed || state.conflict) Warning
                                else LocalLedger.current.ink)
                }
            }
            when {
                showAbout -> AboutScreen(state) { showAbout = false }
                showSettings -> SettingsScreen(state,
                    onBack = { showSettings = false },
                    onAbout = { showAbout = true },
                    onOpenBook = { showSettings = false; tab = 3; selectedAccount = null })
                // Old book is released while the refreshed one parses;
                // show progress, not the connect screen, in between.
                book == null && state.busy -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Accent)
                    Spacer(Modifier.height(16.dp))
                    Text(state.status.ifBlank { "Loading book…" }, color = Muted)
                }
                book == null -> ConnectScreen(state)
                selectedAccount != null -> AccountScreen(state, selectedAccount!!,
                    onBack = { selectedAccount = null },
                    onEditTxn = { editTxn = it },
                    onAddTxn = { showNewTxn = true; newTxnFor = selectedAccount })
                tab == 0 -> AccountsScreen(state) { selectedAccount = it }
                tab == 1 -> TransactionsScreen(state) { editTxn = it }
                tab == 2 -> ReportsScreen(state)
                else -> ConnectScreen(state)
            }
        }
    }

    if (showNewTxn && book != null) {
        TxnEditor(state, null, newTxnFor?.takeIf { it.isNotBlank() }) { showNewTxn = false }
    }
    editTxn?.let { t -> if (book != null) TxnEditor(state, t, null) { editTxn = null } }
    if (state.conflict) {
        AlertDialog(onDismissRequest = { state.conflict = false },
            icon = { Icon(Icons.Filled.WarningAmber, null, tint = Warning) },
            title = { Text("Book changed in the cloud") },
            text = { Text("Someone (or GnuCash on your PC) saved a newer version since you opened it.\n\nReload to get the newest version (your unsaved edits here are lost), or force-save yours — a backup of the cloud version is made first either way.") },
            confirmButton = {
                TextButton(onClick = {
                    state.conflict = false
                    val s = state.store; val f = state.file
                    if (s != null && f != null) state.openBook(s, f, refreshing = true)
                }) { Text("Reload newest") }
            },
            dismissButton = {
                TextButton(onClick = { state.conflict = false; state.save("force", force = true) }) {
                    Text("Force-save mine", color = Danger)
                }
            })
    }
    if (confirmReload) {
        AlertDialog(onDismissRequest = { confirmReload = false },
            title = { Text("Refresh from cloud?") },
            text = { Text("You have unsaved changes. Refreshing reloads the book from the cloud and discards them. Save first if you want to keep them.") },
            confirmButton = {
                Button(onClick = {
                    confirmReload = false
                    val s = state.store; val f = state.file
                    if (s != null && f != null) state.openBook(s, f, refreshing = true)
                }) { Text("Discard & refresh") }
            },
            dismissButton = { TextButton(onClick = { confirmReload = false }) { Text("Keep editing") } })
    }
}

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Card)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}


// ---------------- Settings & About ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: AppState, onBack: () -> Unit, onAbout: () -> Unit,
                   onOpenBook: () -> Unit) {
    @Suppress("UNUSED_EXPRESSION") state.version
    var hideZero by remember { mutableStateOf(state.prefs.get("hideZero") != "0") }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
                Text("Settings", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }
        item {
            SectionCard("Appearance") {
                val modes = listOf("system" to "System", "light" to "Light", "dark" to "Dark")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { i, (mode, label) ->
                        SegmentedButton(
                            selected = state.themeMode == mode,
                            onClick = { state.updateThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(i, modes.size)
                        ) { Text(label) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("System follows your phone's light/dark setting.",
                    color = Muted, fontSize = 12.sp)
            }
        }
        item {
            SectionCard("Book & cloud") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.MenuBook, null, tint = Accent)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(state.file?.name ?: "No book open", fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(state.store?.label ?: "Open a book from the Book tab",
                            color = Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = onOpenBook, Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Tonal,
                        contentColor = LocalLedger.current.ink)) {
                    Icon(Icons.Filled.FolderOpen, null, tint = Accent)
                    Spacer(Modifier.width(10.dp))
                    Text("Switch / open book", Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                }
                TextButton(onClick = onOpenBook) {
                    Text("Cloud setup / change credentials (in the Book tab)")
                }
            }
        }
        item { BackupSettings(state) }
        item {
            SectionCard("Accounts display") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hide zero-balance accounts")
                        Text("Same as the Hide zero chip on Accounts.",
                            color = Muted, fontSize = 12.sp)
                    }
                    Switch(hideZero, { hideZero = it
                        state.prefs.put("hideZero", if (it) "1" else "0"); state.touch() })
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Show hidden accounts")
                        Text("Same as the Show hidden chip on Accounts.",
                            color = Muted, fontSize = 12.sp)
                    }
                    Switch(state.accountsShowHidden, {
                        state.accountsShowHidden = it
                        state.prefs.putBool("showHidden", it); state.touch()
                    })
                }
            }
        }
        item {
            SectionCard("About") {
                Row(Modifier.fillMaxWidth().clickable { onAbout() }
                    .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Info, null, tint = Accent)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("About GnuCash Companion", fontWeight = FontWeight.SemiBold)
                        Text("Version ${appVersionName()} · safety, privacy and links",
                            color = Muted, fontSize = 12.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun appVersionName(): String {
    val ctx = LocalContext.current
    return remember {
        try {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
        } catch (e: Exception) { "" }
    }
}

@Composable
fun AboutScreen(state: AppState, onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
                Text("About", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }
        item {
            SectionCard("GnuCash Companion") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).clip(CircleShape)
                        .background(LocalLedger.current.primaryContainer),
                        contentAlignment = Alignment.Center) {
                        Text("$", fontSize = 28.sp, fontWeight = FontWeight.Bold,
                            color = LocalLedger.current.onPrimaryContainer)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Your GnuCash book, in your pocket",
                            fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text("Version ${appVersionName()}", color = Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Unofficial companion — not affiliated with the GnuCash project. " +
                    "It views and edits the same .gnucash book you keep in the cloud.",
                    color = Muted, fontSize = 13.sp)
            }
        }
        item {
            SectionCard("Safety & privacy") {
                listOf(
                    "A timestamped backup is uploaded before every save, so a bad edit can be rolled back.",
                    "Receipt OCR runs on this phone — receipt photos are not uploaded.",
                    "Cloud connector tokens are kept in the app's private storage.",
                    "Keep desktop GnuCash closed while editing here, so the two don't overwrite each other."
                ).forEach { line ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Icon(Icons.Filled.CheckCircle, null, tint = Accent,
                            modifier = Modifier.size(18.dp).padding(top = 1.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(line, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            SectionCard("Links") {
                listOf(
                    "Source code on GitHub" to
                        "https://github.com/centavodev/gnucash-companion-android",
                    "Releases & changelog" to
                        "https://github.com/centavodev/gnucash-companion-android/releases",
                    "GnuCash website" to "https://gnucash.org",
                    "MIT licence" to
                        "https://github.com/centavodev/gnucash-companion-android/blob/main/LICENSE"
                ).forEach { (label, url) ->
                    Row(Modifier.fillMaxWidth().clickable { uriHandler.openUri(url) }
                        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), fontSize = 14.sp)
                        Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun ConnectScreen(state: AppState) {
    val ctx = LocalContext.current
    var files by remember { mutableStateOf<List<CloudFile>>(emptyList()) }
    var filesStore by remember { mutableStateOf<CloudStore?>(null) }
    var showSetup by remember { mutableStateOf<String?>(null) }
    @Suppress("UNUSED_EXPRESSION") state.version

    fun listBooks(store: CloudStore) {
        state.busy = true; state.status = "Looking for .gnucash books in ${store.label}…"
        state.scope.launch {
            try {
                files = store.listBooks(); filesStore = store
                state.status = if (files.isEmpty()) "No .gnucash book found in ${store.label}."
                    else "Tap a book to open it. It stays in ${store.label} — no local copy."
            } catch (e: Exception) { state.status = "${store.label}: ${e.message}" }
            state.busy = false
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (e: Exception) { }
            state.prefs.put("safTreeUri", uri.toString())
            listBooks(SafStore(ctx, uri))
        }
    }

    var pendingPick by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    fun acceptPick(uri: Uri, name: String) {
        try {
            ctx.contentResolver.takePersistableUriPermission(uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (e: Exception) { }
        state.prefs.put("safFileUri", uri.toString())
        state.prefs.put("safFileName", name)
        listBooks(SafFileStore(ctx, uri, name))
    }
    val bookFileLauncher = rememberLauncherForActivityResult(OpenBookDocument()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (e: Exception) { }
            val name = androidx.documentfile.provider.DocumentFile.fromSingleUri(ctx, uri)?.name
                ?: "book.gnucash"
            val looksLikeBackup = name.contains(".backup-") || name.contains("muse-backup") ||
                name.matches(Regex(".*[.]\\d{14}([.]gnucash)?")) || !name.endsWith(".gnucash")
            if (looksLikeBackup) pendingPick = uri to name else acceptPick(uri, name)
        }
    }

    // Google Drive authorization (Play services)
    val driveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            try {
                val result = Identity.getAuthorizationClient(ctx)
                    .getAuthorizationResultFromIntent(res.data)
                val token = result.accessToken
                if (token != null) {
                    state.prefs.put("driveToken", token)
                    listBooks(DriveStore(token))
                } else state.status = "Drive sign-in gave no token."
            } catch (e: Exception) { state.status = "Drive sign-in failed: ${e.message}" }
        }
    }
    fun connectDrive() {
        val req = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive")))
            .build()
        Identity.getAuthorizationClient(ctx).authorize(req)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    driveLauncher.launch(IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build())
                } else {
                    val token = result.accessToken
                    if (token != null) { state.prefs.put("driveToken", token); listBooks(DriveStore(token)) }
                    else state.status = "Drive sign-in gave no token."
                }
            }
            .addOnFailureListener { state.status = "Drive sign-in failed: ${it.message}. " +
                "The app's package + signing fingerprint must be registered as an Android OAuth client in your Google Cloud project (see setup notes)." }
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            if (state.book == null) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).clip(CircleShape)
                        .background(LocalLedger.current.primaryContainer),
                        contentAlignment = Alignment.Center) {
                        Text("$", fontSize = 32.sp, fontWeight = FontWeight.Bold,
                            color = LocalLedger.current.onPrimaryContainer)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Your GnuCash book, in your pocket",
                        fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("Accounts, transactions, receipt photos and reports — " +
                        "editing the same book you keep in the cloud.",
                        color = Muted, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp))
                }
            } else {
                SectionCard("Current book") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MenuBook, null, tint = Accent)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(state.file?.name ?: "", fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOf(state.store?.label ?: "",
                                if (state.lastBackup.isNotBlank())
                                    "last backup ${state.lastBackup}" else "")
                                .filter { it.isNotBlank() }.joinToString(" · "),
                                color = Muted, fontSize = 12.sp)
                        }
                        TextButton(onClick = { state.refresh() }) { Text("Refresh") }
                    }
                }
            }
        }
        item {
            SectionCard("Open your book from the cloud") {
                Text("Your book lives in the cloud. Every save first uploads a timestamped backup, " +
                    "then overwrites — so a bad edit can always be rolled back. " +
                    "Keep desktop GnuCash closed while editing here.",
                    color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    val saved = state.prefs.get("safFileUri")
                    if (saved.isNotBlank()) listBooks(SafFileStore(ctx, Uri.parse(saved),
                        state.prefs.get("safFileName").ifBlank { "book.gnucash" }))
                    else bookFileLauncher.launch(Unit)
                }, Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent)) {
                    Icon(Icons.Filled.FolderOpen, null); Spacer(Modifier.width(10.dp))
                    Text("Open book from Drive — no setup", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                }
                Text("Pick your .gnucash book in the Drive picker (search its name). The Drive app " +
                    "handles login and sync; timestamped backups are kept on the phone before every save.",
                    color = Muted, fontSize = 12.sp)
                if (state.prefs.get("safFileName").isNotBlank())
                    Text("Current book file: " + state.prefs.get("safFileName"),
                        color = Muted, fontSize = 12.sp)
                TextButton(onClick = { bookFileLauncher.launch(Unit) }) { Text("Pick a different book file") }
                pendingPick?.let { (uri, name) ->
                    AlertDialog(onDismissRequest = { pendingPick = null },
                        title = { Text("That looks like a backup") },
                        text = { Text(name + " looks like a timestamped/backup copy, not the live book. " +
                            "The live book is the plain name ending in .gnucash. Open it anyway?") },
                        confirmButton = { TextButton(onClick = { pendingPick = null; acceptPick(uri, name) }) { Text("Open anyway") } },
                        dismissButton = { TextButton(onClick = { pendingPick = null; bookFileLauncher.launch(Unit) }) { Text("Pick another") } })
                }
                TextButton(onClick = { folderLauncher.launch(null) }) {
                    Text("Or pick a folder (Nextcloud / local / OneDrive)") }
                Spacer(Modifier.height(6.dp))
                Text("Or connect directly via API:", color = Muted, fontSize = 12.sp)
                CloudButton("Google Drive", Icons.Filled.Cloud, state.prefs.get("driveToken").isNotBlank()) {
                    val t = state.prefs.get("driveToken")
                    if (t.isNotBlank()) listBooks(DriveStore(t)) else connectDrive()
                }
                if (state.prefs.get("driveToken").isNotBlank())
                    TextButton(onClick = { connectDrive() }) { Text("Reconnect Drive (refresh sign-in)") }
                CloudButton("Dropbox", Icons.Filled.Folder, state.prefs.get("dropboxToken").isNotBlank()) {
                    val t = state.prefs.get("dropboxToken")
                    val refresh = state.prefs.get("dropboxRefresh")
                    when {
                        refresh.isNotBlank() -> state.scope.launch {
                            try {
                                val j = OAuth.refreshDropbox(state.prefs.get("dropboxKey"), refresh)
                                val nt = j.getString("access_token")
                                state.prefs.put("dropboxToken", nt); listBooks(DropboxStore(nt))
                            } catch (e: Exception) {
                                if (t.isNotBlank()) listBooks(DropboxStore(t)) else showSetup = "Dropbox"
                            }
                        }
                        t.isNotBlank() -> listBooks(DropboxStore(t))
                        else -> showSetup = "Dropbox"
                    }
                }
                CloudButton("OneDrive", Icons.Filled.CloudQueue, state.prefs.get("onedriveToken").isNotBlank()) {
                    val t = state.prefs.get("onedriveToken")
                    val refresh = state.prefs.get("onedriveRefresh")
                    when {
                        refresh.isNotBlank() -> state.scope.launch {
                            try {
                                val j = OAuth.refreshOneDrive(state.prefs.get("onedriveClient"), refresh)
                                val nt = j.getString("access_token")
                                state.prefs.put("onedriveToken", nt)
                                j.optString("refresh_token").takeIf { it.isNotBlank() }
                                    ?.let { state.prefs.put("onedriveRefresh", it) }
                                listBooks(OneDriveStore(nt))
                            } catch (e: Exception) {
                                if (t.isNotBlank()) listBooks(OneDriveStore(t)) else showSetup = "OneDrive"
                            }
                        }
                        t.isNotBlank() -> listBooks(OneDriveStore(t))
                        else -> showSetup = "OneDrive"
                    }
                }
                CloudButton("WebDAV (Nextcloud etc.)", Icons.Filled.Storage,
                    state.prefs.get("webdavUrl").isNotBlank()) {
                    val url = state.prefs.get("webdavUrl")
                    if (url.isNotBlank()) listBooks(WebDavStore(url, state.prefs.get("webdavUser"), state.prefs.get("webdavPass")))
                    else showSetup = "WebDAV"
                }
                TextButton(onClick = { showSetup = "setup" }) { Text("Cloud setup / change credentials") }
            }
        }
        if (files.isNotEmpty()) {
            item { Text("Books in ${filesStore?.label}", Modifier.padding(16.dp, 8.dp),
                fontWeight = FontWeight.Bold) }
            items(files) { f ->
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    .clickable { filesStore?.let { state.openBook(it, f) } },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Card)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MenuBook, null, tint = Accent)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.name, fontWeight = FontWeight.SemiBold)
                            Text(listOf(f.path, f.modified.take(10),
                                if (f.size > 0) "${f.size / 1024} KB" else "")
                                .filter { it.isNotBlank() }.joinToString(" · "),
                                color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    showSetup?.let { which ->
        CloudSetupDialog(state, which,
            onDismiss = { showSetup = null },
            onConnectDropbox = { key ->
                val v = OAuth.verifier()
                state.prefs.put("oauthVerifier", v); state.prefs.put("oauthProvider", "Dropbox")
                state.prefs.put("dropboxKey", key)
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OAuth.dropboxAuthUrl(key, v))))
            },
            onConnectOneDrive = { client ->
                val v = OAuth.verifier()
                state.prefs.put("oauthVerifier", v); state.prefs.put("oauthProvider", "OneDrive")
                state.prefs.put("onedriveClient", client)
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OAuth.oneDriveAuthUrl(client, v))))
            },
            onWebDav = { url, user, pass ->
                state.prefs.put("webdavUrl", url); state.prefs.put("webdavUser", user); state.prefs.put("webdavPass", pass)
                listBooks(WebDavStore(url, user, pass))
            })
    }
}

@Composable
fun CloudButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                connected: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Tonal,
            contentColor = LocalLedger.current.ink)) {
        Icon(icon, null, tint = Accent); Spacer(Modifier.width(10.dp))
        Text(label, Modifier.weight(1f))
        Text(if (connected) "Connected" else "Set up", color = if (connected) Accent else Muted, fontSize = 12.sp)
    }
}

@Composable
fun BackupSettings(state: AppState) {
    var keep by remember { mutableStateOf(state.prefs.getInt("backupKeep", 50).toString()) }
    var autosave by remember { mutableStateOf(state.prefs.getBool("autosave", true)) }
    SectionCard("Backups & autosave") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Autosave after every edit")
                Text("Saves ~4 seconds after you change something. A backup is uploaded before every save.",
                    color = Muted, fontSize = 12.sp)
            }
            Switch(checked = autosave, onCheckedChange = {
                autosave = it; state.prefs.putBool("autosave", it)
                if (it && state.book?.dirty == true) state.edited()
            })
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(keep, { keep = it.filter { c -> c.isDigit() }
            keep.toIntOrNull()?.let { v -> state.prefs.putInt("backupKeep", v.coerceIn(1, 500)) } },
            label = { Text("Backups to keep in the cloud") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth())
        Text("Backups are named BookName.backup-YYYYMMDD-HHMMSS.gnucash next to your book " +
            "(Dropbox: a “GnuCash Backups” folder). Older ones beyond the limit are pruned. " +
            "To roll back, open a backup file in GnuCash on your PC, or rename it over the book in the cloud.",
            color = Muted, fontSize = 12.sp)
        if (state.lastBackup.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("Last backup: ${state.lastBackup}", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun CloudSetupDialog(state: AppState, which: String, onDismiss: () -> Unit,
                     onConnectDropbox: (String) -> Unit, onConnectOneDrive: (String) -> Unit,
                     onWebDav: (String, String, String) -> Unit) {
    var dropboxKey by remember { mutableStateOf(state.prefs.get("dropboxKey")) }
    var onedriveClient by remember { mutableStateOf(state.prefs.get("onedriveClient")) }
    var davUrl by remember { mutableStateOf(state.prefs.get("webdavUrl")) }
    var davUser by remember { mutableStateOf(state.prefs.get("webdavUser")) }
    var davPass by remember { mutableStateOf(state.prefs.get("webdavPass")) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("Cloud setup") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).let { it }) {
                LazyColumn {
                    item {
                        Text("Google Drive", fontWeight = FontWeight.Bold, color = Accent)
                        Text("Uses your Google account sign-in. One-time: in Google Cloud Console, enable the Drive API, " +
                            "create an Android OAuth client for package io.github.centavodev.gnucashcompanion with this app's signing SHA-1 " +
                            "(Muse will give you the fingerprint), and add yourself as a test user.", fontSize = 13.sp, color = Muted)
                        Spacer(Modifier.height(14.dp))
                        Text("Dropbox", fontWeight = FontWeight.Bold, color = Accent)
                        Text("Create an app at dropbox.com/developers (Full Dropbox, files.content.write/read), " +
                            "add redirect URI gnucashcompanion://oauth, paste the App key:", fontSize = 13.sp, color = Muted)
                        OutlinedTextField(dropboxKey, { dropboxKey = it }, label = { Text("Dropbox App key") },
                            modifier = Modifier.fillMaxWidth())
                        Button(onClick = { onConnectDropbox(dropboxKey.trim()); onDismiss() },
                            enabled = dropboxKey.isNotBlank()) { Text("Connect Dropbox") }
                        Spacer(Modifier.height(14.dp))
                        Text("OneDrive", fontWeight = FontWeight.Bold, color = Accent)
                        Text("Register an app at entra.microsoft.com (personal accounts, Files.ReadWrite), " +
                            "add redirect URI gnucashcompanion://oauth, paste the Application (client) ID:", fontSize = 13.sp, color = Muted)
                        OutlinedTextField(onedriveClient, { onedriveClient = it }, label = { Text("OneDrive client ID") },
                            modifier = Modifier.fillMaxWidth())
                        Button(onClick = { onConnectOneDrive(onedriveClient.trim()); onDismiss() },
                            enabled = onedriveClient.isNotBlank()) { Text("Connect OneDrive") }
                        Spacer(Modifier.height(14.dp))
                        Text("WebDAV", fontWeight = FontWeight.Bold, color = Accent)
                        Text("Nextcloud/ownCloud: server URL like https://cloud.example.com/remote.php/dav/files/you/ " +
                            "with an app password.", fontSize = 13.sp, color = Muted)
                        OutlinedTextField(davUrl, { davUrl = it }, label = { Text("WebDAV URL") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(davUser, { davUser = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(davPass, { davPass = it }, label = { Text("App password") },
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        Button(onClick = { onWebDav(davUrl.trim(), davUser.trim(), davPass); onDismiss() },
                            enabled = davUrl.isNotBlank()) { Text("Connect WebDAV") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } })
}

// ---------------- Accounts ----------------
@Composable
fun Book.depthOf(a: Account): Int {
    var d = 0; var cur = a
    while (true) { val pid = cur.parentId ?: return d
        cur = accounts[pid] ?: return d; if (cur.isRoot) return d; d++ }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountsScreen(state: AppState, onOpen: (String) -> Unit) {
    val book = state.book ?: return
    @Suppress("UNUSED_EXPRESSION") state.version
    var query by remember { mutableStateOf(state.accountsQuery) }
    var showHidden by remember { mutableStateOf(state.accountsShowHidden) }
    var hideZero by remember { mutableStateOf(state.prefs.get("hideZero") != "0") }
    var expanded by remember { mutableStateOf(state.accountsExpanded) }
    var editAccount by remember { mutableStateOf<Account?>(null) }
    var menuAccount by remember { mutableStateOf<Account?>(null) }
    var newAccount by remember { mutableStateOf(false) }
    val balances = remember(state.version) { book.balancesByAccount() }
    fun subtreeBalance(a: Account): BigDecimal = book.subtreeValueIn(a.id, a.commodityId, balances)

    fun hasNonZero(id: String): Boolean =
        book.descendants(id).any { (balances[it] ?: BigDecimal.ZERO).abs() >= BigDecimal("0.005") }
    val expandedSet = expanded ?: book.accounts.values
        .filter { book.depthOf(it) <= 1 }.map { it.id }.toSet()
    val rows = remember(query, showHidden, hideZero, expandedSet, state.version) {
        if (query.isNotBlank()) {
            book.accounts.values.filter { !it.isRoot && (showHidden || (!it.hidden && it.id !in state.appHidden)) }
                .filter { !hideZero || hasNonZero(it.id) }
                .filter { book.fullName(it).contains(query, true) }
                .sortedBy { book.fullName(it) }
                .map { it to 0 }
        } else {
            val out = mutableListOf<Pair<Account, Int>>()
            fun walk(parentId: String?, depth: Int) {
                book.childrenOf(parentId).filter { showHidden || (!it.hidden && it.id !in state.appHidden) }
                    .filter { !hideZero || hasNonZero(it.id) }
                    .sortedBy { it.name.lowercase() }.forEach { a ->
                        out.add(a to depth)
                        if (a.id in expandedSet) walk(a.id, depth + 1)
                    }
            }
            walk(book.rootId(), 0)
            out
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Cash summary card (same totals as the old cash line, promoted)
        val cashTotals = listOf("PHP", "BRL", "USD").map { cur ->
            cur to book.accounts.values
                .filter { it.type in setOf("BANK", "CASH") && it.commodityId == cur && book.childrenOf(it.id).isEmpty() }
                .fold(BigDecimal.ZERO) { acc, a -> acc + (balances[a.id] ?: BigDecimal.ZERO) }
        }.filter { it.second.signum() != 0 }
        if (cashTotals.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = LocalLedger.current.primaryContainer,
                    contentColor = LocalLedger.current.onPrimaryContainer)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("Cash", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    cashTotals.forEach { (cur, total) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(cur, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            MoneyText(money(total, cur), fontSize = 22.sp,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                    val caption = listOf(state.file?.name ?: "",
                        if (state.lastBackup.isNotBlank()) "last backup ${state.lastBackup}" else "")
                        .filter { it.isNotBlank() }.joinToString(" · ")
                    if (caption.isNotBlank())
                        Text(caption, fontSize = 11.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(query, { query = it; state.accountsQuery = it }, placeholder = { Text("Search accounts") },
                leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f))
            IconButton(onClick = { newAccount = true }) { Icon(Icons.Filled.CreateNewFolder, "New account", tint = Accent) }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = hideZero, onClick = {
                hideZero = !hideZero
                state.prefs.put("hideZero", if (hideZero) "1" else "0")
            }, label = { Text("Hide zero") })
            FilterChip(selected = showHidden, onClick = {
                showHidden = !showHidden; state.accountsShowHidden = showHidden
                state.prefs.putBool("showHidden", showHidden)
            }, label = { Text("Show hidden") })
            if (query.isBlank()) {
                AssistChip(onClick = { expanded = book.accounts.keys.toSet(); state.accountsExpanded = expanded },
                    label = { Text("Expand all") })
                AssistChip(onClick = { expanded = emptySet(); state.accountsExpanded = expanded },
                    label = { Text("Collapse all") })
            }
        }
        LazyColumn(Modifier.fillMaxSize(), state = state.accountsListState) {
            if (rows.isEmpty()) item {
                Text(if (query.isNotBlank()) "No accounts match “$query”."
                     else "No accounts to show — try turning off Hide zero.",
                    Modifier.padding(24.dp), color = Muted, fontSize = 14.sp)
            }
            items(rows, key = { it.first.id }) { (a, depth) ->
                val bal = if (book.childrenOf(a.id).isNotEmpty()) subtreeBalance(a)
                          else balances[a.id] ?: BigDecimal.ZERO
                val isCategory = a.type in setOf("INCOME", "EXPENSE")
                val display = if (a.type == "INCOME" || a.type == "LIABILITY" || a.type == "CREDIT" || a.type == "EQUITY")
                    bal.negate() else bal
                Row(Modifier.fillMaxWidth().combinedClickable(
                        onClick = { onOpen(a.id) },
                        onLongClick = { menuAccount = a })
                    .padding(start = (16 + depth * 18).dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (query.isBlank() && book.childrenOf(a.id).isNotEmpty()) {
                        IconButton(onClick = {
                            expanded = if (a.id in expandedSet) expandedSet - a.id else expandedSet + a.id; state.accountsExpanded = expanded
                        }, Modifier.size(36.dp)) {
                            Icon(if (a.id in expandedSet) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight,
                                if (a.id in expandedSet) "Collapse" else "Expand", tint = Muted)
                        }
                    } else Spacer(Modifier.width(36.dp))
                    Box(Modifier.size(38.dp).clip(CircleShape)
                        .background(if (a.placeholder) Tonal else Accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center) {
                        Icon(when (a.type) {
                            "BANK" -> Icons.Filled.AccountBalance
                            "CASH" -> Icons.Filled.Payments
                            "CREDIT", "LIABILITY" -> Icons.Filled.CreditCard
                            "INCOME" -> Icons.Filled.TrendingUp
                            "EXPENSE" -> Icons.Filled.TrendingDown
                            "STOCK", "MUTUAL" -> Icons.Filled.ShowChart
                            else -> Icons.Filled.Folder
                        }, null, tint = if (a.placeholder) Muted else Accent,
                            modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (query.isNotBlank()) book.fullName(a) else a.name,
                            fontWeight = if (depth == 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (a.placeholder) Muted else Color.Unspecified,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${accountTypeLabel(a.type)} · ${currencySymbol(a.commodityId)}" +
                            if (a.placeholder) " · Group" else "",
                            fontSize = 11.sp, color = Muted)
                    }
                    MoneyText(money(display, a.commodityId),
                        color = when {
                            isCategory -> Muted
                            display.signum() < 0 -> Danger
                            else -> Color.Unspecified
                        }, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = (62 + depth * 18).dp))
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
    if (newAccount) AccountEditor(state, null) { newAccount = false }
    menuAccount?.let { a ->
        AlertDialog(onDismissRequest = { menuAccount = null },
            title = { Text(a.name) },
            text = { Column {
                Text("Hiding here only affects this app, not the book.", fontSize = 12.sp, color = Muted)
                if (a.id !in state.appHidden) {
                    TextButton(onClick = { state.setAppHidden(listOf(a.id), true); menuAccount = null }) { Text("Hide this account in app") }
                    if (book.childrenOf(a.id).isNotEmpty())
                        TextButton(onClick = { state.setAppHidden(book.descendants(a.id), true); menuAccount = null }) { Text("Hide whole branch in app") }
                } else {
                    TextButton(onClick = { state.setAppHidden(listOf(a.id), false); menuAccount = null }) { Text("Unhide this account") }
                    if (book.childrenOf(a.id).isNotEmpty())
                        TextButton(onClick = { state.setAppHidden(book.descendants(a.id), false); menuAccount = null }) { Text("Unhide whole branch") }
                }
                if (a.hidden)
                    TextButton(onClick = { book.setHidden(listOf(a.id), false); state.edited(); menuAccount = null }) {
                        Text("This account is hidden in the book itself — unhide in book", color = Danger) }
            } },
            confirmButton = { TextButton(onClick = { menuAccount = null }) { Text("Cancel") } })
    }
    editAccount?.let { AccountEditor(state, it) { editAccount = null } }
}

@Composable
fun AccountScreen(state: AppState, accountId: String, onBack: () -> Unit,
                  onEditTxn: (Txn) -> Unit, onAddTxn: () -> Unit) {
    val book = state.book ?: return
    @Suppress("UNUSED_EXPRESSION") state.version
    val account = book.accounts[accountId] ?: run { onBack(); return }
    var editAccount by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val entries = remember(accountId, state.version) { book.txnsFor(accountId) }
    val balance = remember(accountId, state.version) { book.subtreeValueIn(accountId, account.commodityId, book.balancesByAccount()) }
    val ownBalance = remember(accountId, state.version) { book.balance(accountId, false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text(book.fullName(account), fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${accountTypeLabel(account.type)} · ${currencySymbol(account.commodityId)} · ${entries.size} transactions",
                    color = Muted, fontSize = 12.sp)
            }
            IconButton(onClick = { editAccount = true }) { Icon(Icons.Filled.Edit, "Edit account") }
        }
        SectionCard("Balance") {
            val shownBalance = if (account.type in setOf("INCOME", "LIABILITY", "CREDIT", "EQUITY"))
                balance.negate() else balance
            MoneyText(money(shownBalance, account.commodityId),
                fontSize = 34.sp, fontWeight = FontWeight.Bold,
                color = if (shownBalance.signum() < 0) Danger else Color.Unspecified)
            if (balance.compareTo(ownBalance) != 0)
                Text("Own transactions only: ${money(ownBalance, account.commodityId)} (total includes sub-accounts)",
                    color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onAddTxn, shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent)) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Add transaction")
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (entries.isEmpty()) item {
                Text("No transactions yet. Tap Add transaction to record the first one.",
                    Modifier.padding(24.dp), color = Muted, fontSize = 14.sp)
            }
            entries.groupBy { java.time.YearMonth.from(it.first.date) }
                .forEach { (month, monthEntries) ->
                    item(key = "month-$month") {
                        Row(Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                                fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                                color = Muted, modifier = Modifier.weight(1f))
                            MoneyText(signedMoney(
                                monthEntries.fold(BigDecimal.ZERO) { acc, e -> acc + e.second.quantity },
                                account.commodityId),
                                fontSize = 12.sp, color = Muted, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    items(monthEntries) { (t, s) ->
                        val other = t.splits.firstOrNull { it.accountId != accountId }
                            ?.let { book.accounts[it.accountId]?.name } ?: "split"
                        Row(Modifier.fillMaxWidth().clickable { onEditTxn(t) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.description.ifBlank { "(no description)" }, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text("${t.date} · $other" + if (t.splits.size > 2) " · ${t.splits.size} splits" else "",
                                    color = Muted, fontSize = 12.sp)
                            }
                            MoneyText(signedMoney(s.quantity, account.commodityId),
                                color = when {
                                    s.quantity.signum() < 0 -> Danger
                                    s.quantity.signum() > 0 -> Accent
                                    else -> Muted
                                }, fontWeight = FontWeight.SemiBold)
                        }
                        HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = 16.dp))
                    }
                }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
    if (editAccount) AccountEditor(state, account,
        onDelete = { editAccount = false; confirmDelete = true }) { editAccount = false }
    if (confirmDelete) {
        val why = book.canDeleteAccount(account)
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Delete account?") },
            text = { Text(why?.let { "Can't delete: $it." }
                ?: "Delete “${account.name}”? A cloud backup is made before the save.") },
            confirmButton = {
                if (why == null) TextButton(onClick = {
                    book.deleteAccount(account); state.edited(); confirmDelete = false; onBack()
                }) { Text("Delete", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
    }
}

@Composable
fun TransactionsScreen(state: AppState, onEditTxn: (Txn) -> Unit) {
    val book = state.book ?: return
    @Suppress("UNUSED_EXPRESSION") state.version
    var query by remember { mutableStateOf("") }
    val list = remember(query, state.version) {
        book.txns.filter {
            query.isBlank() || it.description.contains(query, true) ||
            it.splits.any { s -> book.accounts[s.accountId]?.name?.contains(query, true) == true }
        }.sortedByDescending { it.date }.take(500)
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(query, { query = it; state.accountsQuery = it }, placeholder = { Text("Search description or account") },
            leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
        Text("${list.size} shown (newest first)", Modifier.padding(horizontal = 16.dp),
            color = Muted, fontSize = 12.sp)
        LazyColumn(Modifier.fillMaxSize()) {
            if (list.isEmpty()) item {
                Text(if (query.isNotBlank()) "No transactions match “$query”."
                     else "No transactions yet.",
                    Modifier.padding(24.dp), color = Muted, fontSize = 14.sp)
            }
            list.groupBy { java.time.YearMonth.from(it.date) }.forEach { (month, txns) ->
                item(key = "month-$month") {
                    Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Muted)
                }
                items(txns, key = { it.id }) { t ->
                    val fromName = t.splits.firstOrNull { it.value.signum() < 0 }
                        ?.let { book.accounts[it.accountId]?.name }
                    val toName = t.splits.firstOrNull { it.value.signum() > 0 }
                        ?.let { book.accounts[it.accountId]?.name }
                    val route = if (t.simple && fromName != null && toName != null)
                        "$fromName → $toName"
                    else t.splits.mapNotNull { book.accounts[it.accountId]?.name }
                        .distinct().joinToString(" ↔ ")
                    Row(Modifier.fillMaxWidth().clickable { onEditTxn(t) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(t.description.ifBlank { "(no description)" }, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false))
                                if (!t.simple) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(shape = RoundedCornerShape(50), color = Tonal) {
                                        Text("split", fontSize = 10.sp, color = Muted,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            Text("${t.date} · $route", color = Muted, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        MoneyText(money(t.amount, t.currency), fontWeight = FontWeight.SemiBold)
                    }
                    HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = 16.dp))
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

// ---------------- Editors ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountPicker(book: Book, label: String, selectedId: String?, includePlaceholders: Boolean = false, onPick: (Account) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    val selected = selectedId?.let { book.accounts[it] }
    Box {
        OutlinedTextField(
            value = selected?.let { book.fullName(it) } ?: "",
            onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().clickable { expanded = true })
        // transparent overlay to catch taps (read-only field swallows them)
        Box(Modifier.matchParentSize().clickable { expanded = true })
    }
    if (expanded) {
        AlertDialog(onDismissRequest = { expanded = false },
            title = { Text(label) },
            text = {
                Column {
                    OutlinedTextField(filter, { filter = it }, placeholder = { Text("Filter") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        val opts = book.accounts.values.filter { (includePlaceholders || !it.placeholder) && (!it.isRoot || includePlaceholders) }
                            .filter { filter.isBlank() || book.fullName(it).contains(filter, true) }
                            .sortedBy { book.fullName(it) }
                        items(opts) { a ->
                            Row(Modifier.fillMaxWidth().clickable { onPick(a); expanded = false }
                                .padding(vertical = 10.dp, horizontal = 4.dp)) {
                                Column {
                                    Text(a.name)
                                    Text(book.fullName(a), color = Muted, fontSize = 11.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { expanded = false }) { Text("Cancel") } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleDropdown(label: String, options: List<String>, selected: String, onPick: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { expanded = it }) {
        OutlinedTextField(selected, {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.menuAnchor().fillMaxWidth())
        ExposedDropdownMenu(expanded, { expanded = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { onPick(o); expanded = false })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxnEditor(state: AppState, existing: Txn?, presetAccountId: String?, onDone: () -> Unit) {
    val book = state.book ?: return
    val simple = existing == null || existing.simple
    var dateText by remember { mutableStateOf((existing?.date ?: LocalDate.now()).toString()) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var amountText by remember { mutableStateOf(existing?.amount?.setScale(2)?.toPlainString() ?: "") }
    var currency by remember { mutableStateOf(existing?.currency ?: "PHP") }
    var memo by remember { mutableStateOf(existing?.splits?.firstOrNull()?.memo ?: "") }
    var fromId by remember { mutableStateOf(
        existing?.splits?.firstOrNull { it.value.signum() < 0 }?.accountId ?: presetAccountId) }
    var toId by remember { mutableStateOf(
        existing?.splits?.firstOrNull { it.value.signum() > 0 }?.accountId) }
    var error by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val datePicker = rememberDatePickerState(
        initialSelectedDateMillis = try {
            LocalDate.parse(dateText).toEpochDay() * 86400000L
        } catch (e: Exception) { System.currentTimeMillis() })
    var showDatePicker by remember { mutableStateOf(false) }
    var showMemo by remember { mutableStateOf(memo.isNotBlank()) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var ocrBusy by remember { mutableStateOf(false) }
    var ocrNote by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    fun applyHistory(t: Txn) {
        description = t.description
        currency = t.currency
        fromId = t.splits.firstOrNull { it.value.signum() < 0 }?.accountId ?: fromId
        toId = t.splits.firstOrNull { it.value.signum() > 0 }?.accountId ?: toId
    }
    fun applyReceipt(bitmap: android.graphics.Bitmap) {
        ocrBusy = true; ocrNote = "Reading receipt…"
        scope.launch {
            try {
                val r = ReceiptOcr.read(bitmap)
                if (r.merchant.isNotBlank()) {
                    val history = book.lastTxnForDescription(r.merchant, fromId)
                    if (history != null) {
                        applyHistory(history)
                        ocrNote = "Merchant matched “${history.description}” — filled its last category."
                    } else {
                        description = r.merchant
                        ocrNote = "Merchant read from receipt. Pick the category once — it'll be remembered."
                    }
                }
                r.total?.let { amountText = it.setScale(2).toPlainString() }
                r.date?.let { dateText = it.toString() }
                if (r.total == null) ocrNote += " Couldn't find a total — type the amount."
            } catch (e: Exception) {
                ocrNote = "OCR failed: ${e.message}"
            }
            ocrBusy = false
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()) { bmp -> if (bmp != null) applyReceipt(bmp) }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input)?.let { applyReceipt(it) }
                        ?: run { ocrNote = "Couldn't read that image." }
                }
            } catch (e: Exception) { ocrNote = "Couldn't open image: ${e.message}" }
        }
    }

    fun saveTxn() {
        val date = try { LocalDate.parse(dateText.trim()) } catch (e: Exception) {
            error = "Date must be yyyy-mm-dd"; return
        }
        try {
            if (!simple && existing != null) {
                // description/date only, via a same-amount rewrite is unsafe; edit DOM directly
                book.upsertSimpleTxnDescriptionOnly(existing, date, description)
            } else {
                val amt = amountText.replace(",", "").toBigDecimalOrNull()
                when {
                    amt == null || amt.signum() <= 0 -> { error = "Enter an amount above 0"; return }
                    fromId == null || toId == null -> { error = "Pick both accounts"; return }
                    fromId == toId -> { error = "From and To must differ"; return }
                    else -> book.upsertSimpleTxn(existing, date, description, currency, amt, fromId!!, toId!!, memo)
                }
            }
            state.edited(); onDone()
        } catch (e: Exception) { error = e.message ?: "Failed" }
    }

    // Full-height bottom sheet (was an AlertDialog): amount first,
    // From -> To with swap, sticky Add bar. Same fields and save path.
    ModalBottomSheet(onDismissRequest = onDone, sheetState = sheetState,
        containerColor = Card) {
        Column(Modifier.fillMaxHeight(0.94f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (existing == null) "New transaction" else "Edit transaction",
                    fontWeight = FontWeight.Bold, fontSize = 20.sp,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = onDone) { Icon(Icons.Filled.Close, "Close") }
            }
            LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                item {
                    if (!simple) {
                        Surface(shape = RoundedCornerShape(14.dp), color = WarningContainer,
                            modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp)) {
                                Icon(Icons.Filled.WarningAmber, null, tint = Warning,
                                    modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("This transaction has ${existing!!.splits.size} splits (or trading splits). " +
                                    "Amount/accounts are read-only here — edit those in desktop GnuCash. " +
                                    "Description and date can still be changed.",
                                    color = Warning, fontSize = 13.sp,
                                    modifier = Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        existing.splits.forEach { s ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Text(book.accounts[s.accountId]?.let { book.fullName(it) } ?: s.accountId,
                                    Modifier.weight(1f), fontSize = 13.sp)
                                MoneyText(money(s.value, existing.currency), fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (existing == null && simple) {
                        Row {
                            Button(onClick = { cameraLauncher.launch(null) }, enabled = !ocrBusy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Tonal,
                                    contentColor = LocalLedger.current.ink),
                                modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.PhotoCamera, null, tint = Accent)
                                Spacer(Modifier.width(6.dp)); Text("Photo receipt")
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { galleryLauncher.launch("image/*") }, enabled = !ocrBusy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Tonal,
                                    contentColor = LocalLedger.current.ink),
                                modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Image, null, tint = Accent)
                                Spacer(Modifier.width(6.dp)); Text("From gallery")
                            }
                        }
                        if (ocrBusy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Accent)
                        if (ocrNote.isNotBlank()) Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = LocalLedger.current.primaryContainer,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(ocrNote, fontSize = 12.sp,
                                color = LocalLedger.current.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (simple) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(amountText, { amountText = it }, label = { Text("Amount") },
                                textStyle = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"),
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1.4f), singleLine = true)
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f)) {
                                SimpleDropdown("Currency", listOf("PHP", "BRL", "USD", "EUR"), currency) { currency = it }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        AccountPicker(book, "From account (money out)", fromId) { fromId = it.id }
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ArrowDownward, null, tint = Muted,
                                modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Surface(shape = CircleShape, color = Tonal) {
                                IconButton(onClick = { val t = fromId; fromId = toId; toId = t },
                                    modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Filled.SwapVert, "Swap From and To", tint = Accent)
                                }
                            }
                        }
                        AccountPicker(book, "To account (money in / category)", toId) { toId = it.id }
                        Spacer(Modifier.height(6.dp))
                        Text("Money leaves From and arrives in To. Expense: bank → category. " +
                            "Income: income category → bank. Transfer: source → destination.",
                            color = Muted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(description, { description = it },
                        label = { Text("Description (autofills last category)") },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (simple) {
                        val suggestions = remember(description, fromId) { book.descriptionSuggestions(description, accountId = fromId) }
                            .filter { !it.description.equals(description, true) }
                        suggestions.forEach { t ->
                            val toName = t.splits.firstOrNull { it.value.signum() > 0 }
                                ?.let { book.accounts[it.accountId]?.name } ?: ""
                            val fromName = t.splits.firstOrNull { it.value.signum() < 0 }
                                ?.let { book.accounts[it.accountId]?.name } ?: ""
                            Row(Modifier.fillMaxWidth().clickable { applyHistory(t) }
                                .padding(vertical = 7.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.History, null, tint = Accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(t.description, fontSize = 14.sp)
                                    Text("$fromName → $toName · last ${t.date} · ${money(t.amount, t.currency)}",
                                        color = Muted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(dateText, { dateText = it }, label = { Text("Date (yyyy-mm-dd)") },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f), singleLine = true)
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Filled.CalendarMonth, "Pick date", tint = Accent)
                        }
                    }
                    if (simple) {
                        if (showMemo) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(memo, { memo = it }, label = { Text("Memo (optional)") },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth())
                        } else {
                            TextButton(onClick = { showMemo = true }) { Text("Add memo") }
                        }
                    }
                    if (error.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(shape = RoundedCornerShape(12.dp), color = WarningContainer,
                            modifier = Modifier.fillMaxWidth()) {
                            Text(error, color = Danger, fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
            HorizontalDivider(color = DividerColor)
            Row(Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (existing != null) TextButton(onClick = { confirmDelete = true }) {
                    Text("Delete", color = Danger)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDone) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { saveTxn() }, shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent,
                        contentColor = OnAccent),
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (existing == null) "Add transaction" else "Save changes",
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialog(onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePicker.selectedDateMillis?.let {
                        dateText = LocalDate.ofEpochDay(it / 86400000L).toString()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            }) { DatePicker(datePicker) }
    }
    if (confirmDelete && existing != null) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Delete transaction?") },
            text = { Text("“${existing.description}” ${money(existing.amount, existing.currency)} on ${existing.date}. " +
                "A cloud backup is made before the save.") },
            confirmButton = {
                TextButton(onClick = { book.deleteTxn(existing); state.edited(); confirmDelete = false; onDone() }) {
                    Text("Delete", color = Danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
    }
}

@Composable
fun AccountEditor(state: AppState, existing: Account?, onDelete: (() -> Unit)? = null, onDone: () -> Unit) {
    val book = state.book ?: return
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: "BANK") }
    var currency by remember { mutableStateOf(existing?.commodityId ?: "PHP") }
    var parentId by remember { mutableStateOf(existing?.parentId ?: book.rootId()) }
    var error by remember { mutableStateOf("") }
    val types = listOf("BANK", "CASH", "ASSET", "CREDIT", "LIABILITY", "INCOME", "EXPENSE", "EQUITY", "STOCK", "MUTUAL")
    AlertDialog(onDismissRequest = onDone,
        title = { Text(if (existing == null) "New account" else "Edit account") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                if (existing?.isRoot != true) SimpleDropdown("Type", types, type) { type = it }
                Spacer(Modifier.height(8.dp))
                if (existing == null) SimpleDropdown("Currency", listOf("PHP", "BRL", "USD", "EUR"), currency) { currency = it }
                else Text("Currency: ${existing.commodityId} (change in desktop GnuCash)", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                AccountPicker(book, "Parent account", parentId, includePlaceholders = true) { parentId = it.id }
                if (error.isNotBlank()) Text(error, color = Danger, fontSize = 13.sp)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) { error = "Name is required"; return@Button }
                if (parentId == existing?.id) { error = "Parent can't be itself"; return@Button }
                try {
                    book.upsertAccount(existing, name.trim(), type, parentId, currency)
                    state.edited(); onDone()
                } catch (e: Exception) { error = e.message ?: "Failed" }
            }) { Text(if (existing == null) "Create" else "Save") }
        },
        dismissButton = {
            Row {
                if (existing != null && onDelete != null) TextButton(onClick = onDelete) {
                    Text("Delete", color = Danger)
                }
                TextButton(onClick = onDone) { Text("Cancel") }
            }
        })
}

// ---------------- Reports ----------------
@Composable
fun ReportsScreen(state: AppState) {
    val book = state.book ?: return
    val ctx = LocalContext.current
    @Suppress("UNUSED_EXPRESSION") state.version
    var cfg by remember { mutableStateOf(ReportConfig()) }
    var savedNames by remember { mutableStateOf(
        state.prefs.get("reportNames").split("|").filter { it.isNotBlank() }) }
    var showAccountPick by remember { mutableStateOf(false) }
    val result = remember(cfg, state.version) {
        try { Reports.run(book, cfg) } catch (e: Exception) { null }
    }

    fun saveConfig() {
        val name = cfg.name.ifBlank { cfg.kind.label }
        state.prefs.put("report:$name",
            listOf(cfg.kind.name, cfg.currency, cfg.months, cfg.topN, cfg.cumulative,
                cfg.accountIds.joinToString(",")).joinToString(";"))
        val names = (savedNames + name).distinct()
        savedNames = names
        state.prefs.put("reportNames", names.joinToString("|"))
        state.status = "Report “$name” saved."
    }
    fun loadConfig(name: String) {
        val parts = state.prefs.get("report:$name").split(";")
        if (parts.size >= 6) cfg = ReportConfig(
            name = name,
            kind = try { ReportKind.valueOf(parts[0]) } catch (e: Exception) { ReportKind.INCOME_VS_EXPENSE },
            currency = parts[1], months = parts[2].toIntOrNull() ?: 12,
            topN = parts[3].toIntOrNull() ?: 8, cumulative = parts[4].toBoolean(),
            accountIds = parts[5].split(",").filter { it.isNotBlank() })
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            SectionCard("Month-by-month report") {
                SimpleDropdown("Report", ReportKind.entries.map { it.label }, cfg.kind.label) { label ->
                    cfg = cfg.copy(kind = ReportKind.entries.first { it.label == label })
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Box(Modifier.weight(1f)) {
                        SimpleDropdown("Currency", listOf("PHP", "BRL", "USD", "EUR"), cfg.currency) {
                            cfg = cfg.copy(currency = it)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        SimpleDropdown("Period", listOf("Last 3 months", "Last 6 months", "Last 12 months",
                            "Last 24 months", "Last 36 months"),
                            "Last ${cfg.months} months") {
                            cfg = cfg.copy(months = it.filter { c -> c.isDigit() }.toInt())
                        }
                    }
                }
                if (cfg.kind == ReportKind.EXPENSE_CATEGORIES || cfg.kind == ReportKind.INCOME_CATEGORIES) {
                    Spacer(Modifier.height(8.dp))
                    SimpleDropdown("Categories shown", listOf("Top 5", "Top 8", "Top 12", "Top 20"),
                        "Top ${cfg.topN}") { cfg = cfg.copy(topN = it.filter { c -> c.isDigit() }.toInt()) }
                }
                if (cfg.kind == ReportKind.CUSTOM_ACCOUNTS || cfg.kind == ReportKind.BALANCE_TREND) {
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { showAccountPick = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Tonal,
                            contentColor = LocalLedger.current.ink)) {
                        Icon(Icons.Filled.Checklist, null, tint = Accent); Spacer(Modifier.width(8.dp))
                        Text(if (cfg.accountIds.isEmpty()) "Choose accounts"
                            else "${cfg.accountIds.size} account(s) chosen")
                    }
                    if (cfg.kind == ReportKind.CUSTOM_ACCOUNTS) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Cumulative (running total)", Modifier.weight(1f), fontSize = 13.sp)
                            Switch(cfg.cumulative, { cfg = cfg.copy(cumulative = it) })
                        }
                    }
                    cfg.accountIds.forEach { id ->
                        book.accounts[id]?.let {
                            Text("• ${book.fullName(it)}", fontSize = 12.sp, color = Muted)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(cfg.name, { cfg = cfg.copy(name = it) },
                        label = { Text("Report name") }, singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { saveConfig() }, shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent,
                            contentColor = OnAccent)) { Text("Save") }
                }
                if (savedNames.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        savedNames.forEach { n ->
                            FilterChip(selected = cfg.name == n,
                                onClick = { loadConfig(n) }, label = { Text(n) },
                                modifier = Modifier.padding(end = 6.dp))
                        }
                    }
                }
            }
        }
        if (result == null || result.seriesNames.isEmpty()) {
            item { Text("No data for this setup. Pick accounts / check the currency.",
                Modifier.padding(16.dp), color = Muted) }
        } else {
            item {
                SectionCard("${cfg.kind.label} · ${cfg.currency}") {
                    ReportChart(result)
                    Spacer(Modifier.height(8.dp))
                    result.seriesNames.forEachIndexed { i, name ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).background(
                                ChartColors[i % ChartColors.size], RoundedCornerShape(3.dp)))
                            Spacer(Modifier.width(8.dp))
                            Text(name, Modifier.weight(1f), fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            MoneyText(money(result.total(i), cfg.currency),
                                fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        val csv = result.toCsv(cfg.currency)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "${cfg.name} (${cfg.currency})")
                            putExtra(Intent.EXTRA_TEXT, csv)
                        }
                        ctx.startActivity(Intent.createChooser(send, "Share report CSV"))
                    }, shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Tonal,
                            contentColor = LocalLedger.current.ink)) {
                        Icon(Icons.Filled.Share, null, tint = Accent); Spacer(Modifier.width(8.dp))
                        Text("Share / export CSV")
                    }
                }
            }
            item {
                SectionCard("Monthly table") {
                    Column(Modifier.horizontalScroll(rememberScrollState())) {
                        Row {
                            Text("Month", Modifier.width(84.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            result.seriesNames.forEach {
                                Text(it, Modifier.width(118.dp), fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        HorizontalDivider(color = DividerColor)
                        result.months.forEachIndexed { mi, m ->
                            Row(Modifier.padding(vertical = 4.dp)) {
                                Text(m.toString(), Modifier.width(84.dp), fontSize = 12.sp, color = Muted)
                                result.values.forEach { series ->
                                    val v = series[mi]
                                    MoneyText(money(v, cfg.currency), Modifier.width(118.dp),
                                        fontSize = 12.sp,
                                        color = if (v.signum() < 0) Danger else Color.Unspecified)
                                }
                            }
                        }
                        HorizontalDivider(color = DividerColor)
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Text("Total", Modifier.width(84.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            result.seriesNames.indices.forEach { si ->
                                MoneyText(money(result.total(si), cfg.currency),
                                    Modifier.width(118.dp),
                                    fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAccountPick) {
        var filter by remember { mutableStateOf("") }
        var picked by remember { mutableStateOf(cfg.accountIds.toSet()) }
        AlertDialog(onDismissRequest = { showAccountPick = false },
            title = { Text("Choose accounts") },
            text = {
                Column {
                    OutlinedTextField(filter, { filter = it }, placeholder = { Text("Filter") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyColumn(Modifier.heightIn(max = 440.dp)) {
                        val opts = book.accounts.values.filter { !it.isRoot }
                            .filter { filter.isBlank() || book.fullName(it).contains(filter, true) }
                            .sortedBy { book.fullName(it) }
                        items(opts) { a ->
                            Row(Modifier.fillMaxWidth()
                                .clickable { picked = if (a.id in picked) picked - a.id else picked + a.id }
                                .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(a.id in picked, { picked = if (it) picked + a.id else picked - a.id })
                                Column {
                                    Text(a.name, fontSize = 14.sp)
                                    Text(book.fullName(a), color = Muted, fontSize = 11.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { cfg = cfg.copy(accountIds = picked.toList()); showAccountPick = false }) {
                    Text("Use ${picked.size} account(s)")
                }
            },
            dismissButton = { TextButton(onClick = { showAccountPick = false }) { Text("Cancel") } })
    }
}

@Composable
fun ReportChart(result: ReportResult) {
    val axisColor = DividerColor
    val all = result.values.flatten()
    val maxV = all.maxOfOrNull { it.abs() }?.toFloat()?.takeIf { it > 0 } ?: 1f
    val hasNegative = all.any { it.signum() < 0 }
    Column {
        Canvas(Modifier.fillMaxWidth().height(190.dp)) {
            val w = size.width; val h = size.height
            val zeroY = if (hasNegative) h * 0.62f else h - 18f
            val scale = (if (hasNegative) h * 0.55f else h - 30f) / maxV
            drawLine(axisColor, Offset(0f, zeroY), Offset(w, zeroY), strokeWidth = 1.5f)
            val groups = result.months.size.coerceAtLeast(1)
            val series = result.seriesNames.size.coerceAtLeast(1)
            val groupW = w / groups
            val barW = (groupW * 0.78f / series).coerceAtLeast(2f)
            result.values.forEachIndexed { si, vals ->
                vals.forEachIndexed { mi, v ->
                    val bh = v.abs().toFloat() * scale
                    if (bh < 1f) return@forEachIndexed
                    val x = mi * groupW + groupW * 0.11f + si * barW
                    val y = if (v.signum() >= 0) zeroY - bh else zeroY
                    drawRect(ChartColors[si % ChartColors.size],
                        topLeft = Offset(x, y), size = Size(barW * 0.86f, bh))
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            val step = when {
                result.months.size <= 6 -> 1
                result.months.size <= 12 -> 2
                result.months.size <= 24 -> 3
                else -> 6
            }
            result.months.forEachIndexed { i, m ->
                Text(if (i % step == 0) "%02d/%02d".format(m.monthValue, m.year % 100) else "",
                    Modifier.weight(1f), fontSize = 9.sp, color = Muted)
            }
        }
    }
}
