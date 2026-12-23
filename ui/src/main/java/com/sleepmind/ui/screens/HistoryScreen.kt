package com.sleepmind.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleepmind.core.model.NapRecord
import com.sleepmind.core.util.TimeUtils
import com.sleepmind.ui.theme.SleepMindColors
import com.sleepmind.ui.viewmodel.SleepMindUiState
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    state: SleepMindUiState,
    onAddManualNap: (Long, Long, String) -> Unit,
    onConfirmNap: (NapRecord) -> Unit,
    onDeleteNap: (Long) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val currentMonth = YearMonth.now(zone)
    val sessionsByDate = remember(state.sessionsDescending) { state.sessionsDescending.associateBy { it.dateIso } }
    var selectedDateIso by remember { mutableStateOf<String?>(null) }
    var showNapDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Sleep History & Calendar", style = MaterialTheme.typography.headlineMedium)
                OutlinedButton(onClick = { showNapDialog = true }) { Text("+ Nap") }
            }
        }

        // Monthly Sleep Calendar
        item {
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${currentMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${currentMonth.year}", style = MaterialTheme.typography.titleMedium)
                    val daysInMonth = currentMonth.lengthOfMonth()
                    val weeks = (1..daysInMonth).chunked(7)
                    weeks.forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            week.forEach { day ->
                                val iso = currentMonth.atDay(day).toString()
                                val session = sessionsByDate[iso]
                                val dotColor = when {
                                    session == null -> MaterialTheme.colorScheme.surfaceVariant
                                    session.estimatedSleepMinutes >= state.goalConfig.targetSleepMinutes - 15 -> SleepMindColors.Emerald
                                    session.estimatedSleepMinutes >= state.goalConfig.targetSleepMinutes - 60 -> SleepMindColors.MutedBlue
                                    else -> SleepMindColors.SoftAmber
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(dotColor.copy(alpha = if (session == null) 0.5f else 0.85f))
                                        .clickable { selectedDateIso = iso },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$day",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (session == null) MaterialTheme.colorScheme.onSurfaceVariant else SleepMindColors.DeepMidnightNavy
                                    )
                                }
                            }
                            repeat(7 - week.size) {
                                Box(modifier = Modifier.size(36.dp))
                            }
                        }
                    }
                    selectedDateIso?.let { iso ->
                        val s = sessionsByDate[iso]
                        Text(
                            text = if (s != null) {
                                "$iso: ${TimeUtils.formatDuration(s.estimatedSleepMinutes)} (${TimeUtils.formatClockTime(s.bedtimeEpochMs, zone)} → ${TimeUtils.formatClockTime(s.wakeUpEpochMs, zone)}, ${s.source.name.replace('_', ' ')})"
                            } else {
                                "$iso: Missing data (no sleep record logged)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Naps Section
        if (state.naps.isNotEmpty()) {
            item { Text("Naps", style = MaterialTheme.typography.titleMedium) }
            items(state.naps, key = { "nap_${it.id}" }) { nap ->
                Card(shape = RoundedCornerShape(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${nap.dateIso} • ${nap.durationMinutes}m (${nap.source.name.replace('_', ' ')})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${TimeUtils.formatClockTime(nap.startEpochMs, zone)} → ${TimeUtils.formatClockTime(nap.endEpochMs, zone)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            if (!nap.confirmed) {
                                TextButton(onClick = { onConfirmNap(nap) }) { Text("Confirm") }
                            }
                            TextButton(onClick = { onDeleteNap(nap.id) }) { Text("Remove") }
                        }
                    }
                }
            }
        }

        // Sessions List
        item { Text("Recorded Sleep Sessions (${state.sessionsDescending.size})", style = MaterialTheme.typography.titleMedium) }
        if (state.sessionsDescending.isEmpty()) {
            item {
                Text("No sessions logged yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(state.sessionsDescending, key = { "sess_${it.id}_${it.dateIso}" }) { s ->
                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.dateIso, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(TimeUtils.formatDuration(s.estimatedSleepMinutes), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            "${TimeUtils.formatClockTime(s.bedtimeEpochMs, zone)} → ${TimeUtils.formatClockTime(s.wakeUpEpochMs, zone)}  •  ${s.interruptions.size} int.  •  ${s.confidenceScore}% conf",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Source: ${s.source.name.replace('_', ' ')}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }

        // Subjective Journal History
        if (state.journals.isNotEmpty()) {
            item { Text("Subjective Morning Journals", style = MaterialTheme.typography.titleMedium) }
            items(state.journals.take(10), key = { "j_${it.id}_${it.dateIso}" }) { j ->
                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(
                            "${j.dateIso}: " + if (j.skipped) "Skipped" else "Rested ${j.restedRating}/5 • Quality ${j.overallQualityRating}/5 • Dreams: ${if (j.rememberedDreams) "Yes" else "No"}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (j.notes.isNotBlank()) {
                            Text(j.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showNapDialog) {
        var napMin by remember { mutableFloatStateOf(30f) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNapDialog = false },
            title = { Text("Log Manual Nap") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nap duration: ${napMin.roundToInt()} minutes")
                    Slider(value = napMin, onValueChange = { napMin = it }, valueRange = 15f..150f)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Optional note") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val end = System.currentTimeMillis()
                    val start = end - napMin.roundToInt() * 60_000L
                    onAddManualNap(start, end, note)
                    showNapDialog = false
                }) { Text("Save Nap") }
            },
            dismissButton = { TextButton(onClick = { showNapDialog = false }) { Text("Cancel") } }
        )
    }
}
