package com.example.domain.model

import androidx.compose.runtime.Immutable
import java.util.Locale

enum class WorklogStage(
    val apiValue: String,
    val displayLabel: String
) {
    DONE("DONE", "DONE"),
    IN_PROGRESS("IN_PROGRESS", "IN_PROGRESS"),
    BACKLOG("BACKLOG", "BACKLOG"),
    CANCELED("CANCELED", "CANCELED");

    companion object {
        fun fromString(raw: String?): WorklogStage {
            return when (raw?.trim()?.uppercase(Locale.US)) {
                "DONE", "COMPLETED", "SELESAI" -> DONE
                "IN_PROGRESS", "INPROGRESS", "PROGRESS", "PROSES",
                "WAITING_USER", "WAITING", "PENDING_USER", "ON_HOLD" -> IN_PROGRESS
                "CANCELED", "CANCELLED", "DIBATALKAN" -> CANCELED
                else -> BACKLOG
            }
        }
    }
}

@Immutable
data class WorklogData(
    val month: String,
    val monthName: String,
    val year: Int,
    val activeDaysCount: Int,
    val technicianName: String,
    val technicianRole: String,
    val technicianAvatarUrl: String? = null,
    val department: String,
    val subDepartment: String? = null,
    val supervisor: String,
    val totalTasks: Int,
    val completedTasks: Int,
    val inProgressTasks: Int,
    val canceledTasks: Int,
    val totalHours: String,
    val avgHoursPerDay: String,
    val completionRate: Double,
    val tasks: List<WorklogItem>,
    val docId: String,
    val auditHash: String,
    val isMultiPage: Boolean
) {
    val departmentDisplay: String
        get() = formatDepartmentDisplay(department, subDepartment) ?: department
}

@Immutable
data class WorklogItem(
    val no: Int,
    val id: Long,
    val ticketCode: String,
    val title: String,
    val location: String,
    val formattedDate: String,
    val formattedTime: String,
    val formattedDuration: String,
    val technicalNotes: String,
    val stage: WorklogStage
)

@Immutable
data class WorklogUiState(
    val isPreviewVisible: Boolean = false,
    val isLoading: Boolean = false,
    val data: WorklogData? = null,
    val errorMessage: String? = null
)

object WorklogPeriodUtil {
    private val INDONESIAN_MONTHS = arrayOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    fun currentYearMonthKey(todayEpochDay: Long = DateEpochUtil.todayEpochDay()): String {
        val (year, month) = DateEpochUtil.yearMonthFromEpochDay(todayEpochDay)
        return formatYearMonthKey(year, month)
    }

    fun formatYearMonthKey(year: Int, month: Int): String {
        val clampedMonth = month.coerceIn(1, 12)
        return String.format(Locale.US, "%04d-%02d", year, clampedMonth)
    }

    fun parseYearMonthKey(monthKey: String): Pair<Int, Int> {
        val parts = monthKey.trim().split("-")
        if (parts.size == 2) {
            val year = parts[0].toIntOrNull()
            val month = parts[1].toIntOrNull()
            if (year != null && month != null && month in 1..12) {
                return year to month
            }
        }
        return DateEpochUtil.yearMonthFromEpochDay(DateEpochUtil.todayEpochDay())
    }

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val (year, month) = parseYearMonthKey(monthKey)
        var totalMonths = year * 12 + (month - 1) + deltaMonths
        if (totalMonths < 2020 * 12) totalMonths = 2020 * 12
        if (totalMonths > 2035 * 12 + 11) totalMonths = 2035 * 12 + 11
        val newYear = totalMonths / 12
        val newMonth = (totalMonths % 12) + 1
        return formatYearMonthKey(newYear, newMonth)
    }

    fun formatMonthLabel(monthKey: String): String {
        val (year, month) = parseYearMonthKey(monthKey)
        val monthName = INDONESIAN_MONTHS.getOrElse(month - 1) { "Bulan $month" }
        return "$monthName $year"
    }
}
