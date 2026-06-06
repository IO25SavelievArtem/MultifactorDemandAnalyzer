package com.artemsav.multifactordemandanalyzer.pages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artemsav.multifactordemandanalyzer.data.AnalyticsCache
import com.artemsav.multifactordemandanalyzer.data.AnalyticsEngine
import com.artemsav.multifactordemandanalyzer.data.CsvStorage
import com.artemsav.multifactordemandanalyzer.data.TagInfluence

@Composable
fun TagAnalysisContent() {
    val context = LocalContext.current

    val tagsState = produceState<List<TagInfluence>?>(initialValue = null) {
        val cached = AnalyticsCache.loadTagRegression(context)
        if (cached != null) {
            value = cached
        } else {
            val items    = CsvStorage.loadItems(context)
            val tx       = CsvStorage.loadTransactions(context)
            val computed = AnalyticsEngine.computeTagRegression(items, tx)
            AnalyticsCache.saveTagRegression(context, computed)
            value = computed
        }
    }

    val tags = tagsState.value

    if (tags == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator()
                Text("Running regression analysis...", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val maxEffect = tags.maxOfOrNull { tag ->
        val best  = tag.pairEffects.maxOfOrNull { it.value } ?: 0.0
        val worst = tag.pairEffects.minOfOrNull { it.value } ?: 0.0
        maxOf(kotlin.math.abs(tag.coefficient + best), kotlin.math.abs(tag.coefficient + worst))
    }?.coerceAtLeast(0.001) ?: 1.0

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)) {
                    TagEffectChart(tags = tags, maxEffect = maxEffect)
                }
            }
            items(tags) { tag -> TagInfluenceCard(tag, maxEffect) }
        }
    }
}


@Composable
private fun TagEffectChart(tags: List<TagInfluence>, maxEffect: Double) {
    val sortedPos = tags
        .sortedByDescending { tag ->
            tag.coefficient + (tag.pairEffects.maxOfOrNull { it.value } ?: 0.0)
        }
        .take(2)

    val sortedNeg = tags
        .sortedBy { tag ->
            tag.coefficient + (tag.pairEffects.minOfOrNull { it.value } ?: 0.0)
        }
        .take(2)

    val displayed = sortedPos + sortedNeg
    if (displayed.isEmpty()) return

    val barPos  = MaterialTheme.colorScheme.primary
    val barNeg  = MaterialTheme.colorScheme.error
    val bgColor = MaterialTheme.colorScheme.surfaceVariant
    val textClr = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Most Influential Tags", style = MaterialTheme.typography.labelMedium, color = textClr)

        Text("▲ Best potential", style = MaterialTheme.typography.labelSmall, color = barPos)
        sortedPos.forEach { tag ->
            val bestEntry  = tag.pairEffects.maxByOrNull { it.value }
            val bestEffect = bestEntry?.value ?: 0.0
            val total      = tag.coefficient + bestEffect
            val fraction   = (kotlin.math.abs(total) / maxEffect).toFloat().coerceIn(0f, 1f)
            ChartRow(tag.tag, bestEntry?.key, total, fraction, barPos, bgColor)
        }

        Text("▼ Worst potential", style = MaterialTheme.typography.labelSmall, color = barNeg)
        sortedNeg.forEach { tag ->
            val worstEntry  = tag.pairEffects.minByOrNull { it.value }
            val worstEffect = worstEntry?.value ?: 0.0
            val total       = tag.coefficient + worstEffect
            val fraction    = (kotlin.math.abs(total) / maxEffect).toFloat().coerceIn(0f, 1f)
            ChartRow(tag.tag, worstEntry?.key, total, fraction, barNeg, bgColor)
        }
    }
}

@Composable
private fun ChartRow(
    label: String,
    pairTag: String?,
    total: Double,
    fraction: Float,
    barColor: androidx.compose.ui.graphics.Color,
    bgColor: androidx.compose.ui.graphics.Color
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.width(80.dp)) {
            Text(label,
                style    = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            if (pairTag != null) {
                Text("+$pairTag",
                    style    = MaterialTheme.typography.labelSmall,
                    color    = barColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.weight(1f).height(12.dp)) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                drawRect(bgColor)
                drawRect(barColor,
                    size = androidx.compose.ui.geometry.Size(size.width * fraction, size.height))
            }
        }
        Text("%+.1f s/m".format(total),
            style    = MaterialTheme.typography.bodySmall,
            color    = barColor,
            modifier = Modifier.width(44.dp))
    }
}


@Composable
fun TagInfluenceCard(tag: TagInfluence, maxEffect: Double) {
    val bestPair  = tag.pairEffects.maxByOrNull { it.value }
    val worstPair = tag.pairEffects.minByOrNull { it.value }
    val averagePair = if (tag.pairEffects.isEmpty()) 0.0
                      else tag.pairEffects.values.average()
    val total       = tag.coefficient + averagePair
    val isPositive  = total >= 0
    val barColor    = if (isPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val barFraction = (kotlin.math.abs(total) / maxEffect).toFloat().coerceIn(0f, 1f)

    val effectLabel = when {
        kotlin.math.abs(total) / maxEffect > 0.66 -> if (isPositive) "Strong positive" else "Strong negative"
        kotlin.math.abs(total) / maxEffect > 0.33 -> if (isPositive) "Moderate positive" else "Moderate negative"
        else                                       -> if (isPositive) "Weak positive"     else "Weak negative"
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tag.tag, style = MaterialTheme.typography.bodyMedium)
                Text(effectLabel, style = MaterialTheme.typography.bodySmall, color = barColor)
            }
            Box(Modifier
                .fillMaxWidth()
                .height(6.dp)) {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    drawRect(androidx.compose.ui.graphics.Color.LightGray, size = size)
                    drawRect(barColor,
                        size = androidx.compose.ui.geometry.Size(size.width * barFraction, size.height))
                }
            }
            Column(Modifier.fillMaxWidth()) {
                EffectRow(
                    "Direct: ",
                    tag.coefficient,
                    MaterialTheme.colorScheme.onSurfaceVariant
                )
                EffectRow(
                    "Average combination: ",
                    averagePair,
                    MaterialTheme.colorScheme.onSurfaceVariant
                )
                bestPair?.let {
                    PairEffectRow(
                        label  = "Best pair: ",
                        pair  = bestPair,
                        color  = MaterialTheme.colorScheme.primary
                    )
                }
                worstPair?.let {
                    PairEffectRow(
                        label  = "Worst pair: ",
                        pair  = worstPair,
                        color  = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun EffectRow(
    label: String,
    value: Double,
    color: androidx.compose.ui.graphics.Color
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style    = MaterialTheme.typography.bodySmall,
            color    = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            "%+.2f sales per month".format(value),
            style = MaterialTheme.typography.bodySmall,
            color = color
        )
    }
}

@Composable
private fun PairEffectRow(
    label: String,
    pair: Map.Entry<String, Double>,
    color: androidx.compose.ui.graphics.Color
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style    = MaterialTheme.typography.bodySmall,
            color    = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            pair.key,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            "%+.2f sales per month".format(pair.value),
            style = MaterialTheme.typography.bodySmall,
            color = color
        )
    }
}