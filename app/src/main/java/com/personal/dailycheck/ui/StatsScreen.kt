package com.personal.dailycheck.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.dailycheck.data.DayStat
import com.personal.dailycheck.data.TaskStats
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    stats7: List<DayStat>,
    stats14: List<DayStat>,
    stats30: List<DayStat>,
    stats84: List<DayStat>,
    currentStreak: Int,
    bestStreak: Int,
    perTaskStats: List<TaskStats>,
    onGenerateDemo: () -> Unit
) {
    var selectedRange by remember { mutableIntStateOf(7) }
    val activeStats = when (selectedRange) {
        14 -> stats14
        30 -> stats30
        else -> stats7
    }
    var selectedBarIndex by remember(selectedRange) { mutableStateOf<Int?>(null) }

    val rate7 = computeAverageRate(stats7)
    val rate30 = computeAverageRate(stats30)
    val totalCompleted30 = stats30.sumOf { it.completed }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
    ) {
        // KPI Summary Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatKpiCard(
                    title = "Current Streak",
                    value = "${currentStreak}d",
                    subtitle = "Best: ${bestStreak}d",
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    title = "7-Day Rate",
                    value = "${(rate7 * 100).roundToInt()}%",
                    subtitle = "30d: ${(rate30 * 100).roundToInt()}%",
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    title = "Done (30d)",
                    value = "$totalCompleted30",
                    subtitle = "Completed",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Main Statistical Completion Bar Chart
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Completion Trend",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val avgPct = (computeAverageRate(activeStats) * 100).roundToInt()
                            Text(
                                text = "Average: $avgPct% across last $selectedRange days",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(7, 14, 30).forEach { range ->
                                val isSel = selectedRange == range
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.clickable { selectedRange = range }
                                ) {
                                    Text(
                                        text = "${range}D",
                                        color = if (isSel) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    CompletionBarChart(
                        stats = activeStats,
                        selectedIndex = selectedBarIndex,
                        onSelectBar = { selectedBarIndex = it }
                    )

                    val inspected = selectedBarIndex?.let { activeStats.getOrNull(it) }
                    if (inspected != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val label = inspected.date.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
                        val pct = (inspected.rate * 100).roundToInt()
                        Text(
                            text = "$label — ${inspected.completed}/${inspected.scheduled} completed ($pct%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 12-Week Consistency Heatmap
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "12-Week Consistency Heatmap",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Darker accent = higher daily task completion",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    HeatmapGrid(stats = stats84)
                }
            }
        }

        // Per-Task Breakdown Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Task Breakdown (30 Days)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onGenerateDemo) {
                    Icon(Icons.Rounded.AutoGraph, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Load Demo Data", fontSize = 12.sp)
                }
            }
        }

        items(perTaskStats, key = { it.task.id }) { item ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.task.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${item.currentStreak}d",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { item.rate.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${item.completedLast30}/${item.scheduledLast30} days (${(item.rate * 100).roundToInt()}%) • ${item.task.recurrenceShortLabel()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompletionBarChart(
    stats: List<DayStat>,
    selectedIndex: Int?,
    onSelectBar: (Int) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    val avgRate = computeAverageRate(stats)

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(165.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                // Horizontal 0%, 50%, 100% grid lines
                listOf(0f, 0.5f, 1f).forEach { level ->
                    val y = height * (1f - level)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.5f
                    )
                }

                // Average dashed line
                if (avgRate > 0f) {
                    val avgY = height * (1f - avgRate.coerceIn(0f, 1f))
                    drawLine(
                        color = Color(0xFF10B981),
                        start = Offset(0f, avgY),
                        end = Offset(width, avgY),
                        strokeWidth = 2.5f,
                        pathEffect = dash
                    )
                }

                if (stats.isNotEmpty()) {
                    val count = stats.size
                    val slotWidth = width / count
                    val barWidth = (slotWidth * 0.62f).coerceIn(4f, 44f)
                    val radius = CornerRadius(barWidth / 3f, barWidth / 3f)

                    stats.forEachIndexed { i, day ->
                        val left = i * slotWidth + (slotWidth - barWidth) / 2f
                        // Background track
                        drawRoundRect(
                            color = track,
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, height),
                            cornerRadius = radius
                        )
                        // Filled value
                        val fillH = (height * day.rate.coerceIn(0f, 1f)).coerceAtLeast(if (day.completed > 0) 6f else 0f)
                        if (fillH > 0f) {
                            val color = if (selectedIndex == i) Color(0xFF10B981) else primary
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(left, height - fillH),
                                size = Size(barWidth, fillH),
                                cornerRadius = radius
                            )
                        }
                    }
                }
            }

            // Invisible touch zones to inspect any bar cleanly
            Row(modifier = Modifier.fillMaxSize()) {
                stats.forEachIndexed { idx, _ ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectBar(idx) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Axis labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val fmt = DateTimeFormatter.ofPattern(if (stats.size <= 7) "EEE" else "MMM d")
            val first = stats.firstOrNull()?.date?.format(fmt) ?: ""
            val mid = stats.getOrNull(stats.size / 2)?.date?.format(fmt) ?: ""
            val last = stats.lastOrNull()?.date?.format(fmt) ?: ""
            Text(first, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(mid, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(last, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HeatmapGrid(stats: List<DayStat>) {
    val primary = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    // 12 columns (weeks) x 7 rows (days)
    val weeks = stats.chunked(7)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        weeks.forEach { week ->
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                week.forEach { day ->
                    val cellColor = when {
                        day.scheduled == 0 || day.completed == 0 -> empty
                        day.rate < 0.35f -> primary.copy(alpha = 0.30f)
                        day.rate < 0.70f -> primary.copy(alpha = 0.60f)
                        day.rate < 1.0f -> primary.copy(alpha = 0.85f)
                        else -> primary
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(cellColor)
                    )
                }
            }
        }
    }
}

private fun computeAverageRate(stats: List<DayStat>): Float {
    val valid = stats.filter { it.scheduled > 0 }
    if (valid.isEmpty()) return 0f
    return valid.map { it.rate }.average().toFloat()
}
