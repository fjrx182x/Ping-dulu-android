package com.example.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WorklogResponseDto(
    @Json(name = "success") val success: Boolean? = true,
    @Json(name = "period") val period: WorklogPeriodDto? = null,
    @Json(name = "technician") val technician: WorklogTechnicianDto? = null,
    @Json(name = "kpi") val kpi: WorklogKpiDto? = null,
    @Json(name = "tasks") val tasks: List<WorklogTaskItemDto>? = emptyList(),
    @Json(name = "document_meta") val documentMeta: WorklogMetaDto? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "error") val error: String? = null
)

@JsonClass(generateAdapter = true)
data class WorklogPeriodDto(
    @Json(name = "month") val month: String? = null,
    @Json(name = "month_name") val monthName: String? = null,
    @Json(name = "year") val year: Int? = null,
    @Json(name = "month_num") val monthNum: Int? = null,
    @Json(name = "days_in_month") val daysInMonth: Int? = null,
    @Json(name = "start_epoch_day") val startEpochDay: Long? = null,
    @Json(name = "end_epoch_day") val endEpochDay: Long? = null,
    @Json(name = "active_days_count") val activeDaysCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class WorklogTechnicianDto(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "username") val username: String? = null,
    @Json(name = "display_name") val displayName: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "role") val role: String? = null,
    @Json(name = "department") val department: String? = null,
    @Json(name = "sub_department") val subDepartment: String? = null,
    @Json(name = "avatar_url") val avatarUrl: String? = null,
    @Json(name = "is_active") val isActive: Any? = null,
    @Json(name = "supervisor") val supervisor: String? = null
) {
    val resolvedName: String
        get() = displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: name?.trim()?.takeIf { it.isNotEmpty() }
            ?: username?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Teknisi"

    val resolvedIsActive: Boolean
        get() = when (isActive) {
            null -> true
            else -> parseFlexibleBoolean(isActive)
        }
}

@JsonClass(generateAdapter = true)
data class WorklogKpiDto(
    @Json(name = "total_tasks") val totalTasks: Int? = null,
    @Json(name = "completed_tasks") val completedTasks: Int? = null,
    @Json(name = "in_progress_tasks") val inProgressTasks: Int? = null,
    @Json(name = "canceled_tasks") val canceledTasks: Int? = null,
    @Json(name = "pending_tasks") val pendingTasks: Int? = null,
    @Json(name = "total_tracked_seconds") val totalTrackedSeconds: Long? = null,
    @Json(name = "total_hours") val totalHours: String? = null,
    @Json(name = "total_hours_num") val totalHoursNum: Double? = null,
    @Json(name = "avg_hours_per_day") val avgHoursPerDay: String? = null,
    @Json(name = "completion_rate") val completionRate: Double? = null
)

@JsonClass(generateAdapter = true)
data class WorklogTaskItemDto(
    @Json(name = "no") val no: Int? = null,
    @Json(name = "id") val id: Long? = null,
    @Json(name = "ticket_code") val ticketCode: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "project_or_category") val projectOrCategory: String? = null,
    @Json(name = "site_location") val siteLocation: String? = null,
    @Json(name = "location") val location: String? = null,
    @Json(name = "task_location") val taskLocation: String? = null,
    @Json(name = "room") val room: String? = null,
    @Json(name = "ruangan") val ruangan: String? = null,
    @Json(name = "lokasi") val lokasi: String? = null,
    @Json(name = "site_name") val siteName: String? = null,
    @Json(name = "stage") val stage: String? = null,
    @Json(name = "priority") val priority: String? = null,
    @Json(name = "scheduled_date_epoch_day") val scheduledDateEpochDay: Long? = null,
    @Json(name = "formatted_date") val formattedDate: String? = null,
    @Json(name = "formatted_time") val formattedTime: String? = null,
    @Json(name = "tracked_seconds") val trackedSeconds: Long? = null,
    @Json(name = "formatted_duration") val formattedDuration: String? = null,
    @Json(name = "technical_notes") val technicalNotes: String? = null
)

@JsonClass(generateAdapter = true)
data class WorklogMetaDto(
    @Json(name = "doc_id") val docId: String? = null,
    @Json(name = "hash") val hash: String? = null,
    @Json(name = "generated_at") val generatedAt: Long? = null,
    @Json(name = "is_multi_page") val isMultiPage: Boolean? = null,
    @Json(name = "estimated_pages") val estimatedPages: Int? = null
)

@JsonClass(generateAdapter = true)
data class WorklogPrintTokenRequestDto(
    @Json(name = "month") val month: String
)

@JsonClass(generateAdapter = true)
data class WorklogPrintTokenResponseDto(
    @Json(name = "success") val success: Boolean? = null,
    @Json(name = "print_token") val printToken: String? = null,
    @Json(name = "expires_in") val expiresInSeconds: Int? = null,
    @Json(name = "message") val message: String? = null
)
