package com.ponto.clockin.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ponto.clockin.data.ScheduleConfig

@Composable
fun SettingsDialog(
    currentConfig: ScheduleConfig,
    onDismiss: () -> Unit,
    onSave: (ScheduleConfig) -> Unit
) {
    var notificationsEnabled by remember { mutableStateOf(currentConfig.notificationsEnabled) }
    var dailyWorkText by remember { mutableStateOf(currentConfig.dailyWorkMinutes.toString()) }
    var dailyToleranceText by remember { mutableStateOf(currentConfig.dailyToleranceMinutes.toString()) }
    var firstShiftText by remember { mutableStateOf(currentConfig.firstShiftMinutes.toString()) }
    var lunchBreakText by remember { mutableStateOf(currentConfig.lunchBreakMinutes.toString()) }
    var advanceText by remember { mutableStateOf(currentConfig.advanceNotifyMinutes.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurações") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Notificar próximo Clock-in",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { notificationsEnabled = it }
                    )
                }

                Text(
                    text = "As notificações só disparam nos dias em que você registrar uma Entrada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = dailyWorkText,
                    onValueChange = { dailyWorkText = it.filter(Char::isDigit) },
                    label = { Text("Jornada mínima diária (minutos)") },
                    supportingText = { Text("Ex.: 480 = 8h totais no dia") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = dailyToleranceText,
                    onValueChange = { dailyToleranceText = it.filter(Char::isDigit) },
                    label = { Text("Tolerância diária do banco (minutos)") },
                    supportingText = { Text("Ex.: 10 = até ±10min/dia não conta") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = firstShiftText,
                    onValueChange = { firstShiftText = it.filter(Char::isDigit) },
                    label = { Text("1º turno até intervalo (minutos)") },
                    supportingText = { Text("Ex.: 240 = 4h") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = lunchBreakText,
                    onValueChange = { lunchBreakText = it.filter(Char::isDigit) },
                    label = { Text("Duração do intervalo (minutos)") },
                    supportingText = { Text("Ex.: 60 = 1h") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = advanceText,
                    onValueChange = { advanceText = it.filter(Char::isDigit) },
                    label = { Text("Avisar antes (minutos)") },
                    supportingText = { Text("0 = no horário exato") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val updated = ScheduleConfig(
                        dailyWorkMinutes = dailyWorkText.toIntOrNull() ?: currentConfig.dailyWorkMinutes,
                        dailyToleranceMinutes = dailyToleranceText.toIntOrNull() ?: currentConfig.dailyToleranceMinutes,
                        firstShiftMinutes = firstShiftText.toIntOrNull() ?: currentConfig.firstShiftMinutes,
                        lunchBreakMinutes = lunchBreakText.toIntOrNull() ?: currentConfig.lunchBreakMinutes,
                        advanceNotifyMinutes = advanceText.toIntOrNull() ?: currentConfig.advanceNotifyMinutes,
                        notificationsEnabled = notificationsEnabled
                    )
                    onSave(updated)
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
