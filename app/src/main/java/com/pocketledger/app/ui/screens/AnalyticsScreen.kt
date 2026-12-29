package com.pocketledger.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pocketledger.app.core.DateUtil
import com.pocketledger.app.core.MoneyMath
import com.pocketledger.app.ui.theme.CalmAmber
import com.pocketledger.app.ui.theme.SoftGreen
import com.pocketledger.app.ui.theme.tnum
import com.pocketledger.app.ui.viewmodel.DashboardSnapshot
import kotlin.math.max

@Composable
fun AnalyticsScreen(
    snapshot: DashboardSnapshot,
    currencyCode: String,
    hideBalances: Boolean
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Analytics · ${DateUtil.monthDisplay(snapshot.monthIso)}", style = MaterialTheme.typography.headlineSmall)
        }

        // High-signal ratios row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiMiniCard(
                    modifier = Modifier.weight(1f),
                    label = "SAVINGS RATE",
                    value = "${snapshot.savingsRatePct}%",
                    subtitle = if (snapshot.incomeMinor > 0) "of monthly income" else "Add income to track"
                )
                KpiMiniCard(
                    modifier = Modifier.weight(1f),
                    label = "DAILY AVERAGE",
                    value = MoneyMath.formatMinor(snapshot.dailyAvgMinor, currencyCode, hideBalances),
                    subtitle = "Net spend / day"
                )
            }
        }

        // Fixed vs Variable vs Sinking Fund accounting split
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("FIXED vs VARIABLE vs SINKING FUNDS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Fixed Bills", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(MoneyMath.formatMinor(snapshot.committedBillsMinor, currencyCode, hideBalances), style = MaterialTheme.typography.titleMedium.tnum())
                        }
                        Column {
                            Text("Variable", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(MoneyMath.formatMinor(snapshot.variableSpentMinor, currencyCode, hideBalances), style = MaterialTheme.typography.titleMedium.tnum())
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Sinking", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(MoneyMath.formatMinor(snapshot.sinkingSpentMinor, currencyCode, hideBalances), style = MaterialTheme.typography.titleMedium.tnum())
                        }
                    }
                }
            }
        }

        // Zero-Baseline Cumulative Burn-Rate Line Chart
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CUMULATIVE BURN RATE (ZERO-BASELINE)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val cum = snapshot.dailyCumulativeSpend
                    if (cum.all { it == 0L }) {
                        Text("Log expenses this month to visualize actual vs ideal pacing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val lineCol = MaterialTheme.colorScheme.primary
                        val guideCol = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        val idealTarget = max(snapshot.incomeMinor, max(cum.maxOrNull() ?: 1L, 1L))
                        val yMax = max(idealTarget, cum.maxOrNull() ?: 1L).toFloat()
                        val todayIdx = DateUtil.currentDayOfMonth(snapshot.monthIso).coerceIn(1, cum.size)

                        Canvas(modifier = Modifier.fillMaxWidth().height(170.dp)) {
                            val w = size.width
                            val h = size.height
                            // Zero-baseline X axis
                            drawLine(guideCol, Offset(0f, h - 2f), Offset(w, h - 2f), strokeWidth = 2f)
                            // Ideal linear pacing line (dashed)
                            drawLine(
                                color = guideCol,
                                start = Offset(0f, h - 2f),
                                end = Offset(w, h - 2f - (idealTarget / yMax) * (h - 14f)),
                                strokeWidth = 3f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                            )
                            // Actual cumulative spend curve
                            val path = Path()
                            for (i in 0 until todayIdx) {
                                val x = if (cum.size > 1) (i.toFloat() / (cum.size - 1)) * w else w
                                val y = (h - 2f) - (cum[i].toFloat() / yMax) * (h - 14f)
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, color = lineCol, style = Stroke(width = 6f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Day 1 · 0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Solid: Actual  |  Dashed: Ideal Pace", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Zero-Baseline Category Share Horizontal Bar Chart
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("CATEGORY SHARE (ZERO-BASELINE)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val nonZero = snapshot.categoryStats.filter { it.spentMinor > 0L }
                    val maxCat = nonZero.maxOfOrNull { it.spentMinor } ?: 1L
                    if (nonZero.isEmpty()) {
                        Text("No categorized expenses yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        nonZero.forEach { cs ->
                            val frac = (cs.spentMinor.toFloat() / maxCat.toFloat()).coerceIn(0f, 1f)
                            val share = MoneyMath.percentInt(cs.spentMinor, max(1L, snapshot.totalSpentMinor))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cs.category.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${MoneyMath.formatMinor(cs.spentMinor, currencyCode, hideBalances)} ($share%)",
                                        style = MaterialTheme.typography.bodySmall.tnum(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(frac).fillMaxHeight()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (share >= 40) CalmAmber else SoftGreen)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Trip / Vehicle / Project Tag Totals
        if (snapshot.tagSummaries.isNotEmpty()) {
            item {
                Text("TAGS, TRIPS & VEHICLE TOTALS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(snapshot.tagSummaries, key = { it.tag.id }) { ts ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("#${ts.tag.name}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${ts.count} entries" + if (ts.maxOdometerKm != null) " · Odo: ${ts.maxOdometerKm} km" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(MoneyMath.formatMinor(ts.totalMinor, currencyCode, hideBalances), style = MaterialTheme.typography.titleMedium.tnum())
                    }
                }
            }
        }
    }
}
