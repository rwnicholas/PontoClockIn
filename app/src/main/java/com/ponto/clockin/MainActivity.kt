package com.ponto.clockin

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.TimePunchEntity
import com.ponto.clockin.domain.WorkdayCalculator
import com.ponto.clockin.ui.PontoViewModel
import com.ponto.clockin.ui.components.DeletePunchDialog
import com.ponto.clockin.ui.components.PunchEditorDialog
import com.ponto.clockin.ui.components.SettingsDialog
import com.ponto.clockin.ui.screens.ClockInScreen
import com.ponto.clockin.ui.screens.HistoryScreen
import com.ponto.clockin.ui.screens.HoursBankScreen
import com.ponto.clockin.ui.theme.PontoClockInTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    private val viewModel: PontoViewModel by viewModels {
        PontoViewModel.factory((application as PontoApp).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PontoClockInTheme {
                PontoRootScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncTodayNotification()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PontoRootScreen(viewModel: PontoViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val todayState by viewModel.todayUiState.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedHistoryDate.collectAsStateWithLifecycle()
    val selectedDatePunches by viewModel.selectedDatePunches.collectAsStateWithLifecycle()
    val allDaySummaries by viewModel.allDaySummaries.collectAsStateWithLifecycle()
    val monthlyHoursBank by viewModel.monthlyHoursBank.collectAsStateWithLifecycle()
    val scheduleConfig by viewModel.scheduleConfig.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var editingPunch by remember { mutableStateOf<TimePunchEntity?>(null) }
    var deletingPunch by remember { mutableStateOf<TimePunchEntity?>(null) }
    var addingForDate by remember { mutableStateOf<LocalDate?>(null) }
    val exactAlarmMissing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.canScheduleExactAlarms().not()
    } else {
        false
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val targetMonth = monthlyHoursBank.month
            coroutineScope.launch {
                try {
                    val (csv, count) = viewModel.buildMonthExportCsv(targetMonth)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: error("Não foi possível abrir o arquivo para escrita")
                    }
                    val msg = if (count == 0) {
                        "Modelo CSV exportado para $targetMonth (sem batidas)"
                    } else {
                        "Exportado: $count batida(s) de $targetMonth"
                    }
                    viewModel.notifyFeedback(msg)
                } catch (e: Exception) {
                    viewModel.notifyFeedback("Erro ao exportar CSV: ${e.message ?: "falha"}")
                }
            }
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val csvText = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        } ?: error("Não foi possível ler o arquivo selecionado")
                    }
                    viewModel.importPunchesFromCsv(csvText)
                } catch (e: Exception) {
                    viewModel.notifyFeedback("Erro ao importar CSV: ${e.message ?: "falha"}")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.feedbackMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val title = when (selectedTab) {
                        0 -> "Ponto Clock-in"
                        1 -> "Histórico de Batidas"
                        else -> "Banco de Horas"
                    }
                    Text(title)
                },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Configurar lembretes"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                    label = { Text("Clock-in") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text("Histórico") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                    label = { Text("Banco") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> ClockInScreen(
                state = todayState,
                onClockInClick = { viewModel.onQuickClockIn() },
                onAddManualClick = { addingForDate = LocalDate.now() },
                onEditPunch = { editingPunch = it },
                onDeletePunch = { deletingPunch = it },
                exactAlarmMissing = exactAlarmMissing,
                onRequestExactAlarm = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                },
                modifier = Modifier.padding(innerPadding)
            )
            1 -> HistoryScreen(
                selectedDate = selectedDate,
                selectedDatePunches = selectedDatePunches,
                allDaySummaries = allDaySummaries,
                onSelectDate = { viewModel.selectHistoryDate(it) },
                onStepDate = { viewModel.stepHistoryDate(it) },
                onAddPunchForSelectedDate = { addingForDate = selectedDate },
                onEditPunch = { editingPunch = it },
                onDeletePunch = { deletingPunch = it },
                modifier = Modifier.padding(innerPadding)
            )
            else -> HoursBankScreen(
                bank = monthlyHoursBank,
                onStepMonth = { viewModel.stepBankMonth(it) },
                onSelectCurrentMonth = { viewModel.selectBankMonth(YearMonth.now()) },
                onExportMonthCsv = {
                    exportCsvLauncher.launch("PontoClockIn-${monthlyHoursBank.month}.csv")
                },
                onImportMonthCsv = {
                    importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                },
                onOpenDayInHistory = { date ->
                    viewModel.selectHistoryDate(date)
                    selectedTab = 1
                },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    editingPunch?.let { punch ->
        PunchEditorDialog(
            title = "Alterar batida",
            initialTime = punch.localTime(),
            initialType = punch.punchType,
            initialNote = punch.note,
            onDismiss = { editingPunch = null },
            onConfirm = { newTime, newType, newNote ->
                viewModel.updatePunch(punch, newTime, newType, newNote)
                editingPunch = null
            }
        )
    }

    addingForDate?.let { targetDate ->
        val dayPunches = if (targetDate == LocalDate.now()) todayState.punches else selectedDatePunches
        val suggestedType = WorkdayCalculator.determineNextPunchType(dayPunches)
        PunchEditorDialog(
            title = "Adicionar batida",
            initialTime = LocalTime.now(),
            initialType = suggestedType,
            initialNote = "",
            onDismiss = { addingForDate = null },
            onConfirm = { chosenTime, chosenType, note ->
                viewModel.addManualPunch(targetDate, chosenTime, chosenType, note)
                addingForDate = null
            }
        )
    }

    deletingPunch?.let { punch ->
        val label = "${punch.punchType.label} às ${punch.localTime().format(DateTimeFormatter.ofPattern("HH:mm"))}"
        DeletePunchDialog(
            punchLabel = label,
            onDismiss = { deletingPunch = null },
            onConfirm = {
                viewModel.deletePunch(punch)
                deletingPunch = null
            }
        )
    }

    if (showSettings) {
        SettingsDialog(
            currentConfig = scheduleConfig,
            onDismiss = { showSettings = false },
            onSave = { updated ->
                viewModel.saveScheduleConfig(updated)
                showSettings = false
            }
        )
    }
}
