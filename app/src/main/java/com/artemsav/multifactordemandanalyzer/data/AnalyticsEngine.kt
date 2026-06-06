package com.artemsav.multifactordemandanalyzer.data

import android.content.Context
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.sqrt


data class HomeAnalytics(
    val totalSale: Double,
    val totalCost: Double,
    val totalLaborCosts: Double,
    val totalProfit: Double,
    val trend: List<Pair<YearMonth, Double>>
)

data class BestPrice(
    val price: Double,
    val intensityRatio: Double
)

data class SeasonPoint(
    val month: Month,
    val value: Double,
    val forecastValue: Double,
    val isCurrentMonth: Boolean,
    val isForecast: Boolean
)

data class ItemAnalytics(
    val itemId: String,
    val integratedSellingPrice: Double,
    val integratedPurchasePrice: Double,
    val integratedMargin: Double,
    val avgMonthlyDemand: Double,
    val bestPrice: BestPrice?,
    val seasonality: List<SeasonPoint>,
    val frequentCoBuyers: List<Pair<String, Double>>,
    val trendPoints: List<Pair<YearMonth, Double>> = emptyList()
)

private data class TrendSeasonality(
    val intercept: Double,
    val slope: Double,
    val seasonIndices: Map<Month, Double>,
    val baseYM: YearMonth
)

data class AbcXyzEntry(
    val item: Item,
    val profitShare: Double,
    val totalProfit: Double,
    val cv: Double,
    val abcClass: Char,
    val xyzClass: Char
)

data class TagInfluence(
    val tag: String,
    val coefficient: Double,
    val pairEffects: Map<String, Double>
)

data class SalesForecastEntry(
    val item: Item,
    val expectedQty: Double,
    val expectedProfit: Double
)

enum class PriceSensitivityLabel { DEAL_HUNTER, MIXED, STABLE }

data class ItemPriceSensitivityEntry(
    val item: Item,
    val promoShareOfSales: Double,
    val label: PriceSensitivityLabel
)

data class CustomerPriceSensitivityEntry(
    val customerId: String,
    val customerName: String,
    val promoShareOfSpend: Double,
    val totalSpend: Double,
    val label: PriceSensitivityLabel
)

enum class RfmSegment(val label: String) {
    CHAMPIONS("Champions"),
    LOYAL("Loyal Customers"),
    POTENTIAL_LOYALIST("Potential Loyalists"),
    PROMISING("Promising"),
    NEW_CUSTOMER("New Customers"),
    NEED_ATTENTION("Need Attention"),
    ABOUT_TO_SLEEP("About to Sleep"),
    AT_RISK("At Risk"),
    CANT_LOSE("Can't Lose"),
    HIBERNATING("Hibernating")
}

data class RFMEntry(
    val customerId: String,
    val customerName: String,
    val recencyDays: Int,
    val frequency: Int,
    val monetary: Double,
    val rScore: Int,
    val fScore: Int,
    val mScore: Int,
    val segment: RfmSegment
)


object AnalyticsEngine {

    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun parseMonth(date: String): YearMonth? = runCatching {
        val ldt = LocalDateTime.parse(date, fmt)
        YearMonth.of(ldt.year, ldt.month)
    }.getOrNull()

    private fun parseDate(date: String): LocalDate? = runCatching {
        LocalDateTime.parse(date, fmt).toLocalDate()
    }.getOrNull()

    fun computeTrend(
        data: List<Pair<YearMonth, Double>>,
        windowSize: Int = 3
    ): List<Pair<YearMonth, Double>> {
        if (data.size < 2) return data
        val half = windowSize / 2
        return data.mapIndexed { i, (ym, _) ->
            val from = (i - half).coerceAtLeast(0)
            val to   = (i + half).coerceAtMost(data.size - 1)
            ym to data.subList(from, to + 1).map { it.second }.average()
        }
    }


