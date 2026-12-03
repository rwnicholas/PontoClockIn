package com.ponto.clockin.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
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
    var firstShiftText by remember { mutableStateOf(currentConfig.firstShiftMinutes.toString()) }
    var lunchBreakText by remember { mutableStateOf(currentConfig.lunchBreakMinutes.toString()) }
    var secondShiftText by remember { mutableStateOf(currentConfig.secondShiftMinutes.toString()) }
    var advanceText by remember { mutableStateOf(currentConfig.advanceNotifyMinutes.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurar lembretes") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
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
                    value = secondShiftText,
                    onValueChange = { secondShiftText = it.filter(Char::isDigit) },
                    label = { Text("2º turno até saída final (minutos)") },
                    supportingText = { Text("Ex.: 240 = 4h") },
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
                        firstShiftMinutes = firstShiftText.toIntOrNull() ?: currentConfig.firstShiftMinutes,
                        lunchBreakMinutes = lunchBreakText.toIntOrNull() ?: currentConfig.lunchBreakMinutes,
                        secondShiftMinutes = secondShiftText.toIntOrNull() ?: currentConfig.secondShiftMinutes,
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
