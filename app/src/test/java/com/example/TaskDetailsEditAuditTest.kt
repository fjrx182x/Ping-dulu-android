package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.TaskEntity
import com.example.data.remote.PingDuluApiService
import com.example.data.remote.dto.AddChecklistStepRequestDto
import com.example.data.remote.dto.AddCommentRequestDto
import com.example.data.remote.dto.AuthMeResponseDto
import com.example.data.remote.dto.AvatarUploadResponseDto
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
import com.example.data.remote.dto.UpdateUserRequestDto
import com.example.data.remote.dto.UserMutationResponseDto
import com.example.data.remote.dto.WorkTaskResponseDto
import com.example.data.remote.dto.WorklogPrintTokenRequestDto
import com.example.data.remote.dto.WorklogPrintTokenResponseDto
import com.example.data.remote.dto.WorklogResponseDto
import com.example.data.repository.TaskRepositoryImpl
import com.example.domain.model.Assignee
import com.example.domain.model.DateEpochUtil
import com.example.domain.model.Priority
import com.example.domain.model.Stage
import com.example.domain.model.Task
import com.example.domain.model.TaskPolicyHelper
import com.example.domain.model.TicketCategory
import com.example.domain.repository.SyncResult
import com.example.domain.repository.TaskRepository
import com.example.presentation.components.TaskDetailBottomSheet
import com.example.presentation.schedule.ScheduleViewModel
import com.example.ui.theme.PingDuluFieldOpsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class TaskDetailsEditAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: AppDatabase
    private val sampleEpochDay = DateEpochUtil.toEpochDay(2026, Calendar.DECEMBER, 8)
    private val sampleCreatedAtMillis = DateEpochUtil.combineEpochDayAndMinutesToMillis(
        epochDay = sampleEpochDay,
        minutesFromMidnight = 8 * 60 + 30
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun policy_onlyAdminAndAssignedTechnicianCanEditTaskDetails() {
        val assignedTask = sampleTask(
            assignees = listOf(Assignee(id = 7L, name = "fajar teknisi", role = "technician", isLead = true)),
            assignedToId = 7L,
            createdById = 99L,
            createdByName = "Teknisi Pembuat"
        )

        // 1. Admin & Administrator always allowed (even if not assigned)
        assertTrue(
            TaskPolicyHelper.canEditTaskDetails(
                task = assignedTask,
                currentUserId = 1L,
                currentUserName = "NOC Admin",
                currentUserRole = "admin"
            )
        )
        assertTrue(
            TaskPolicyHelper.canEditTaskDetails(
                task = assignedTask,
                currentUserId = 2L,
                currentUserName = "Super Admin",
                currentUserRole = "Administrator"
            )
        )

        // 2. Assigned technician allowed (by ID or name)
        assertTrue(
            TaskPolicyHelper.canEditTaskDetails(
                task = assignedTask,
                currentUserId = 7L,
                currentUserName = "fajar teknisi",
                currentUserRole = "technician"
            )
        )

        // 3. Creator who is NOT assigned (role technician) CANNOT edit
        assertFalse(
            TaskPolicyHelper.canEditTaskDetails(
                task = assignedTask,
                currentUserId = 99L,
                currentUserName = "Teknisi Pembuat",
                currentUserRole = "technician"
            )
        )

        // 4. Other unrelated technician or viewer CANNOT edit
        assertFalse(
            TaskPolicyHelper.canEditTaskDetails(
                task = assignedTask,
                currentUserId = 55L,
                currentUserName = "Teknisi Lain",
                currentUserRole = "technician"
            )
        )
        assertFalse(
            TaskPolicyHelper.canEditTaskDetails(
                task = assignedTask,
                currentUserId = 56L,
                currentUserName = "Viewer",
                currentUserRole = "viewer"
            )
        )

        // 5. Unassigned task cannot be edited by regular technician, only admin
        val unassignedTask = sampleTask(assignees = emptyList(), assignedToId = null)
        assertFalse(
            TaskPolicyHelper.canEditTaskDetails(
                task = unassignedTask,
                currentUserId = 7L,
                currentUserName = "fajar teknisi",
                currentUserRole = "technician"
            )
        )
        assertTrue(
            TaskPolicyHelper.canEditTaskDetails(
                task = unassignedTask,
                currentUserId = 1L,
                currentUserName = "Admin",
                currentUserRole = "admin"
            )
        )
    }

    @Test
    fun dateEpochUtil_roundTripsReportedTimeAndFormatsDuration() {
        val original = DateEpochUtil.combineEpochDayAndMinutesToMillis(
            epochDay = sampleEpochDay,
            minutesFromMidnight = 14 * 60 + 45
        )
        val (day, minutes) = DateEpochUtil.reportedDateAndTimeParts(original)
        assertEquals(sampleEpochDay, day)
        assertEquals(14 * 60 + 45, minutes)

        assertEquals("0m", DateEpochUtil.formatDurationCompact(0L))
        assertEquals("45m", DateEpochUtil.formatDurationCompact(45 * 60L))
        assertEquals("1j 30m", DateEpochUtil.formatDurationCompact(90 * 60L))
        assertEquals("2j 0m", DateEpochUtil.formatDurationCompact(7200L))
    }

    @Test
    fun repository_updateTaskDetails_persistsToRoomAndSendsPatch_andRollsBackOn403() = runBlocking {
        val dao = database.taskDao()
        val entity = TaskEntity(
            id = 301L,
            ticketCode = "HRD-301",
            title = "Judul Awal",
            category = TicketCategory.HRD.code,
            scheduledDateEpochDay = sampleEpochDay,
            scheduledTimeMinutes = 510,
            timeSlotLabel = "08:30",
            priority = Priority.P2_HIGH.apiValue,
            stage = Stage.DONE.apiValue,
            technicalNotes = "Catatan",
            trackedSeconds = 1800L,
            isTimerRunning = false,
            timerStartedAtMillis = null,
            location = "HRD",
            slaTargetTime = "",
            checklist = emptyList(),
            assignees = listOf(Assignee(7L, "fajar teknisi", "technician", isLead = true)),
            isSynced = true,
            createdAtMillis = sampleCreatedAtMillis,
            assignedToId = 7L,
            updatedAtMillis = sampleCreatedAtMillis
        )
        dao.upsertTask(entity)

        var lastPatchId: Long? = null
        var lastPatchBody: TaskPatchRequestDto? = null
        var return403 = false

        val api = EditAuditFakeApiService(
            patchHandler = { id, body ->
                lastPatchId = id
                lastPatchBody = body
                if (return403) {
                    Response.error(
                        403,
                        """{"message":"Hanya admin atau teknisi bertugas yang diizinkan."}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                } else {
                    Response.success("{}".toResponseBody("application/json".toMediaType()))
                }
            }
        )

        val repo = TaskRepositoryImpl(
            taskDao = dao,
            apiServiceProvider = { api },
            database = database
        )

        val newCreatedAt = DateEpochUtil.combineEpochDayAndMinutesToMillis(
            epochDay = sampleEpochDay,
            minutesFromMidnight = 13 * 60 + 20
        )
        val successResult = repo.updateTaskDetails(
            taskId = 301L,
            title = "Penggantian RAM DDR4 Ruang Dosen",
            location = "Ruang Dosen Lt. 2",
            createdAtMillis = newCreatedAt,
            trackedSeconds = 5400L
        )
        assertTrue(successResult.isSuccess)
        assertEquals(301L, lastPatchId)
        assertEquals("Penggantian RAM DDR4 Ruang Dosen", lastPatchBody?.title)
        assertEquals("Ruang Dosen Lt. 2", lastPatchBody?.location)
        assertEquals(newCreatedAt, lastPatchBody?.createdAtMillis)
        assertEquals(5400L, lastPatchBody?.trackedSeconds)

        val saved = dao.getTaskByIdOnce(301L)!!
        assertEquals("Penggantian RAM DDR4 Ruang Dosen", saved.title)
        assertEquals("Ruang Dosen Lt. 2", saved.location)
        assertEquals(newCreatedAt, saved.createdAtMillis)
        assertEquals(5400L, saved.trackedSeconds)
        assertTrue(saved.isSynced)

        // 403 policy rejection must roll back Room state
        return403 = true
        val deniedResult = repo.updateTaskDetails(
            taskId = 301L,
            title = "Tidak Sah",
            location = "Lokasi Tidak Sah",
            createdAtMillis = sampleCreatedAtMillis,
            trackedSeconds = 60L
        )
        assertTrue(deniedResult.isFailure)
        val rolledBack = dao.getTaskByIdOnce(301L)!!
        assertEquals("Penggantian RAM DDR4 Ruang Dosen", rolledBack.title)
        assertEquals("Ruang Dosen Lt. 2", rolledBack.location)
        assertEquals(5400L, rolledBack.trackedSeconds)
    }

    @Test
    fun ui_taskDetailSheetShowsEditForAssignedTechOrAdmin_hidesForUnauthorized_andSavesEdits() {
        val task = sampleTask(
            assignees = listOf(Assignee(7L, "fajar teknisi", "technician", isLead = true)),
            assignedToId = 7L
        )

        var savedTitle: String? = null
        var savedLocation: String? = null
        var savedCreatedAt: Long? = null
        var savedTrackedSeconds: Long? = null
        var roleState by androidx.compose.runtime.mutableStateOf("technician")
        var userIdState by androidx.compose.runtime.mutableLongStateOf(99L)
        var userNameState by androidx.compose.runtime.mutableStateOf("Teknisi Lain")

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                TaskDetailBottomSheet(
                    task = task,
                    onDismiss = {},
                    onToggleChecklistItem = { _, _ -> },
                    onToggleTimer = {},
                    onMarkCompleted = {},
                    onReopenTask = {},
                    currentUserId = userIdState,
                    currentUserName = userNameState,
                    currentUserRole = roleState,
                    onEditTaskDetails = { _, newTitle, newLoc, newCreatedAt, newSeconds ->
                        savedTitle = newTitle
                        savedLocation = newLoc
                        savedCreatedAt = newCreatedAt
                        savedTrackedSeconds = newSeconds
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Unauthorized technician must NOT see the edit button
        composeRule.onNodeWithTag("sheet_edit_task_button").assertDoesNotExist()
        composeRule.onNodeWithTag("sheet_duration_text").assertIsDisplayed()

        // 2. Switch to Assigned Technician -> Edit button appears and dialog saves all 4 fields
        userIdState = 7L
        userNameState = "fajar teknisi"
        roleState = "technician"
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_edit_task_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("edit_task_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_task_title_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("edit_task_title_input").performScrollTo().performTextInput("Installasi Printer Ruang Fakultas")
        composeRule.onNodeWithTag("edit_task_location_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("edit_task_location_input").performScrollTo().performTextInput("Ruang Fakultas Lt. 3")

        // Reset duration then set 1h + 30m via fields/preset
        composeRule.onNodeWithTag("edit_task_duration_reset").performScrollTo().performClick()
        composeRule.onNodeWithTag("edit_task_duration_preset_1h").performScrollTo().performClick()
        composeRule.onNodeWithTag("edit_task_duration_preset_30m").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Total: 1j 30m").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("edit_task_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals("Installasi Printer Ruang Fakultas", savedTitle)
        assertEquals("Ruang Fakultas Lt. 3", savedLocation)
        assertEquals(sampleCreatedAtMillis, savedCreatedAt)
        assertEquals(5400L, savedTrackedSeconds)
    }

    @Test
    fun viewModel_updateTaskDetails_enforcesAdminOrAssigneePolicy() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val task = sampleTask(
                id = 505L,
                assignees = listOf(Assignee(7L, "fajar teknisi", "technician", isLead = true)),
                assignedToId = 7L
            )
            var repoCallCount = 0
            val fakeRepo = object : TaskRepository {
                private val tasksFlow = MutableStateFlow(listOf(task))
                override fun observeTasksByEpochDay(epochDay: Long): Flow<List<Task>> = tasksFlow
                override fun observeTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<Task>> = tasksFlow
                override fun observeAllTasks(): Flow<List<Task>> = tasksFlow
                override fun observeActiveHeroTask(): Flow<Task?> = tasksFlow.map { it.firstOrNull() }
                override fun observeTaskById(taskId: Long): Flow<Task?> = tasksFlow.map { list -> list.firstOrNull { it.id == taskId } }
                override fun observeUnsyncedCount(): Flow<Int> = MutableStateFlow(0)
                override suspend fun initializeOfflineCache() {}
                override suspend fun refreshTasksFromServer(): SyncResult = SyncResult.Success(1, 0)
                override suspend fun toggleChecklistItem(taskId: Long, checklistId: Long) {}
                override suspend fun toggleTaskTimer(taskId: Long) {}
                override suspend fun persistTimerTick(taskId: Long, newTrackedSeconds: Long) {}
                override suspend fun updateTaskStage(taskId: Long, newStage: Stage) {}
                override suspend fun markTaskCompleted(taskId: Long) {}
                override suspend fun createQuickTask(
                    title: String,
                    category: TicketCategory,
                    priority: Priority,
                    epochDay: Long,
                    location: String,
                    scheduledTimeMinutes: Int?,
                    technicalNotes: String,
                    labels: List<String>,
                    assigneeIds: List<Long>,
                    labelIds: List<Long>,
                    checklistSteps: List<String>,
                    isRecurring: Boolean,
                    recurrenceInterval: String?
                ): Task = task
                override suspend fun login(username: String, password: String): Result<String> = Result.success("tok")
                override suspend fun clearSyncedCacheOnLogout() {}
                override suspend fun updateTaskDetails(
                    taskId: Long,
                    title: String,
                    location: String,
                    createdAtMillis: Long,
                    trackedSeconds: Long
                ): Result<Task> {
                    repoCallCount++
                    val updated = tasksFlow.value.first().copy(
                        title = title,
                        location = location,
                        createdAtMillis = createdAtMillis,
                        trackedSeconds = trackedSeconds
                    )
                    tasksFlow.value = listOf(updated)
                    return Result.success(updated)
                }
            }

            // 1. Non-assigned technician is blocked at ViewModel layer
            val unauthorizedVm = ScheduleViewModel(
                repository = fakeRepo,
                enableBackgroundTicker = false,
                enableSseStream = false,
                baseEpochDayProvider = { sampleEpochDay },
                initialUserIdForTesting = 88L,
                initialTechnicianNameForTesting = "Teknisi Lain",
                initialTechnicianRoleForTesting = "technician"
            )
            val unauthorizedJob = backgroundScope.launch { unauthorizedVm.uiState.collect {} }
            advanceUntilIdle()

            unauthorizedVm.updateTaskDetails(
                taskId = 505L,
                title = "Edit Ilegal",
                location = "Lokasi Ilegal",
                createdAtMillis = sampleCreatedAtMillis,
                trackedSeconds = 3600L
            )
            advanceUntilIdle()
            assertEquals(0, repoCallCount)
            assertTrue(
                unauthorizedVm.uiState.value.syncMessage?.contains("administrator", ignoreCase = true) == true
            )
            unauthorizedJob.cancel()
            unauthorizedVm.stopBackgroundJobs()

            // 2. Admin succeeds even when not assigned
            val adminVm = ScheduleViewModel(
                repository = fakeRepo,
                enableBackgroundTicker = false,
                enableSseStream = false,
                baseEpochDayProvider = { sampleEpochDay },
                initialUserIdForTesting = 1L,
                initialTechnicianNameForTesting = "Admin NOC",
                initialTechnicianRoleForTesting = "administrator"
            )
            val adminJob = backgroundScope.launch { adminVm.uiState.collect {} }
            advanceUntilIdle()

            adminVm.updateTaskDetails(
                taskId = 505L,
                title = "MiniPC Nvidia DGX Updated",
                location = "Lab AI Gedung D",
                createdAtMillis = sampleCreatedAtMillis + 60_000L,
                trackedSeconds = 7200L
            )
            advanceUntilIdle()
            assertEquals(1, repoCallCount)
            assertEquals("Detail tiket berhasil diperbarui.", adminVm.uiState.value.syncMessage)
            assertNull(adminVm.uiState.value.activeTaskLimitWarning)

            val latestTask = fakeRepo.observeTaskById(505L).first()!!
            assertEquals("MiniPC Nvidia DGX Updated", latestTask.title)
            assertEquals("Lab AI Gedung D", latestTask.location)
            assertEquals(sampleCreatedAtMillis + 60_000L, latestTask.createdAtMillis)
            assertEquals(7200L, latestTask.trackedSeconds)

            adminJob.cancel()
            adminVm.stopBackgroundJobs()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun sampleTask(
        id: Long = 10L,
        assignees: List<Assignee> = emptyList(),
        assignedToId: Long? = null,
        createdById: Long? = null,
        createdByName: String? = null
    ): Task {
        return Task(
            id = id,
            ticketCode = "HRD-$id",
            title = "Installasi dan pemasangan Unit MiniPC Nvidia DGX",
            category = TicketCategory.HRD,
            scheduledDateEpochDay = sampleEpochDay,
            scheduledTimeMinutes = 510,
            timeSlotLabel = "08:30",
            priority = Priority.P2_HIGH,
            stage = Stage.IN_PROGRESS,
            technicalNotes = "Pemasangan unit baru",
            trackedSeconds = 1800L,
            isTimerRunning = false,
            timerStartedAtMillis = null,
            location = "Lab DGX Lt. 2",
            slaTargetTime = "",
            checklist = emptyList(),
            assignees = assignees,
            createdAtMillis = sampleCreatedAtMillis,
            assignedToId = assignedToId,
            createdById = createdById,
            createdByName = createdByName
        )
    }
}

private class EditAuditFakeApiService(
    private val patchHandler: suspend (Long, TaskPatchRequestDto) -> Response<ResponseBody> = { _, _ ->
        Response.success("{}".toResponseBody("application/json".toMediaType()))
    }
) : PingDuluApiService {
    private val jsonMedia = "application/json".toMediaType()
    override suspend fun patchTask(id: Long, body: TaskPatchRequestDto): Response<ResponseBody> = patchHandler(id, body)
    override suspend fun getTasks(): Response<TaskResponseDto> = Response.success(TaskResponseDto())
    override suspend fun getIndividualWorklog(month: String?): Response<WorklogResponseDto> =
        Response.success(WorklogResponseDto(success = true))
    override suspend fun createWorklogPrintToken(body: WorklogPrintTokenRequestDto): Response<WorklogPrintTokenResponseDto> =
        Response.success(WorklogPrintTokenResponseDto(success = true, printToken = "ptok"))
    override suspend fun logout(): Response<ResponseBody> = Response.success("{}".toResponseBody(jsonMedia))
    override suspend fun login(body: LoginRequestDto): Response<LoginResponseDto> = error("unused")
    override suspend fun getUsersRaw(): Response<ResponseBody> = Response.success("[]".toResponseBody(jsonMedia))
    override suspend fun getLabelsRaw(): Response<ResponseBody> = Response.success("[]".toResponseBody(jsonMedia))
    override suspend fun getTaskDetailRaw(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun createTask(body: CreateTaskRequestDto): Response<CreateTaskResponseDto> = error("unused")
    override suspend fun updateStage(id: Long, body: StageUpdateDto): Response<Unit> = Response.success(Unit)
    override suspend fun updateTimer(id: Long, body: TimerActionRequestDto): Response<Unit> = Response.success(Unit)
    override suspend fun addChecklistStep(taskId: Long, body: AddChecklistStepRequestDto): Response<ResponseBody> = error("unused")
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
    override suspend fun deleteTask(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun getHolidays(year: Int): Response<HolidayResponseDto> = error("unused")
    override suspend fun getCalendar(year: Int, month: Int): Response<CalendarAgendaResponseDto> = error("unused")
    override suspend fun postSpeedTestRecord(body: SpeedTestRecordRequestDto): Response<ResponseBody> = error("unused")
    override suspend fun getSpeedTestRecordsRaw(): Response<ResponseBody> = error("unused")
    override suspend fun getMyProfile(): Response<AuthMeResponseDto> = error("unused")
    override suspend fun uploadUserAvatar(userId: Long, file: MultipartBody.Part): Response<AvatarUploadResponseDto> = error("unused")
    override suspend fun deleteUserAvatar(userId: Long): Response<UserMutationResponseDto> = error("unused")
    override suspend fun updateUserProfile(userId: Long, request: UpdateUserRequestDto): Response<UserMutationResponseDto> = error("unused")
}
