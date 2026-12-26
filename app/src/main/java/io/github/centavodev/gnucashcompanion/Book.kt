package io.github.centavodev.gnucashcompanion

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

const val NS_GNC = "http://www.gnucash.org/XML/gnc"
const val NS_ACT = "http://www.gnucash.org/XML/act"
const val NS_TRN = "http://www.gnucash.org/XML/trn"
const val NS_SPLIT = "http://www.gnucash.org/XML/split"
const val NS_CMD = "http://www.gnucash.org/XML/cmdty"
const val NS_TS = "http://www.gnucash.org/XML/ts"
const val NS_SLOT = "http://www.gnucash.org/XML/slot"

data class Account(
    val id: String, var name: String, var type: String, var parentId: String?,
    var commoditySpace: String, var commodityId: String, var placeholder: Boolean,
    var hidden: Boolean, val el: Element
) {
    val isRoot get() = type == "ROOT"
}

data class Split(
    val id: String, var accountId: String, var value: BigDecimal, var quantity: BigDecimal,
    var memo: String, val el: Element
)

data class Txn(
    val id: String, var date: LocalDate, var description: String, var currency: String,
    val splits: MutableList<Split>, val el: Element
) {
    val simple: Boolean get() = splits.size == 2 && splits.any { it.value.signum() > 0 } && splits.any { it.value.signum() < 0 }
    val amount: BigDecimal get() = splits.maxOfOrNull { it.value.abs() } ?: BigDecimal.ZERO
}

fun parseRational(s: String?): BigDecimal {
    if (s.isNullOrBlank()) return BigDecimal.ZERO
    val t = s.trim()
    return if (t.contains('/')) {
        val (a, b) = t.split('/', limit = 2)
        if (b.toBigDecimal().signum() == 0) BigDecimal.ZERO
        else a.toBigDecimal().divide(b.toBigDecimal(), MathContext(20))
    } else t.toBigDecimal()
}

fun fmtRational(v: BigDecimal): String {
    val cents = v.setScale(2, java.math.RoundingMode.HALF_UP).movePointRight(2).toBigInteger()
    return "$cents/100"
}

fun Element.children(local: String): List<Element> {
    val out = mutableListOf<Element>()
    val nl = childNodes
    for (i in 0 until nl.length) {
        val n = nl.item(i)
        if (n is Element && (n.localName == local || n.tagName.endsWith(":$local") || n.tagName == local)) out.add(n)
    }
    return out
}
fun Element.child(local: String): Element? = children(local).firstOrNull()
fun Element.childText(local: String): String? = child(local)?.textContent?.trim()

class Book(val doc: Document, var gzipped: Boolean) {
    val accounts = LinkedHashMap<String, Account>()
    val txns = mutableListOf<Txn>()
    /** Latest price per (commodity, currency) from the book's price DB. */
    val prices = HashMap<Pair<String, String>, BigDecimal>()
    /** True only while in-memory edits have not been uploaded. Mutations go
     *  through markDirty(); a save clears it via markSaved(generation) only
     *  if nothing was edited after the snapshot it uploaded, so an edit made
     *  while a save was in flight can never be silently marked saved. */
    var dirty = false
        private set
    var editGeneration = 0
        private set
    fun markDirty() { dirty = true; editGeneration++ }
    fun markSaved(generation: Int) { if (editGeneration == generation) dirty = false }

    private val bookEl: Element get() = doc.documentElement.children("book").first()

    init { reload() }

    fun reload() {
        accounts.clear(); txns.clear(); prices.clear()
        for (el in bookEl.children("account")) {
            val id = el.childText("id") ?: continue
            val cmd = el.child("commodity")
            var placeholder = false; var hidden = false
            el.child("slots")?.children("slot")?.forEach { slot ->
                when (slot.childText("key")) {
                    "placeholder" -> placeholder = slot.childText("value") == "true"
                    "hidden" -> hidden = slot.childText("value") == "true"
                }
            }
            accounts[id] = Account(
                id, el.childText("name") ?: "", el.childText("type") ?: "ASSET",
                el.childText("parent"), cmd?.childText("space") ?: "CURRENCY",
                cmd?.childText("id") ?: "PHP", placeholder, hidden, el
            )
        }
        for (el in bookEl.children("transaction")) {
            val id = el.childText("id") ?: continue
            val dateStr = el.child("date-posted")?.childText("date") ?: continue
            val date = try { LocalDate.parse(dateStr.substring(0, 10)) } catch (e: Exception) { continue }
            val splits = mutableListOf<Split>()
            el.child("splits")?.children("split")?.forEach { sp ->
                splits.add(Split(
                    sp.childText("id") ?: guid(), sp.childText("account") ?: "",
                    parseRational(sp.childText("value")), parseRational(sp.childText("quantity")),
                    sp.childText("memo") ?: "", sp
                ))
            }
            txns.add(Txn(id, date, el.childText("description") ?: "",
                el.child("currency")?.childText("id") ?: "PHP", splits, el))
        }
        txns.sortWith(compareBy({ it.date }, { it.description.lowercase() }))
        // price DB: keep latest by date per commodity->currency
        val latest = HashMap<Pair<String, String>, Pair<String, BigDecimal>>()
        bookEl.child("pricedb")?.children("price")?.forEach { pr ->
            val com = pr.child("commodity")?.childText("id") ?: return@forEach
            val cur = pr.child("currency")?.childText("id") ?: return@forEach
            val date = pr.child("time")?.childText("date") ?: ""
            val value = parseRational(pr.childText("value"))
            if (value.signum() <= 0) return@forEach
            val key = com to cur
            if (latest[key] == null || date >= latest[key]!!.first) latest[key] = date to value
        }
        latest.forEach { (k, v) -> prices[k] = v.second }
    }

