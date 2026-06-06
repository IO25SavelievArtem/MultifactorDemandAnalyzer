package com.artemsav.multifactordemandanalyzer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// Один сектор діаграми
data class PieSlice(val label: String, val value: Double, val color: Color)

// Заповнена кругова діаграма
@Composable
fun PieChart(slices: List<PieSlice>, modifier: Modifier = Modifier) {
    if (slices.isEmpty() || slices.all { it.value <= 0.0 }) return
    val total = slices.sumOf { it.value }.coerceAtLeast(0.001)
    Canvas(modifier = modifier) {
        val d  = minOf(size.width, size.height)
        val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
        val sz = Size(d, d)
        var start = -90f
        slices.forEach { s ->
            val sweep = (s.value / total * 360.0).toFloat()
            drawArc(color = s.color, startAngle = start, sweepAngle = sweep,
                useCenter = true, topLeft = tl, size = sz)
            start += sweep
        }
    }
}

// Кільцева (donut) діаграма - використовується там де треба показати розподіл категорій
@Composable
fun DonutChart(slices: List<PieSlice>, modifier: Modifier = Modifier) {
    if (slices.isEmpty() || slices.all { it.value <= 0.0 }) return
    val total = slices.sumOf { it.value }.coerceAtLeast(0.001)
    Canvas(modifier = modifier) {
        val d       = minOf(size.width, size.height)
        val strokeW = d * 0.30f          // товщина кільця - 30% діаметру
        val inner   = d - strokeW
        val tl      = Offset((size.width - inner) / 2f, (size.height - inner) / 2f)
        val sz      = Size(inner, inner)
        var start   = -90f
        slices.forEach { s ->
            val sweep = (s.value / total * 360.0).toFloat()
            drawArc(color = s.color, startAngle = start, sweepAngle = sweep,
                useCenter = false, topLeft = tl, size = sz, style = Stroke(strokeW))
            start += sweep
        }
    }
}

// Легенда: кольоровий кружок + підпис для кожного сектору
@Composable
fun PieLegend(slices: List<PieSlice>, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        slices.forEach { s ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Canvas(Modifier.size(10.dp)) { drawCircle(s.color) }
                Text(s.label, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}