package com.example.data.repository

import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.data.remote.PingDuluApiService
import com.example.data.remote.dto.WorklogPrintTokenRequestDto
import com.example.data.remote.dto.WorklogTaskItemDto
import com.example.domain.model.AccountDeactivatedException
import com.example.domain.model.DEACTIVATED_ACCOUNT_MESSAGE
import com.example.domain.model.DateEpochUtil
import com.example.domain.model.WorklogData
import com.example.domain.model.WorklogItem
import com.example.domain.model.WorklogPeriodUtil
import com.example.domain.model.WorklogStage
import com.example.domain.model.isDeactivatedAccountErrorPayload
import com.example.domain.repository.WorklogRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class WorklogRepositoryImpl(
    private val taskDao: TaskDao? = null,
    private val apiServiceProvider: () -> PingDuluApiService
) : WorklogRepository {

    override suspend fun getMonthlyWorklog(month: String): Result<WorklogData> = withContext(Dispatchers.IO) {
        val normalizedMonth = month.trim().ifEmpty { WorklogPeriodUtil.currentYearMonthKey() }
        try {
            val response = apiServiceProvider().getIndividualWorklog(normalizedMonth)
            if (response.code() == 403) {
                val rawError = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("")
                if (isDeactivatedAccountErrorPayload(rawError)) {
                    return@withContext Result.failure(AccountDeactivatedException(DEACTIVATED_ACCOUNT_MESSAGE))
                }
                return@withContext Result.failure(
                    IllegalStateException("Akses ditolak saat mengambil worklog (HTTP 403).")
                )
            }
            if (response.code() == 401) {
                return@withContext Result.failure(
                    IllegalStateException("Sesi login berakhir (HTTP 401). Silakan login ulang.")
                )
            }
            val dto = response.body()
            if (!response.isSuccessful || dto == null) {
                val detail = runCatching { response.errorBody()?.string().orEmpty().take(120) }.getOrDefault("")
                val suffix = if (detail.isNotBlank()) ": $detail" else ""
                return@withContext Result.failure(
                    IllegalStateException("Gagal mengambil data worklog dari server (HTTP ${response.code()})$suffix")
                )
            }
            if (dto.success == false) {
                val errMsg = dto.message?.takeIf { it.isNotBlank() }
                    ?: dto.error?.takeIf { it.isNotBlank() }
                    ?: "Server gagal menyusun laporan worklog bulanan."
                return@withContext Result.failure(IllegalStateException(errMsg))
            }

            val parsedYearMonth = WorklogPeriodUtil.parseYearMonthKey(dto.period?.month ?: normalizedMonth)
            val resolvedMonthKey = dto.period?.month?.trim()?.takeIf { it.isNotEmpty() } ?: normalizedMonth
            val resolvedMonthName = dto.period?.monthName?.trim()?.takeIf { it.isNotEmpty() }
                ?: WorklogPeriodUtil.formatMonthLabel(resolvedMonthKey)
            val resolvedYear = dto.period?.year?.takeIf { it > 0 } ?: parsedYearMonth.first

            val localTasks = if (taskDao != null) {
                runCatching { taskDao.getAllTasks().first() }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val localTasksById = localTasks
                .filter { it.id > 0L }
                .associateBy { it.id }
            val localTasksByTicketCode = localTasks
                .mapNotNull { entity ->
                    normalizeTicketCode(entity.ticketCode)?.let { code -> code to entity }
                }
                .toMap()
            val localTasksByTitle = localTasks
                .mapNotNull { entity ->
                    normalizeTitle(entity.title)?.let { key -> key to entity }
                }
                .groupBy({ it.first }, { it.second })

            val rawTasks = dto.tasks.orEmpty()
            val domainItems = rawTasks.mapIndexed { idx, t ->
                val matchedTask = matchLocalTask(
                    item = t,
                    tasksById = localTasksById,
                    tasksByTicketCode = localTasksByTicketCode,
                    tasksByTitle = localTasksByTitle
                )
                val resolvedLocation = resolveWorklogLocation(item = t, matchedTask = matchedTask)
                val resolvedId = t.id?.takeIf { it > 0L }
                    ?: matchedTask?.id?.takeIf { it > 0L }
                    ?: (idx + 1L)
                val resolvedTicketCode = t.ticketCode?.trim()?.takeIf { it.isNotEmpty() }
                    ?: matchedTask?.ticketCode?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "-"
                val isUnsyncedLocal = matchedTask != null && !matchedTask.isSynced
                val resolvedTitle = if (isUnsyncedLocal && matchedTask?.title?.isNotBlank() == true) {
                    matchedTask.title.trim()
                } else {
                    t.title?.trim()?.takeIf { it.isNotEmpty() }
                        ?: matchedTask?.title?.trim()?.takeIf { it.isNotEmpty() }
                        ?: "Aktivitas Lapangan"
                }
                val fallbackEpochDay = t.scheduledDateEpochDay?.takeIf { it > 15_000L }
                    ?: matchedTask?.scheduledDateEpochDay?.takeIf { it > 15_000L }
                val resolvedFormattedDate = t.formattedDate?.trim()?.takeIf { it.isNotEmpty() }
                    ?: fallbackEpochDay?.let { DateEpochUtil.formatShortDayMonth(it) }
                    ?: "-"
                val resolvedFormattedTime = t.formattedTime?.trim()?.takeIf { it.isNotEmpty() }
                    ?: matchedTask?.scheduledTimeMinutes?.let { DateEpochUtil.formatScheduledClock(it) }
                    ?: "-"
                val resolvedFormattedDuration = if (isUnsyncedLocal && matchedTask != null) {
                    DateEpochUtil.formatDurationCompact(matchedTask.trackedSeconds)
                } else {
                    t.formattedDuration?.trim().orEmpty()
                }
                val resolvedTechnicalNotes = if (isUnsyncedLocal && matchedTask?.technicalNotes?.isNotBlank() == true) {
                    matchedTask.technicalNotes.trim()
                } else {
                    t.technicalNotes?.trim().orEmpty()
                }
                val resolvedStage = if (isUnsyncedLocal && matchedTask != null) {
                    WorklogStage.fromString(matchedTask.stage)
                } else {
                    WorklogStage.fromString(t.stage)
                }

                WorklogItem(
                    no = t.no?.takeIf { it > 0 } ?: (idx + 1),
                    id = resolvedId,
                    ticketCode = resolvedTicketCode,
                    title = resolvedTitle,
                    location = resolvedLocation,
                    formattedDate = resolvedFormattedDate,
                    formattedTime = resolvedFormattedTime,
                    formattedDuration = resolvedFormattedDuration,
                    technicalNotes = resolvedTechnicalNotes,
                    stage = resolvedStage
                )
            }

            val kpi = dto.kpi
            val totalTasks = kpi?.totalTasks ?: domainItems.size
            val completedTasks = kpi?.completedTasks ?: domainItems.count { it.stage == WorklogStage.DONE }
            val inProgressTasks = kpi?.inProgressTasks ?: domainItems.count { it.stage == WorklogStage.IN_PROGRESS }
            val canceledTasks = kpi?.canceledTasks ?: domainItems.count { it.stage == WorklogStage.CANCELED }
            val rawCompletionRate = kpi?.completionRate ?: if (totalTasks > 0) {
                ((completedTasks * 1000) / totalTasks) / 10.0
            } else {
                0.0
            }
            val completionRate = rawCompletionRate.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 0.0

            val tech = dto.technician
            val meta = dto.documentMeta
            val data = WorklogData(
                month = resolvedMonthKey,
                monthName = resolvedMonthName,
                year = resolvedYear,
                activeDaysCount = dto.period?.activeDaysCount ?: 0,
                technicianName = tech?.resolvedName ?: "Teknisi",
                technicianRole = tech?.role?.trim()?.takeIf { it.isNotEmpty() } ?: "technician",
                technicianAvatarUrl = tech?.avatarUrl?.trim()?.takeIf { it.isNotEmpty() },
                department = tech?.department?.trim()?.takeIf { it.isNotEmpty() } ?: "IC",
                subDepartment = tech?.subDepartment?.trim()?.takeIf { it.isNotEmpty() },
                supervisor = tech?.supervisor?.trim().orEmpty(),
                totalTasks = totalTasks,
                completedTasks = completedTasks,
                inProgressTasks = inProgressTasks,
                canceledTasks = canceledTasks,
                totalHours = kpi?.totalHours?.trim()?.takeIf { it.isNotEmpty() } ?: "0h",
                avgHoursPerDay = kpi?.avgHoursPerDay?.trim()?.takeIf { it.isNotEmpty() } ?: "0h/d",
                completionRate = completionRate,
                tasks = domainItems,
                docId = meta?.docId?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "WL-MON-${resolvedMonthKey.replace("-", "")}",
                auditHash = meta?.hash?.trim()?.takeIf { it.isNotEmpty() } ?: "VERIFIED",
                isMultiPage = meta?.isMultiPage ?: (domainItems.size > 14)
            )
            Result.success(data)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Gagal terhubung ke server PingDulu saat mengambil worklog."
            Result.failure(IllegalStateException(msg, e))
        }
    }

    override suspend fun requestShortLivedPrintToken(month: String): String? = withContext(Dispatchers.IO) {
        val normalizedMonth = month.trim().ifEmpty { WorklogPeriodUtil.currentYearMonthKey() }
        try {
            val response = apiServiceProvider().createWorklogPrintToken(
                WorklogPrintTokenRequestDto(month = normalizedMonth)
            )
            if (response.isSuccessful) {
                response.body()?.printToken?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    private fun matchLocalTask(
        item: WorklogTaskItemDto,
        tasksById: Map<Long, TaskEntity>,
        tasksByTicketCode: Map<String, TaskEntity>,
        tasksByTitle: Map<String, List<TaskEntity>>
    ): TaskEntity? {
        val normalizedCode = normalizeTicketCode(item.ticketCode)
        val byId = item.id?.takeIf { it > 0L }?.let { tasksById[it] }
        if (byId != null) {
            val idTaskCode = normalizeTicketCode(byId.ticketCode)
            if (normalizedCode == null || idTaskCode == null || normalizedCode == idTaskCode) {
                return byId
            }
        }
        val byCode = normalizedCode?.let { tasksByTicketCode[it] }
        if (byCode != null) return byCode

        val normalizedTitle = normalizeTitle(item.title)
        if (normalizedTitle != null) {
            val titleMatches = tasksByTitle[normalizedTitle].orEmpty()
            if (titleMatches.size == 1) {
                return titleMatches.first()
            }
            if (titleMatches.size > 1) {
                val epochDay = item.scheduledDateEpochDay?.takeIf { it > 15_000L }
                val cat = item.projectOrCategory?.trim()?.takeIf { it.isNotEmpty() }
                val narrowed = titleMatches.firstOrNull { cand ->
                    (epochDay != null && cand.scheduledDateEpochDay == epochDay) ||
                        (cat != null && cand.category.equals(cat, ignoreCase = true))
                }
                if (narrowed != null) return narrowed
                return titleMatches.first()
            }
        }
        return byId
    }

    private fun resolveWorklogLocation(
        item: WorklogTaskItemDto,
        matchedTask: TaskEntity?
    ): String {
        val localRaw = matchedTask?.location?.trim()?.takeIf { it.isNotEmpty() }
        val localSpecific = localRaw?.takeIf { !isNonSpecificOrCategoryLocation(it, item, matchedTask) }

        val dtoLocationRaw = item.location?.trim()?.takeIf { it.isNotEmpty() }
        val dtoLocationSpecific = dtoLocationRaw?.takeIf { !isNonSpecificOrCategoryLocation(it, item, matchedTask) }

        val dtoSiteLocationRaw = item.siteLocation?.trim()?.takeIf { it.isNotEmpty() }
        val dtoSiteLocationSpecific = dtoSiteLocationRaw?.takeIf { !isNonSpecificOrCategoryLocation(it, item, matchedTask) }

        val dtoAliases = listOfNotNull(
            item.taskLocation,
            item.lokasi,
            item.room,
            item.ruangan,
            item.siteName
        ).map { it.trim() }.filter { it.isNotEmpty() }
        val dtoAliasSpecific = dtoAliases.firstOrNull { !isNonSpecificOrCategoryLocation(it, item, matchedTask) }
        val dtoAliasRaw = dtoAliases.firstOrNull()

        return when {
            matchedTask != null && !matchedTask.isSynced && localRaw != null -> localRaw
            localSpecific != null -> localSpecific
            dtoLocationSpecific != null -> dtoLocationSpecific
            dtoAliasSpecific != null -> dtoAliasSpecific
            dtoSiteLocationSpecific != null -> dtoSiteLocationSpecific
            localRaw != null && !isGenericPlaceholder(localRaw) -> localRaw
            dtoLocationRaw != null && !isGenericPlaceholder(dtoLocationRaw) -> dtoLocationRaw
            dtoAliasRaw != null && !isGenericPlaceholder(dtoAliasRaw) -> dtoAliasRaw
            dtoSiteLocationRaw != null && !isGenericPlaceholder(dtoSiteLocationRaw) -> dtoSiteLocationRaw
            localRaw != null -> localRaw
            dtoLocationRaw != null -> dtoLocationRaw
            dtoSiteLocationRaw != null -> dtoSiteLocationRaw
            else -> "-"
        }
    }

    private fun normalizeTicketCode(raw: String?): String? {
        val clean = raw?.trim()
            ?.removePrefix("#")
            ?.trim()
            ?.uppercase()
            ?.takeIf { it.isNotEmpty() && it != "-" }
        return clean
    }

    private fun normalizeTitle(raw: String?): String? {
        val clean = raw?.trim()
            ?.lowercase()
            ?.replace(Regex("\\s+"), " ")
            ?.takeIf { it.isNotEmpty() }
        return clean
    }

    private fun isGenericPlaceholder(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        return clean.isEmpty() ||
            clean == "-" ||
            clean.equals("N/A", ignoreCase = true) ||
            clean.equals("null", ignoreCase = true) ||
            clean.equals(DEFAULT_PLACEHOLDER_LOCATION, ignoreCase = true)
    }

    private fun isNonSpecificOrCategoryLocation(
        raw: String?,
        item: WorklogTaskItemDto,
        matchedTask: TaskEntity?
    ): Boolean {
        if (isGenericPlaceholder(raw)) return true
        val clean = raw?.trim().orEmpty()
        val itemCategory = item.projectOrCategory?.trim()?.takeIf { it.isNotEmpty() }
        val localCategory = matchedTask?.category?.trim()?.takeIf { it.isNotEmpty() }
        val ticketPrefix = item.ticketCode?.trim()?.removePrefix("#")?.substringBefore('-')?.trim()
            ?.takeIf { it.isNotEmpty() }
        if ((itemCategory != null && clean.equals(itemCategory, ignoreCase = true)) ||
            (localCategory != null && clean.equals(localCategory, ignoreCase = true)) ||
            (ticketPrefix != null && clean.equals(ticketPrefix, ignoreCase = true))
        ) {
            return true
        }
        return clean.uppercase() in KNOWN_CATEGORY_CODES
    }

    companion object {
        private const val DEFAULT_PLACEHOLDER_LOCATION = "Lokasi Lapangan"
        private val KNOWN_CATEGORY_CODES = setOf(
            "NET", "SRV", "HRD", "ONB", "SEC", "INF", "SYS", "OPS", "DEV", "SUP", "CLD", "MTN", "GENERAL", "GEN"
        )
    }
}
