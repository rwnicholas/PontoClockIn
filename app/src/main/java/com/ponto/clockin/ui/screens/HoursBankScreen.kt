package com.ponto.clockin.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ponto.clockin.domain.DayBankEntry
import com.ponto.clockin.domain.HoursBankCalculator
import com.ponto.clockin.domain.MonthlyHoursBank
import com.ponto.clockin.domain.WorkdayCalculator
import com.ponto.clockin.ui.theme.EntradaColor
import com.ponto.clockin.ui.theme.SaidaColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BANK_LOCALE = Locale.forLanguageTag("pt-BR")
private val MONTH_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", BANK_LOCALE)
private val BANK_DAY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy (EEE)", BANK_LOCALE)

@Composable
fun HoursBankScreen(
    bank: MonthlyHoursBank,
    onStepMonth: (Long) -> Unit,
    onSelectCurrentMonth: () -> Unit,
    onExportMonthCsv: () -> Unit,
    onImportMonthCsv: () -> Unit,
    onOpenDayInHistory: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrentMonth = bank.month == YearMonth.now()
    val monthTitle = bank.month.format(MONTH_FORMATTER)
        .replaceFirstChar { it.titlecase(BANK_LOCALE) }

    val balanceColor = when {
        bank.netBalanceMinutes > 0L -> EntradaColor
        bank.netBalanceMinutes < 0L -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val balanceStatusLabel = when {
        bank.netBalanceMinutes > 0L -> "Horas extras acumuladas"
        bank.netBalanceMinutes < 0L -> "Horas a compensar"
        else -> "Saldo zerado"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { onStepMonth(-1) }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Mês anterior")
                        }
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { onStepMonth(1) }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Próximo mês")
                        }
                    }

                    if (!isCurrentMonth) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(onClick = onSelectCurrentMonth) {
                                Text("Voltar para mês atual")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onImportMonthCsv,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar CSV")
                        }
                        OutlinedButton(
                            onClick = onExportMonthCsv,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar CSV")
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = balanceStatusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = HoursBankCalculator.formatSignedMinutes(bank.netBalanceMinutes),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = balanceColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val targetStr = WorkdayCalculator.formatDuration(bank.dailyTargetMinutes * 60_000L)
                    Text(
                        text = "${bank.countedDays} dia(s) contabilizado(s) • Meta: $targetStr/dia • Tolerância: ±${bank.dailyToleranceMinutes}min",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BankMetricBox(
                            label = "Extras",
                            value = HoursBankCalculator.formatSignedMinutes(bank.extraMinutes),
                            valueColor = EntradaColor,
                            modifier = Modifier.weight(1f)
                        )
                        BankMetricBox(
                            label = "A compensar",
                            value = HoursBankCalculator.formatSignedMinutes(-bank.missingMinutes),
                            valueColor = if (bank.missingMinutes > 0L) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (bank.hasInProgressToday) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "O dia de hoje está em andamento e só entra no saldo ao encerrar o expediente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Detalhamento diário",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (bank.entries.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nenhum dia registrado neste mês. Dias sem batidas não entram no cálculo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(bank.entries, key = { it.date.toEpochDay() }) { entry ->
                DayBankRowCard(
                    entry = entry,
                    onClick = { onOpenDayInHistory(entry.date) }
                )
            }
        }
    }
}

@Composable
private fun BankMetricBox(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor
            )
        }
    }
}

@Composable
private fun DayBankRowCard(
    entry: DayBankEntry,
    onClick: () -> Unit
) {
    val badgeText: String
    val badgeColor = when {
        entry.isInProgress -> {
            badgeText = "Em andamento"
            SaidaColor
        }
        entry.isWithinTolerance -> {
            badgeText = "00h 00min"
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        entry.balanceMinutes > 0L -> {
            badgeText = HoursBankCalculator.formatSignedMinutes(entry.balanceMinutes)
            EntradaColor
        }
        else -> {
            badgeText = HoursBankCalculator.formatSignedMinutes(entry.balanceMinutes)
            MaterialTheme.colorScheme.error
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.date.format(BANK_DAY_FORMATTER),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                val workedText = "Trabalhado: ${WorkdayCalculator.formatDuration(entry.workedMillis)}"
                val extraInfo = if (entry.isWithinTolerance && entry.rawDiffMinutes != 0L) {
                    " (${HoursBankCalculator.formatSignedMinutes(entry.rawDiffMinutes)} na tolerância)"
                } else {
                    ""
                }
                Text(
                    text = workedText + extraInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                color = badgeColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = badgeText,
                    color = badgeColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