    fun guid() = UUID.randomUUID().toString().replace("-", "")

    fun fullName(a: Account): String {
        val parts = mutableListOf<String>()
        var cur: Account? = a
        var guard = 0
        while (cur != null && !cur.isRoot && guard++ < 20) {
            parts.add(0, cur.name)
            cur = cur.parentId?.let { accounts[it] }
        }
        return parts.joinToString(":")
    }

    fun childrenOf(id: String?) = accounts.values.filter { it.parentId == id && !it.isRoot }
    fun rootId(): String? = accounts.values.firstOrNull { it.isRoot }?.id
    fun descendants(id: String): Set<String> {
        val out = mutableSetOf(id)
        var frontier = listOf(id)
        while (frontier.isNotEmpty()) {
            val next = accounts.values.filter { it.parentId in frontier }.map { it.id }
            out.addAll(next); frontier = next
        }
        return out
    }

    /** Balance in the account's own commodity (sum of split quantities), optionally incl. descendants. */
    fun balance(id: String, inclDescendants: Boolean = false): BigDecimal {
        val ids = if (inclDescendants) descendants(id) else setOf(id)
        var sum = BigDecimal.ZERO
        for (t in txns) for (s in t.splits) if (s.accountId in ids) sum += s.quantity
        return sum
    }

    fun balancesByAccount(): Map<String, BigDecimal> {
        val m = HashMap<String, BigDecimal>()
        for (t in txns) for (s in t.splits) m[s.accountId] = (m[s.accountId] ?: BigDecimal.ZERO) + s.quantity
        return m
    }

    /** Rate to convert 1 unit of [from] into [to], via price DB (direct, inverse, or pivot). */
    fun rate(from: String, to: String): BigDecimal? {
        if (from == to) return BigDecimal.ONE
        prices[from to to]?.let { return it }
        prices[to to from]?.let { return BigDecimal.ONE.divide(it, MathContext(20)) }
        for (pivot in listOf("PHP", "BRL", "USD", "EUR")) {
            val a = rateDirect(from, pivot); val b = rateDirect(pivot, to)
            if (a != null && b != null) return a * b
        }
        return null
    }
    private fun rateDirect(from: String, to: String): BigDecimal? {
        if (from == to) return BigDecimal.ONE
        prices[from to to]?.let { return it }
        prices[to to from]?.let { return BigDecimal.ONE.divide(it, MathContext(20)) }
        return null
    }

    /** Subtree balance converted into [target] currency at latest prices.
     *  Securities are valued at market price; unpriceable commodities count 0. */
    fun subtreeValueIn(id: String, target: String, balances: Map<String, BigDecimal>): BigDecimal {
        var sum = BigDecimal.ZERO
        for (d in descendants(id)) {
            val a = accounts[d] ?: continue
            val qty = balances[d] ?: BigDecimal.ZERO
            if (qty.signum() == 0) continue
            val r = rate(a.commodityId, target) ?: continue
            sum += qty * r
        }
        return sum
    }

    fun txnsFor(id: String): List<Pair<Txn, Split>> =
        txns.flatMap { t -> t.splits.filter { it.accountId == id }.map { t to it } }
            .sortedByDescending { it.first.date }

    // ---------- editing ----------
    private fun setText(parent: Element, ns: String, prefix: String, local: String, text: String, attrs: Map<String, String> = emptyMap()): Element {
        var el = parent.child(local)
        if (el == null) {
            el = doc.createElementNS(ns, "$prefix:$local")
            parent.appendChild(el)
        }
        attrs.forEach { (k, v) -> el.setAttribute(k, v) }
        el.textContent = text
        return el
    }

