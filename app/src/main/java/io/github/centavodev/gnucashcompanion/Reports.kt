package io.github.centavodev.gnucashcompanion

import java.math.BigDecimal
import java.time.YearMonth

enum class ReportKind(val label: String) {
    INCOME_VS_EXPENSE("Income vs Expenses"),
    EXPENSE_CATEGORIES("Expenses by category"),
    INCOME_CATEGORIES("Income by category"),
    CUSTOM_ACCOUNTS("Custom accounts (monthly change)"),
    BALANCE_TREND("Account balance over time"),
    NET_WORTH("Net worth over time")
}

data class ReportConfig(
    var name: String = "Monthly report",
    var kind: ReportKind = ReportKind.INCOME_VS_EXPENSE,
    var currency: String = "PHP",
    var months: Int = 12,
    var topN: Int = 8,
    var cumulative: Boolean = false,
    var accountIds: List<String> = emptyList()
)

data class ReportResult(
    val months: List<YearMonth>,
    val seriesNames: List<String>,
    /** series -> per-month values */
    val values: List<List<BigDecimal>>
) {
    fun total(series: Int): BigDecimal = values[series].fold(BigDecimal.ZERO) { a, b -> a + b }
    /** Latest month's value — the right summary for cumulative series
     *  (net worth / balance trend), where summing months is meaningless. */
    fun latest(series: Int): BigDecimal = values[series].lastOrNull() ?: BigDecimal.ZERO
    fun summary(series: Int, cumulative: Boolean): BigDecimal =
        if (cumulative) latest(series) else total(series)
    fun toCsv(currency: String, cumulative: Boolean = false): String {
        val sb = StringBuilder()
        sb.append("Month,").append(seriesNames.joinToString(",") { "\"$it ($currency)\"" }).append("\n")
        months.forEachIndexed { i, m ->
            sb.append(m).append(",")
                .append(values.joinToString(",") { it[i].setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() })
                .append("\n")
        }
        sb.append(if (cumulative) "Latest," else "Total,")
            .append(values.indices.joinToString(",") {
                summary(it, cumulative).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
            }).append("\n")
        return sb.toString()
    }
}

object Reports {
    fun run(book: Book, cfg: ReportConfig): ReportResult {
        val end = YearMonth.now()
        val months = (cfg.months - 1 downTo 0).map { end.minusMonths(it.toLong()) }
        val idx = months.withIndex().associate { it.value to it.index }

        fun blank() = MutableList(months.size) { BigDecimal.ZERO }

        // Top-level category = child of the root-type account (e.g. Expenses:Food -> Food),
        // falling back to the account itself.
        fun categoryOf(a: Account): Account {
            var cur = a
            var guard = 0
            while (guard++ < 20) {
                val parent = cur.parentId?.let { book.accounts[it] } ?: return cur
                if (parent.isRoot) return cur
                val grand = parent.parentId?.let { book.accounts[it] }
                if (grand == null || grand.isRoot) return cur
                cur = parent
            }
            return cur
        }

        return when (cfg.kind) {
            ReportKind.INCOME_VS_EXPENSE -> {
                val income = blank(); val expense = blank()
                for (t in book.txns) {
                    if (t.currency != cfg.currency) continue
                    val i = idx[YearMonth.from(t.date)] ?: continue
                    for (s in t.splits) {
                        val a = book.accounts[s.accountId] ?: continue
                        when (a.type) {
                            "INCOME" -> income[i] += s.value.negate()
                            "EXPENSE" -> expense[i] += s.value
                        }
                    }
                }
                val net = months.indices.map { income[it] - expense[it] }
                ReportResult(months, listOf("Income", "Expenses", "Net"), listOf(income, expense, net))
            }
            ReportKind.EXPENSE_CATEGORIES, ReportKind.INCOME_CATEGORIES -> {
                val type = if (cfg.kind == ReportKind.EXPENSE_CATEGORIES) "EXPENSE" else "INCOME"
                val byCat = LinkedHashMap<String, MutableList<BigDecimal>>()
                for (t in book.txns) {
                    if (t.currency != cfg.currency) continue
                    val i = idx[YearMonth.from(t.date)] ?: continue
                    for (s in t.splits) {
                        val a = book.accounts[s.accountId] ?: continue
                        if (a.type != type) continue
                        val cat = categoryOf(a).name
                        val v = if (type == "EXPENSE") s.value else s.value.negate()
                        byCat.getOrPut(cat) { blank() }[i] += v
                    }
                }
                val sorted = byCat.entries.sortedByDescending { e -> e.value.fold(BigDecimal.ZERO) { a, b -> a + b } }
                val top = sorted.take(cfg.topN)
                val rest = sorted.drop(cfg.topN)
                val names = top.map { it.key }.toMutableList()
                val vals = top.map { it.value.toList() }.toMutableList()
                if (rest.isNotEmpty()) {
                    names.add("Other")
                    vals.add(months.indices.map { i -> rest.fold(BigDecimal.ZERO) { acc, e -> acc + e.value[i] } })
                }
                ReportResult(months, names, vals)
            }
            ReportKind.NET_WORTH -> {
                // Assets + liabilities (liability balances are negative),
                // own-currency accounts only; no invented FX conversion.
                val assetTypes = setOf("ASSET", "BANK", "CASH", "STOCK", "MUTUAL")
                val liabilityTypes = setOf("LIABILITY", "CREDIT")
                fun series(types: Set<String>): List<BigDecimal> {
                    val monthly = blank(); var opening = BigDecimal.ZERO
                    val start = months.first().atDay(1)
                    for (t in book.txns) for (sp in t.splits) {
                        val a = book.accounts[sp.accountId] ?: continue
                        if (a.type !in types || a.commodityId != cfg.currency) continue
                        if (t.date < start) opening += sp.quantity
                        else idx[YearMonth.from(t.date)]?.let { monthly[it] += sp.quantity }
                    }
                    var run = opening
                    return monthly.map { run += it; run }
                }
                val assets = series(assetTypes)
                val liabilities = series(liabilityTypes)
                val net = months.indices.map { assets[it] + liabilities[it] }
                ReportResult(months, listOf("Net worth", "Assets", "Liabilities"),
                    listOf(net, assets, liabilities))
            }
            ReportKind.CUSTOM_ACCOUNTS, ReportKind.BALANCE_TREND -> {
                val ids = cfg.accountIds.filter { book.accounts.containsKey(it) }
                val names = ids.map { book.accounts[it]!!.name }
                val vals = ids.map { id ->
                    val desc = book.descendants(id)
                    val monthly = blank()
                    var opening = BigDecimal.ZERO
                    val start = months.first().atDay(1)
                    for (t in book.txns) for (s in t.splits) {
                        if (s.accountId !in desc) continue
                        if (t.date < start) opening += s.quantity
                        else idx[YearMonth.from(t.date)]?.let { monthly[it] += s.quantity }
                    }
                    if (cfg.kind == ReportKind.BALANCE_TREND || cfg.cumulative) {
                        var run = opening
                        monthly.map { run += it; run }
                    } else monthly
                }
                ReportResult(months, names, vals)
            }
        }
    }
}
