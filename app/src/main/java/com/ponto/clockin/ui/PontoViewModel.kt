package com.ponto.clockin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ponto.clockin.data.PontoRepository
import com.ponto.clockin.data.PunchType
import com.ponto.clockin.data.ScheduleConfig
import com.ponto.clockin.data.TimePunchEntity
import com.ponto.clockin.domain.HoursBankCalculator
import com.ponto.clockin.domain.MonthlyHoursBank
import com.ponto.clockin.domain.NextClockInCalculator
import com.ponto.clockin.domain.NextClockInPlan
import com.ponto.clockin.domain.WorkdayCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

data class DaySummary(
    val date: LocalDate,
    val punches: List<TimePunchEntity>,
    val workedMillis: Long
)

data class TodayUiState(
    val today: LocalDate = LocalDate.now(),
    val nowTime: LocalTime = LocalTime.now(),
    val nowMillis: Long = System.currentTimeMillis(),
    val punches: List<TimePunchEntity> = emptyList(),
    val nextPunchType: PunchType = PunchType.ENTRADA,
    val workedMillis: Long = 0L,
    val isCurrentlyWorking: Boolean = false,
    val nextClockInPlan: NextClockInPlan? = null
)

class PontoViewModel(
    private val repository: PontoRepository
) : ViewModel() {

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    private val _selectedHistoryDate = MutableStateFlow(LocalDate.now())
    val selectedHistoryDate: StateFlow<LocalDate> = _selectedHistoryDate.asStateFlow()

    private val _selectedBankMonth = MutableStateFlow(YearMonth.now())
    val selectedBankMonth: StateFlow<YearMonth> = _selectedBankMonth.asStateFlow()

    val scheduleConfig: StateFlow<ScheduleConfig> = repository.scheduleConfig

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val todayPunchesFlow = tickerFlow
        .map { LocalDate.now() }
        .distinctUntilChanged()
        .flatMapLatest { today -> repository.observePunchesForDay(today) }

    val todayUiState: StateFlow<TodayUiState> = combine(
        todayPunchesFlow,
        repository.scheduleConfig,
        tickerFlow
    ) { punches, config, nowMillis ->
        val today = LocalDate.now()
        val working = WorkdayCalculator.isCurrentlyWorking(punches)
        val worked = WorkdayCalculator.calculateWorkedMillis(
            dayPunchesSorted = punches,
            ongoingNowMillis = if (working) nowMillis else null
        )
        val nextType = WorkdayCalculator.determineNextPunchType(punches)
        val nextPlan = NextClockInCalculator.calculateNextPlan(
            todayPunchesSorted = punches,
            config = config,
            nowMillis = nowMillis
        )
        TodayUiState(
            today = today,
            nowTime = LocalTime.now(),
            nowMillis = nowMillis,
            punches = punches,
            nextPunchType = nextType,
            workedMillis = worked,
            isCurrentlyWorking = working,
            nextClockInPlan = nextPlan
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedDatePunches: StateFlow<List<TimePunchEntity>> =
        _selectedHistoryDate
            .flatMapLatest { date -> repository.observePunchesForDay(date) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val allDaySummaries: StateFlow<List<DaySummary>> = combine(
        repository.observeAllPunches(),
        tickerFlow
    ) { allPunches, nowMillis ->
        val today = LocalDate.now()
        allPunches
            .groupBy { it.localDate() }
            .entries
            .sortedByDescending { it.key }
            .map { (date, list) ->
                val sorted = list.sortedBy { it.timestampMillis }
                val worked = WorkdayCalculator.calculateWorkedMillis(
                    dayPunchesSorted = sorted,
                    ongoingNowMillis = if (date == today && WorkdayCalculator.isCurrentlyWorking(sorted)) nowMillis else null
                )
                DaySummary(date = date, punches = sorted, workedMillis = worked)
            }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val monthlyHoursBank: StateFlow<MonthlyHoursBank> = combine(
        _selectedBankMonth,
        repository.observeAllPunches(),
        repository.scheduleConfig,
        tickerFlow
    ) { month, allPunches, config, nowMillis ->
        HoursBankCalculator.calculateMonthlyBank(
            month = month,
            allPunches = allPunches,
            config = config,
            today = LocalDate.now(),
            nowMillis = nowMillis
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonthlyHoursBank(
            month = YearMonth.now(),
            dailyTargetMinutes = repository.scheduleConfig.value.dailyWorkMinutes,
            dailyToleranceMinutes = repository.scheduleConfig.value.dailyToleranceMinutes,
            entries = emptyList(),
            countedDays = 0,
            extraMinutes = 0L,
            missingMinutes = 0L,
            netBalanceMinutes = 0L,
            hasInProgressToday = false
        )
    )

    fun onQuickClockIn() {
        viewModelScope.launch {
            val saved = repository.quickClockInNow()
            val timeStr = saved.localTime().format(TIME_FORMATTER)
            _feedbackMessages.emit("${saved.punchType.label} registrada às $timeStr")
        }
    }

    fun selectHistoryDate(date: LocalDate) {
        _selectedHistoryDate.value = date
    }

    fun stepHistoryDate(days: Long) {
        _selectedHistoryDate.value = _selectedHistoryDate.value.plusDays(days)
    }

    fun selectBankMonth(month: YearMonth) {
        _selectedBankMonth.value = month
    }

    fun stepBankMonth(months: Long) {
        _selectedBankMonth.value = _selectedBankMonth.value.plusMonths(months)
    }

    fun addManualPunch(date: LocalDate, time: LocalTime, type: PunchType, note: String) {
        viewModelScope.launch {
            repository.addManualPunch(date, time, type, note)
            _feedbackMessages.emit("${type.label} adicionada às ${time.format(TIME_FORMATTER)}")
        }
    }

    fun updatePunch(punch: TimePunchEntity, newTime: LocalTime, newType: PunchType, newNote: String) {
        viewModelScope.launch {
            repository.updatePunch(punch, newTime, newType, newNote)
            _feedbackMessages.emit("Batida atualizada para ${newType.label} às ${newTime.format(TIME_FORMATTER)}")
        }
    }

    fun deletePunch(punch: TimePunchEntity) {
        viewModelScope.launch {
            repository.deletePunch(punch)
            _feedbackMessages.emit("Batida removida")
        }
    }

    fun saveScheduleConfig(config: ScheduleConfig) {
        viewModelScope.launch {
            repository.updateScheduleConfig(config)
            _feedbackMessages.emit("Configurações salvas")
        }
    }

    fun syncTodayNotification() {
        viewModelScope.launch {
            repository.syncTodayNotification()
        }
    }

    suspend fun buildMonthExportCsv(month: YearMonth): Pair<String, Int> {
        return repository.exportMonthCsv(month)
    }

    fun importPunchesFromCsv(csvContent: String) {
        viewModelScope.launch {
            val summary = repository.importCsv(csvContent)
            summary.primaryMonth?.let { _selectedBankMonth.value = it }

            val message = when {
                summary.importedCount > 0 -> {
                    val extras = buildList {
                        if (summary.skippedDuplicatesCount > 0) {
                            add("${summary.skippedDuplicatesCount} duplicada(s)")
                        }
                        if (summary.invalidRowsCount > 0) {
                            add("${summary.invalidRowsCount} inválida(s)")
                        }
                    }
                    if (extras.isEmpty()) {
                        "${summary.importedCount} batida(s) importada(s)"
                    } else {
                        "${summary.importedCount} batida(s) importada(s) (${extras.joinToString(", ")} ignoradas)"
                    }
                }
                summary.skippedDuplicatesCount > 0 ->
                    "Nenhuma batida nova (${summary.skippedDuplicatesCount} já existiam)"
                else ->
                    "Nenhuma batida válida encontrada no CSV"
            }
            _feedbackMessages.emit(message)
        }
    }

    fun notifyFeedback(message: String) {
        viewModelScope.launch {
            _feedbackMessages.emit(message)
        }
    }

    companion object {
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun factory(repository: PontoRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PontoViewModel(repository) as T
                }
            }
    }
}
