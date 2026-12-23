package com.sleepmind.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleepmind.core.util.TimeUtils
import com.sleepmind.ui.viewmodel.SleepMindUiState

@Composable
fun InsightsScreen(
    state: SleepMindUiState,
    onRequestLlmCoach: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("AI Sleep Coach", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Evidence-grounded coaching running 100% offline, with optional user-configured LLM support.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Daily Sleep Report
        state.dailyReport?.let { rep ->
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Daily Report • ${rep.dateIso}", style = MaterialTheme.typography.labelMedium)
                        Text(rep.headline, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(rep.summary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Smart Bedtime Recommendation
        state.smartWeekdayBedtime?.let { wk ->
            item {
                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Smart Bedtime Recommendation", style = MaterialTheme.typography.titleMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Weekday Bedtime", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(TimeUtils.formatMinuteOfDay(wk.recommendedBedtimeMinuteOfDay), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                Text("Wind-down: ${TimeUtils.formatMinuteOfDay(wk.windDownStartMinuteOfDay)}", style = MaterialTheme.typography.labelSmall)
                            }
                            state.smartWeekendBedtime?.let { we ->
                                Column {
                                    Text("Weekend Bedtime", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(TimeUtils.formatMinuteOfDay(we.recommendedBedtimeMinuteOfDay), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary)
                                    Text("Wind-down: ${TimeUtils.formatMinuteOfDay(we.windDownStartMinuteOfDay)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Text(wk.rationale, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Weekly Sleep Review
        item {
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Weekly Sleep Review", style = MaterialTheme.typography.titleMedium)
                    Text(state.weeklyReview.headline, style = MaterialTheme.typography.titleLarge)
                    state.weeklyReview.highlights.forEach { h ->
                        Text("• $h", style = MaterialTheme.typography.bodyMedium)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Text(
                            "Next week focus: ${state.weeklyReview.focusForNextWeek}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Actionable Recommendations
        items(state.recommendations, key = { it.id }) { rec ->
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(rec.category.name.replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    Text(rec.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Why: ${rec.rationale}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Action: ${rec.actionStep}", style = MaterialTheme.typography.bodyMedium)
                    rec.outcomeSummary?.let { out ->
                        Text("Outcome: $out", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Optional LLM Coaching Enhancement
        item {
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Optional AI API Summary", style = MaterialTheme.typography.titleMedium)
                    val configured = state.goalConfig.llmApiKey.isNotBlank() && state.goalConfig.llmApiBaseUrl.isNotBlank()
                    Text(
                        if (configured) "Custom LLM endpoint configured (${state.goalConfig.llmModel})." else "Not configured. Offline deterministic coach is active. Add an optional API endpoint in Settings if desired.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (configured) {
                        Button(onClick = onRequestLlmCoach) { Text("Generate AI Summary") }
                    }
                    state.optionalLlmResponse?.let { resp ->
                        Text(resp, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
