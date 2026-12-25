package io.github.centavodev.gnucashcompanion

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ReceiptData(
    val merchant: String,
    val total: BigDecimal?,
    val date: LocalDate?,
    val rawText: String
)

object ReceiptOcr {
    suspend fun read(bitmap: Bitmap): ReceiptData {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val image = InputImage.fromBitmap(bitmap, 0)
        val text = suspendCancellableCoroutine<String> { cont ->
            recognizer.process(image)
                .addOnSuccessListener { cont.resume(it.text) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
        return parse(text)
    }

    private val amountRe = Regex("""(?:₱|PHP|P|R\$|\$)?\s*(\d{1,3}(?:[,\s]\d{3})*(?:\.\d{2})|\d+\.\d{2})""")
    private val totalWords = listOf(
        "grand total", "total due", "amount due", "total amount", "balance due",
        "total", "amount payable", "net amount", "total sales"
    )
    private val skipWords = listOf(
        "subtotal", "sub total", "vat", "tax", "change", "cash", "tendered",
        "discount", "qty", "item", "receipt", "invoice", "official", "tin",
        "tel", "phone", "address", "thank", "welcome", "cashier", "terminal",
        "approval", "reference", "card", "visa", "mastercard", "gcash", "maya"
    )

    fun parse(text: String): ReceiptData {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }

        // Total: prefer an amount on/after a TOTAL line; else largest plausible amount
        // that isn't on a subtotal/VAT/change/cash line.
        var total: BigDecimal? = null
        for ((i, line) in lines.withIndex()) {
            val low = line.lowercase()
            if (totalWords.any { low.contains(it) } && !low.contains("subtotal") && !low.contains("sub total")) {
                val here = amountsIn(line).maxOrNull()
                val next = lines.getOrNull(i + 1)?.let { amountsIn(it).maxOrNull() }
                val cand = here ?: next
                if (cand != null && (total == null || cand > total)) total = cand
            }
        }
        if (total == null) {
            total = lines.filter { line -> skipWords.none { line.lowercase().contains(it) } }
                .flatMap { amountsIn(it) }
                .filter { it > BigDecimal.ZERO }
                .maxOrNull()
        }

        // Merchant: first line that looks like a name (letters, not mostly digits,
        // not a generic receipt header). Prefer a line matching a known description later.
        val merchant = lines.firstOrNull { line ->
            val low = line.lowercase()
            line.count { it.isLetter() } >= 3 &&
                line.count { it.isDigit() } < line.count { it.isLetter() } &&
                skipWords.none { low == it || low.startsWith(it) } &&
                !low.contains("official receipt") && !low.contains("sales invoice")
        }?.let { cleanMerchant(it) } ?: ""

        val date = findDate(text)
        return ReceiptData(merchant, total, date, text)
    }

    private fun amountsIn(line: String): List<BigDecimal> =
        amountRe.findAll(line).mapNotNull {
            it.groupValues[1].replace(",", "").replace(" ", "").toBigDecimalOrNull()
        }.filter { it < BigDecimal("10000000") }.toList()

    private fun cleanMerchant(s: String): String =
        s.replace(Regex("""[^A-Za-z0-9&'.\- ]"""), " ")
            .replace(Regex("""\s+"""), " ").trim()
            .split(" ").joinToString(" ") { w ->
                if (w.length > 2 && w == w.uppercase()) w.lowercase().replaceFirstChar { it.uppercase() } else w
            }

    private fun findDate(text: String): LocalDate? {
        val patterns = listOf(
            Regex("""(\d{4})[-/](\d{1,2})[-/](\d{1,2})"""),          // yyyy-mm-dd
            Regex("""(\d{1,2})[-/](\d{1,2})[-/](\d{4})"""),          // mm/dd/yyyy or dd/mm/yyyy
            Regex("""(?i)(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\.?\s+(\d{1,2}),?\s+(\d{4})""")
        )
        patterns[0].find(text)?.let {
            val (y, m, d) = it.destructured
            runCatching { return LocalDate.of(y.toInt(), m.toInt(), d.toInt()) }
        }
        patterns[1].find(text)?.let {
            val (a, b, y) = it.destructured
            // Philippine receipts are usually MM/DD/YYYY; swap only if impossible
            val (m, d) = if (a.toInt() > 12) b.toInt() to a.toInt() else a.toInt() to b.toInt()
            runCatching { return LocalDate.of(y.toInt(), m, d) }
        }
        patterns[2].find(text)?.let {
            val (mon, d, y) = it.destructured
            val m = listOf("jan","feb","mar","apr","may","jun","jul","aug","sep","oct","nov","dec")
                .indexOf(mon.lowercase()) + 1
            if (m > 0) runCatching { return LocalDate.of(y.toInt(), m, d.toInt()) }
        }
        return null
    }
}

/**
 * Last transaction in the book with this description (or containing the merchant).
 * When [accountId] is given (a source account is already selected), only
 * transactions with a split to/from that account are considered.
 */
fun Book.lastTxnForDescription(query: String, accountId: String? = null): Txn? {
    val q = query.trim().lowercase()
    if (q.length < 2) return null
    val pool = txns.filter {
        it.simple && (accountId == null || it.splits.any { s -> s.accountId == accountId })
    }
    return pool
        .sortedByDescending { it.date }
        .firstOrNull { it.description.lowercase() == q }
        ?: pool.sortedByDescending { it.date }
            .firstOrNull {
                it.description.lowercase().contains(q) || q.contains(it.description.lowercase())
            }
}

/**
 * Distinct descriptions matching the typed text, most recently used first.
 * When [accountId] is given (a source account is already selected), only
 * previous transactions with a split to/from that account are suggested,
 * so no suggestion is offered for a description never used on that account.
 */
fun Book.descriptionSuggestions(query: String, limit: Int = 8, accountId: String? = null): List<Txn> {
    val q = query.trim().lowercase()
    if (q.length < 2) return emptyList()
    val seen = mutableSetOf<String>()
    return txns.filter {
            it.simple && it.description.lowercase().contains(q) &&
                (accountId == null || it.splits.any { s -> s.accountId == accountId })
        }
        .sortedByDescending { it.date }
        .filter { seen.add(it.description.lowercase()) }
        .take(limit)
}
