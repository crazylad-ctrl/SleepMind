package com.sleepmind.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleepmind.core.model.InterruptionClassification
import com.sleepmind.core.model.SleepEnvironmentEntry
import com.sleepmind.core.model.SleepJournalEntry
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.util.TimeUtils
import com.sleepmind.ui.components.SleepScoreGauge
import com.sleepmind.ui.components.SleepTimelineBar
import com.sleepmind.ui.theme.SleepMindColors
import com.sleepmind.ui.viewmodel.SleepMindUiState
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: SleepMindUiState,
    onOpenUsageAccess: () -> Unit,
    onGrantConsent: () -> Unit,
    onAnalyzeNow: () -> Unit,
    onSyncHealthConnect: () -> Unit,
    onCorrectSession: (SleepSession, Long, Long) -> Unit,
    onClassifyInterruption: (Long, Long, InterruptionClassification) -> Unit,
    onSaveJournal: (SleepJournalEntry) -> Unit,
    onSaveEnvironment: (SleepEnvironmentEntry) -> Unit,
    onSaveManualSleep: (String, Long, Long, String) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val todayIso = LocalDate.now(zone).toString()
    var showScoreBreakdown by remember { mutableStateOf(false) }
    var showCorrectionDialog by remember { mutableStateOf(false) }
    var showEnvDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }

    val latest = state.latestSession
    val daily = state.latestDailyMetrics
    val hasTodayJournal = state.journals.any { it.dateIso == todayIso }
    var calmMode by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SleepMind", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${state.trackedEventsCount} local phone signals recorded",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = calmMode,
                        onClick = { calmMode = !calmMode },
                        label = { Text(if (calmMode) "Calm Mode" else "Score On") }
                    )
                    IconButton(onClick = onAnalyzeNow) {
                        Icon(Icons.Default.Refresh, contentDescription = "Run passive analysis")
                    }
                }
            }
        }

        // Permission & Consent Onboarding Card (only when needed)
        val dev = state.deviceInfo
        if (!state.goalConfig.passiveTrackingConsentGranted || (dev != null && !dev.hasUsageStatsPermission)) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Enable Passive Sleep Detection", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "SleepMind estimates your sleep locally using Android Usage Access (screen off and unlock timestamps). All data stays encrypted on your device.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!state.goalConfig.passiveTrackingConsentGranted) {
                                Button(onClick = onGrantConsent) { Text("Enable Tracking") }
                            }
                            if (dev != null && !dev.hasUsageStatsPermission) {
                                OutlinedButton(onClick = onOpenUsageAccess) { Text("Grant Usage Access") }
                            }
                        }
                    }
                }
            }
        }

        // Main Today's Sleep Card or Honest Empty State
        if (latest != null && daily != null) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${latest.source.name.replace('_', ' ')} · ${latest.confidenceScore}% conf (±${latest.uncertaintyMinutes}m)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = TimeUtils.formatDuration(latest.estimatedSleepMinutes),
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Time in bed: ${TimeUtils.formatDuration(latest.timeInBedMinutes)}  ·  ${TimeUtils.formatShortDate(latest.dateIso)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!calmMode) {
                                    SleepScoreGauge(
                                        score = daily.score.totalScore,
                                        modifier = Modifier.clickable { showScoreBreakdown = !showScoreBreakdown }
                                    )
                                }
                            }

                            // 4 Key KPI pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MetricPill("Bedtime", TimeUtils.formatClockTime(latest.bedtimeEpochMs, zone))
                                MetricPill("Wake time", TimeUtils.formatClockTime(latest.wakeUpEpochMs, zone))
                                MetricPill("Interruptions", "${latest.interruptions.size}")
                                MetricPill("Goal", "${daily.goalAchievementPercent}%")
                            }

                            SleepTimelineBar(session = latest, zoneId = zone)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!calmMode) {
                                    TextButton(onClick = { showScoreBreakdown = !showScoreBreakdown }) {
                                        Text(if (showScoreBreakdown) "Hide Score Breakdown" else "Why this Score?")
                                    }
                                } else {
                                    Text(
                                        "Calm Mode hides composite scores",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = { showCorrectionDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Correct Times")
                                }
                            }

                            if (showScoreBreakdown) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Transparent Score Breakdown", style = MaterialTheme.typography.titleMedium)
                                    daily.score.factors.forEach { factor ->
                                        Column {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(factor.name, style = MaterialTheme.typography.labelMedium)
                                                Text("${factor.earnedPoints}/${factor.maxPoints}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                            }
                                            LinearProgressIndicator(
                                                progress = { factor.earnedPoints.toFloat() / factor.maxPoints.toFloat() },
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                            )
                                            Text(factor.explanation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Text(
                                        daily.score.disclaimer,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Evidence & Uncertainty Card
            item {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Estimate Evidence & Uncertainty", style = MaterialTheme.typography.titleMedium)
                        latest.supportingEvidence.forEach { ev ->
                            Text("• $ev", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (latest.alternativeExplanations.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Possible Alternatives", style = MaterialTheme.typography.labelMedium, color = SleepMindColors.SoftAmber)
                            latest.alternativeExplanations.forEach { alt ->
                                Text("• $alt", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Nighttime Interruptions Classification Card
            if (latest.interruptions.isNotEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Nighttime Phone Interruptions (${latest.interruptions.size})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Classify each unlock so SleepMind calibrates future estimates.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            latest.interruptions.forEach { intr ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "${TimeUtils.formatClockTime(intr.timestampEpochMs, zone)} • ${(intr.durationMs / 60_000L).coerceAtLeast(1)}m • ${intr.unlockCount} unlock(s)",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            InterruptionClassification.GENUINE_AWAKENING to "Awakening",
                                            InterruptionClassification.CHECKING_TIME to "Checking Time",
                                            InterruptionClassification.ACCIDENTAL_UNLOCK to "Accidental",
                                            InterruptionClassification.OTHER to "Other"
                                        ).forEach { (cls, lbl) ->
                                            FilterChip(
                                                selected = intr.classification == cls,
                                                onClick = { onClassifyInterruption(intr.id, intr.durationMs, cls) },
                                                label = { Text(lbl) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Honest zero-fake-data empty state
            item {
                Card(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("No Sleep Sessions Recorded Yet", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "SleepMind does not display fake data. Grant Usage Access to automatically estimate last night's sleep, sync Health Connect, or log a manual entry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onAnalyzeNow) { Text("Analyze Now") }
                            OutlinedButton(onClick = onSyncHealthConnect) { Text("Sync Health") }
                        }
                        TextButton(onClick = { showManualDialog = true }) { Text("+ Log Manual Sleep Entry") }
                    }
                }
            }
        }

        // Health Connect Vitals Snapshot (ONLY shown when genuine Health Connect vitals exist)
        val latestVitals = state.vitals.firstOrNull()
        if (latestVitals != null) {
            item {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Health Connect Vitals (${latestVitals.dateIso})", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            latestVitals.restingHeartRateBpm?.let { MetricPill("Resting HR", "${it.roundToInt()} bpm") }
                            latestVitals.avgHeartRateBpm?.let { MetricPill("Avg HR", "${it.roundToInt()} bpm") }
                            latestVitals.avgSpo2Percent?.let { MetricPill("SpO2", "${"%.1f".format(it)}%") }
                            latestVitals.avgRespiratoryRateRpm?.let { MetricPill("Resp Rate", "${"%.1f".format(it)}/m") }
                            latestVitals.dailySteps?.let { MetricPill("Steps", "$it") }
                            latestVitals.activeExerciseMinutes?.let { MetricPill("Exercise", "${it}m") }
                        }
                    }
                }
            }
        }

        // Quick 30-Second Morning Journal Card
        if (!hasTodayJournal) {
            item {
                QuickMorningJournalCard(
                    dateIso = todayIso,
                    onSave = onSaveJournal
                )
            }
        }

        // Quick Environment Journal trigger
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { showEnvDialog = true }, modifier = Modifier.weight(1f)) {
                    Text("Log Sleep Environment")
                }
                OutlinedButton(onClick = { showManualDialog = true }, modifier = Modifier.weight(1f)) {
                    Text("+ Log Sleep")
                }
            }
        }
    }

    if (showCorrectionDialog && latest != null) {
        var bedShift by remember { mutableFloatStateOf(0f) }
        var wakeShift by remember { mutableFloatStateOf(0f) }
        AlertDialog(
            onDismissRequest = { showCorrectionDialog = false },
            title = { Text("Correct Sleep Window") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val newBed = latest.bedtimeEpochMs + (bedShift.roundToInt() * 60_000L)
                    val newWake = latest.wakeUpEpochMs + (wakeShift.roundToInt() * 60_000L)
                    Text("Bedtime: ${TimeUtils.formatClockTime(newBed, zone)} (${bedShift.roundToInt()}m)")
                    Slider(value = bedShift, onValueChange = { bedShift = it }, valueRange = -120f..120f)
                    Text("Wake-up: ${TimeUtils.formatClockTime(newWake, zone)} (${wakeShift.roundToInt()}m)")
                    Slider(value = wakeShift, onValueChange = { wakeShift = it }, valueRange = -120f..120f)
                    Text("Your correction also calibrates future passive estimates.", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val newBed = latest.bedtimeEpochMs + (bedShift.roundToInt() * 60_000L)
                    val newWake = latest.wakeUpEpochMs + (wakeShift.roundToInt() * 60_000L)
                    onCorrectSession(latest, newBed, newWake)
                    showCorrectionDialog = false
                }) { Text("Save Correction") }
            },
            dismissButton = { TextButton(onClick = { showCorrectionDialog = false }) { Text("Cancel") } }
        )
    }

    if (showEnvDialog) {
        var temp by remember { mutableStateOf("") }
        var noise by remember { mutableStateOf("") }
        var light by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEnvDialog = false },
            title = { Text("Sleep Environment Journal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = temp, onValueChange = { temp = it }, label = { Text("Room Temp (°C, optional)") })
                    OutlinedTextField(value = noise, onValueChange = { noise = it }, label = { Text("Noise Level (dB, optional)") })
                    OutlinedTextField(value = light, onValueChange = { light = it }, label = { Text("Light Exposure (lux, optional)") })
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Environment notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveEnvironment(
                        SleepEnvironmentEntry(
                            dateIso = todayIso,
                            roomTempCelsius = temp.toFloatOrNull(),
                            noiseLevelDb = noise.toFloatOrNull(),
                            lightLux = light.toFloatOrNull(),
                            notes = notes
                        )
                    )
                    showEnvDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEnvDialog = false }) { Text("Cancel") } }
        )
    }

    if (showManualDialog) {
        var hours by remember { mutableFloatStateOf(7.5f) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Log Manual Sleep Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Estimated sleep duration: ${"%.1f".format(hours)} hours")
                    Slider(value = hours, onValueChange = { hours = it }, valueRange = 2f..12f)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Optional note") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val wakeMs = System.currentTimeMillis()
                    val bedMs = wakeMs - (hours * 3_600_000L).toLong()
                    onSaveManualSleep(todayIso, bedMs, wakeMs, note)
                    showManualDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showManualDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun QuickMorningJournalCard(
    dateIso: String,
    onSave: (SleepJournalEntry) -> Unit
) {
    var rested by remember { mutableIntStateOf(3) }
    var ease by remember { mutableIntStateOf(3) }
    var quality by remember { mutableIntStateOf(3) }
    var wokeNight by remember { mutableStateOf(false) }
    var dreams by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("30-Second Morning Check-In", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = {
                    onSave(SleepJournalEntry(dateIso = dateIso, createdAtEpochMs = System.currentTimeMillis(), skipped = true))
                }) { Text("Skip") }
            }
            Text("Restedness: $rested/5", style = MaterialTheme.typography.labelMedium)
            Slider(value = rested.toFloat(), onValueChange = { rested = it.roundToInt() }, valueRange = 1f..5f, steps = 3)
            Text("Ease of falling asleep: $ease/5", style = MaterialTheme.typography.labelMedium)
            Slider(value = ease.toFloat(), onValueChange = { ease = it.roundToInt() }, valueRange = 1f..5f, steps = 3)
            Text("Overall subjective quality: $quality/5", style = MaterialTheme.typography.labelMedium)
            Slider(value = quality.toFloat(), onValueChange = { quality = it.roundToInt() }, valueRange = 1f..5f, steps = 3)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Woke up during the night?", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = wokeNight, onCheckedChange = { wokeNight = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Remembered dreams?", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = dreams, onCheckedChange = { dreams = it })
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Optional morning note") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSave(
                        SleepJournalEntry(
                            dateIso = dateIso,
                            createdAtEpochMs = System.currentTimeMillis(),
                            restedRating = rested,
                            fallAsleepEaseRating = ease,
                            wokeUpDuringNight = wokeNight,
                            rememberedDreams = dreams,
                            overallQualityRating = quality,
                            notes = notes,
                            skipped = false
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save Morning Journal") }
        }
    }
}
