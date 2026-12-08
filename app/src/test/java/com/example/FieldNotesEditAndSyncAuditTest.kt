package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.data.local.toEntity
import com.example.data.remote.PingDuluApiService
import com.example.data.remote.dto.AddChecklistStepRequestDto
import com.example.data.remote.dto.AddCommentRequestDto
import com.example.data.remote.dto.CalendarAgendaResponseDto
import com.example.data.remote.dto.ChecklistStepToggleDto
import com.example.data.remote.dto.ClaimTaskResponseDto
import com.example.data.remote.dto.CreateTaskRequestDto
import com.example.data.remote.dto.CreateTaskResponseDto
import com.example.data.remote.dto.HolidayResponseDto
import com.example.data.remote.dto.LoginRequestDto
import com.example.data.remote.dto.LoginResponseDto
import com.example.data.remote.dto.SpeedTestRecordRequestDto
import com.example.data.remote.dto.StageUpdateDto
import com.example.data.remote.dto.TaskPatchRequestDto
import com.example.data.remote.dto.TaskResponseDto
import com.example.data.remote.dto.TimerActionRequestDto
import com.example.data.remote.dto.WorkTaskResponseDto
import com.example.data.repository.TaskRepositoryImpl
import com.example.domain.model.Assignee
import com.example.domain.model.ChecklistItem
import com.example.domain.model.DateEpochUtil
import com.example.domain.model.Priority
import com.example.domain.model.Stage
import com.example.domain.model.Task
import com.example.domain.model.TaskPolicyHelper
import com.example.domain.model.TicketCategory
import com.example.presentation.components.TaskDetailBottomSheet
import com.example.ui.theme.PingDuluFieldOpsTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class FieldNotesEditAndSyncAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val todayEpochDay = DateEpochUtil.toEpochDay(2026, 11, 24)

    @Test
    fun policy_allowsEditingTechnicalNotesForDelegatedOrCreatedTasks() {
        val delegatedTask = Task(
            id = 1L,
            ticketCode = "PNG-1",
            title = "Pemasangan kembali Unifi AP",
            category = TicketCategory.HRD,
            scheduledDateEpochDay = todayEpochDay,
            timeSlotLabel = "09:00",
            priority = Priority.P3_NORMAL,
            stage = Stage.IN_PROGRESS,
            technicalNotes = "Dikerjakan",
            trackedSeconds = 0L,
            isTimerRunning = false,
            timerStartedAtMillis = null,
            location = "Lt. 2",
            slaTargetTime = "",
            checklist = emptyList(),
            assignees = listOf(Assignee(7L, "fajar teknisi", "technician", isLead = true)),
            assignedToId = 7L,
            createdById = 1L,
            createdByName = "Admin NOC",
            creatorClient = "web",
            creatorRole = "admin"
        )

        // 1. Assigned technician (delegated to Fajar Teknisi) can enter/edit field notes
        assertTrue(
            TaskPolicyHelper.canEditTechnicalNotes(
                task = delegatedTask,
                currentUserId = 7L,
                currentUserName = "fajar teknisi",
                currentUserRole = "technician"
            )
        )

        // 2. Technician who created the task (even if delegated to another technician #99) can edit field notes
        val createdByMeDelegatedToTeammate = delegatedTask.copy(
            id = 2L,
            assignees = listOf(Assignee(99L, "Budi", "technician", isLead = true)),
            assignedToId = 99L,
            createdById = 7L,
            createdByName = "fajar teknisi",
            creatorClient = "android",
            creatorRole = "technician"
        )
        assertTrue(
            TaskPolicyHelper.canEditTechnicalNotes(
                task = createdByMeDelegatedToTeammate,
                currentUserId = 7L,
                currentUserName = "fajar teknisi",
                currentUserRole = "technician"
            )
        )

        // 3. Unrelated technician (#88) who neither created nor is assigned to the ticket cannot edit
        assertFalse(
            TaskPolicyHelper.canEditTechnicalNotes(
                task = delegatedTask,
                currentUserId = 88L,
                currentUserName = "Teknisi Lain",
                currentUserRole = "technician"
            )
        )
    }

    @Test
    fun repository_updateTechnicalNotes_persistsToRoomAndPatchesServer() = runBlocking {
        val initialTask = Task(
            id = 101L,
            ticketCode = "PNG-1",
            title = "Pemasangan kembali Unifi AP",
            category = TicketCategory.HRD,
            scheduledDateEpochDay = todayEpochDay,
            timeSlotLabel = "09:00",
            priority = Priority.P3_NORMAL,
            stage = Stage.IN_PROGRESS,
            technicalNotes = "Dikerjakan",
            trackedSeconds = 0L,
            isTimerRunning = false,
            timerStartedAtMillis = null,
            location = "Koridor Lt. 2",
            slaTargetTime = "",
            checklist = listOf(ChecklistItem(1L, "Survey lapangan memastikan medan", isDone = true)),
            assignees = listOf(Assignee(7L, "fajar teknisi", "technician", isLead = true)),
            assignedToId = 7L
        ).toEntity()

        val dao = InMemoryFieldNotesTaskDao(listOf(initialTask))
        val api = FakeFieldNotesApiService()
        val repo = TaskRepositoryImpl(taskDao = dao, apiServiceProvider = { api })

        val updatedNote = "Temuan: PoE injector longgar.\nTindakan: Crimping ulang RJ45 Cat6 & pasang Unifi AP, sinyal -52 dBm normal."
        val res = repo.updateTechnicalNotes(taskId = 101L, technicalNotes = updatedNote)

        assertTrue("Expected updateTechnicalNotes to succeed", res.isSuccess)
        assertEquals(updatedNote, res.getOrThrow().technicalNotes)

        val stored = dao.getTaskByIdOnce(101L)
        assertNotNull(stored)
        assertEquals(updatedNote, stored?.technicalNotes)
        assertTrue("Expected task to be marked synced after 200 PATCH", stored?.isSynced == true)

        assertEquals(101L, api.lastPatchedTaskId)
        assertEquals(updatedNote, api.lastPatchBody?.technicalNotes)
    }

    @Test
    fun ui_taskDetailBottomSheet_showsInputOptionAndSavesFieldNotesOnDelegatedTask() {
        var savedTaskId: Long? = null
        var savedNotes: String? = null

        val taskFromScreenshot = Task(
            id = 1L,
            ticketCode = "PNG-1",
            title = "Pemasangan kembali Unifi AP",
            category = TicketCategory.HRD,
            scheduledDateEpochDay = todayEpochDay,
            timeSlotLabel = "09:00",
            priority = Priority.P3_NORMAL,
            stage = Stage.IN_PROGRESS,
            technicalNotes = "Dikerjakan",
            trackedSeconds = 120L,
            isTimerRunning = false,
            timerStartedAtMillis = null,
            location = "Koridor Lt. 2",
            slaTargetTime = "",
            checklist = listOf(
                ChecklistItem(1L, "Survey lapangan memastikan medan", isDone = true),
                ChecklistItem(2L, "Penanganan Merapikan Kembali", isDone = true),
                ChecklistItem(3L, "Pemasangan kembali Unifi AP", isDone = true),
                ChecklistItem(4L, "Pengetestan", isDone = true)
            ),
            assignees = listOf(Assignee(7L, "fajar teknisi", "technician", isLead = true)),
            assignedToId = 7L
        )

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                TaskDetailBottomSheet(
                    task = taskFromScreenshot,
                    onDismiss = {},
                    onToggleChecklistItem = { _, _ -> },
                    onToggleTimer = {},
                    onMarkCompleted = {},
                    onReopenTask = {},
                    currentUserId = 7L,
                    currentUserName = "fajar teknisi",
                    currentUserRole = "technician",
                    onUpdateTechnicalNotes = { id, notes ->
                        savedTaskId = id
                        savedNotes = notes
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Verify "+ Isi Catatan Lapangan" button is displayed in the CATATAN TEKNIS & LAPANGAN card
        composeRule.onNodeWithTag("sheet_technical_notes_card").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_edit_technical_notes_button").assertIsDisplayed()
        composeRule.onNodeWithText("+ Isi Catatan Lapangan").assertIsDisplayed()

        // 2. Tap "+ Isi Catatan Lapangan" to open the in-place field notes input
        composeRule.onNodeWithTag("sheet_edit_technical_notes_button").performClick()
        composeRule.waitForIdle()

        // 3. Enter field report notes and tap "Simpan Catatan"
        composeRule.onNodeWithTag("sheet_technical_notes_input")
            .performScrollTo()
            .performTextInput("Unifi AP sudah terpasang rapi, hasil test roaming & throughput normal 180 Mbps.")
        composeRule.onNodeWithTag("sheet_save_technical_notes_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(1L, savedTaskId)
        assertEquals(
            "Unifi AP sudah terpasang rapi, hasil test roaming & throughput normal 180 Mbps.",
            savedNotes
        )
    }
}

private class InMemoryFieldNotesTaskDao(initial: List<TaskEntity>) : TaskDao {
    private val map = LinkedHashMap<Long, TaskEntity>().apply {
        initial.forEach { put(it.id, it) }
    }
    private val flow = MutableStateFlow(map.values.toList())
    private fun emit() { flow.value = map.values.toList() }

    override fun getTasksByEpochDay(epochDay: Long): Flow<List<TaskEntity>> =
        flow.map { list -> list.filter { it.scheduledDateEpochDay == epochDay } }
    override fun getTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<TaskEntity>> =
        flow.map { list -> list.filter { it.scheduledDateEpochDay in startEpochDay..endEpochDay } }
    override fun getAllTasks(): Flow<List<TaskEntity>> = flow
    override fun getActiveHeroTask(): Flow<TaskEntity?> =
        flow.map { list -> list.firstOrNull { it.stage == Stage.IN_PROGRESS.apiValue } }
    override fun getTaskById(taskId: Long): Flow<TaskEntity?> =
        flow.map { list -> list.firstOrNull { it.id == taskId } }
    override suspend fun getTaskByIdOnce(taskId: Long): TaskEntity? = map[taskId]
    override suspend fun getTaskByClientSyncId(clientSyncId: String): TaskEntity? =
        map.values.firstOrNull { it.clientSyncId == clientSyncId }
    override suspend fun getUnsyncedTasks(): List<TaskEntity> = map.values.filter { !it.isSynced }
    override fun getUnsyncedCount(): Flow<Int> = flow.map { list -> list.count { !it.isSynced } }
    override suspend fun countTasks(): Int = map.size
    override suspend fun upsertTasks(tasks: List<TaskEntity>) { tasks.forEach { map[it.id] = it }; emit() }
    override suspend fun upsertTask(task: TaskEntity) { map[task.id] = task; emit() }
    override suspend fun updateChecklist(taskId: Long, checklistJson: String, isSynced: Boolean, updatedAtMillis: Long) = Unit
    override suspend fun updateTaskTimer(taskId: Long, seconds: Long, isRunning: Boolean, timerStartedAtMillis: Long?, isSynced: Boolean, updatedAtMillis: Long) = Unit
    override suspend fun pauseAllOtherTimers(excludeTaskId: Long, updatedAtMillis: Long) = Unit
    override suspend fun updateTaskStage(taskId: Long, stage: String, isRunning: Boolean, timerStartedAtMillis: Long?, isSynced: Boolean, updatedAtMillis: Long) = Unit
    override suspend fun markTaskSynced(taskId: Long) { map[taskId]?.let { map[taskId] = it.copy(isSynced = true) }; emit() }
    override suspend fun deleteTaskById(taskId: Long) { map.remove(taskId); emit() }
    override suspend fun deletePendingByClientSyncId(clientSyncId: String) {
        map.entries.removeAll { it.key < 0L && it.value.clientSyncId == clientSyncId }
        emit()
    }
    override suspend fun deleteStaleSyncedTasks(activeIds: List<Long>) = Unit
    override suspend fun deleteAllSyncedTasks() { map.entries.removeAll { it.value.isSynced }; emit() }
}

private class FakeFieldNotesApiService : PingDuluApiService {
    var lastPatchedTaskId: Long? = null
    var lastPatchBody: TaskPatchRequestDto? = null
    private val jsonMedia = "application/json".toMediaType()

    override suspend fun patchTask(id: Long, body: TaskPatchRequestDto): Response<ResponseBody> {
        lastPatchedTaskId = id
        lastPatchBody = body
        return Response.success("""{"success":true}""".toResponseBody(jsonMedia))
    }

    override suspend fun login(body: LoginRequestDto): Response<LoginResponseDto> = error("unused")
    override suspend fun getUsersRaw(): Response<ResponseBody> = error("unused")
    override suspend fun getLabelsRaw(): Response<ResponseBody> = error("unused")
    override suspend fun getTasks(): Response<TaskResponseDto> = error("unused")
    override suspend fun getTaskDetailRaw(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun createTask(body: CreateTaskRequestDto): Response<CreateTaskResponseDto> = error("unused")
    override suspend fun updateStage(id: Long, body: StageUpdateDto): Response<Unit> = Response.success(Unit)
    override suspend fun updateTimer(id: Long, body: TimerActionRequestDto): Response<Unit> = Response.success(Unit)
    override suspend fun toggleChecklistStep(id: Long, stepId: Long, body: ChecklistStepToggleDto): Response<Unit> = Response.success(Unit)
    override suspend fun getAttachmentsRaw(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun uploadAttachment(taskId: Long, file: MultipartBody.Part): Response<ResponseBody> = error("unused")
    override suspend fun getCommentsRaw(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun postComment(taskId: Long, body: AddCommentRequestDto): Response<ResponseBody> = error("unused")
    override suspend fun getActivitiesRaw(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun getActivitySingularRaw(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun getTaskLogsRaw(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun workTask(taskId: Long): Response<WorkTaskResponseDto> = error("unused")
    override suspend fun claimTask(taskId: Long): Response<ClaimTaskResponseDto> = error("unused")
    override suspend fun addChecklistStep(taskId: Long, body: AddChecklistStepRequestDto): Response<ResponseBody> = error("unused")
    override suspend fun deleteTask(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun getHolidays(year: Int): Response<HolidayResponseDto> = error("unused")
    override suspend fun getCalendar(year: Int, month: Int): Response<CalendarAgendaResponseDto> = error("unused")
    override suspend fun postSpeedTestRecord(body: SpeedTestRecordRequestDto): Response<ResponseBody> = Response.success("""{"success":true}""".toResponseBody(jsonMedia))
    override suspend fun getSpeedTestRecordsRaw(): Response<ResponseBody> = Response.success("""[]""".toResponseBody(jsonMedia))
    override suspend fun getMyProfile(): Response<com.example.data.remote.dto.AuthMeResponseDto> = Response.success(com.example.data.remote.dto.AuthMeResponseDto(success = true))
    override suspend fun uploadUserAvatar(userId: Long, file: MultipartBody.Part): Response<com.example.data.remote.dto.AvatarUploadResponseDto> = Response.success(com.example.data.remote.dto.AvatarUploadResponseDto(success = true))
    override suspend fun deleteUserAvatar(userId: Long): Response<com.example.data.remote.dto.UserMutationResponseDto> = Response.success(com.example.data.remote.dto.UserMutationResponseDto(success = true))
    override suspend fun updateUserProfile(userId: Long, request: com.example.data.remote.dto.UpdateUserRequestDto): Response<com.example.data.remote.dto.UserMutationResponseDto> = Response.success(com.example.data.remote.dto.UserMutationResponseDto(success = true))
    override suspend fun getIndividualWorklog(month: String?): Response<com.example.data.remote.dto.WorklogResponseDto> = Response.success(com.example.data.remote.dto.WorklogResponseDto(success = true))
    override suspend fun logout(): Response<ResponseBody> = Response.success(ResponseBody.create(null, "{}"))
    override suspend fun createWorklogPrintToken(body: com.example.data.remote.dto.WorklogPrintTokenRequestDto): Response<com.example.data.remote.dto.WorklogPrintTokenResponseDto> = Response.success(com.example.data.remote.dto.WorklogPrintTokenResponseDto(success = true))
}