    private fun newSplitEl(accountId: String, value: BigDecimal, memo: String): Element {
        val sp = doc.createElementNS(NS_TRN, "trn:split")
        setText(sp, NS_SPLIT, "split", "id", guid(), mapOf("type" to "guid"))
        if (memo.isNotBlank()) setText(sp, NS_SPLIT, "split", "memo", memo)
        setText(sp, NS_SPLIT, "split", "reconciled-state", "n")
        setText(sp, NS_SPLIT, "split", "value", fmtRational(value))
        setText(sp, NS_SPLIT, "split", "quantity", fmtRational(value))
        setText(sp, NS_SPLIT, "split", "account", accountId, mapOf("type" to "guid"))
        return sp
    }

    private fun dateEl(parent: Element, local: String, date: LocalDate, time: String = "10:59:00") {
        var wrap = parent.child(local)
        if (wrap == null) { wrap = doc.createElementNS(NS_TRN, "trn:$local"); parent.appendChild(wrap) }
        setText(wrap, NS_TS, "ts", "date", "$date $time +0800")
    }

    private fun updateCountData() {
        bookEl.children("count-data").forEach { cd ->
            when (cd.getAttribute("cd:type")) {
                "transaction" -> cd.textContent = txns.size.toString()
                "account" -> cd.textContent = accounts.size.toString()
            }
        }
    }

    /** Add or update a simple 2-split transaction. from = credited (-), to = debited (+). */
    fun upsertSimpleTxn(existing: Txn?, date: LocalDate, description: String, currency: String,
                        amount: BigDecimal, fromId: String, toId: String, memo: String = ""): Txn {
        if (existing == null) {
            val el = doc.createElementNS(NS_GNC, "gnc:transaction")
            el.setAttribute("version", "2.0.0")
            setText(el, NS_TRN, "trn", "id", guid(), mapOf("type" to "guid"))
            val cur = doc.createElementNS(NS_TRN, "trn:currency"); el.appendChild(cur)
            setText(cur, NS_CMD, "cmdty", "space", "CURRENCY")
            setText(cur, NS_CMD, "cmdty", "id", currency)
            dateEl(el, "date-posted", date)
            val now = LocalDateTime.now()
            val entered = doc.createElementNS(NS_TRN, "trn:date-entered"); el.appendChild(entered)
            setText(entered, NS_TS, "ts", "date",
                now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + " +0800")
            setText(el, NS_TRN, "trn", "description", description)
            val slots = doc.createElementNS(NS_TRN, "trn:slots"); el.appendChild(slots)
            val slot = doc.createElement("slot"); slots.appendChild(slot)
            setText(slot, NS_SLOT, "slot", "key", "date-posted")
            val valEl = doc.createElementNS(NS_SLOT, "slot:value"); valEl.setAttribute("type", "gdate"); slot.appendChild(valEl)
            val gd = doc.createElement("gdate"); gd.textContent = date.toString(); valEl.appendChild(gd)
            val splitsEl = doc.createElementNS(NS_TRN, "trn:splits"); el.appendChild(splitsEl)
            splitsEl.appendChild(newSplitEl(toId, amount, memo))
            splitsEl.appendChild(newSplitEl(fromId, amount.negate(), memo))
            bookEl.appendChild(el)
            reload(); markDirty(); updateCountData()
            return txns.last { it.description == description && it.date == date }
        } else {
            val el = existing.el
            setText(el, NS_TRN, "trn", "description", description)
            dateEl(el, "date-posted", date)
            el.child("slots")?.children("slot")?.firstOrNull { it.childText("key") == "date-posted" }
                ?.child("value")?.child("gdate")?.let { it.textContent = date.toString() }
            val pos = existing.splits.first { it.value.signum() > 0 }
            val neg = existing.splits.first { it.value.signum() < 0 }
            fun upd(s: Split, acc: String, v: BigDecimal) {
                setText(s.el, NS_SPLIT, "split", "account", acc, mapOf("type" to "guid"))
                setText(s.el, NS_SPLIT, "split", "value", fmtRational(v))
                // Only mirror quantity when it equalled value (plain currency split)
                if (s.quantity.compareTo(s.value) == 0) setText(s.el, NS_SPLIT, "split", "quantity", fmtRational(v))
                if (memo.isNotBlank()) setText(s.el, NS_SPLIT, "split", "memo", memo)
            }
            upd(pos, toId, amount); upd(neg, fromId, amount.negate())
            reload(); markDirty()
            return txns.first { it.id == existing.id }
        }
    }