    fun computeHomeAnalytics(
        context: Context,
        transactions: List<Transaction>,
        windowMonths: Int = 12
    ): HomeAnalytics {
        val currentMonth = YearMonth.now()

        val currentTx    = transactions.filter { parseMonth(it.date) == currentMonth }
        var sale = 0.0; var cost = 0.0
        currentTx.forEach { t ->
            val qty  = t.amount.toDoubleOrNull() ?: return@forEach
            val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            val buy  = t.purchasePrice.toDoubleOrNull() ?: return@forEach
            sale += sell * qty
            cost += buy * qty
        }

        val laborCosts = CsvStorage.loadEmployees(context)
            .sumOf { it.salary.toDoubleOrNull() ?: 0.0 }

        val profit = sale - cost - laborCosts

        val allMonths   = transactions.mapNotNull { parseMonth(it.date) }.toSortedSet().toList()
        val trendMonths = if (allMonths.size > windowMonths) allMonths.takeLast(windowMonths) else allMonths
        val trendMap    = TrendCache.getTrend(context, trendMonths, transactions)
        val trend       = trendMonths.map { it to (trendMap[it] ?: 0.0) }

        return HomeAnalytics(sale, cost, laborCosts, profit, trend)
    }


    fun computeItemAnalytics(
        itemId: String,
        transactions: List<Transaction>,
        allItems: List<Item>
    ): ItemAnalytics {
        val itemTx = transactions.filter { it.itemId == itemId }

        var sumSell = 0.0; var sumBuy = 0.0; var sumMargin = 0.0; var totalQty = 0.0
        itemTx.forEach { t ->
            val qty  = t.amount.toDoubleOrNull() ?: return@forEach
            val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            val buy  = t.purchasePrice.toDoubleOrNull() ?: return@forEach
            sumSell   += sell * qty; sumBuy += buy * qty
            sumMargin += (sell - buy) * qty; totalQty += qty
        }
        val intSell   = if (totalQty > 0) sumSell   / totalQty else 0.0
        val intCost   = if (totalQty > 0) sumBuy     / totalQty else 0.0
        val intMargin = if (totalQty > 0) sumMargin  / totalQty else 0.0

        val bestPrice = computeBestPrices(itemTx)

        val demandByYearMonth = mutableMapOf<YearMonth, Double>()
        itemTx.forEach { t ->
            val ym  = parseMonth(t.date) ?: return@forEach
            val qty = t.amount.toDoubleOrNull() ?: return@forEach
            demandByYearMonth[ym] = (demandByYearMonth[ym] ?: 0.0) + qty
        }
        val avgMonthlyDemand = if (demandByYearMonth.isNotEmpty())
            demandByYearMonth.values.sum() / demandByYearMonth.size else 0.0

        val seasonality = computeSeasonality(demandByYearMonth)

        val coBuyers = computeFrequentCoBuyers(itemId, transactions, allItems)

        return ItemAnalytics(itemId,
            intSell,
            intCost,
            intMargin,
            avgMonthlyDemand,
            bestPrice,
            seasonality,
            coBuyers,
            demandByYearMonth.toSortedMap().toList()
        )
    }

    private fun computeBestPrices(itemTx: List<Transaction>): BestPrice? {
        if (itemTx.isEmpty()) return null

        data class PriceStats(var totalQty: Double = 0.0, val dates: MutableSet<LocalDate> = mutableSetOf())
        val priceStats = mutableMapOf<Double, PriceStats>()

        itemTx.forEach { t ->
            val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            val qty  = t.amount.toDoubleOrNull() ?: return@forEach
            val date = parseDate(t.date) ?: return@forEach
            priceStats.getOrPut(sell) { PriceStats() }.also { it.totalQty += qty; it.dates.add(date) }
        }

        val intensities = priceStats.map { (price, stats) ->
            price to (stats.totalQty / stats.dates.size.coerceAtLeast(1))
        }

        val sorted   = intensities.sortedByDescending { it.second }
        val best     = sorted.first()
        val baseline = intensities.map { it.second }.average().coerceAtLeast(0.001)

        return BestPrice(
            price          = best.first,
            intensityRatio = best.second / baseline
        )
    }

