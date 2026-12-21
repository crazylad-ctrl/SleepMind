package com.sleepmind.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.health.connect.client.PermissionController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sleepmind.ui.screens.HistoryScreen
import com.sleepmind.ui.screens.HomeScreen
import com.sleepmind.ui.screens.InsightsScreen
import com.sleepmind.ui.screens.SettingsScreen
import com.sleepmind.ui.screens.TrendsScreen
import com.sleepmind.ui.theme.SleepMindTheme
import com.sleepmind.ui.viewmodel.SleepMindViewModel
import java.io.File

@Composable
fun SleepMindRoot(
    viewModel: SleepMindViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshDeviceEnvironment()
    }

    val healthConnectPermLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.syncHealthConnectNow()
    }

    LaunchedEffect(state.statusBanner) {
        state.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    fun shareExportFile(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = when {
            file.name.endsWith(".csv") -> "text/csv"
            file.name.endsWith(".json") -> "application/json"
            file.name.endsWith(".pdf") -> "application/pdf"
            else -> "application/octet-stream"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share SleepMind Export"))
    }

    val tabs = listOf(
        "Home" to Icons.Default.Home,
        "Trends" to Icons.Default.Insights,
        "Insights" to Icons.Default.AutoAwesome,
        "History" to Icons.Default.CalendarMonth,
        "Settings" to Icons.Default.Settings
    )

    SleepMindTheme(themeMode = state.goalConfig.themeMode) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { idx, (title, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == idx,
                            onClick = {
                                selectedTab = idx
                                viewModel.refreshDeviceEnvironment()
                            },
                            icon = { Icon(icon, contentDescription = title) },
                            label = { Text(title) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(Modifier.padding(innerPadding)) {
                when (selectedTab) {
                    0 -> HomeScreen(
                        state = state,
                        onOpenUsageAccess = { context.startActivity(viewModel.compatHelper.createUsageAccessSettingsIntent()) },
                        onGrantConsent = { viewModel.grantConsentAndStartTracking() },
                        onAnalyzeNow = { viewModel.triggerAnalysisNow() },
                        onSyncHealthConnect = { viewModel.syncHealthConnectNow() },
                        onCorrectSession = { s, b, w -> viewModel.applyManualCorrection(s, b, w) },
                        onClassifyInterruption = { id, dur, cls -> viewModel.classifyInterruption(id, dur, cls) },
                        onSaveJournal = { viewModel.saveMorningJournal(it) },
                        onSaveEnvironment = { viewModel.saveEnvironment(it) },
                        onSaveManualSleep = { d, b, w, n -> viewModel.saveManualSleepEntry(d, b, w, n) }
                    )
                    1 -> TrendsScreen(state = state)
                    2 -> InsightsScreen(
                        state = state,
                        onRequestLlmCoach = { viewModel.requestOptionalLlmCoaching() }
                    )
                    3 -> HistoryScreen(
                        state = state,
                        onAddManualNap = { s, e, n -> viewModel.addManualNap(s, e, n) },
                        onConfirmNap = { viewModel.confirmNap(it) },
                        onDeleteNap = { viewModel.deleteNap(it) }
                    )
                    4 -> SettingsScreen(
                        state = state,
                        onOpenUsageAccess = { context.startActivity(viewModel.compatHelper.createUsageAccessSettingsIntent()) },
                        onOpenBatterySettings = { context.startActivity(viewModel.compatHelper.createBatteryOptimizationSettingsIntent()) },
                        onOpenExactAlarmSettings = { context.startActivity(viewModel.compatHelper.createExactAlarmSettingsIntent()) },
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onRequestHealthConnectPermissions = {
                            healthConnectPermLauncher.launch(viewModel.healthConnectManager.requiredPermissions)
                        },
                        onSyncHealthConnect = { viewModel.syncHealthConnectNow() },
                        onUpdateGoal = { viewModel.updateGoalConfig(it) },
                        onSaveAlarm = { viewModel.saveAndScheduleAlarm(it) },
                        onDeleteAlarm = { viewModel.deleteAlarm(it) },
                        onExport = { fmt -> viewModel.exportFile(fmt) { shareExportFile(it) } },
                        onBackup = { pass -> viewModel.createLocalBackup(pass) { shareExportFile(it) } },
                        onDeleteAllData = { viewModel.deleteAllData() }
                    )
                }
            }
        }
    }
}
