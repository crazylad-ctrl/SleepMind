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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sleepmind.core.model.AppThemeMode
import com.sleepmind.core.model.SleepGoalConfig
import com.sleepmind.core.model.SmartAlarmConfig
import com.sleepmind.core.util.TimeUtils
import com.sleepmind.ui.theme.SleepMindColors
import com.sleepmind.ui.viewmodel.SleepMindUiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: SleepMindUiState,
    onOpenUsageAccess: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestHealthConnectPermissions: () -> Unit,
    onSyncHealthConnect: () -> Unit,
    onUpdateGoal: (SleepGoalConfig) -> Unit,
    onSaveAlarm: (SmartAlarmConfig) -> Unit,
    onDeleteAlarm: (Long) -> Unit,
    onExport: (String) -> Unit,
    onBackup: (String?) -> Unit,
    onDeleteAllData: () -> Unit
) {
    val goal = state.goalConfig
    val dev = state.deviceInfo
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showAddAlarmDialog by remember { mutableStateOf(false) }
    var llmUrl by remember(goal.llmApiBaseUrl) { mutableStateOf(goal.llmApiBaseUrl) }
    var llmModel by remember(goal.llmModel) { mutableStateOf(goal.llmModel) }
    var llmKey by remember(goal.llmApiKey) { mutableStateOf(goal.llmApiKey) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text("Settings, Integrations & Privacy", style = MaterialTheme.typography.headlineMedium) }

        // 1. Device & Permissions Card
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Device & Android Permissions", style = MaterialTheme.typography.titleMedium)
                    dev?.let {
                        Text(
                            "${it.manufacturer} ${it.model} • Android ${it.androidRelease} (API ${it.sdkInt})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (it.isXiaomiOrRedmi) {
                            Text(
                                "Redmi/MIUI/HyperOS detected: set Battery Saver to 'No restrictions' and enable Autostart for reliable overnight tracking.",
                                style = MaterialTheme.typography.labelMedium,
                                color = SleepMindColors.SoftAmber
                            )
                        }
                        PermissionRow("Usage Access (Passive Tracking)", it.hasUsageStatsPermission, onOpenUsageAccess)
                        PermissionRow("Notifications (Reminders & Alarm)", it.hasNotificationPermission, onRequestNotificationPermission)
                        PermissionRow("Exact Alarms (Gentle Wake-Up)", it.canScheduleExactAlarms, onOpenExactAlarmSettings)
                        PermissionRow("Unrestricted Battery", it.isIgnoringBatteryOptimizations, onOpenBatterySettings)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Collect Minimal App Categories", style = MaterialTheme.typography.bodyMedium)
                            Text("Optional: logs broad category (video/social/reading) instead of app names.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = goal.collectAppCategorySignals,
                            onCheckedChange = { onUpdateGoal(goal.copy(collectAppCategorySignals = it)) }
                        )
                    }
                }
            }
        }

        // 2. Google Health Connect
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Google Health Connect", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Availability: ${state.healthConnectAvailability.name}  •  Status: ${state.healthSyncState.status.name}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Permissions: ${state.healthSyncState.grantedPermissionsCount}/${state.healthSyncState.totalRequestedPermissionsCount} granted",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.healthSyncState.lastSyncEpochMs?.let { ts ->
                        Text("Last sync: ${TimeUtils.formatClockTime(ts)}", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRequestHealthConnectPermissions) { Text("Manage Permissions") }
                        OutlinedButton(onClick = onSyncHealthConnect) { Text("Sync Now") }
                    }
                }
            }
        }

        // 3. Sleep Goals & Reminders
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Smart Sleep Schedule & Reminders", style = MaterialTheme.typography.titleMedium)
                    Text("Daily Sleep Target: ${TimeUtils.formatDuration(goal.targetSleepMinutes)}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = goal.targetSleepMinutes.toFloat(),
                        onValueChange = { onUpdateGoal(goal.copy(targetSleepMinutes = (it / 15f).roundToInt() * 15)) },
                        valueRange = 300f..660f
                    )
                    ToggleRow("Wind-Down Reminder (${goal.windDownMinutesBeforeBed}m before bed)", goal.windDownReminderEnabled) {
                        onUpdateGoal(goal.copy(windDownReminderEnabled = it))
                    }
                    ToggleRow("Bedtime Reminder", goal.bedtimeReminderEnabled) {
                        onUpdateGoal(goal.copy(bedtimeReminderEnabled = it))
                    }
                    ToggleRow("Morning Sleep Report", goal.morningReportEnabled) {
                        onUpdateGoal(goal.copy(morningReportEnabled = it))
                    }
                    ToggleRow("Weekly Sleep Review", goal.weeklyReviewEnabled) {
                        onUpdateGoal(goal.copy(weeklyReviewEnabled = it))
                    }
                }
            }
        }

        // 4. Smart Alarm
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Gentle Smart Alarms", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { showAddAlarmDialog = true }) { Text("+ Add Alarm") }
                    }
                    Text(
                        "Gradual volume ramp-up & snooze. Does not falsely claim REM-cycle detection without sensor hardware.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.alarms.forEach { alarm ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(
                                    String.format("%02d:%02d — %s", alarm.hour, alarm.minute, alarm.label),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text("Gradual ramp: ${alarm.gradualVolumeSeconds}s • Snooze: ${alarm.snoozeMinutes}m", style = MaterialTheme.typography.labelSmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(checked = alarm.enabled, onCheckedChange = { onSaveAlarm(alarm.copy(enabled = it)) })
                                TextButton(onClick = { onDeleteAlarm(alarm.id) }) { Text("Del") }
                            }
                        }
                    }
                }
            }
        }

        // 5. Appearance
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = goal.themeMode == mode,
                                onClick = { onUpdateGoal(goal.copy(themeMode = mode)) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            }
        }

        // 6. Optional AI Coach LLM API
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Optional LLM Coach API", style = MaterialTheme.typography.titleMedium)
                    Text("Leave blank to stay 100% offline with built-in coaching.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = llmUrl, onValueChange = { llmUrl = it }, label = { Text("OpenAI-Compatible Base URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = llmModel, onValueChange = { llmModel = it }, label = { Text("Model Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = llmKey, onValueChange = { llmKey = it }, label = { Text("API Key (stored locally)") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        onUpdateGoal(goal.copy(llmApiBaseUrl = llmUrl.trim(), llmModel = llmModel.trim(), llmApiKey = llmKey.trim()))
                    }) { Text("Save AI Config") }
                }
            }
        }

        // 7. Data Export, Backup & Privacy
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export, Encrypted Backup & Privacy", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Local-first SQLCipher AES-256 encrypted database. Zero ads, zero hidden analytics SDKs, zero cloud upload of raw phone logs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onExport("CSV") }) { Text("CSV") }
                        OutlinedButton(onClick = { onExport("JSON") }) { Text("JSON") }
                        OutlinedButton(onClick = { onExport("PDF") }) { Text("PDF Report") }
                    }
                    OutlinedButton(onClick = { showBackupDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Create Encrypted Local Backup (.smbak)")
                    }
                    Button(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Delete All SleepMind Data") }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete All Local Data?") },
            text = { Text("This permanently erases all phone activity events, sleep sessions, journals, alarms, and preferences stored by SleepMind.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteAllData(); showDeleteConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Everything") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showBackupDialog) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter an optional passphrase to encrypt the backup with AES-256-GCM before exporting.")
                    OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Backup Passphrase (optional)") })
                }
            },
            confirmButton = {
                Button(onClick = { onBackup(pass.ifBlank { null }); showBackupDialog = false }) { Text("Export Backup") }
            },
            dismissButton = { TextButton(onClick = { showBackupDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddAlarmDialog) {
        var hour by remember { mutableIntStateOf(7) }
        var minute by remember { mutableIntStateOf(0) }
        var label by remember { mutableStateOf("Morning Wake") }
        AlertDialog(
            onDismissRequest = { showAddAlarmDialog = false },
            title = { Text("New Gentle Alarm") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Alarm Label") })
                    Text("Hour: ${String.format("%02d", hour)}")
                    Slider(value = hour.toFloat(), onValueChange = { hour = it.roundToInt() }, valueRange = 0f..23f)
                    Text("Minute: ${String.format("%02d", minute)}")
                    Slider(value = minute.toFloat(), onValueChange = { minute = it.roundToInt() }, valueRange = 0f..55f, steps = 10)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveAlarm(SmartAlarmConfig(label = label, hour = hour, minute = minute, enabled = true))
                    showAddAlarmDialog = false
                }) { Text("Save & Schedule") }
            },
            dismissButton = { TextButton(onClick = { showAddAlarmDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (granted) {
            Text("Granted", style = MaterialTheme.typography.labelMedium, color = SleepMindColors.Emerald)
        } else {
            TextButton(onClick = onAction) { Text("Grant") }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