    private fun decomposeTimeSeries(demandByYM: Map<YearMonth, Double>): TrendSeasonality {
        if (demandByYM.isEmpty()) return TrendSeasonality(0.0, 0.0, Month.entries.associateWith { 1.0 }, YearMonth.now())

        val sorted = demandByYM.toSortedMap()
        val firstYM = sorted.firstKey()

        var sumX = 0.0; var sumY = 0.0; var sumXY = 0.0; var sumX2 = 0.0
        val n = sorted.size

        val dataPoints = sorted.map { (ym, y) ->
            val x = ((ym.year - firstYM.year) * 12 + (ym.monthValue - firstYM.monthValue)).toDouble()
            sumX += x; sumY += y; sumXY += x * y; sumX2 += x * x
            Triple(ym, x, y)
        }

        val denominator = n * sumX2 - sumX * sumX
        val slope = if (denominator == 0.0) 0.0 else (n * sumXY - sumX * sumY) / denominator
        val intercept = if (n > 0) (sumY - slope * sumX) / n else 0.0

        val byCalMonth = mutableMapOf<Month, MutableList<Double>>()
        dataPoints.forEach { (ym, x, y) ->
            val trendVal = (intercept + slope * x).coerceAtLeast(0.001)
            byCalMonth.getOrPut(ym.month) { mutableListOf() }.add(y / trendVal)
        }

        val rawIndex = Month.entries.associateWith { m -> byCalMonth[m]?.average() ?: 1.0 }
        val meanIndex = rawIndex.values.average().coerceAtLeast(0.001)
        val seasonIndices = rawIndex.mapValues { it.value / meanIndex }

        return TrendSeasonality(intercept, slope, seasonIndices, firstYM)
    }

    private fun computeSeasonality(demandByYearMonth: Map<YearMonth, Double>): List<SeasonPoint> {
        if (demandByYearMonth.isEmpty()) return emptyList()

        val currentYM = YearMonth.now()
        val nextYM    = currentYM.plusMonths(1)

        val history = demandByYearMonth.filterKeys { it != currentYM }
        if (history.isEmpty()) return emptyList()

        val decomp = decomposeTimeSeries(history)

        val allYMs = history.keys.sorted()
        val window = if (allYMs.size > 10) allYMs.takeLast(10) else allYMs

        val result = mutableListOf<SeasonPoint>()

        window.forEach { ym ->
            result.add(SeasonPoint(
                month          = ym.month,
                value          = decomp.seasonIndices[ym.month] ?: 1.0,
                forecastValue  = 0.0,
                isCurrentMonth = false,
                isForecast     = false
            ))
        }

        val expectedIndex = decomp.seasonIndices[currentYM.month] ?: 1.0
        val actualDemand  = demandByYearMonth[currentYM] ?: 0.0
        val currentX = ((currentYM.year - decomp.baseYM.year) * 12 + (currentYM.monthValue - decomp.baseYM.monthValue)).toDouble()
        val trendCurrent = (decomp.intercept + decomp.slope * currentX).coerceAtLeast(0.001)
        val actualNorm = actualDemand / trendCurrent

        result.add(SeasonPoint(
            month          = currentYM.month,
            value          = actualNorm,
            forecastValue  = expectedIndex,
            isCurrentMonth = true,
            isForecast     = false
        ))

        result.add(SeasonPoint(
            month          = nextYM.month,
            value          = 0.0,
            forecastValue  = decomp.seasonIndices[nextYM.month] ?: 1.0,
            isCurrentMonth = false,
            isForecast     = true
        ))

        return result
    }

