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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.border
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
    val danger: Color, val dangerContainer: Color, val divider: Color,
    val chip: Color, val expense: Color,
    val blueBg: Color, val blueFg: Color, val coralBg: Color, val coralFg: Color,
    val goldBg: Color, val goldFg: Color
)
val LightLedger = LedgerPalette(
    background = Color(0xFFF7F5EF), surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEFEBE0), ink = Color(0xFF17211D),
    muted = Color(0xFF52635A), primary = Color(0xFF087F5B),
    onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFCFF3E2),
    onPrimaryContainer = Color(0xFF06402D), secondary = Color(0xFF3567C9),
    warning = Color(0xFF7A4D00), warningContainer = Color(0xFFFFF0C2),
    danger = Color(0xFFB3261E), dangerContainer = Color(0xFFFDECEA),
    divider = Color(0xFFE3DED2), chip = Color(0xFFE9F5EE), expense = Color(0xFFE56B55),
    blueBg = Color(0xFFDFEAFF), blueFg = Color(0xFF234F9C),
    coralBg = Color(0xFFFFE3DC), coralFg = Color(0xFF8C3826),
    goldBg = Color(0xFFFFF0C2), goldFg = Color(0xFF7A4D00)
)
val DarkLedger = LedgerPalette(
    background = Color(0xFF0E1513), surface = Color(0xFF17211E),
    surfaceVariant = Color(0xFF1E2B27), ink = Color(0xFFEAF3EF),
    muted = Color(0xFFA8BBB3), primary = Color(0xFF2DD4A7),
    onPrimary = Color(0xFF052E22), primaryContainer = Color(0xFF0C3B2E),
    onPrimaryContainer = Color(0xFFB9F4DF), secondary = Color(0xFF8FB2F5),
    warning = Color(0xFFF5C15C), warningContainer = Color(0xFF3A2D10),
    danger = Color(0xFFFF8A80), dangerContainer = Color(0xFF3C1D1A),
    divider = Color(0xFF2A3833), chip = Color(0xFF193129), expense = Color(0xFFE56B55),
    blueBg = Color(0xFF1D315C), blueFg = Color(0xFFBCD2FF),
    coralBg = Color(0xFF47251E), coralFg = Color(0xFFFFC4B3),
    goldBg = Color(0xFF3A2D10), goldFg = Color(0xFFF5C15C)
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

val LocalHideBalances = compositionLocalOf { false }

/** Mask digits, keep sign/currency so layout and meaning stay. */
fun maskedMoney(text: String): String =
    text.map { if (it.isDigit()) '•' else it }.joinToString("")

/** Money figures with tabular numerals so columns never jitter.
 *  When hide-balances is on, every MoneyText masks itself, so no
 *  screen can leak an amount by forgetting to check. */
@Composable
fun MoneyText(text: String, modifier: Modifier = Modifier,
              color: Color = Color.Unspecified, fontWeight: FontWeight? = null,
              fontSize: TextUnit = TextUnit.Unspecified,
              textAlign: TextAlign? = null) {
    Text(if (LocalHideBalances.current) maskedMoney(text) else text,
        modifier = modifier, color = color, fontWeight = fontWeight,
        fontSize = fontSize, maxLines = 1, softWrap = false, textAlign = textAlign,
        style = TextStyle(fontFeatureSettings = "tnum"))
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

/** App-local favourite transaction. Stored in prefs only; never
 *  written to the book XML. */
data class TxnTemplate(val name: String, val description: String,
                       val amount: String, val currency: String,
                       val fromId: String, val toId: String, val memo: String)

fun templateFromTxn(t: Txn): TxnTemplate? {
    if (!t.simple) return null
    val from = t.splits.firstOrNull { it.value.signum() < 0 } ?: return null
    val to = t.splits.firstOrNull { it.value.signum() > 0 } ?: return null
    return TxnTemplate(t.description.ifBlank { "Template" }, t.description,
        t.amount.setScale(2).toPlainString(), t.currency,
        from.accountId, to.accountId, from.memo)
}

class AppState(val prefs: Prefs) {
    var hideBalances by mutableStateOf(prefs.getBool("hideBalances", false))
    fun updateHideBalances(hide: Boolean) {
        hideBalances = hide; prefs.putBool("hideBalances", hide); touch()
    }
    var templates by mutableStateOf(loadTemplates())
    private fun loadTemplates(): List<TxnTemplate> = try {
        val arr = org.json.JSONArray(prefs.get("txnTemplates"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TxnTemplate(o.optString("name"), o.optString("description"),
                o.optString("amount"), o.optString("currency", "PHP"),
                o.optString("fromId"), o.optString("toId"), o.optString("memo"))
        }
    } catch (e: Exception) { emptyList() }
    private fun saveTemplates() {
        val arr = org.json.JSONArray()
        templates.forEach { t -> arr.put(org.json.JSONObject()
            .put("name", t.name).put("description", t.description)
            .put("amount", t.amount).put("currency", t.currency)
            .put("fromId", t.fromId).put("toId", t.toId).put("memo", t.memo)) }
        prefs.put("txnTemplates", arr.toString())
    }
    fun addTemplate(t: TxnTemplate) {
        templates = (listOf(t) + templates.filterNot {
            it.description.equals(t.description, true) && it.fromId == t.fromId && it.toId == t.toId
        }).take(20)
        saveTemplates(); touch()
    }
    fun deleteTemplate(t: TxnTemplate) {
        templates = templates - t; saveTemplates(); touch()
    }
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

    /** Restore a backup over the current book. Safety order:
     *  download + parse-validate the backup first, back up the current
     *  remote version, only then upload the backup and reopen. */
    fun restoreBackup(backup: CloudFile) {
        val s = store ?: return; val f = file ?: return
        if (busy) { status = "Wait — a save/open is still in progress."; return }
        autosaveJob?.cancel(); pendingSave = false
        busy = true; status = "Restoring ${backup.name}…"
        scope.launch {
            try {
                val (backupBytes, _) = s.download(backup)
                withContext(Dispatchers.Default) { Book.parse(backupBytes) } // validate
                val (remoteBytes, _) = s.download(f)
                val keep = prefs.getInt("backupKeep", 50)
                lastBackup = s.backup(f, remoteBytes, keep)
                s.upload(f, backupBytes)
                busy = false
                status = "Restored ${backup.name}; previous version backed up as $lastBackup"
                openBook(s, f, refreshing = true)
            } catch (e: CancellationException) { throw e }
            catch (e: Throwable) {
                saveFailed = true
                status = "Restore failed: ${e.message ?: e.javaClass.simpleName}. " +
                    "Your current book was not overwritten unless the upload had already started."
                busy = false; touch()
            }
        }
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
            // Every Material role is pinned to the palette: leaving roles
            // unspecified leaks stock Material lavender/grey into chips,
            // switches, dialogs, menus and text fields.
            val scheme = if (dark) darkColorScheme(
                primary = palette.primary, onPrimary = palette.onPrimary,
                primaryContainer = palette.primaryContainer,
                onPrimaryContainer = palette.onPrimaryContainer,
                secondary = palette.secondary, onSecondary = palette.background,
                secondaryContainer = palette.chip, onSecondaryContainer = palette.ink,
                tertiary = palette.secondary, onTertiary = palette.background,
                tertiaryContainer = palette.blueBg, onTertiaryContainer = palette.blueFg,
                background = palette.background, onBackground = palette.ink,
                surface = palette.surface, onSurface = palette.ink,
                surfaceVariant = palette.surfaceVariant,
                onSurfaceVariant = palette.muted, surfaceTint = Color.Transparent,
                surfaceBright = palette.surfaceVariant, surfaceDim = palette.background,
                surfaceContainerLowest = palette.background,
                surfaceContainerLow = palette.surface,
                surfaceContainer = palette.surface,
                surfaceContainerHigh = palette.surface,
                surfaceContainerHighest = palette.surfaceVariant,
                inverseSurface = palette.ink, inverseOnSurface = palette.background,
                inversePrimary = palette.primary,
                error = palette.danger, onError = palette.background,
                errorContainer = palette.dangerContainer,
                onErrorContainer = palette.danger,
                outline = palette.divider, outlineVariant = palette.divider,
                scrim = Color(0xFF07100C)
            ) else lightColorScheme(
                primary = palette.primary, onPrimary = palette.onPrimary,
                primaryContainer = palette.primaryContainer,
                onPrimaryContainer = palette.onPrimaryContainer,
                secondary = palette.secondary, onSecondary = Color.White,
                secondaryContainer = palette.chip, onSecondaryContainer = palette.ink,
                tertiary = palette.secondary, onTertiary = Color.White,
                tertiaryContainer = palette.blueBg, onTertiaryContainer = palette.blueFg,
                background = palette.background, onBackground = palette.ink,
                surface = palette.surface, onSurface = palette.ink,
                surfaceVariant = palette.surfaceVariant,
                onSurfaceVariant = palette.muted, surfaceTint = Color.Transparent,
                surfaceBright = palette.surface, surfaceDim = palette.surfaceVariant,
                surfaceContainerLowest = palette.surface,
                surfaceContainerLow = palette.surface,
                surfaceContainer = palette.surface,
                surfaceContainerHigh = palette.surface,
                surfaceContainerHighest = palette.surfaceVariant,
                inverseSurface = palette.ink, inverseOnSurface = palette.background,
                inversePrimary = palette.primary,
                error = palette.danger, onError = Color.White,
                errorContainer = palette.dangerContainer,
                onErrorContainer = palette.danger,
                outline = palette.divider, outlineVariant = palette.divider,
                scrim = Color(0xFF07100C)
            )
            CompositionLocalProvider(LocalLedger provides palette,
                LocalHideBalances provides state.hideBalances) {
                MaterialTheme(
                    colorScheme = scheme,
                    typography = Typography(
                        headlineLarge = TextStyle(fontSize = 36.sp, lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp),
                        headlineMedium = TextStyle(fontSize = 27.sp, lineHeight = 32.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
                        titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 27.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
                        titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold),
                        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
                        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                        bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp),
                        labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp,
                            fontWeight = FontWeight.Bold),
                        labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 17.sp,
                            fontWeight = FontWeight.Bold),
                        labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    ),
                    shapes = Shapes(
                        extraSmall = RoundedCornerShape(8.dp),
                        small = RoundedCornerShape(12.dp),
                        medium = RoundedCornerShape(16.dp),
                        large = RoundedCornerShape(20.dp),
                        extraLarge = RoundedCornerShape(28.dp)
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

// ---- Ledger Mint mockup components ----
// Mockup spec: content inset 18dp, cards white surface / 1dp hairline /
// 24dp radius / 18dp padding / soft shadow, list rows inside cards.
@Composable
fun LedgerCard(modifier: Modifier = Modifier, container: Color = Card,
               content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(1.dp, DividerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(text.uppercase(), Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 9.dp),
        fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.0.sp, color = Muted)
}

@Composable
fun ListCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Card),
        border = BorderStroke(1.dp, DividerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Column(content = content)
    }
}

enum class AvatarKind { MINT, BLUE, CORAL, GOLD }
@Composable
fun AvatarChip(icon: androidx.compose.ui.graphics.vector.ImageVector,
               kind: AvatarKind = AvatarKind.MINT, size: Int = 42) {
    val p = LocalLedger.current
    val (bg, fg) = when (kind) {
        AvatarKind.MINT -> p.chip to p.primary
        AvatarKind.BLUE -> p.blueBg to p.blueFg
        AvatarKind.CORAL -> p.coralBg to p.coralFg
        AvatarKind.GOLD -> p.goldBg to p.goldFg
    }
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = fg, modifier = Modifier.size((size * 0.48f).dp))
    }
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null,
                 trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Surface(shape = CircleShape, color = Card, shadowElevation = 2.dp,
                border = BorderStroke(1.dp, DividerColor)) {
                IconButton(onClick = onBack, Modifier.size(44.dp)) {
                    Icon(Icons.Filled.ArrowBack, "Back")
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 21.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = Muted, fontSize = 12.5.sp,
                modifier = Modifier.padding(top = 3.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
fun SearchPill(query: String, placeholder: String, modifier: Modifier = Modifier,
               onChange: (String) -> Unit) {
    TextField(query, onChange, placeholder = { Text(placeholder, color = Muted) },
        leadingIcon = { Icon(Icons.Filled.Search, null, tint = Muted) },
        singleLine = true, shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Tonal, unfocusedContainerColor = Tonal,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = LocalLedger.current.ink,
            unfocusedTextColor = LocalLedger.current.ink),
        modifier = modifier.fillMaxWidth().height(64.dp).padding(horizontal = 18.dp, vertical = 6.dp))
}

@Composable
fun MockChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    // Box, not Surface(onClick)/FilterChip: those enforce a 48dp minimum
    // interactive height, which made the v1.1.0 chips far taller than
    // the mockup's ~34dp.
    Box(Modifier.clip(CircleShape)
            .background(if (selected) LocalLedger.current.primaryContainer else Card)
            .then(if (selected) Modifier
                  else Modifier.border(1.dp, DividerColor, CircleShape))
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 9.dp)) {
        Text((if (selected) "✓ " else "") + label,
            fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            color = if (selected) LocalLedger.current.onPrimaryContainer else Muted)
    }
}

@Composable
fun PrimaryPill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = 52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun SecondaryPill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = 52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = LocalLedger.current.primaryContainer,
            contentColor = LocalLedger.current.onPrimaryContainer),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun StatusChip(text: String, setup: Boolean = false) {
    Surface(shape = CircleShape,
        color = if (setup) Tonal else LocalLedger.current.primaryContainer) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
            color = if (setup) Muted else LocalLedger.current.onPrimaryContainer)
    }
}

