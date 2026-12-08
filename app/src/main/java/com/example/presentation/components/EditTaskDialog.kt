package com.example.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.DateEpochUtil
import com.example.domain.model.Task
import com.example.ui.theme.PingDuluNavy

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditTaskDialog(
    task: Task,
    isUpdating: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (title: String, location: String, createdAtMillis: Long, trackedSeconds: Long) -> Unit
) {
    val initialReportedParts = remember(task.id, task.createdAtMillis) {
        DateEpochUtil.reportedDateAndTimeParts(task.createdAtMillis)
    }
    val initialHours = remember(task.id, task.trackedSeconds) {
        (task.trackedSeconds.coerceAtLeast(0L) / 3600L).toInt()
    }
    val initialMinutes = remember(task.id, task.trackedSeconds) {
        ((task.trackedSeconds.coerceAtLeast(0L) % 3600L) / 60L).toInt()
    }

    var title by remember(task.id, task.title) { mutableStateOf(task.title) }
    var location by remember(task.id, task.location) { mutableStateOf(task.location) }
    var reportedEpochDay by remember(task.id, task.createdAtMillis) {
        mutableLongStateOf(initialReportedParts.first)
    }
    var reportedTimeMinutes by remember(task.id, task.createdAtMillis) {
        mutableIntStateOf(initialReportedParts.second)
    }
    var hoursText by remember(task.id, task.trackedSeconds) {
        mutableStateOf(initialHours.toString())
    }
    var minutesText by remember(task.id, task.trackedSeconds) {
        mutableStateOf(initialMinutes.toString())
    }
    var showTitleError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val parsedHours = hoursText.toLongOrNull()?.coerceIn(0L, 999L) ?: 0L
    val parsedMinutes = minutesText.toLongOrNull()?.coerceIn(0L, 999L) ?: 0L
    val previewTrackedSeconds = (parsedHours * 3600L) + (parsedMinutes * 60L)
    val previewCreatedAtMillis = remember(reportedEpochDay, reportedTimeMinutes) {
        DateEpochUtil.combineEpochDayAndMinutesToMillis(reportedEpochDay, reportedTimeMinutes)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .imePadding()
                .testTag("edit_task_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PingDuluNavy.copy(alpha = 0.12f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit tiket",
                                tint = PingDuluNavy,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Edit Detail Tiket",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = task.ticketCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("edit_task_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup edit tiket",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(weight = 1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Edit Judul
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            if (showTitleError && it.isNotBlank()) showTitleError = false
                        },
                        label = { Text("Judul Pekerjaan *") },
                        placeholder = { Text("Contoh: Penggantian RAM DDR4 Ruang Dosen") },
                        isError = showTitleError,
                        supportingText = if (showTitleError) {
                            { Text("Judul tiket tidak boleh kosong") }
                        } else {
                            null
                        },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_task_title_input")
                    )

                    // 2. Edit Lokasi Lapangan
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Lokasi Lapangan") },
                        placeholder = { Text("Contoh: Ruang Fakultas Lt. 2 / Lab DGX") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "Lokasi lapangan",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_task_location_input")
                    )

                    // 3. Edit Waktu Lapor
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "WAKTU LAPOR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.5.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { showDatePicker = true },
                                modifier = Modifier
                                    .weight(1.35f)
                                    .heightIn(min = 52.dp)
                                    .testTag("edit_task_reported_date_button"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = "Pilih tanggal lapor",
                                        tint = PingDuluNavy,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "TANGGAL LAPOR",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = DateEpochUtil.formatFullDate(reportedEpochDay),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = { showTimePicker = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("edit_task_reported_time_button"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = "Pilih jam lapor",
                                        tint = PingDuluNavy,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "JAM LAPOR",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = DateEpochUtil.formatScheduledClock(
                                                minutesFromMidnight = reportedTimeMinutes,
                                                referenceMillis = previewCreatedAtMillis
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Edit Waktu Pengerjaan (Lama Pengerjaan)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Lama pengerjaan",
                                    tint = PingDuluNavy,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "WAKTU PENGERJAAN (LAMA)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    letterSpacing = 0.5.sp
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = PingDuluNavy.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "Total: ${DateEpochUtil.formatDurationCompact(previewTrackedSeconds)}",
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                        .testTag("edit_task_duration_preview"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PingDuluNavy
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = hoursText,
                                onValueChange = { raw ->
                                    hoursText = raw.filter { it.isDigit() }.take(3)
                                },
                                label = { Text("Jam") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_task_duration_hours_input")
                            )
                            OutlinedTextField(
                                value = minutesText,
                                onValueChange = { raw ->
                                    minutesText = raw.filter { it.isDigit() }.take(3)
                                },
                                label = { Text("Menit") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_task_duration_minutes_input")
                            )
                        }

                        val addMinutesPreset: (Int) -> Unit = { deltaMinutes ->
                            val currentTotalMinutes = (parsedHours * 60L + parsedMinutes + deltaMinutes)
                                .coerceIn(0L, 999L * 60L)
                            hoursText = (currentTotalMinutes / 60L).toString()
                            minutesText = (currentTotalMinutes % 60L).toString()
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val presets = listOf(
                                Triple("+15m", 15, "edit_task_duration_preset_15m"),
                                Triple("+30m", 30, "edit_task_duration_preset_30m"),
                                Triple("+1j", 60, "edit_task_duration_preset_1h"),
                                Triple("+2j", 120, "edit_task_duration_preset_2h")
                            )
                            presets.forEach { (label, delta, tag) ->
                                Surface(
                                    onClick = { addMinutesPreset(delta) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.testTag(tag)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PingDuluNavy,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    hoursText = "0"
                                    minutesText = "0"
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.testTag("edit_task_duration_reset")
                            ) {
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isUpdating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("edit_task_cancel_button")
                    ) {
                        Text("Batal", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            val cleanTitle = title.trim()
                            if (cleanTitle.isEmpty()) {
                                showTitleError = true
                                return@Button
                            }
                            val finalCreatedAt = DateEpochUtil.combineEpochDayAndMinutesToMillis(
                                epochDay = reportedEpochDay,
                                minutesFromMidnight = reportedTimeMinutes
                            )
                            onSave(
                                cleanTitle,
                                location.trim().ifBlank { "Lokasi Lapangan" },
                                finalCreatedAt,
                                previewTrackedSeconds
                            )
                        },
                        enabled = !isUpdating,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PingDuluNavy,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.35f)
                            .heightIn(min = 48.dp)
                            .testTag("edit_task_save_button")
                    ) {
                        Text(
                            text = if (isUpdating) "Menyimpan..." else "Simpan Perubahan",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateEpochUtil.utcPickerMillisFromEpochDay(reportedEpochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            reportedEpochDay = DateEpochUtil.epochDayFromUtcPickerMillis(millis)
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("edit_task_date_dialog_confirm")
                ) {
                    Text("Pilih Tanggal", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = (reportedTimeMinutes / 60).coerceIn(0, 23),
            initialMinute = (reportedTimeMinutes % 60).coerceIn(0, 59),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = {
                Text(
                    text = "Pilih Jam Lapor (WIB)",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        reportedTimeMinutes = timePickerState.hour * 60 + timePickerState.minute
                        showTimePicker = false
                    },
                    modifier = Modifier.testTag("edit_task_time_dialog_confirm")
                ) {
                    Text("Simpan Jam", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
