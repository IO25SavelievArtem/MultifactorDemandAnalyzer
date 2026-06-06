package com.artemsav.multifactordemandanalyzer.data

import android.content.Context
import java.io.File
import java.time.YearMonth

object TrendCache {

    private fun file(context: Context) = File(UserContext.cacheDir(context), "trend_cache.csv")

    private fun read(context: Context): Pair<MutableSet<YearMonth>, MutableMap<YearMonth, Double>> {
        val f = file(context)
        if (!f.exists()) return mutableSetOf<YearMonth>() to mutableMapOf()

        val lines      = f.readLines()
        val dirty      = mutableSetOf<YearMonth>()
        val cached     = mutableMapOf<YearMonth, Double>()

        lines.forEach { line ->
            if (line.startsWith("DIRTY_MONTHS:")) {
                val part = line.removePrefix("DIRTY_MONTHS:").trim()
                if (part.isNotBlank()) {
                    part.split(",").forEach { s ->
                        runCatching { dirty.add(YearMonth.parse(s.trim())) }
                    }
                }
            } else if (line.isNotBlank()) {
                val parts = line.split(",")
                if (parts.size == 2) {
                    runCatching {
                        cached[YearMonth.parse(parts[0].trim())] = parts[1].trim().toDouble()
                    }
                }
            }
        }
        return dirty to cached
    }

    private fun write(context: Context, dirty: Set<YearMonth>, cached: Map<YearMonth, Double>) {
        val sb = StringBuilder()
        sb.appendLine("DIRTY_MONTHS:${dirty.joinToString(",")}")
        cached.entries.sortedBy { it.key }.forEach { (m, v) ->
            sb.appendLine("$m,%.2f".format(v))
        }
        file(context).writeText(sb.toString())
    }

    fun markDirty(context: Context, month: YearMonth) {
        val (dirty, cached) = read(context)
        dirty.add(month)
        write(context, dirty, cached)
    }

    fun getTrend(
        context: Context,
        months: List<YearMonth>,
        transactions: List<Transaction>
    ): Map<YearMonth, Double> {
        val (dirty, cached) = read(context)

        val toRecalc = months.filter { it in dirty || it !in cached }

        if (toRecalc.isNotEmpty()) {
            toRecalc.forEach { month ->
                val monthTx = transactions.filter { t ->
                    runCatching {
                        val ldt = java.time.LocalDateTime.parse(t.date,
                            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                        YearMonth.of(ldt.year, ldt.month) == month
                    }.getOrDefault(false)
                }
                var sale = 0.0
                monthTx.forEach { t ->
                    val qty  = t.amount.toDoubleOrNull() ?: return@forEach
                    val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
                    sale += sell * qty
                }
                cached[month] = sale
                dirty.remove(month)
            }
            write(context, dirty, cached)
        }

        return months.associateWith { cached[it] ?: 0.0 }
    }

    fun invalidateAll(context: Context) {
        file(context).delete()
    }
}