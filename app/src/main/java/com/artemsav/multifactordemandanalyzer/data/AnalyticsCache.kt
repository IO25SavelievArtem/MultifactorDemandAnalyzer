package com.artemsav.multifactordemandanalyzer.data

import android.content.Context
import java.io.File

object AnalyticsCache {

    private fun abcFile(context: Context) = File(UserContext.cacheDir(context), "abc_cache.csv")

    fun saveAbcXyz(context: Context, entries: List<AbcXyzEntry>) {
        val sb = StringBuilder("ITEM_ID,ABC,XYZ,PROFIT_SHARE,TOTAL_PROFIT,CV\n")
        entries.forEach { e ->
            sb.appendLine("${e.item.itemId},${e.abcClass},${e.xyzClass},${e.profitShare},${e.totalProfit},${e.cv}")
        }
        abcFile(context).writeText(sb.toString())
    }

    fun loadAbcXyz(context: Context, items: List<Item>): List<AbcXyzEntry>? {
        val file = abcFile(context)
        if (!file.exists()) return null
        val itemMap = items.associateBy { it.itemId }
        return try {
            file.readLines().drop(1).filter { it.isNotBlank() }.mapNotNull { line ->
                val c = line.split(",")
                val item = itemMap[c.getOrElse(0) { "" }] ?: return@mapNotNull null
                AbcXyzEntry(
                    item        = item,
                    abcClass    = c.getOrElse(1) { "C" }.firstOrNull() ?: 'C',
                    xyzClass    = c.getOrElse(2) { "Z" }.firstOrNull() ?: 'Z',
                    profitShare = c.getOrElse(3) { "0" }.toDoubleOrNull() ?: 0.0,
                    totalProfit = c.getOrElse(4) { "0" }.toDoubleOrNull() ?: 0.0,
                    cv          = c.getOrElse(5) { "1" }.toDoubleOrNull() ?: 1.0
                )
            }
        } catch (_: Exception) { null }
    }

    private fun tagFile(context: Context) = File(UserContext.cacheDir(context), "tag_cache.csv")

    fun saveTagRegression(context: Context, tags: List<TagInfluence>) {
        val sb = StringBuilder()
        tags.forEach { t ->
            sb.appendLine("TAG,${t.tag},${t.coefficient}")
            t.pairEffects.forEach { (otherTag, effect) ->
                sb.appendLine("PAIR,$otherTag,$effect")
            }
            sb.appendLine("END")
        }
        tagFile(context).writeText(sb.toString())
    }

    fun loadTagRegression(context: Context): List<TagInfluence>? {
        val file = tagFile(context)
        if (!file.exists()) return null
        return try {
            val result  = mutableListOf<TagInfluence>()
            var tag     = ""
            var coeff   = 0.0
            val pairs   = mutableMapOf<String, Double>()

            file.readLines().forEach { line ->
                when {
                    line.startsWith("TAG,") -> {
                        val lastComma = line.lastIndexOf(',')
                        tag   = line.substring(4, lastComma)
                        coeff = line.substring(lastComma + 1).toDoubleOrNull() ?: 0.0
                        pairs.clear()
                    }
                    line.startsWith("PAIR,") -> {
                        val lastComma  = line.lastIndexOf(',')
                        val otherTag   = line.substring(5, lastComma)
                        val effect     = line.substring(lastComma + 1).toDoubleOrNull() ?: 0.0
                        pairs[otherTag] = effect
                    }
                    line.trimEnd() == "END" -> {
                        result.add(TagInfluence(tag, coeff, pairs.toMap()))
                    }
                }
            }
            result.ifEmpty { null }
        } catch (_: Exception) { null }
    }


    private fun salesForecastFile(context: Context, offset: Int) =
        File(UserContext.cacheDir(context), "sales_forecast_${offset}_cache.csv")

    fun saveSalesForecasts(context: Context, offset: Int, entries: List<SalesForecastEntry>) {
        val sb = StringBuilder("ITEM_ID,EXPECTED_QTY,EXPECTED_PROFIT\n")
        entries.forEach { sb.appendLine("${it.item.itemId},${it.expectedQty},${it.expectedProfit}") }
        salesForecastFile(context, offset).writeText(sb.toString())
    }

    fun loadSalesForecasts(context: Context, offset: Int, items: List<Item>): List<SalesForecastEntry>? {
        val file = salesForecastFile(context, offset)
        if (!file.exists()) return null
        val itemMap = items.associateBy { it.itemId }
        return try {
            file.readLines().drop(1).filter { it.isNotBlank() }.mapNotNull { line ->
                val c    = line.split(",")
                val item = itemMap[c.getOrElse(0) { "" }] ?: return@mapNotNull null
                SalesForecastEntry(
                    item           = item,
                    expectedQty    = c.getOrElse(1) { "0" }.toDoubleOrNull() ?: 0.0,
                    expectedProfit = c.getOrElse(2) { "0" }.toDoubleOrNull() ?: 0.0
                )
            }
        } catch (_: Exception) { null }
    }