    private fun computeFrequentCoBuyers(
        itemId: String,
        transactions: List<Transaction>,
        allItems: List<Item>
    ): List<Pair<String, Double>> {
        val byTime = mutableMapOf<String, MutableList<String>>()
        transactions.forEach { t ->
            byTime.getOrPut(t.date) { mutableListOf() }.add(t.itemId)
        }

        val coCount = mutableMapOf<String, Int>()
        val ourTimes = transactions.filter { it.itemId == itemId }.map { it.date }.toSet()

        ourTimes.forEach { time ->
            byTime[time]?.forEach { coItemId ->
                if (coItemId != itemId) {
                    coCount[coItemId] = (coCount[coItemId] ?: 0) + 1
                }
            }
        }

        val totalOurTx = ourTimes.size.coerceAtLeast(1)
        val nameMap    = allItems.associate { it.itemId to it.name }

        return coCount.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (id, count) ->
                val name = nameMap[id] ?: id
                name to count.toDouble() / totalOurTx
            }
            .filter { it.second >= 0.05 }
    }


    fun computeSalesForecasts(
        items: List<Item>,
        transactions: List<Transaction>,
        monthOffset: Int
    ): List<SalesForecastEntry> {
        if (items.isEmpty()) return emptyList()
        val targetYM  = YearMonth.now().plusMonths(monthOffset.toLong() + 1)
        val result    = mutableListOf<SalesForecastEntry>()

        items.forEach { item ->
            val demandByYM = mutableMapOf<YearMonth, Double>()
            transactions.filter { it.itemId == item.itemId }.forEach { t ->
                val ym  = parseMonth(t.date) ?: return@forEach
                val qty = t.amount.toDoubleOrNull() ?: return@forEach
                demandByYM[ym] = (demandByYM[ym] ?: 0.0) + qty
            }
            if (demandByYM.isEmpty()) return@forEach

            val decomp = decomposeTimeSeries(demandByYM)

            val targetX = ((targetYM.year - decomp.baseYM.year) * 12 + (targetYM.monthValue - decomp.baseYM.monthValue)).toDouble()
            val trendFuture = (decomp.intercept + decomp.slope * targetX).coerceAtLeast(0.0)

            val seasonIndex = decomp.seasonIndices[targetYM.month] ?: 1.0

            val expectedQty = trendFuture * seasonIndex

            var sumMargin = 0.0; var totalQty = 0.0
            transactions.filter { it.itemId == item.itemId }.forEach { t ->
                val qty  = t.amount.toDoubleOrNull() ?: return@forEach
                val sell = t.sellingPrice.toDoubleOrNull() ?: return@forEach
                val buy  = t.purchasePrice.toDoubleOrNull() ?: return@forEach
                sumMargin += (sell - buy) * qty
                totalQty  += qty
            }
            val avgMargin      = if (totalQty > 0) sumMargin / totalQty else 0.0
            val expectedProfit = expectedQty * avgMargin

            result.add(SalesForecastEntry(item, expectedQty, expectedProfit))
        }
        return result.sortedByDescending { it.expectedProfit }
    }


    fun computeAbcXyz(
        items: List<Item>,
        transactions: List<Transaction>
    ): List<AbcXyzEntry> {
        if (items.isEmpty()) return emptyList()

        val globalMonthlyTotal: Map<YearMonth, Double> = run {
            val raw = mutableMapOf<YearMonth, Double>()
            transactions.forEach { t ->
                val ym  = parseMonth(t.date) ?: return@forEach
                val qty = t.amount.toDoubleOrNull() ?: return@forEach
                raw[ym] = (raw[ym] ?: 0.0) + qty
            }
            val maxV = raw.values.maxOrNull()?.coerceAtLeast(0.001) ?: 0.001
            raw.mapValues { it.value / maxV }
        }

        data class ItemStats(
            var totalProfit: Double = 0.0,
            val monthlyDemand: MutableMap<YearMonth, Double> = mutableMapOf()
        )

        val statsMap = items.associate { it.itemId to ItemStats() }

        transactions.forEach { t ->
            val stats = statsMap[t.itemId] ?: return@forEach
            val qty   = t.amount.toDoubleOrNull() ?: return@forEach
            val sell  = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            val buy   = t.purchasePrice.toDoubleOrNull() ?: return@forEach
            val ym    = parseMonth(t.date) ?: return@forEach
            stats.totalProfit += (sell - buy) * qty
            stats.monthlyDemand[ym] = (stats.monthlyDemand[ym] ?: 0.0) + qty
        }

        val totalProfit = statsMap.values.sumOf { it.totalProfit }.coerceAtLeast(0.001)

        val sorted = items.sortedByDescending { statsMap[it.itemId]?.totalProfit ?: 0.0 }

        var cumulative = 0.0
        val entries = sorted.map { item ->
            val stats  = statsMap[item.itemId] ?: ItemStats()
            val profit = stats.totalProfit
            val share  = profit / totalProfit
            cumulative += share

            val abcClass = when {
                cumulative - share < 0.80 -> 'A'
                cumulative - share < 0.95 -> 'B'
                else                      -> 'C'
            }

            val normalizedDemands = stats.monthlyDemand.entries.mapNotNull { (ym, qty) ->
                val trendFactor = globalMonthlyTotal[ym] ?: return@mapNotNull null
                if (trendFactor > 0.05) qty / trendFactor else null
            }

            val cv = if (normalizedDemands.size >= 3) {
                val mean = normalizedDemands.average()
                val std  = sqrt(normalizedDemands.sumOf { (it - mean) * (it - mean) } / normalizedDemands.size)
                if (mean > 0) std / mean else 1.0
            } else 1.0

            val xyzClass = when {
                cv < 0.30 -> 'X'
                cv < 0.65 -> 'Y'
                else      -> 'Z'
            }

            AbcXyzEntry(item, share, profit, cv, abcClass, xyzClass)
        }
        return entries
    }

    fun computeTagRegression(
        items: List<Item>,
        transactions: List<Transaction>
    ): List<TagInfluence> {
        if (items.isEmpty()) return emptyList()

        val allMonths = transactions.mapNotNull { parseMonth(it.date) }.toSortedSet()
        val mCount    = allMonths.size.coerceAtLeast(1)

        val demandMap = mutableMapOf<String, Double>()
        transactions.forEach { t ->
            val qty = t.amount.toDoubleOrNull() ?: return@forEach
            demandMap[t.itemId] = (demandMap[t.itemId] ?: 0.0) + qty
        }
        val Y = items.map { (demandMap[it.itemId] ?: 0.0) / mCount }

        val allTags = items.flatMap { it.itemTags.split(",").map { t -> t.trim() } }
            .filter { it.isNotBlank() }.distinct().sorted()
        val p = allTags.size

        val n    = items.size
        val cols = 1 + p + p * (p - 1) / 2

        val X = Array(n) { DoubleArray(cols) }
        items.forEachIndexed { row, item ->
            val tags = item.itemTags.split(",").map { it.trim() }.toSet()
            val xi   = DoubleArray(p) { tagIdx -> if (allTags[tagIdx] in tags) 1.0 else 0.0 }
            X[row][0] = 1.0
            for (i in 0 until p) X[row][1 + i] = xi[i]
            var col = 1 + p
            for (i in 0 until p) for (j in i + 1 until p) {
                X[row][col++] = xi[i] * xi[j]
            }
        }

        val omega = leastSquares(X, Y.toDoubleArray(), n, cols)

        val pairCoeffs = mutableMapOf<Pair<Int,Int>, Double>()
        var col = 1 + p
        for (i in 0 until p) for (j in i + 1 until p) {
            pairCoeffs[i to j] = omega[col++]
        }

        val tagInfluences = allTags.mapIndexed { i, tag ->
            val linearCoeff = omega[1 + i]

            val pairEffects = allTags.mapIndexedNotNull { j, otherTag ->
                if (j == i) return@mapIndexedNotNull null
                val coeff = if (i < j) pairCoeffs[i to j] else pairCoeffs[j to i]
                coeff?.let { otherTag to it }
            }.toMap()

            TagInfluence(tag, linearCoeff, pairEffects)
        }.sortedByDescending { Math.abs(it.coefficient) }
        return tagInfluences
    }

    private fun leastSquares(X: Array<DoubleArray>, Y: DoubleArray, n: Int, p: Int): DoubleArray {
        val lambda = 0.001
        val XtX = Array(p) { DoubleArray(p) }
        for (i in 0 until p) for (j in 0 until p)
            for (k in 0 until n) XtX[i][j] += X[k][i] * X[k][j]
        for (i in 0 until p) XtX[i][i] += lambda
        val XtY = DoubleArray(p)
        for (i in 0 until p) for (k in 0 until n) XtY[i] += X[k][i] * Y[k]
        return gaussianElimination(XtX, XtY, p)
    }

    private fun gaussianElimination(A: Array<DoubleArray>, b: DoubleArray, n: Int): DoubleArray {
        val a = Array(n) { i -> A[i].copyOf() + doubleArrayOf(b[i]) }
        for (col in 0 until n) {
            var maxRow = col
            for (row in col + 1 until n)
                if (Math.abs(a[row][col]) > Math.abs(a[maxRow][col])) maxRow = row
            val tmp = a[col]; a[col] = a[maxRow]; a[maxRow] = tmp
            val pivot = a[col][col]
            if (Math.abs(pivot) < 1e-12) continue
            for (row in col + 1 until n) {
                val factor = a[row][col] / pivot
                for (k in col..n) a[row][k] -= factor * a[col][k]
            }
        }
        val x = DoubleArray(n)
        for (i in n - 1 downTo 0) {
            x[i] = a[i][n]
            for (j in i + 1 until n) x[i] -= a[i][j] * x[j]
            x[i] /= a[i][i].let { if (Math.abs(it) < 1e-12) 1.0 else it }
        }
        return x
    }


    private fun medianPriceByItem(transactions: List<Transaction>): Map<String, Double> {
        val pricesByItem = mutableMapOf<String, MutableList<Double>>()
        transactions.forEach { t ->
            val price = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            pricesByItem.getOrPut(t.itemId) { mutableListOf() }.add(price)
        }
        return pricesByItem.mapValues { (_, prices) -> prices.sorted()[prices.size / 2] }
    }

    private fun isPromo(price: Double, median: Double) = price < median * 0.95

    private fun sensitivityLabel(promoShare: Double) = when {
        promoShare > 0.60 -> PriceSensitivityLabel.DEAL_HUNTER
        promoShare < 0.10 -> PriceSensitivityLabel.STABLE
        else              -> PriceSensitivityLabel.MIXED
    }

    fun computeItemPriceSensitivity(
        items: List<Item>,
        transactions: List<Transaction>
    ): List<ItemPriceSensitivityEntry> {
        if (items.isEmpty()) return emptyList()
        val medians = medianPriceByItem(transactions)
        val itemPriceSensitivities = items.mapNotNull { item ->
            val itemTx  = transactions.filter { it.itemId == item.itemId }
            if (itemTx.isEmpty()) return@mapNotNull null
            val median  = medians[item.itemId] ?: return@mapNotNull null
            val totalQ  = itemTx.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
            val promoQ  = itemTx
                .filter { isPromo(it.sellingPrice.toDoubleOrNull() ?: median, median) }
                .sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
            val share   = if (totalQ > 0) promoQ / totalQ else 0.0
            ItemPriceSensitivityEntry(item, share, sensitivityLabel(share))
        }.sortedByDescending { it.promoShareOfSales }
        return itemPriceSensitivities
    }

    fun computeCustomerPriceSensitivity(
        transactions: List<Transaction>,
        customers: List<Customer>
    ): List<CustomerPriceSensitivityEntry> {
        if (transactions.isEmpty() || customers.isEmpty()) return emptyList()
        val medians     = medianPriceByItem(transactions)
        val customerMap = customers.associateBy { it.customerId }

        data class Spend(var total: Double = 0.0, var promo: Double = 0.0)
        val spendMap = mutableMapOf<String, Spend>()

        transactions.forEach { t ->
            if (t.customerId.isBlank()) return@forEach
            val qty    = t.amount.toDoubleOrNull() ?: return@forEach
            val price  = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            val median = medians[t.itemId] ?: price
            val spend  = price * qty
            val s      = spendMap.getOrPut(t.customerId) { Spend() }
            s.total += spend
            if (isPromo(price, median)) s.promo += spend
        }

        val customerPriceSensitivities = spendMap.mapNotNull { (customerId, s) ->
            if (s.total <= 0) return@mapNotNull null
            val share = s.promo / s.total
            CustomerPriceSensitivityEntry(
                customerId        = customerId,
                customerName      = customerMap[customerId]?.name ?: customerId,
                promoShareOfSpend = share,
                totalSpend        = s.total,
                label             = sensitivityLabel(share)
            )
        }.sortedByDescending { it.promoShareOfSpend }
        return customerPriceSensitivities
    }


    fun computeRFM(
        transactions: List<Transaction>,
        customers: List<Customer>
    ): List<RFMEntry> {
        if (transactions.isEmpty() || customers.isEmpty()) return emptyList()
        val customerMap = customers.associateBy { it.customerId }

        data class Stats(
            var lastDate: LocalDate = LocalDate.MIN,
            val dates: MutableSet<LocalDate> = mutableSetOf(),
            var totalSpend: Double = 0.0
        )
        val statsMap = mutableMapOf<String, Stats>()

        transactions.forEach { t ->
            if (t.customerId.isBlank()) return@forEach
            val date  = parseDate(t.date) ?: return@forEach
            val qty   = t.amount.toDoubleOrNull() ?: return@forEach
            val sell  = t.sellingPrice.toDoubleOrNull() ?: return@forEach
            val s     = statsMap.getOrPut(t.customerId) { Stats() }
            if (date.isAfter(s.lastDate)) s.lastDate = date
            s.dates.add(date)
            s.totalSpend += sell * qty
        }

        val latestTxDate = statsMap.values.maxOfOrNull { it.lastDate } ?: LocalDate.now()
        val referenceDate = if (latestTxDate.isAfter(LocalDate.now())) latestTxDate else LocalDate.now()


        data class Raw(val id: String, val recency: Int, val freq: Int, val monetary: Double)
        val raw = statsMap.map { (id, s) ->
            Raw(id, (referenceDate.toEpochDay() - s.lastDate.toEpochDay()).toInt(), s.dates.size, s.totalSpend)
        }
        if (raw.isEmpty()) return emptyList()

        fun score(values: List<Double>, higherIsBetter: Boolean): IntArray {
            val idx    = values.indices.sortedBy { if (higherIsBetter) values[it] else -values[it] }
            val scores = IntArray(values.size)
            idx.forEachIndexed { rank, origIdx -> scores[origIdx] = rank * 5 / values.size + 1 }
            return scores
        }

        val rScores = score(raw.map { it.recency.toDouble() }, higherIsBetter = false)
        val fScores = score(raw.map { it.freq.toDouble() },    higherIsBetter = true)
        val mScores = score(raw.map { it.monetary },           higherIsBetter = true)

        fun segment(r: Int, f: Int, m: Int) = when {
            r == 5 && f+m <= 3        -> RfmSegment.NEW_CUSTOMER
            r == 4 && f+m == 1        -> RfmSegment.NEW_CUSTOMER
            r >= 4 && f+m <= 4        -> RfmSegment.PROMISING
            r >= 4 && f+m >= 9        -> RfmSegment.CHAMPIONS
            r >= 3 && f+m <= 6        -> RfmSegment.POTENTIAL_LOYALIST
            r >= 3 && f+m >= 7        -> RfmSegment.LOYAL
            r == 2 && f+m <= 4        -> RfmSegment.NEED_ATTENTION
            r == 2 && f+m <= 6        -> RfmSegment.AT_RISK
            r == 2 && f+m <= 8        -> RfmSegment.ABOUT_TO_SLEEP
            r == 2 && f+m >= 9        -> RfmSegment.CANT_LOSE
            r == 1 && f+m >= 8       -> RfmSegment.CANT_LOSE
            r == 1 && f+m >= 6        -> RfmSegment.ABOUT_TO_SLEEP
            else                    -> RfmSegment.HIBERNATING
        }

        val result = raw.mapIndexed { i, entry ->
            val r = rScores[i]; val f = fScores[i]; val m = mScores[i]
            RFMEntry(
                customerId   = entry.id,
                customerName = customerMap[entry.id]?.name ?: entry.id,
                recencyDays  = entry.recency,
                frequency    = entry.freq,
                monetary     = entry.monetary,
                rScore = r, fScore = f, mScore = m,
                segment = segment(r, f, m)
            )
        }.sortedByDescending { it.rScore + it.fScore + it.mScore }
        return result
    }
}