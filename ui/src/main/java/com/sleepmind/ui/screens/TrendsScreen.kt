package com.sleepmind.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleepmind.core.util.TimeUtils
import com.sleepmind.ui.components.InteractiveBarChart
import com.sleepmind.ui.components.InteractiveLineTrendChart
import com.sleepmind.ui.components.ScreenVsSleepScatterChart
import com.sleepmind.ui.theme.SleepMindColors
import com.sleepmind.ui.viewmodel.SleepMindUiState
import java.time.ZoneId

@Composable
fun TrendsScreen(state: SleepMindUiState) {
    val zone = ZoneId.systemDefault()
    val chrono = state.sessionsDescending.sortedBy { it.dateIso }
    val last7 = chrono.takeLast(7)
    val last30 = chrono.takeLast(30)
    val weekly = state.weeklyMetrics
    val monthly = state.monthlyMetrics
    val corr = state.correlationReport

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Trends & Analytics", style = MaterialTheme.typography.headlineMedium)
        }

        // Weekly Summary Card
        item {
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Weekly Summary (${weekly.nightsTracked} nights)", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatCol("Avg Sleep", TimeUtils.formatDuration(weekly.avgSleepMinutes))
                        StatCol("Avg Bed", weekly.avgBedtimeMinuteOfDay?.let { TimeUtils.formatMinuteOfDay(it) } ?: "Pending")
                        StatCol("Avg Wake", weekly.avgWakeMinuteOfDay?.let { TimeUtils.formatMinuteOfDay(it) } ?: "Pending")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatCol("Weekly Debt", TimeUtils.formatDuration(weekly.accumulatedSleepDebtMinutes))
                        StatCol("WoW Change", weekly.weekOverWeekDeltaMinutes?.let { TimeUtils.formatSignedMinutes(it) } ?: "Pending")
                        StatCol("Consistency", "±${weekly.bedtimeConsistencyStdMin}m")
                    }
                    Text(
                        weekly.debtDisclaimer,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Weekly Duration Bar Chart
        item {
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Weekly Sleep Duration", style = MaterialTheme.typography.titleMedium)
                    if (last7.isEmpty()) {
                        Text("No weekly sessions yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        InteractiveBarChart(
                            labels = last7.map { TimeUtils.formatShortDate(it.dateIso) },
                            values = last7.map { it.estimatedSleepMinutes / 60f },
                            goalLineValue = state.goalConfig.targetSleepMinutes / 60f,
                            unitFormatter = { "${"%.1f".format(it)}h" },
                            barColor = SleepMindColors.SoftLavender
                        )
                    }
                }
            }
        }

        // Sleep Debt Visualization
        item {
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Daily Sleep Deficit (Hours Below Target)", style = MaterialTheme.typography.titleMedium)
                    if (last7.isEmpty()) {
                        Text("Track nights to visualize sleep deficit.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        InteractiveBarChart(
                            labels = last7.map { TimeUtils.formatShortDate(it.dateIso) },
                            values = last7.map { ((state.goalConfig.targetSleepMinutes - it.estimatedSleepMinutes).coerceAtLeast(0)) / 60f },
                            unitFormatter = { "${"%.1f".format(it)}h deficit" },
                            barColor = SleepMindColors.SoftAmber
                        )
                    }
                }
            }
        }

        // Monthly Sleep Trends
        item {
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Monthly Sleep Trend (${monthly.nightsTracked} nights)", style = MaterialTheme.typography.titleMedium)
                    Text(monthly.behavioralSummary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatCol("Bed Drift", TimeUtils.formatSignedMinutes(monthly.bedtimeDriftMinutes))
                        StatCol("Wake Drift", TimeUtils.formatSignedMinutes(monthly.wakeDriftMinutes))
                        StatCol("Goal Met", "${monthly.goalCompletionRatePercent}%")
                    }
                    if (last30.isNotEmpty()) {
                        InteractiveLineTrendChart(
                            labels = last30.map { TimeUtils.formatShortDate(it.dateIso) },
                            values = last30.map { it.estimatedSleepMinutes / 60f },
                            unitFormatter = { "${"%.1f".format(it)}h" },
                            lineColor = SleepMindColors.MutedBlue
                        )
                    }
                }
            }
        }

        // Phone Usage & Sleep Relationship + Scatter Plot
        item {
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Phone Usage & Sleep Relationship", style = MaterialTheme.typography.titleMedium)
                    Text(corr.insightText, style = MaterialTheme.typography.bodyMedium)
                    if (corr.scatterPoints.isNotEmpty()) {
                        ScreenVsSleepScatterChart(points = corr.scatterPoints)
                    }
                    if (last7.isNotEmpty()) {
                        Text("Nighttime Phone Unlocks (Last 7 Nights)", style = MaterialTheme.typography.labelMedium)
                        InteractiveBarChart(
                            labels = last7.map { TimeUtils.formatShortDate(it.dateIso) },
                            values = last7.map { it.interruptions.sumOf { i -> i.unlockCount }.toFloat() },
                            unitFormatter = { "${it.toInt()} unlock(s)" },
                            barColor = SleepMindColors.SubtleCyan
                        )
                    }
                    Text(
                        corr.correlationDisclaimer,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCol(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}