    fun upsertSimpleTxnDescriptionOnly(t: Txn, date: LocalDate, description: String) {
        setText(t.el, NS_TRN, "trn", "description", description)
        dateEl(t.el, "date-posted", date)
        t.el.child("slots")?.children("slot")?.firstOrNull { it.childText("key") == "date-posted" }
            ?.child("value")?.child("gdate")?.let { it.textContent = date.toString() }
        reload(); markDirty()
    }

    fun deleteTxn(t: Txn) {
        t.el.parentNode?.removeChild(t.el)
        reload(); markDirty(); updateCountData()
    }

    fun setHidden(ids: Collection<String>, hidden: Boolean) {
        var changed = false
        for (id in ids) {
            val a = accounts[id] ?: continue
            if (a.hidden != hidden) changed = true
            a.hidden = hidden
            var slots = a.el.child("slots")
            if (slots == null) {
                slots = doc.createElementNS(NS_ACT, "act:slots")
                a.el.appendChild(slots)
            }
            var slot = slots.children("slot").firstOrNull { it.childText("key") == "hidden" }
            if (slot == null) {
                slot = doc.createElement("slot"); slots.appendChild(slot)
                val k = doc.createElementNS(NS_SLOT, "slot:key"); k.textContent = "hidden"; slot.appendChild(k)
                val v = doc.createElementNS(NS_SLOT, "slot:value"); v.setAttribute("type", "string"); slot.appendChild(v)
            }
            slot.child("value")?.textContent = if (hidden) "true" else "false"
        }
        if (changed) markDirty()
    }

    fun upsertAccount(existing: Account?, name: String, type: String, parentId: String?,
                      currency: String): Account {
        if (existing == null) {
            val el = doc.createElementNS(NS_GNC, "gnc:account")
            el.setAttribute("version", "2.0.0")
            setText(el, NS_ACT, "act", "name", name)
            val id = guid()
            setText(el, NS_ACT, "act", "id", id, mapOf("type" to "guid"))
            setText(el, NS_ACT, "act", "type", type)
            val cmd = doc.createElementNS(NS_ACT, "act:commodity"); el.appendChild(cmd)
            setText(cmd, NS_CMD, "cmdty", "space", "CURRENCY")
            setText(cmd, NS_CMD, "cmdty", "id", currency)
            setText(el, NS_ACT, "act", "commodity-scu", "100")
            if (parentId != null) setText(el, NS_ACT, "act", "parent", parentId, mapOf("type" to "guid"))
            // insert before first transaction to keep GnuCash's usual ordering
            val firstTxn = bookEl.children("transaction").firstOrNull()
            if (firstTxn != null) bookEl.insertBefore(el, firstTxn) else bookEl.appendChild(el)
            reload(); markDirty(); updateCountData()
            return accounts[id]!!
        } else {
            val el = existing.el
            setText(el, NS_ACT, "act", "name", name)
            if (!existing.isRoot) setText(el, NS_ACT, "act", "type", type)
            if (parentId != null && parentId != existing.id)
                setText(el, NS_ACT, "act", "parent", parentId, mapOf("type" to "guid"))
            reload(); markDirty()
            return accounts[existing.id]!!
        }
    }

    fun canDeleteAccount(a: Account): String? = when {
        a.isRoot -> "Root account"
        childrenOf(a.id).isNotEmpty() -> "Has sub-accounts"
        txns.any { t -> t.splits.any { it.accountId == a.id } } -> "Has transactions"
        else -> null
    }

    fun deleteAccount(a: Account) {
        a.el.parentNode?.removeChild(a.el)
        reload(); markDirty(); updateCountData()
    }

    fun serialize(): ByteArray {
        val out = ByteArrayOutputStream()
        val tf = TransformerFactory.newInstance()
        val tr = tf.newTransformer()
        tr.setOutputProperty(OutputKeys.ENCODING, "utf-8")
        tr.setOutputProperty(OutputKeys.INDENT, "yes")
        if (gzipped) {
            GZIPOutputStream(out).use { gz -> tr.transform(DOMSource(doc), StreamResult(gz)) }
        } else {
            tr.transform(DOMSource(doc), StreamResult(out))
        }
        return out.toByteArray()
    }

    companion object {
        fun parse(bytes: ByteArray): Book {
            val gz = bytes.size > 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()
            // Stream straight into the DOM parser: never materialise the
            // decompressed XML (10+ MB for a real book) as a second copy
            // next to the DOM — that doubled peak heap on refresh and
            // could OOM-crash the app while the old book was still held.
            val input = if (gz) GZIPInputStream(ByteArrayInputStream(bytes))
                        else ByteArrayInputStream(bytes)
            val f = DocumentBuilderFactory.newInstance()
            f.isNamespaceAware = true
            val doc = input.use { f.newDocumentBuilder().parse(it) }
            return Book(doc, gz)
        }
    }
}