    private fun priceItemFile(context: Context) =
        File(UserContext.cacheDir(context), "price_items_cache.csv")

    fun savePriceSensitivity(context: Context, entries: List<ItemPriceSensitivityEntry>) {
        val sb = StringBuilder("ITEM_ID,PROMO_SHARE,LABEL\n")
        entries.forEach { sb.appendLine("${it.item.itemId},${it.promoShareOfSales},${it.label.name}") }
        priceItemFile(context).writeText(sb.toString())
    }

    fun loadPriceSensitivity(context: Context, items: List<Item>): List<ItemPriceSensitivityEntry>? {
        val file = priceItemFile(context)
        if (!file.exists()) return null
        val itemMap = items.associateBy { it.itemId }
        return try {
            file.readLines().drop(1).filter { it.isNotBlank() }.mapNotNull { line ->
                val c    = line.split(",")
                val item = itemMap[c.getOrElse(0) { "" }] ?: return@mapNotNull null
                ItemPriceSensitivityEntry(
                    item              = item,
                    promoShareOfSales = c.getOrElse(1) { "0" }.toDoubleOrNull() ?: 0.0,
                    label             = runCatching { PriceSensitivityLabel.valueOf(c.getOrElse(2) { "" }) }
                        .getOrDefault(PriceSensitivityLabel.MIXED)
                )
            }
        } catch (_: Exception) { null }
    }


    private fun priceCustomerFile(context: Context) =
        File(UserContext.cacheDir(context), "price_customers_cache.csv")

    fun saveCustomerPriceSensitivity(context: Context, entries: List<CustomerPriceSensitivityEntry>) {
        val sb = StringBuilder("CUSTOMER_ID,PROMO_SHARE,TOTAL_SPEND,LABEL\n")
        entries.forEach { sb.appendLine("${it.customerId},${it.promoShareOfSpend},${it.totalSpend},${it.label.name}") }
        priceCustomerFile(context).writeText(sb.toString())
    }

    fun loadCustomerPriceSensitivity(
        context: Context,
        customerMap: Map<String, String>
    ): List<CustomerPriceSensitivityEntry>? {
        val file = priceCustomerFile(context)
        if (!file.exists()) return null
        return try {
            file.readLines().drop(1).filter { it.isNotBlank() }.map { line ->
                val c = line.split(",")
                val id = c.getOrElse(0) { "" }
                CustomerPriceSensitivityEntry(
                    customerId        = id,
                    customerName      = customerMap[id] ?: id,
                    promoShareOfSpend = c.getOrElse(1) { "0" }.toDoubleOrNull() ?: 0.0,
                    totalSpend        = c.getOrElse(2) { "0" }.toDoubleOrNull() ?: 0.0,
                    label             = runCatching { PriceSensitivityLabel.valueOf(c.getOrElse(3) { "" }) }
                        .getOrDefault(PriceSensitivityLabel.MIXED)
                )
            }
        } catch (_: Exception) { null }
    }


    private fun rfmFile(context: Context) = File(UserContext.cacheDir(context), "rfm_cache.csv")

    fun saveRfm(context: Context, entries: List<RFMEntry>) {
        val sb = StringBuilder("CUSTOMER_ID,RECENCY,FREQUENCY,MONETARY,R,F,M,SEGMENT\n")
        entries.forEach { e ->
            sb.appendLine("${e.customerId},${e.recencyDays},${e.frequency},${e.monetary}," +
                    "${e.rScore},${e.fScore},${e.mScore},${e.segment.name}")
        }
        rfmFile(context).writeText(sb.toString())
    }

    fun loadRfm(context: Context, customerMap: Map<String, String>): List<RFMEntry>? {
        val file = rfmFile(context)
        if (!file.exists()) return null
        return try {
            file.readLines().drop(1).filter { it.isNotBlank() }.map { line ->
                val c  = line.split(",")
                val id = c.getOrElse(0) { "" }
                RFMEntry(
                    customerId   = id,
                    customerName = customerMap[id] ?: id,
                    recencyDays  = c.getOrElse(1) { "0" }.toIntOrNull() ?: 0,
                    frequency    = c.getOrElse(2) { "0" }.toIntOrNull() ?: 0,
                    monetary     = c.getOrElse(3) { "0" }.toDoubleOrNull() ?: 0.0,
                    rScore       = c.getOrElse(4) { "1" }.toIntOrNull() ?: 1,
                    fScore       = c.getOrElse(5) { "1" }.toIntOrNull() ?: 1,
                    mScore       = c.getOrElse(6) { "1" }.toIntOrNull() ?: 1,
                    segment      = runCatching { RfmSegment.valueOf(c.getOrElse(7) { "" }) }
                        .getOrDefault(RfmSegment.HIBERNATING)
                )
            }
        } catch (_: Exception) { null }
    }


    fun invalidate(context: Context) {
        abcFile(context).delete()
        tagFile(context).delete()
        for (i in 0..2) salesForecastFile(context, i).delete()
        priceItemFile(context).delete()
        priceCustomerFile(context).delete()
        rfmFile(context).delete()
    }
}