@Composable
fun MonthHeader(label: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp,
            modifier = Modifier.weight(1f))
        if (trailing != null) MoneyText(trailing, fontSize = 13.sp, color = Muted)
    }
}

@Composable
fun App(state: AppState) {
    var tab by remember { mutableStateOf(0) }
    var selectedAccount by remember { mutableStateOf<String?>(null) }
    var editTxn by remember { mutableStateOf<Txn?>(null) }
    var duplicateTxn by remember { mutableStateOf<Txn?>(null) }
    var newTxnFor by remember { mutableStateOf<String?>(null) } // account id or "" for generic
    var showNewTxn by remember { mutableStateOf(false) }
    var confirmReload by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val book = state.book
    BackHandler(enabled = editTxn != null || duplicateTxn != null || showNewTxn || showAbout || showSettings ||
        selectedAccount != null || tab != 0) {
        when {
            editTxn != null -> editTxn = null
            duplicateTxn != null -> duplicateTxn = null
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
    LaunchedEffect(state.book) { editTxn = null; duplicateTxn = null; showNewTxn = false }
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
            // Mockup header: book name 21sp, sync pill in primary-container,
            // circular white Save / Refresh / gear. Pushed screens
            // (detail/Settings/About) draw their own header instead.
            if (!showSettings && !showAbout && selectedAccount == null) {
                Row(Modifier.fillMaxWidth().background(Bg)
                        .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(state.file?.name?.removeSuffix(".gnucash") ?: "GnuCash Companion",
                            fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 24.sp,
                            letterSpacing = (-0.4).sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val needsAttention = book?.dirty == true
                        Surface(shape = CircleShape,
                            color = if (needsAttention) WarningContainer
                                    else LocalLedger.current.primaryContainer,
                            modifier = Modifier.padding(top = 8.dp)) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(when {
                                    state.busy -> Icons.Filled.Sync
                                    needsAttention -> Icons.Filled.WarningAmber
                                    book == null -> Icons.Filled.Cloud
                                    else -> Icons.Filled.Check
                                }, null, Modifier.size(14.dp),
                                    tint = if (needsAttention) Warning
                                           else LocalLedger.current.onPrimaryContainer)
                                Spacer(Modifier.width(5.dp))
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
                                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    color = if (needsAttention) Warning
                                            else LocalLedger.current.onPrimaryContainer,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    // Single status pill: the sync pill under the title
                    // ("Saved in … · backup …" / "Unsaved …"). The top-right
                    // pill is only the manual Save action, shown while dirty;
                    // a clean book no longer shows a duplicate "Saved" pill.
                    if (book != null && book.dirty) {
                        Surface(shape = CircleShape, color = Card, shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, DividerColor)) {
                            TextButton(onClick = { state.save("manual") },
                                enabled = !state.busy, shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                                Icon(Icons.Filled.Check, "Save now (backs up first)",
                                    tint = Warning,
                                    modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Warning)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Surface(shape = CircleShape, color = Card, shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, DividerColor)) {
                        IconButton(onClick = { state.updateHideBalances(!state.hideBalances) },
                            Modifier.size(44.dp)) {
                            Icon(if (state.hideBalances) Icons.Filled.VisibilityOff
                                 else Icons.Filled.Visibility,
                                if (state.hideBalances) "Show balances" else "Hide balances")
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = CircleShape, color = Card, shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, DividerColor)) {
                        IconButton(onClick = { showSettings = true }, Modifier.size(44.dp)) {
                            Icon(Icons.Filled.Settings, "Settings")
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (book != null) Column {
                HorizontalDivider(color = DividerColor)
                NavigationBar(containerColor = Card, tonalElevation = 0.dp,
                    modifier = Modifier.height(82.dp)) {
                listOf("Accounts" to Icons.Filled.AccountBalanceWallet,
                    "Transactions" to Icons.Filled.List,
                    "Reports" to Icons.Filled.BarChart,
                    "Book" to Icons.Filled.MenuBook).forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(selected = tab == i && !showSettings && !showAbout,
                        onClick = { tab = i; selectedAccount = null; showSettings = false; showAbout = false },
                        icon = { Icon(icon, label) },
                        // "Transactions" wrapped and cropped at the default
                        // label size; 11sp single-line fits a quarter-width item.
                        label = { Text(label, fontSize = 11.sp, maxLines = 1,
                            softWrap = false, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = LocalLedger.current.onPrimaryContainer,
                            selectedTextColor = LocalLedger.current.ink,
                            indicatorColor = LocalLedger.current.primaryContainer,
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted))
                }
                }
            }
        },
        floatingActionButton = {
            if (book != null && tab <= 1 && !showSettings && !showAbout) {
                ExtendedFloatingActionButton(
                    onClick = { showNewTxn = true; newTxnFor = selectedAccount ?: "" },
                    containerColor = Accent, contentColor = OnAccent,
                    shape = CircleShape, modifier = Modifier.height(52.dp),
                    elevation = FloatingActionButtonDefaults.elevation(8.dp, 10.dp),
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Transaction", fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold) })
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
            // Routine status ("Opened … · N accounts") lives in the sync
            // pill; a permanent banner under the header is not in the
            // mockup and was a major visual divergence. Banner only for
            // attention states and on the connect screen.
            if (state.status.isNotBlank() &&
                (state.saveFailed || state.conflict || book == null)) {
                Surface(shape = RoundedCornerShape(20.dp),
                    color = if (state.saveFailed || state.conflict) WarningContainer else Tonal,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
                    Text(state.status, Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                        fontSize = 13.5.sp, lineHeight = 19.sp,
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
                    onDuplicateTxn = { duplicateTxn = it },
                    onAddTxn = { showNewTxn = true; newTxnFor = selectedAccount })
                tab == 0 -> AccountsScreen(state) { selectedAccount = it }
                tab == 1 -> TransactionsScreen(state, onEditTxn = { editTxn = it },
                    onDuplicateTxn = { duplicateTxn = it })
                tab == 2 -> ReportsScreen(state)
                else -> ConnectScreen(state)
            }
        }
    }

    if (showNewTxn && book != null) {
        TxnEditor(state, null, newTxnFor?.takeIf { it.isNotBlank() }) { showNewTxn = false }
    }
    editTxn?.let { t -> if (book != null) TxnEditor(state, t, null) { editTxn = null } }
    duplicateTxn?.let { t -> if (book != null)
        TxnEditor(state, null, null, duplicateOf = t) { duplicateTxn = null } }
    if (state.conflict) {
        Dialog(onDismissRequest = { state.conflict = false }) {
            Surface(shape = RoundedCornerShape(28.dp), color = Card,
                border = BorderStroke(1.dp, DividerColor)) {
                Column(Modifier.padding(24.dp)) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(WarningContainer),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.WarningAmber, null, tint = Warning,
                            modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("This book changed elsewhere", fontSize = 24.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
                    Spacer(Modifier.height(8.dp))
                    Text("The cloud copy is newer than the one open here. Reload it to avoid " +
                        "overwriting those changes, or force-save only if you are sure this " +
                        "phone has the copy you want to keep.",
                        color = Muted, fontSize = 14.sp, lineHeight = 21.sp)
                    state.file?.name?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(20.dp))
                    PrimaryPill("Reload cloud copy", Modifier.fillMaxWidth()) {
                        state.conflict = false
                        val st = state.store; val f = state.file
                        if (st != null && f != null) state.openBook(st, f, refreshing = true)
                    }
                    Spacer(Modifier.height(9.dp))
                    SecondaryPill("Keep editing for now", Modifier.fillMaxWidth()) {
                        state.conflict = false
                    }
                    TextButton(onClick = { state.conflict = false; state.save("force", force = true) },
                        Modifier.fillMaxWidth()) {
                        Text("Force-save this copy", color = Danger,
                            fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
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
    LedgerCard {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(10.dp))
        content()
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
            ScreenHeader("Settings",
                state.file?.name?.removeSuffix(".gnucash") ?: "No book open", onBack)
        }
        item { SectionLabel("Book & cloud") }
        item {
            ListCard {
                Row(Modifier.fillMaxWidth().clickable { onOpenBook() }
                        .padding(horizontal = 15.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    AvatarChip(Icons.Filled.MenuBook)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Current book", fontWeight = FontWeight.Bold)
                        Text(listOf(state.file?.name ?: "No book open",
                                state.store?.label ?: "")
                                .filter { it.isNotBlank() }.joinToString(" · "),
                            color = Muted, fontSize = 12.5.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                }
                HorizontalDivider(color = DividerColor,
                    modifier = Modifier.padding(start = 69.dp))
                Row(Modifier.fillMaxWidth().clickable { onOpenBook() }
                        .padding(horizontal = 15.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    AvatarChip(Icons.Filled.Cloud, AvatarKind.BLUE)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Cloud connections", fontWeight = FontWeight.Bold)
                        Text("Providers and credentials (in the Book tab)",
                            color = Muted, fontSize = 12.5.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                }
            }
        }
        item { SectionLabel("Backups & autosave") }
        item { BackupSettings(state) }
        item { SectionLabel("Appearance") }
        item {
            LedgerCard {
                Text("Theme", fontWeight = FontWeight.Bold)
                Text("Follow your phone by default", color = Muted, fontSize = 12.5.sp,
                    modifier = Modifier.padding(top = 2.dp))
                Spacer(Modifier.height(10.dp))
                // Mockup segmented control: variant pill track, white selected.
                val modes = listOf("system" to "System", "light" to "Light", "dark" to "Dark")
                Surface(shape = CircleShape, color = Tonal,
                    modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(4.dp)) {
                        modes.forEach { (mode, label) ->
                            val selected = state.themeMode == mode
                            Surface(shape = CircleShape, onClick = { state.updateThemeMode(mode) },
                                color = if (selected) Card else Color.Transparent,
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                modifier = Modifier.weight(1f)) {
                                Text(label, Modifier.padding(vertical = 9.dp),
                                    textAlign = TextAlign.Center, fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) LocalLedger.current.ink else Muted)
                            }
                        }
                    }
                }
            }
        }
        item { SectionLabel("Accounts display") }
        item {
            ListCard {
                Row(Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hide zero balances", fontWeight = FontWeight.Bold)
                        Text("Default for the account list", color = Muted, fontSize = 12.5.sp)
                    }
                    Switch(hideZero, { hideZero = it
                        state.prefs.put("hideZero", if (it) "1" else "0"); state.touch() })
                }
                HorizontalDivider(color = DividerColor,
                    modifier = Modifier.padding(start = 15.dp))
                Row(Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Show hidden accounts", fontWeight = FontWeight.Bold)
                        Text("Default for the account list", color = Muted, fontSize = 12.5.sp)
                    }
                    Switch(state.accountsShowHidden, {
                        state.accountsShowHidden = it
                        state.prefs.putBool("showHidden", it); state.touch()
                    })
                }
            }
        }
        item { SectionLabel("Privacy") }
        item {
            ListCard {
                Row(Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hide balances", fontWeight = FontWeight.Bold)
                        Text("Mask every amount in the app (eye in header too)",
                            color = Muted, fontSize = 12.5.sp)
                    }
                    Switch(state.hideBalances, { state.updateHideBalances(it) })
                }
            }
        }
        item { SectionLabel("Templates") }
        item {
            ListCard {
                if (state.templates.isEmpty()) {
                    Text("No templates yet. Long-press a transaction, or use " +
                        "“Save as template” in the entry sheet. Templates stay " +
                        "in this app, never in the book.",
                        Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                        color = Muted, fontSize = 12.5.sp, lineHeight = 18.sp)
                }
                state.templates.forEachIndexed { i, t ->
                    if (i > 0) HorizontalDivider(color = DividerColor,
                        modifier = Modifier.padding(start = 15.dp))
                    Row(Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name, fontWeight = FontWeight.Bold, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            Text("${state.book?.accounts?.get(t.fromId)?.name ?: "?"} → " +
                                (state.book?.accounts?.get(t.toId)?.name ?: "?"),
                                color = Muted, fontSize = 12.5.sp, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { state.deleteTemplate(t) }) {
                            Icon(Icons.Filled.Delete, "Delete template", tint = Danger)
                        }
                    }
                }
            }
        }
        item { SectionLabel("About") }
        item {
            ListCard {
                Row(Modifier.fillMaxWidth().clickable { onAbout() }
                        .padding(horizontal = 15.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    AvatarChip(Icons.Filled.Info)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("About GnuCash Companion", fontWeight = FontWeight.Bold)
                        Text("Version ${appVersionName()} · privacy, safety and links",
                            color = Muted, fontSize = 12.5.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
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
        item { ScreenHeader("About", null, onBack) }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(92.dp).clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF0B1512)),
                    contentAlignment = Alignment.Center) {
                    Text("$", fontSize = 52.sp, fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF2DD4A7))
                }
                Spacer(Modifier.height(16.dp))
                Text("GnuCash Companion", fontSize = 27.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp, textAlign = TextAlign.Center)
                Text("Version ${appVersionName()}\nYour GnuCash book, in your pocket.",
                    color = Muted, fontSize = 12.5.sp, lineHeight = 18.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 5.dp))
            }
        }
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = WarningContainer,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text("Unofficial companion", fontWeight = FontWeight.ExtraBold,
                        color = Warning, fontSize = 13.5.sp)
                    Text("Not affiliated with the GnuCash project. It views and edits " +
                        "the same .gnucash book you keep in the cloud.",
                        color = Warning, fontSize = 13.5.sp, lineHeight = 19.sp)
                }
            }
        }
        item {
            val rows = listOf(
                Triple(Icons.Filled.Check, AvatarKind.MINT,
                    "Backup before every save" to "So a bad save can be rolled back"),
                Triple(Icons.Filled.PhotoCamera, AvatarKind.BLUE,
                    "Receipt OCR stays on-device" to "Receipt photos are not uploaded for OCR"),
                Triple(Icons.Filled.Lock, AvatarKind.GOLD,
                    "Tokens stay private" to "Connector credentials use private app storage"),
                Triple(Icons.Filled.Home, AvatarKind.CORAL,
                    "Close desktop GnuCash" to "Avoid editing the same book in two places")
            )
            ListCard {
                rows.forEachIndexed { i, (icon, kind, texts) ->
                    if (i > 0) HorizontalDivider(color = DividerColor,
                        modifier = Modifier.padding(start = 69.dp))
                    Row(Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        AvatarChip(icon, kind)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(texts.first, fontWeight = FontWeight.Bold)
                            Text(texts.second, color = Muted, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
        item { SectionLabel("Links") }
        item {
            val links = listOf(
                "GitHub repository" to
                    "https://github.com/centavodev/gnucash-companion-android",
                "Releases & changelog" to
                    "https://github.com/centavodev/gnucash-companion-android/releases",
                "GnuCash website" to "https://gnucash.org",
                "MIT licence" to
                    "https://github.com/centavodev/gnucash-companion-android/blob/main/LICENSE"
            )
            ListCard {
                links.forEachIndexed { i, (label, url) ->
                    if (i > 0) HorizontalDivider(color = DividerColor,
                        modifier = Modifier.padding(start = 15.dp))
                    Row(Modifier.fillMaxWidth().clickable { uriHandler.openUri(url) }
                            .padding(horizontal = 15.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), fontWeight = FontWeight.Bold,
                            color = Accent2)
                        Icon(Icons.Filled.OpenInNew, null, tint = Muted,
                            modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
fun ConnectScreen(state: AppState) {
    val ctx = LocalContext.current
    var files by remember { mutableStateOf<List<CloudFile>>(emptyList()) }
    var filesStore by remember { mutableStateOf<CloudStore?>(null) }
    var showSetup by remember { mutableStateOf<String?>(null) }
    var confirmRefresh by remember { mutableStateOf(false) }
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
                    Box(Modifier.size(92.dp).clip(RoundedCornerShape(28.dp))
                            .background(Color(0xFF0B1512)),
                        contentAlignment = Alignment.Center) {
                        Text("$", fontSize = 52.sp, fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF2DD4A7))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Your GnuCash book, in your pocket",
                        fontWeight = FontWeight.Bold, fontSize = 24.sp,
                        letterSpacing = (-0.5).sp, textAlign = TextAlign.Center)
                    Text("Accounts, transactions, receipt photos and reports — " +
                        "editing the same book you keep in the cloud.",
                        color = Muted, fontSize = 13.sp, lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp))
                }
            } else {
                LedgerCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarChip(Icons.Filled.MenuBook, size = 54)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(state.file?.name ?: "", fontWeight = FontWeight.Bold,
                                fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOf(state.store?.label ?: "",
                                if (state.lastBackup.isNotBlank())
                                    "backed up ${state.lastBackup}" else "")
                                .filter { it.isNotBlank() }.joinToString(" · "),
                                color = Muted, fontSize = 12.5.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        StatusChip("Open")
                    }
                    Spacer(Modifier.height(18.dp))
                    Row {
                        PrimaryPill("Switch book", Modifier.weight(1f)) {
                            val saved = state.prefs.get("safFileUri")
                            if (saved.isNotBlank()) listBooks(SafFileStore(ctx, Uri.parse(saved),
                                state.prefs.get("safFileName").ifBlank { "book.gnucash" }))
                            else bookFileLauncher.launch(Unit)
                        }
                        Spacer(Modifier.width(10.dp))
                        SecondaryPill("↻ Refresh") {
                            if (state.book?.dirty == true) confirmRefresh = true
                            else state.refresh()
                        }
                    }
                }
            }
        }
        item { SectionLabel("Open another book") }
        item {
            Column(Modifier.padding(horizontal = 18.dp)) {
                PrimaryPill("Open from Drive — no setup", Modifier.fillMaxWidth()) {
                    val saved = state.prefs.get("safFileUri")
                    if (saved.isNotBlank()) listBooks(SafFileStore(ctx, Uri.parse(saved),
                        state.prefs.get("safFileName").ifBlank { "book.gnucash" }))
                    else bookFileLauncher.launch(Unit)
                }
                Spacer(Modifier.height(10.dp))
                SecondaryPill("Choose a folder", Modifier.fillMaxWidth()) {
                    folderLauncher.launch(null)
                }
                Text("Pick your .gnucash book in the Drive picker (search its name). The Drive app " +
                    "handles login and sync; timestamped backups are kept on the phone before every save.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 10.dp))
                if (state.prefs.get("safFileName").isNotBlank())
                    Text("Current book file: " + state.prefs.get("safFileName"),
                        color = Muted, fontSize = 12.sp)
                TextButton(onClick = { bookFileLauncher.launch(Unit) }) {
                    Text("Pick a different book file", fontWeight = FontWeight.Bold)
                }
                pendingPick?.let { (uri, name) ->
                    AlertDialog(onDismissRequest = { pendingPick = null },
                        title = { Text("That looks like a backup") },
                        text = { Text(name + " looks like a timestamped/backup copy, not the live book. " +
                            "The live book is the plain name ending in .gnucash. Open it anyway?") },
                        confirmButton = { TextButton(onClick = { pendingPick = null; acceptPick(uri, name) }) { Text("Open anyway") } },
                        dismissButton = { TextButton(onClick = { pendingPick = null; bookFileLauncher.launch(Unit) }) { Text("Pick another") } })
                }
            }
        }
        item { SectionLabel("Direct connections") }
        item {
            ListCard {
                CloudButton("Google Drive", Icons.Filled.Cloud,
                    state.prefs.get("driveToken").isNotBlank(), AvatarKind.BLUE,
                    if (state.prefs.get("driveToken").isNotBlank()) "Connected account"
                    else "Not connected") {
                    val t = state.prefs.get("driveToken")
                    if (t.isNotBlank()) listBooks(DriveStore(t)) else connectDrive()
                }
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = 69.dp))
                CloudButton("Dropbox", Icons.Filled.Folder,
                    state.prefs.get("dropboxToken").isNotBlank(), AvatarKind.MINT,
                    if (state.prefs.get("dropboxToken").isNotBlank()) "Connected account"
                    else "Not connected") {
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
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = 69.dp))
                CloudButton("OneDrive", Icons.Filled.CloudQueue,
                    state.prefs.get("onedriveToken").isNotBlank(), AvatarKind.GOLD,
                    if (state.prefs.get("onedriveToken").isNotBlank()) "Connected account"
                    else "Not connected") {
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
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = 69.dp))
                CloudButton("WebDAV", Icons.Filled.Storage,
                    state.prefs.get("webdavUrl").isNotBlank(), AvatarKind.CORAL,
                    "Server connection") {
                    val url = state.prefs.get("webdavUrl")
                    if (url.isNotBlank()) listBooks(WebDavStore(url, state.prefs.get("webdavUser"), state.prefs.get("webdavPass")))
                    else showSetup = "WebDAV"
                }
            }
            Column(Modifier.padding(horizontal = 18.dp)) {
                if (state.prefs.get("driveToken").isNotBlank())
                    TextButton(onClick = { connectDrive() }) {
                        Text("Reconnect Drive (refresh sign-in)", fontWeight = FontWeight.Bold) }
                TextButton(onClick = { showSetup = "setup" }) {
                    Text("Cloud setup / change credentials", fontWeight = FontWeight.Bold) }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = WarningContainer,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text("Before you edit", fontWeight = FontWeight.ExtraBold,
                        color = Warning, fontSize = 13.5.sp)
                    Text("A backup is made before every save. Keep desktop GnuCash " +
                        "closed while editing on your phone.",
                        color = Warning, fontSize = 13.5.sp, lineHeight = 19.sp)
                }
            }
        }
        if (files.isNotEmpty()) {
            item { SectionLabel("Books in ${filesStore?.label}") }
            item {
                ListCard {
                    files.forEachIndexed { idx, f ->
                        if (idx > 0) HorizontalDivider(color = DividerColor,
                            modifier = Modifier.padding(start = 69.dp))
                        Row(Modifier.fillMaxWidth()
                                .clickable { filesStore?.let { state.openBook(it, f) } }
                                .padding(horizontal = 15.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            AvatarChip(Icons.Filled.MenuBook)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.name, fontWeight = FontWeight.Bold)
                                Text(listOf(f.path, f.modified.take(10),
                                    if (f.size > 0) "${f.size / 1024} KB" else "")
                                    .filter { it.isNotBlank() }.joinToString(" · "),
                                    color = Muted, fontSize = 12.5.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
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
    if (confirmRefresh) {
        AlertDialog(onDismissRequest = { confirmRefresh = false },
            title = { Text("Refresh from cloud?") },
            text = { Text("You have unsaved changes. Refreshing reloads the book from the cloud and discards them. Save first if you want to keep them.") },
            confirmButton = {
                Button(onClick = { confirmRefresh = false; state.refresh() }) {
                    Text("Discard & refresh")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRefresh = false }) { Text("Keep editing") }
            })
    }
}

@Composable
fun CloudButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                connected: Boolean, kind: AvatarKind = AvatarKind.MINT,
                subtitle: String = "", onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }
            .padding(horizontal = 15.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically) {
        AvatarChip(icon, kind)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank())
                Text(subtitle, color = Muted, fontSize = 12.5.sp)
        }
        StatusChip(if (connected) "Connected" else "Set up", setup = !connected)
    }
}

@Composable
fun BackupSettings(state: AppState) {
    var backups by remember { mutableStateOf<List<CloudFile>?>(null) }
    var backupError by remember { mutableStateOf("") }
    var confirmRestore by remember { mutableStateOf<CloudFile?>(null) }
    val scope = rememberCoroutineScope()
    var keep by remember { mutableStateOf(state.prefs.getInt("backupKeep", 50).toString()) }
    var autosave by remember { mutableStateOf(state.prefs.getBool("autosave", true)) }
    var editingKeep by remember { mutableStateOf(false) }
    ListCard {
        Row(Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AvatarChip(Icons.Filled.Sync)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Autosave", fontWeight = FontWeight.Bold)
                Text("Save a few seconds after changes", color = Muted, fontSize = 12.5.sp)
            }
            Switch(checked = autosave, onCheckedChange = {
                autosave = it; state.prefs.putBool("autosave", it)
                if (it && state.book?.dirty == true) state.edited()
            })
        }
        HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = 69.dp))
        Row(Modifier.fillMaxWidth().clickable { editingKeep = !editingKeep }
                .padding(horizontal = 15.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AvatarChip(Icons.Filled.Inventory2, AvatarKind.GOLD)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Backups to keep", fontWeight = FontWeight.Bold)
                Text(if (state.lastBackup.isNotBlank()) "Last backup ${state.lastBackup}"
                     else "A backup is uploaded before every save",
                    color = Muted, fontSize = 12.5.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(keep, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Filled.ChevronRight, null, tint = Muted)
        }
        if (editingKeep) {
            Column(Modifier.padding(horizontal = 15.dp, vertical = 8.dp)) {
                OutlinedTextField(keep, { keep = it.filter { c -> c.isDigit() }
                    keep.toIntOrNull()?.let { v -> state.prefs.putInt("backupKeep", v.coerceIn(1, 500)) } },
                    label = { Text("Backups to keep in the cloud") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth())
                Text("Backups are named BookName.backup-YYYYMMDD-HHMMSS.gnucash next to your book " +
                    "(Dropbox: a “GnuCash Backups” folder; picked file: app backups folder). " +
                    "Older ones beyond the limit are pruned.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = 69.dp))
        Row(Modifier.fillMaxWidth().clickable {
                val st = state.store; val f = state.file
                if (st == null || f == null) { backupError = "Open a book first." }
                else scope.launch {
                    backupError = ""
                    try { backups = st.listBackups(f) }
                    catch (e: Exception) { backupError = e.message ?: "Couldn't list backups" }
                }
            }.padding(horizontal = 15.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AvatarChip(Icons.Filled.History, AvatarKind.BLUE)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Backup history", fontWeight = FontWeight.Bold)
                Text(when {
                        backupError.isNotBlank() -> backupError
                        backups == null -> "Tap to list backups of this book"
                        backups!!.isEmpty() -> "No backups found for this book"
                        else -> "${backups!!.size} backup(s), newest first"
                    }, color = if (backupError.isNotBlank()) Danger else Muted,
                    fontSize = 12.5.sp)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = Muted)
        }
        backups?.take(20)?.forEach { b ->
            HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = 15.dp))
            Row(Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(b.name, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOf(b.modified, if (b.size > 0) "${b.size / 1024} KB" else "")
                            .filter { it.isNotBlank() }.joinToString(" · "),
                        color = Muted, fontSize = 11.5.sp)
                }
                TextButton(onClick = { confirmRestore = b }, enabled = !state.busy) {
                    Text("Restore", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
    confirmRestore?.let { b ->
        AlertDialog(onDismissRequest = { confirmRestore = null },
            title = { Text("Restore this backup?") },
            text = { Text("“${b.name}” will replace the current book" +
                (if (state.book?.dirty == true) ", including unsaved changes" else "") +
                ". The current cloud version is backed up first, so this can be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmRestore = null; state.restoreBackup(b) }) {
                    Text("Restore", color = Danger, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = null }) { Text("Cancel") }
            })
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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
            // Mockup: white card, tracked label, 36sp hero total.
            LedgerCard {
                Text("CASH AVAILABLE", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp, color = Muted)
                val (firstCur, firstTotal) = cashTotals.first()
                MoneyText(money(firstTotal, firstCur), fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp, bottom = 3.dp))
                cashTotals.drop(1).forEach { (cur, total) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(cur, fontSize = 13.sp, color = Muted,
                            modifier = Modifier.weight(1f))
                        MoneyText(money(total, cur), fontSize = 17.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
                val caption = listOf(state.file?.name ?: "",
                    if (state.lastBackup.isNotBlank()) "Last backup ${state.lastBackup}" else "")
                    .filter { it.isNotBlank() }.joinToString("\n")
                if (caption.isNotBlank())
                    Text(caption, fontSize = 12.5.sp, lineHeight = 18.sp, color = Muted,
                        modifier = Modifier.padding(top = 3.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SearchPill(query, "Search accounts", Modifier.weight(1f)) {
                query = it; state.accountsQuery = it
            }
            Surface(shape = CircleShape, color = Card, shadowElevation = 2.dp,
                border = BorderStroke(1.dp, DividerColor),
                modifier = Modifier.padding(end = 18.dp)) {
                IconButton(onClick = { newAccount = true }, Modifier.size(44.dp)) {
                    Icon(Icons.Filled.CreateNewFolder, "New account", tint = Accent)
                }
            }
        }
        // FlowRow, not a scrolling Row: every chip must fit on screen,
        // wrapping to a second line instead of cutting off at the edge.
        FlowRow(Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MockChip("Hide zero", hideZero) {
                hideZero = !hideZero
                state.prefs.put("hideZero", if (hideZero) "1" else "0")
            }
            MockChip("Hidden", showHidden) {
                showHidden = !showHidden; state.accountsShowHidden = showHidden
                state.prefs.putBool("showHidden", showHidden)
            }
            if (query.isBlank()) {
                MockChip("Expand all") {
                    expanded = book.accounts.keys.toSet(); state.accountsExpanded = expanded }
                MockChip("Collapse all") {
                    expanded = emptySet(); state.accountsExpanded = expanded }
            }
        }
        // Bottom padding clears the 52dp extended FAB (+ its margin) so
        // the last rows/amounts can scroll fully out from behind it.
        LazyColumn(Modifier.fillMaxSize(), state = state.accountsListState,
            contentPadding = PaddingValues(bottom = 112.dp)) {
            if (rows.isEmpty()) item {
                Text(if (query.isNotBlank()) "No accounts match “$query”."
                     else "No accounts to show — try turning off Hide zero.",
                    Modifier.padding(24.dp), color = Muted, fontSize = 14.sp)
            }
            // Mockup: one white 24dp list card, rows 11/15dp, hairlines.
            // Segmented per lazy item so large books keep lazy recycling.
            itemsIndexed(rows, key = { _, it -> it.first.id }) { rowIndex, (a, depth) ->
                val segShape = RoundedCornerShape(
                    topStart = if (rowIndex == 0) 24.dp else 0.dp,
                    topEnd = if (rowIndex == 0) 24.dp else 0.dp,
                    bottomStart = if (rowIndex == rows.lastIndex) 24.dp else 0.dp,
                    bottomEnd = if (rowIndex == rows.lastIndex) 24.dp else 0.dp)
                Column(Modifier.fillMaxWidth()
                    .padding(horizontal = 18.dp,
                        vertical = if (rowIndex == 0 || rowIndex == rows.lastIndex) 0.dp else 0.dp)
                    .clip(segShape).background(Card)
                    .border(1.dp, DividerColor, segShape)) {
                val bal = if (book.childrenOf(a.id).isNotEmpty()) subtreeBalance(a)
                          else balances[a.id] ?: BigDecimal.ZERO
                val isCategory = a.type in setOf("INCOME", "EXPENSE")
                val display = if (a.type == "INCOME" || a.type == "LIABILITY" || a.type == "CREDIT" || a.type == "EQUITY")
                    bal.negate() else bal
                if (rowIndex > 0) HorizontalDivider(color = DividerColor,
                    modifier = Modifier.padding(start = (63 + depth * 14).dp))
                Row(Modifier.fillMaxWidth().combinedClickable(
                        onClick = { onOpen(a.id) },
                        onLongClick = { menuAccount = a })
                    .padding(start = (15 + depth * 14).dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (query.isBlank() && book.childrenOf(a.id).isNotEmpty()) {
                        IconButton(onClick = {
                            expanded = if (a.id in expandedSet) expandedSet - a.id else expandedSet + a.id; state.accountsExpanded = expanded
                        }, Modifier.size(28.dp)) {
                            Icon(if (a.id in expandedSet) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight,
                                if (a.id in expandedSet) "Collapse" else "Expand", tint = Muted)
                        }
                    } else if (depth == 0) Spacer(Modifier.width(28.dp))
                    AvatarChip(when (a.type) {
                        "BANK" -> Icons.Filled.AccountBalance
                        "CASH" -> Icons.Filled.Payments
                        "CREDIT", "LIABILITY" -> Icons.Filled.CreditCard
                        "INCOME" -> Icons.Filled.TrendingUp
                        "EXPENSE" -> Icons.Filled.TrendingDown
                        "STOCK", "MUTUAL" -> Icons.Filled.ShowChart
                        else -> Icons.Filled.Folder
                    }, when (a.type) {
                        "BANK" -> AvatarKind.BLUE
                        "EXPENSE", "CREDIT", "LIABILITY" -> AvatarKind.CORAL
                        "STOCK", "MUTUAL" -> AvatarKind.GOLD
                        else -> AvatarKind.MINT
                    }, size = 38)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        // Two lines before ellipsising: long amounts no
                        // longer squeeze names to "Current A…".
                        Text(if (query.isNotBlank()) book.fullName(a) else a.name,
                            fontWeight = FontWeight.Bold, lineHeight = 19.sp,
                            color = if (a.placeholder) Muted else Color.Unspecified,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(if (a.placeholder) "Group"
                             else "${accountTypeLabel(a.type)} · ${currencySymbol(a.commodityId)}",
                            fontSize = 12.5.sp, color = Muted,
                            modifier = Modifier.padding(top = 2.dp))
                    }
                    MoneyText(money(display, a.commodityId), modifier = Modifier.padding(start = 6.dp),
                        color = when {
                            isCategory -> Muted
                            display.signum() < 0 -> Danger
                            else -> Color.Unspecified
                        }, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                }
            }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountScreen(state: AppState, accountId: String, onBack: () -> Unit,
                  onEditTxn: (Txn) -> Unit, onDuplicateTxn: (Txn) -> Unit,
                  onAddTxn: () -> Unit) {
    val book = state.book ?: return
    @Suppress("UNUSED_EXPRESSION") state.version
    val account = book.accounts[accountId] ?: run { onBack(); return }
    var editAccount by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menuTxn by remember { mutableStateOf<Txn?>(null) }
    val entries = remember(accountId, state.version) { book.txnsFor(accountId) }
    val balance = remember(accountId, state.version) { book.subtreeValueIn(accountId, account.commodityId, book.balancesByAccount()) }
    val ownBalance = remember(accountId, state.version) { book.balance(accountId, false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(account.name,
            listOf(book.fullName(account).substringBeforeLast(":", ""),
                accountTypeLabel(account.type), currencySymbol(account.commodityId),
                "${entries.size} entries").filter { it.isNotBlank() }.joinToString(" · "),
            onBack) {
            Surface(shape = CircleShape, color = Card, shadowElevation = 2.dp,
                border = BorderStroke(1.dp, DividerColor)) {
                IconButton(onClick = { editAccount = true }, Modifier.size(44.dp)) {
                    Icon(Icons.Filled.Edit, "Edit account")
                }
            }
        }
        LedgerCard {
            Text("CURRENT BALANCE", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.1.sp, color = Muted)
            val shownBalance = if (account.type in setOf("INCOME", "LIABILITY", "CREDIT", "EQUITY"))
                balance.negate() else balance
            MoneyText(money(shownBalance, account.commodityId),
                fontSize = 36.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp, bottom = 3.dp),
                color = if (shownBalance.signum() < 0) Danger else Color.Unspecified)
            Text(if (balance.compareTo(ownBalance) != 0)
                    "Includes sub-accounts · own transactions only: " +
                        (if (state.hideBalances) maskedMoney(money(ownBalance, account.commodityId))
                         else money(ownBalance, account.commodityId))
                 else "Includes sub-accounts",
                color = Muted, fontSize = 12.5.sp)
            Spacer(Modifier.height(18.dp))
            Row {
                PrimaryPill("＋ Transaction", Modifier.weight(1f)) { onAddTxn() }
                Spacer(Modifier.width(10.dp))
                // Opens the entry sheet, whose first row is Camera/Gallery OCR.
                SecondaryPill("▣ Receipt") { onAddTxn() }
            }
        }
        LazyColumn(Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp)) {
            if (entries.isEmpty()) item {
                Text("No transactions yet. Tap Add transaction to record the first one.",
                    Modifier.padding(24.dp), color = Muted, fontSize = 14.sp)
            }
            entries.groupBy { java.time.YearMonth.from(it.first.date) }
                .forEach { (month, monthEntries) ->
                    item(key = "month-$month") {
                        MonthHeader(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                            "Net " + signedMoney(
                                monthEntries.fold(BigDecimal.ZERO) { acc, e -> acc + e.second.quantity },
                                account.commodityId))
                    }
                    itemsIndexed(monthEntries) { idx, (t, s) ->
                        val other = t.splits.firstOrNull { it.accountId != accountId }
                            ?.let { book.accounts[it.accountId]?.name } ?: "split"
                        val segShape = RoundedCornerShape(
                            topStart = if (idx == 0) 24.dp else 0.dp,
                            topEnd = if (idx == 0) 24.dp else 0.dp,
                            bottomStart = if (idx == monthEntries.lastIndex) 24.dp else 0.dp,
                            bottomEnd = if (idx == monthEntries.lastIndex) 24.dp else 0.dp)
                        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)
                            .clip(segShape).background(Card)
                            .border(1.dp, DividerColor, segShape)) {
                            if (idx > 0) HorizontalDivider(color = DividerColor,
                                modifier = Modifier.padding(start = 69.dp))
                            Row(Modifier.fillMaxWidth()
                                    .combinedClickable(onClick = { onEditTxn(t) },
                                        onLongClick = { menuTxn = t })
                                .padding(horizontal = 15.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                AvatarChip(
                                    if (s.quantity.signum() >= 0) Icons.Filled.SouthWest
                                    else Icons.Filled.NorthEast,
                                    if (s.quantity.signum() >= 0) AvatarKind.MINT
                                    else AvatarKind.CORAL)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(t.description.ifBlank { "(no description)" },
                                        fontWeight = FontWeight.Bold, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                    Text("${t.date.dayOfMonth} ${t.date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} · $other" +
                                        if (t.splits.size > 2) " · ${t.splits.size} splits" else "",
                                        color = Muted, fontSize = 12.5.sp,
                                        modifier = Modifier.padding(top = 2.dp),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                MoneyText(signedMoney(s.quantity, account.commodityId),
                                    modifier = Modifier.padding(start = 8.dp),
                                    color = when {
                                        s.quantity.signum() < 0 -> Danger
                                        s.quantity.signum() > 0 -> Accent
                                        else -> Muted
                                    }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }
                }
        }
    }
    menuTxn?.let { t ->
        AlertDialog(onDismissRequest = { menuTxn = null },
            title = { Text(t.description.ifBlank { "(no description)" }) },
            text = { Text(if (t.simple) "Duplicate opens a new transaction prefilled from this one, dated today."
                          else "Multi-split transactions can't be duplicated or templated here.") },
            confirmButton = {
                if (t.simple) TextButton(onClick = { menuTxn = null; onDuplicateTxn(t) }) {
                    Text("Duplicate")
                }
            },
            dismissButton = {
                Row {
                    if (t.simple) TextButton(onClick = {
                        templateFromTxn(t)?.let { state.addTemplate(it) }; menuTxn = null
                    }) { Text("Save as template") }
                    TextButton(onClick = { menuTxn = null }) { Text("Cancel") }
                }
            })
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(state: AppState, onEditTxn: (Txn) -> Unit,
                       onDuplicateTxn: (Txn) -> Unit) {
    val book = state.book ?: return
    @Suppress("UNUSED_EXPRESSION") state.version
    var query by remember { mutableStateOf("") }
    var menuTxn by remember { mutableStateOf<Txn?>(null) }
    var typeFilter by remember { mutableStateOf("All") } // All/Expenses/Income/Transfers
    var periodFilter by remember { mutableStateOf("All time") }
    var minAmount by remember { mutableStateOf("") }
    var maxAmount by remember { mutableStateOf("") }
    val list = remember(query, typeFilter, periodFilter, minAmount, maxAmount, state.version) {
        val today = LocalDate.now()
        val from = when (periodFilter) {
            "This month" -> today.withDayOfMonth(1)
            "Last 3 months" -> today.minusMonths(3)
            "This year" -> today.withDayOfYear(1)
            else -> null
        }
        val min = minAmount.replace(",", "").toBigDecimalOrNull()
        val max = maxAmount.replace(",", "").toBigDecimalOrNull()
        book.txns.filter { t ->
            val types = t.splits.mapNotNull { book.accounts[it.accountId]?.type }.toSet()
            (query.isBlank() || t.description.contains(query, true) ||
                t.splits.any { sp -> book.accounts[sp.accountId]?.name?.contains(query, true) == true }) &&
            when (typeFilter) {
                "Expenses" -> "EXPENSE" in types
                "Income" -> "INCOME" in types
                "Transfers" -> "EXPENSE" !in types && "INCOME" !in types
                else -> true
            } &&
            (from == null || !t.date.isBefore(from)) &&
            (min == null || t.amount >= min) &&
            (max == null || t.amount <= max)
        }.sortedByDescending { it.date }.take(500)
    }
    Column(Modifier.fillMaxSize()) {
        SearchPill(query, "Search descriptions or accounts") {
            query = it; state.accountsQuery = it
        }
        FlowRow(Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("All", "Expenses", "Income", "Transfers").forEach { f ->
                MockChip(f, typeFilter == f) { typeFilter = f }
            }
            listOf("All time", "This month", "Last 3 months", "This year").forEach { f ->
                MockChip(f, periodFilter == f) { periodFilter = f }
            }
        }
        Row(Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(minAmount, { minAmount = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                label = { Text("Min amount") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f))
            OutlinedTextField(maxAmount, { maxAmount = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                label = { Text("Max amount") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f))
            if (typeFilter != "All" || periodFilter != "All time" ||
                minAmount.isNotBlank() || maxAmount.isNotBlank()) {
                TextButton(onClick = {
                    typeFilter = "All"; periodFilter = "All time"
                    minAmount = ""; maxAmount = ""
                }) { Text("Clear", fontWeight = FontWeight.ExtraBold) }
            }
        }
        Text("Showing ${list.size} most recent entries",
            Modifier.padding(horizontal = 22.dp, vertical = 2.dp),
            color = Muted, fontSize = 12.5.sp)
        LazyColumn(Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp)) {
            if (list.isEmpty()) item {
                Text(if (query.isNotBlank() || typeFilter != "All" ||
                        periodFilter != "All time" || minAmount.isNotBlank() ||
                        maxAmount.isNotBlank()) "No transactions match these filters."
                     else "No transactions yet.",
                    Modifier.padding(24.dp), color = Muted, fontSize = 14.sp)
            }
            list.groupBy { java.time.YearMonth.from(it.date) }.forEach { (month, txns) ->
                item(key = "month-$month") {
                    MonthHeader(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                        "${txns.size} entries")
                }
                itemsIndexed(txns, key = { _, it -> it.id }) { idx, t ->
                    val fromName = t.splits.firstOrNull { it.value.signum() < 0 }
                        ?.let { book.accounts[it.accountId]?.name }
                    val toName = t.splits.firstOrNull { it.value.signum() > 0 }
                        ?.let { book.accounts[it.accountId]?.name }
                    val route = if (t.simple && fromName != null && toName != null)
                        "$fromName → $toName"
                    else t.splits.mapNotNull { book.accounts[it.accountId]?.name }
                        .distinct().joinToString(" ↔ ")
                    val toType = t.splits.firstOrNull { it.value.signum() > 0 }
                        ?.let { book.accounts[it.accountId]?.type }
                    val fromType = t.splits.firstOrNull { it.value.signum() < 0 }
                        ?.let { book.accounts[it.accountId]?.type }
                    val signed = when {
                        toType == "EXPENSE" -> t.amount.negate()
                        fromType == "INCOME" -> t.amount
                        else -> null
                    }
                    val segShape = RoundedCornerShape(
                        topStart = if (idx == 0) 24.dp else 0.dp,
                        topEnd = if (idx == 0) 24.dp else 0.dp,
                        bottomStart = if (idx == txns.lastIndex) 24.dp else 0.dp,
                        bottomEnd = if (idx == txns.lastIndex) 24.dp else 0.dp)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)
                        .clip(segShape).background(Card)
                        .border(1.dp, DividerColor, segShape)) {
                        if (idx > 0) HorizontalDivider(color = DividerColor,
                            modifier = Modifier.padding(start = 69.dp))
                        Row(Modifier.fillMaxWidth()
                                .combinedClickable(onClick = { onEditTxn(t) },
                                    onLongClick = { menuTxn = t })
                            .padding(horizontal = 15.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            AvatarChip(when {
                                !t.simple -> Icons.Filled.CallSplit
                                signed != null && signed.signum() > 0 -> Icons.Filled.SouthWest
                                signed != null -> Icons.Filled.ShoppingCart
                                else -> Icons.Filled.SwapHoriz
                            }, when {
                                !t.simple -> AvatarKind.GOLD
                                signed != null && signed.signum() > 0 -> AvatarKind.MINT
                                signed != null -> AvatarKind.CORAL
                                else -> AvatarKind.BLUE
                            })
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(t.description.ifBlank { "(no description)" },
                                        fontWeight = FontWeight.Bold, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false))
                                    if (!t.simple) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(shape = CircleShape,
                                            color = LocalLedger.current.primaryContainer) {
                                            Text("split", fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = LocalLedger.current.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                    }
                                }
                                Text("${t.date.dayOfMonth} ${t.date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} · $route",
                                    color = Muted, fontSize = 12.5.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            MoneyText(
                                if (signed != null) signedMoney(signed, t.currency)
                                else money(t.amount, t.currency),
                                modifier = Modifier.padding(start = 8.dp),
                                color = when {
                                    signed == null -> Color.Unspecified
                                    signed.signum() < 0 -> Danger
                                    else -> Accent
                                }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
    menuTxn?.let { t ->
        AlertDialog(onDismissRequest = { menuTxn = null },
            title = { Text(t.description.ifBlank { "(no description)" }) },
            text = { Text(if (t.simple) "Duplicate opens a new transaction prefilled from this one, dated today."
                          else "Multi-split transactions can't be duplicated or templated here.") },
            confirmButton = {
                if (t.simple) TextButton(onClick = { menuTxn = null; onDuplicateTxn(t) }) {
                    Text("Duplicate")
                }
            },
            dismissButton = {
                Row {
                    if (t.simple) TextButton(onClick = {
                        templateFromTxn(t)?.let { state.addTemplate(it) }; menuTxn = null
                    }) { Text("Save as template") }
                    TextButton(onClick = { menuTxn = null }) { Text("Cancel") }
                }
            })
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
        TextField(
            value = selected?.let { book.fullName(it) } ?: "",
            onValueChange = {}, readOnly = true,
            label = { Text(label, fontSize = 12.5.sp, color = Muted) },
            textStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = LocalLedger.current.ink),
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null, tint = Muted) },
            shape = RoundedCornerShape(18.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Card, unfocusedContainerColor = Card,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent),
            modifier = Modifier.fillMaxWidth()
                .border(1.5.dp, DividerColor, RoundedCornerShape(18.dp))
                .clickable { expanded = true })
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
        TextField(selected, {}, readOnly = true,
            label = { Text(label, fontSize = 12.5.sp, color = Muted) },
            textStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = LocalLedger.current.ink),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(18.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Card, unfocusedContainerColor = Card,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent),
            modifier = Modifier.menuAnchor().fillMaxWidth()
                .border(1.5.dp, DividerColor, RoundedCornerShape(18.dp)))
        ExposedDropdownMenu(expanded, { expanded = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { onPick(o); expanded = false })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxnEditor(state: AppState, existing: Txn?, presetAccountId: String?,
              duplicateOf: Txn? = null, onDone: () -> Unit) {
    val book = state.book ?: return
    val simple = existing == null || existing.simple
    // Duplicate: prefill from source, date today, save creates a new txn.
    val src = existing ?: duplicateOf
    var dateText by remember { mutableStateOf(
        (if (duplicateOf != null) LocalDate.now() else existing?.date ?: LocalDate.now()).toString()) }
    var description by remember { mutableStateOf(src?.description ?: "") }
    var amountText by remember { mutableStateOf(src?.amount?.setScale(2)?.toPlainString() ?: "") }
    var currency by remember { mutableStateOf(src?.currency ?: "PHP") }
    var memo by remember { mutableStateOf(src?.splits?.firstOrNull()?.memo ?: "") }
    var fromId by remember { mutableStateOf(
        src?.splits?.firstOrNull { it.value.signum() < 0 }?.accountId ?: presetAccountId) }
    var toId by remember { mutableStateOf(
        src?.splits?.firstOrNull { it.value.signum() > 0 }?.accountId) }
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
        containerColor = Bg, shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)) {
        Column(Modifier.fillMaxHeight(0.94f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(when {
                        duplicateOf != null -> "Duplicate transaction"
                        existing == null -> "New transaction"
                        else -> "Edit transaction"
                    },
                    fontWeight = FontWeight.Bold, fontSize = 22.sp,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.weight(1f))
                Surface(shape = CircleShape, color = Card, shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, DividerColor)) {
                    IconButton(onClick = onDone, Modifier.size(44.dp)) {
                        Icon(Icons.Filled.Close, "Close")
                    }
                }
            }
            LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                item {
                    if (!simple) {
                        Surface(shape = CircleShape, color = WarningContainer,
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
                    if (existing == null && simple && state.templates.isNotEmpty()) {
                        Text("Templates", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp, color = Muted)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.templates.forEach { t ->
                                MockChip("★ " + t.name) {
                                    description = t.description; amountText = t.amount
                                    currency = t.currency; memo = t.memo
                                    if (book.accounts.containsKey(t.fromId)) fromId = t.fromId
                                    if (book.accounts.containsKey(t.toId)) toId = t.toId
                                    if (t.memo.isNotBlank()) showMemo = true
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (existing == null && simple) {
                        Row {
                            Button(onClick = { cameraLauncher.launch(null) }, enabled = !ocrBusy,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LocalLedger.current.primaryContainer,
                                    contentColor = LocalLedger.current.onPrimaryContainer),
                                contentPadding = PaddingValues(vertical = 14.dp),
                                modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.PhotoCamera, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Camera receipt", fontWeight = FontWeight.ExtraBold)
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { galleryLauncher.launch("image/*") }, enabled = !ocrBusy,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LocalLedger.current.primaryContainer,
                                    contentColor = LocalLedger.current.onPrimaryContainer),
                                contentPadding = PaddingValues(vertical = 14.dp),
                                modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Image, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery", fontWeight = FontWeight.ExtraBold)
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
                        // Mockup amount field: currency chip, 46sp centred,
                        // borderless on the sheet background.
                        Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(shape = CircleShape,
                                color = LocalLedger.current.primaryContainer,
                                onClick = {
                                    val opts = listOf("PHP", "BRL", "USD", "EUR")
                                    currency = opts[(opts.indexOf(currency) + 1) % opts.size]
                                }) {
                                Text("${currencySymbol(currency)} $currency ⌄",
                                    Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    fontWeight = FontWeight.ExtraBold, fontSize = 14.sp,
                                    color = LocalLedger.current.onPrimaryContainer)
                            }
                            TextField(amountText, { amountText = it },
                                placeholder = { Text("0.00", fontSize = 46.sp,
                                    fontWeight = FontWeight.Bold, color = Muted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()) },
                                textStyle = TextStyle(fontSize = 46.sp, lineHeight = 50.sp,
                                    fontWeight = FontWeight.Bold, letterSpacing = (-1.6).sp,
                                    textAlign = TextAlign.Center,
                                    fontFeatureSettings = "tnum",
                                    color = LocalLedger.current.ink),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent),
                                visualTransformation = if (state.hideBalances)
                                    PasswordVisualTransformation() else
                                    androidx.compose.ui.text.input.VisualTransformation.None,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth())
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TextField(description, { description = it },
                        label = { Text("Description", fontSize = 12.5.sp, color = Muted) },
                        textStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            color = LocalLedger.current.ink),
                        shape = RoundedCornerShape(18.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Card, unfocusedContainerColor = Card,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth()
                            .border(1.5.dp, Accent, RoundedCornerShape(18.dp)),
                        singleLine = true)
                    if (simple) {
                        val suggestions = remember(description, fromId) { book.descriptionSuggestions(description, accountId = fromId) }
                            .filter { !it.description.equals(description, true) }
                        if (suggestions.isNotEmpty()) {
                            Row(Modifier.padding(top = 8.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                suggestions.take(6).forEach { t ->
                                    MockChip(t.description) { applyHistory(t) }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        AccountPicker(book, "From · money leaves", fromId) { fromId = it.id }
                        Box(Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center) {
                            Surface(shape = CircleShape,
                                color = LocalLedger.current.primaryContainer,
                                onClick = { val t = fromId; fromId = toId; toId = t }) {
                                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.SwapVert, "Swap From and To",
                                        tint = LocalLedger.current.onPrimaryContainer)
                                }
                            }
                        }
                        AccountPicker(book, "To · money arrives", toId) { toId = it.id }
                        Spacer(Modifier.height(6.dp))
                        Text("For an expense, choose bank → category. " +
                            "Income: income category → bank. Transfer: source → destination.",
                            color = Muted, fontSize = 12.5.sp, lineHeight = 18.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val parsedDate = try { LocalDate.parse(dateText) } catch (e: Exception) { null }
                        MockChip("▦ " + (parsedDate?.format(
                            DateTimeFormatter.ofPattern("EEE · d MMM yyyy")) ?: dateText),
                            selected = true) { showDatePicker = true }
                        if (simple && !showMemo)
                            MockChip("＋ Add memo") { showMemo = true }
                    }
                    if (simple && showMemo) {
                        Spacer(Modifier.height(10.dp))
                        TextField(memo, { memo = it },
                            label = { Text("Memo (optional)", fontSize = 12.5.sp, color = Muted) },
                            textStyle = TextStyle(fontSize = 16.sp,
                                color = LocalLedger.current.ink),
                            shape = RoundedCornerShape(18.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Card, unfocusedContainerColor = Card,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth()
                                .border(1.5.dp, DividerColor, RoundedCornerShape(18.dp)))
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
            Row(Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (existing != null) TextButton(onClick = { confirmDelete = true }) {
                    Text("Delete", color = Danger, fontWeight = FontWeight.ExtraBold)
                }
                TextButton(onClick = onDone) {
                    Text("Cancel", color = Accent, fontWeight = FontWeight.ExtraBold)
                }
                if (simple && fromId != null && toId != null &&
                    amountText.replace(",", "").toBigDecimalOrNull() != null) {
                    TextButton(onClick = {
                        state.addTemplate(TxnTemplate(
                            description.ifBlank { "Template" }, description,
                            amountText.replace(",", ""), currency,
                            fromId!!, toId!!, memo))
                        error = "Saved as template (app-local, not in book)."
                    }) { Text("☆ Template", color = Accent, fontWeight = FontWeight.ExtraBold) }
                }
                Spacer(Modifier.width(8.dp))
                PrimaryPill(if (existing == null) "Add transaction" else "Save changes",
                    Modifier.weight(1f)) { saveTxn() }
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
            text = { Text("“${existing.description}” " +
                (if (state.hideBalances) maskedMoney(money(existing.amount, existing.currency))
                 else money(existing.amount, existing.currency)) +
                " on ${existing.date}. " +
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(state: AppState) {
    val book = state.book ?: return
    val ctx = LocalContext.current
    @Suppress("UNUSED_EXPRESSION") state.version
    var cfg by remember { mutableStateOf(ReportConfig(months = 6)) }
    var savedNames by remember { mutableStateOf(
        state.prefs.get("reportNames").split("|").filter { it.isNotBlank() }) }
    var showAccountPick by remember { mutableStateOf(false) }
    val result = remember(cfg, state.version) {
        try { Reports.run(book, cfg) } catch (e: Exception) { null }
    }
    // Cumulative series (net worth, balance trend, cumulative custom):
    // legend/footer show the latest month, never the sum across months.
    val cumulative = cfg.kind == ReportKind.NET_WORTH ||
        cfg.kind == ReportKind.BALANCE_TREND ||
        (cfg.kind == ReportKind.CUSTOM_ACCOUNTS && cfg.cumulative)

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
            FlowRow(Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MockChip("Monthly summary",
                    cfg.kind == ReportKind.INCOME_VS_EXPENSE) {
                    cfg = cfg.copy(kind = ReportKind.INCOME_VS_EXPENSE) }
                MockChip("Top expenses",
                    cfg.kind == ReportKind.EXPENSE_CATEGORIES) {
                    cfg = cfg.copy(kind = ReportKind.EXPENSE_CATEGORIES) }
                MockChip("Net worth",
                    cfg.kind == ReportKind.NET_WORTH) {
                    cfg = cfg.copy(kind = ReportKind.NET_WORTH) }
                MockChip("＋ Save") { saveConfig() }
            }
        }
        if (result == null || result.seriesNames.isEmpty()) {
            item { Text("No data for this setup. Pick accounts / check the currency.",
                Modifier.padding(16.dp), color = Muted) }
        } else {
            item {
                LedgerCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(cfg.kind.label.uppercase(), fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.1.sp, color = Muted)
                            Text("Last ${cfg.months} months", fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 3.dp))
                        }
                        MockChip("${currencySymbol(cfg.currency)} ${cfg.currency}⌄") {
                            val opts = listOf("PHP", "BRL", "USD", "EUR")
                            cfg = cfg.copy(currency =
                                opts[(opts.indexOf(cfg.currency) + 1) % opts.size])
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ReportChart(result)
                    Spacer(Modifier.height(12.dp))
                    // FlowRow: legend entries wrap instead of the last
                    // amount (Expenses) cutting off at the card edge.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        result.seriesNames.forEachIndexed { i, name ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(
                                    if (i == 0) Accent
                                    else if (i == 1) LocalLedger.current.expense
                                    else ChartColors[i % ChartColors.size]))
                                Spacer(Modifier.width(6.dp))
                                Text(name, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.width(6.dp))
                                MoneyText(money(result.summary(i, cumulative), cfg.currency),
                                    fontSize = 13.sp, color = Muted)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    SecondaryPill("⇪ Share CSV") {
                        val csv = result.toCsv(cfg.currency, cumulative)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "${cfg.name} (${cfg.currency})")
                            putExtra(Intent.EXTRA_TEXT, csv)
                        }
                        ctx.startActivity(Intent.createChooser(send, "Share report CSV"))
                    }
                }
            }
        item { SectionLabel("Report setup") }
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
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = LocalLedger.current.primaryContainer,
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
                    Button(onClick = { saveConfig() }, shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent,
                            contentColor = OnAccent)) { Text("Save") }
                }
                if (savedNames.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        savedNames.forEach { n ->
                            MockChip(n, cfg.name == n) { loadConfig(n) }
                        }
                    }
                }
            }
        }
            item {
                SectionCard("Monthly table") {
                    // Fit to screen: fixed month column, series share the rest.
                    // Fixed wide columns + horizontal scroll left the right
                    // column cut at the screen edge in the initial position.
                    Column {
                        Row {
                            Text("Month", Modifier.width(64.dp), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            result.seriesNames.forEach {
                                Text(it, Modifier.weight(1f), fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End)
                            }
                        }
                        HorizontalDivider(color = DividerColor)
                        result.months.forEachIndexed { mi, m ->
                            Row(Modifier.padding(vertical = 4.dp)) {
                                Text(m.toString(), Modifier.width(64.dp), fontSize = 11.sp, color = Muted)
                                result.values.forEach { series ->
                                    val v = series[mi]
                                    MoneyText(money(v, cfg.currency), Modifier.weight(1f),
                                        fontSize = 11.sp, textAlign = TextAlign.End,
                                        color = if (v.signum() < 0) Danger else Color.Unspecified)
                                }
                            }
                        }
                        HorizontalDivider(color = DividerColor)
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Text(if (cumulative) "Latest" else "Total",
                                Modifier.width(64.dp), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            result.seriesNames.indices.forEach { si ->
                                MoneyText(money(result.summary(si, cumulative), cfg.currency),
                                    Modifier.weight(1f), textAlign = TextAlign.End,
                                    fontWeight = FontWeight.Bold, fontSize = 11.sp)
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
    val palette = LocalLedger.current
    val seriesColors = listOf(palette.primary, palette.expense) + ChartColors.drop(2)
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
                    drawRoundRect(seriesColors[si % seriesColors.size],
                        topLeft = Offset(x, y), size = Size(barW * 0.86f, bh),
                        cornerRadius = CornerRadius(7f, 7f))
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
                Text(if (i % step == 0)
                        m.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
                     else "",
                    Modifier.weight(1f), fontSize = 11.sp, color = Muted,
                    textAlign = TextAlign.Center)
            }
        }
    }
}
