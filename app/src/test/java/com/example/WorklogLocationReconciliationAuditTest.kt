package com.example

import android.content.Context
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
import com.example.data.remote.dto.TaskDto
import com.example.data.remote.dto.TaskPatchRequestDto
import com.example.data.remote.dto.TaskResponseDto
import com.example.data.remote.dto.TimerActionRequestDto
import com.example.data.remote.dto.UpdateUserRequestDto
import com.example.data.remote.dto.UserMutationResponseDto
import com.example.data.remote.dto.WorkTaskResponseDto
import com.example.data.remote.dto.WorklogKpiDto
import com.example.data.remote.dto.WorklogMetaDto
import com.example.data.remote.dto.WorklogPeriodDto
import com.example.data.remote.dto.WorklogPrintTokenRequestDto
import com.example.data.remote.dto.WorklogPrintTokenResponseDto
import com.example.data.remote.dto.WorklogResponseDto
import com.example.data.remote.dto.WorklogTaskItemDto
import com.example.data.remote.dto.WorklogTechnicianDto
import com.example.data.repository.TaskRepositoryImpl
import com.example.data.repository.WorklogRepositoryImpl
import com.example.domain.model.Priority
import com.example.domain.model.Stage
import com.example.domain.model.TicketCategory
import com.example.domain.model.WorklogData
import com.example.domain.model.WorklogStage
import com.example.domain.repository.SyncResult
import com.example.domain.repository.WorklogRepository
import com.example.presentation.schedule.ScheduleViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import android.os.Looper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorklogLocationReconciliationAuditTest {

    private lateinit var database: AppDatabase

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
    fun worklogRepository_reconcilesMismatchedSiteLocationWithRoomTaskByTicketCode() = runTest {
        val dao = database.taskDao()
        dao.upsertTasks(
            listOf(
                sampleEntity(
                    id = 42L,
                    ticketCode = "NET-20608",
                    title = "AP Cinema (Unifi) terlepas dari plafon",
                    location = "Gedung Utama Lt. 3",
                    isSynced = true
                ),
                sampleEntity(
                    id = 43L,
                    ticketCode = "SRV-101",
                    title = "Cek UPS Rack 2",
                    location = "Ruang Server NOC B",
                    isSynced = true
                )
            )
        )

        val api = WorklogAuditFakeApiService(
            worklogHandler = {
                Response.success(
                    WorklogResponseDto(
                        success = true,
                        period = WorklogPeriodDto(month = "2026-12", monthName = "Desember 2026", year = 2026),
                        technician = WorklogTechnicianDto(id = 2L, displayName = "Fajar"),
                        kpi = WorklogKpiDto(totalTasks = 2, completedTasks = 1, inProgressTasks = 1),
                        tasks = listOf(
                            // Server omits id & location and returns derived/wrong site_location
                            WorklogTaskItemDto(
                                no = 1,
                                id = null,
                                ticketCode = "NET-20608",
                                title = "AP Cinema (Unifi) terlepas dari plafon",
                                siteLocation = "CINEMA G6 L4",
                                location = null,
                                stage = "IN_PROGRESS",
                                formattedDate = "08/12",
                                formattedTime = "09:00",
                                technicalNotes = "Pasang bracket baru"
                            ),
                            // Server returns generic placeholder site_location
                            WorklogTaskItemDto(
                                no = 2,
                                id = null,
                                ticketCode = "SRV-101",
                                title = "Cek UPS Rack 2",
                                siteLocation = "Lokasi Lapangan",
                                location = null,
                                stage = "DONE",
                                formattedDate = "08/12",
                                formattedTime = "10:30"
                            )
                        ),
                        documentMeta = WorklogMetaDto(docId = "WL-202612", hash = "ABC123")
                    )
                )
            }
        )

        val repo = WorklogRepositoryImpl(apiServiceProvider = { api }, taskDao = dao)
        val result = repo.getMonthlyWorklog("2026-12")
        assertTrue(result.isSuccess)

        val items = result.getOrThrow().tasks
        assertEquals(2, items.size)
        assertEquals(42L, items[0].id)
        assertEquals("Gedung Utama Lt. 3", items[0].location)
        assertEquals(43L, items[1].id)
        assertEquals("Ruang Server NOC B", items[1].location)
    }

    @Test
    fun worklogRepository_prioritizesDtoLocationOverSiteLocationAndUnsyncedEditsFirst() = runTest {
        val dao = database.taskDao()
        dao.upsertTasks(
            listOf(
                sampleEntity(
                    id = 88L,
                    ticketCode = "NET-88",
                    title = "Ganti Patch Cord",
                    location = "Ruang Core Lt. 5 (Lokal Terbaru)",
                    technicalNotes = "Catatan lokal belum sync",
                    stage = Stage.DONE.apiValue,
                    isSynced = false
                )
            )
        )

        val api = WorklogAuditFakeApiService(
            worklogHandler = {
                Response.success(
                    WorklogResponseDto(
                        success = true,
                        period = WorklogPeriodDto(month = "2026-12", monthName = "Desember 2026", year = 2026),
                        tasks = listOf(
                            // Unsynced local task should override stale server location, notes, and stage
                            WorklogTaskItemDto(
                                no = 1,
                                id = 88L,
                                ticketCode = "NET-88",
                                title = "Ganti Patch Cord",
                                siteLocation = "LOKASI SALAH",
                                location = "Lokasi Lama Server",
                                stage = "IN_PROGRESS",
                                technicalNotes = "Dikerjakan"
                            ),
                            // Unmatched server item having both location and site_location must prefer location
                            WorklogTaskItemDto(
                                no = 2,
                                id = 99L,
                                ticketCode = "HRD-99",
                                title = "Perbaikan Printer",
                                siteLocation = "CINEMA G6 L4",
                                location = "Ruang Finance Lt. 1",
                                stage = "DONE"
                            )
                        )
                    )
                )
            }
        )

        val repo = WorklogRepositoryImpl(apiServiceProvider = { api }, taskDao = dao)
        val items = repo.getMonthlyWorklog("2026-12").getOrThrow().tasks

        assertEquals("Ruang Core Lt. 5 (Lokal Terbaru)", items[0].location)
        assertEquals("Catatan lokal belum sync", items[0].technicalNotes)
        assertEquals(WorklogStage.DONE, items[0].stage)

        assertEquals("Ruang Finance Lt. 1", items[1].location)
    }

    @Test
    fun worklogRepository_overridesCategoryCodeHrdInDtoLocationUsingTitleAndRoomTask() = runTest {
        val dao = database.taskDao()
        dao.upsertTasks(
            listOf(
                sampleEntity(
                    id = 301L,
                    ticketCode = "HRD-301",
                    title = "Penggantian RAM DDR 4 , Dosen Uyok Saputro",
                    location = "Ruang Dosen Utama",
                    isSynced = true
                ).copy(category = TicketCategory.HRD.code),
                sampleEntity(
                    id = 302L,
                    ticketCode = "HRD-302",
                    title = "Installasi Printer Ruang Fakultas",
                    location = "Ruang Fakultas Lt. 2",
                    isSynced = true
                ).copy(category = TicketCategory.HRD.code)
            )
        )

        val api = WorklogAuditFakeApiService(
            worklogHandler = {
                Response.success(
                    WorklogResponseDto(
                        success = true,
                        period = WorklogPeriodDto(month = "2026-12", monthName = "Desember 2026", year = 2026),
                        tasks = listOf(
                            // Server sends category code "HRD" in both location & site_location and omits id
                            WorklogTaskItemDto(
                                no = 1,
                                id = null,
                                ticketCode = "HRD-301",
                                title = "Penggantian RAM DDR 4 , Dosen Uyok Saputro",
                                projectOrCategory = "HRD",
                                siteLocation = "HRD",
                                location = "HRD",
                                stage = "DONE"
                            ),
                            // Server omits BOTH id and matching ticketCode, matching only via normalized title
                            WorklogTaskItemDto(
                                no = 2,
                                id = null,
                                ticketCode = null,
                                title = "  Installasi   Printer Ruang Fakultas ",
                                projectOrCategory = "HRD",
                                siteLocation = "HRD",
                                location = "HRD",
                                stage = "DONE"
                            ),
                            // Unmatched item whose location fell back to category code "HRD" while ruangan has real room
                            WorklogTaskItemDto(
                                no = 3,
                                id = 999L,
                                ticketCode = "HRD-999",
                                title = "Installasi dan pemasangan Unit MiniPC Nvidia DGX",
                                projectOrCategory = "HRD",
                                siteLocation = "HRD",
                                location = "HRD",
                                ruangan = "Lab AI DGX Lt. 3",
                                stage = "DONE"
                            )
                        )
                    )
                )
            }
        )

        val repo = WorklogRepositoryImpl(apiServiceProvider = { api }, taskDao = dao)
        val items = repo.getMonthlyWorklog("2026-12").getOrThrow().tasks

        assertEquals(3, items.size)
        assertEquals("Ruang Dosen Utama", items[0].location)
        assertEquals("Ruang Fakultas Lt. 2", items[1].location)
        assertEquals("Lab AI DGX Lt. 3", items[2].location)
    }

    @Test
    fun taskRepository_pullSnapshotPreservesExistingLocationWhenServerDtoOmitsLocation() = runTest {
        val dao = database.taskDao()
        dao.upsertTask(
            sampleEntity(
                id = 55L,
                ticketCode = "NET-55",
                title = "Upgrade Switch",
                location = "Rak Core Gedung C",
                isSynced = true
            )
        )

        val api = WorklogAuditFakeApiService(
            tasksHandler = {
                Response.success(
                    TaskResponseDto(
                        tasks = listOf(
                            TaskDto(
                                id = 55L,
                                ticketCode = "NET-55",
                                title = "Upgrade Switch",
                                projectOrCategory = "NET",
                                scheduledDateEpochDay = 20780L,
                                priority = "P2_HIGH",
                                stage = "IN_PROGRESS",
                                location = null
                            )
                        )
                    )
                )
            }
        )

        val repo = TaskRepositoryImpl(
            taskDao = dao,
            apiServiceProvider = { api },
            database = database
        )
        val syncResult = repo.refreshTasksFromServer()
        assertTrue(syncResult is SyncResult.Success)

        val stored = dao.getTaskByIdOnce(55L)
        assertEquals("Rak Core Gedung C", stored?.location)
    }

    @Test
    fun scheduleViewModel_openWorklogPreviewFlushesUnsyncedTasksAndClearsStaleMonthData() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val dao = database.taskDao()
            dao.upsertTask(
                sampleEntity(
                    id = -100L,
                    ticketCode = "NET-901",
                    title = "Tarik Kabel Baru",
                    location = "Lobby Barat",
                    isSynced = false
                )
            )

            val events = mutableListOf<String>()
            val api = WorklogAuditFakeApiService(
                createTaskHandler = { req ->
                    events += "push:${req.location}"
                    Response.success(
                        CreateTaskResponseDto(
                            success = true,
                            task = TaskDto(
                                id = 901L,
                                ticketCode = req.ticketCode,
                                title = req.title,
                                projectOrCategory = req.projectOrCategory,
                                scheduledDateEpochDay = req.scheduledDateEpochDay,
                                priority = req.priority,
                                stage = req.stage,
                                location = req.location,
                                clientSyncId = req.clientSyncId
                            )
                        )
                    )
                },
                tasksHandler = {
                    Response.success(
                        TaskResponseDto(
                            tasks = listOf(
                                TaskDto(
                                    id = 901L,
                                    ticketCode = "NET-901",
                                    title = "Tarik Kabel Baru",
                                    projectOrCategory = "NET",
                                    scheduledDateEpochDay = 20780L,
                                    priority = "P2_HIGH",
                                    stage = "BACKLOG",
                                    location = "Lobby Barat"
                                )
                            )
                        )
                    )
                }
            )
            val taskRepo = TaskRepositoryImpl(
                taskDao = dao,
                apiServiceProvider = { api },
                database = database
            )

            var worklogDelayMs = 0L
            val fakeWorklogRepo = object : WorklogRepository {
                override suspend fun getMonthlyWorklog(month: String): Result<WorklogData> {
                    events += "worklog:$month"
                    if (worklogDelayMs > 0L) delay(worklogDelayMs)
                    return Result.success(
                        WorklogData(
                            month = month,
                            monthName = "Desember 2026",
                            year = 2026,
                            activeDaysCount = 1,
                            technicianName = "Fajar",
                            technicianRole = "technician",
                            department = "IC",
                            supervisor = "NOC Lead",
                            totalTasks = 1,
                            completedTasks = 0,
                            inProgressTasks = 0,
                            canceledTasks = 0,
                            totalHours = "0h",
                            avgHoursPerDay = "0h/d",
                            completionRate = 0.0,
                            tasks = emptyList(),
                            docId = "WL-$month",
                            auditHash = "HASH",
                            isMultiPage = false
                        )
                    )
                }

                override suspend fun requestShortLivedPrintToken(month: String): String = "ptok_$month"
            }

            val viewModel = ScheduleViewModel(
                repository = taskRepo,
                enableBackgroundTicker = false,
                enableSseStream = false,
                baseEpochDayProvider = { 20780L },
                worklogRepository = fakeWorklogRepo
            )
            suspend fun pumpUntil(condition: suspend () -> Boolean) {
                val deadline = System.currentTimeMillis() + 5_000L
                while (!condition()) {
                    assertTrue(
                        "Timed out waiting for Room/IO coroutine completion",
                        System.currentTimeMillis() < deadline
                    )
                    dispatcher.scheduler.runCurrent()
                    Shadows.shadowOf(Looper.getMainLooper()).idle()
                    Thread.sleep(10L)
                }
            }

            // Keep uiState active and confirm Room sees pending unsynced row
            val collectorJob = backgroundScope.launch { viewModel.uiState.collect {} }
            pumpUntil { taskRepo.observeUnsyncedCount().first() == 1 }
            assertEquals(1, taskRepo.observeUnsyncedCount().first())

            viewModel.openWorklogPreview()
            pumpUntil {
                events.size >= 2 &&
                    !viewModel.worklogUiState.value.isLoading &&
                    viewModel.worklogUiState.value.data?.month == "2026-11"
            }

            assertEquals(listOf("push:Lobby Barat", "worklog:2026-11"), events.take(2))
            assertEquals("2026-11", viewModel.worklogUiState.value.data?.month)

            // Shifting to a different month while loading must clear stale previous-month data
            worklogDelayMs = 500L
            viewModel.shiftWorklogMonth(1)
            pumpUntil { events.contains("worklog:2026-12") }
            assertTrue(viewModel.worklogUiState.value.isLoading)
            assertNull(viewModel.worklogUiState.value.data)

            advanceUntilIdle()
            pumpUntil {
                !viewModel.worklogUiState.value.isLoading &&
                    viewModel.worklogUiState.value.data?.month == "2026-12"
            }
            assertEquals("2026-12", viewModel.worklogUiState.value.data?.month)

            viewModel.stopBackgroundJobs()
            collectorJob.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun sampleEntity(
        id: Long,
        ticketCode: String,
        title: String,
        location: String,
        technicalNotes: String = "Catatan teknis",
        stage: String = Stage.IN_PROGRESS.apiValue,
        isSynced: Boolean = true
    ): TaskEntity {
        return TaskEntity(
            id = id,
            ticketCode = ticketCode,
            title = title,
            category = TicketCategory.NET.code,
            scheduledDateEpochDay = 20780L,
            scheduledTimeMinutes = 540,
            timeSlotLabel = "09:00",
            priority = Priority.P2_HIGH.apiValue,
            stage = stage,
            technicalNotes = technicalNotes,
            trackedSeconds = 0L,
            isTimerRunning = false,
            timerStartedAtMillis = null,
            location = location,
            slaTargetTime = "",
            checklist = emptyList(),
            assignees = emptyList(),
            isSynced = isSynced,
            createdAtMillis = 1_795_000_000_000L,
            updatedAtMillis = 1_795_000_000_000L,
            clientSyncId = "sync-$ticketCode"
        )
    }
}

private class WorklogAuditFakeApiService(
    private val worklogHandler: suspend (String?) -> Response<WorklogResponseDto> = {
        Response.success(WorklogResponseDto(success = true))
    },
    private val tasksHandler: suspend () -> Response<TaskResponseDto> = {
        Response.success(TaskResponseDto(tasks = emptyList()))
    },
    private val createTaskHandler: suspend (CreateTaskRequestDto) -> Response<CreateTaskResponseDto> = {
        error("unused")
    }
) : PingDuluApiService {
    private val jsonMedia = "application/json".toMediaType()
    override suspend fun getIndividualWorklog(month: String?): Response<WorklogResponseDto> = worklogHandler(month)
    override suspend fun getTasks(): Response<TaskResponseDto> = tasksHandler()
    override suspend fun createTask(body: CreateTaskRequestDto): Response<CreateTaskResponseDto> = createTaskHandler(body)
    override suspend fun createWorklogPrintToken(body: WorklogPrintTokenRequestDto): Response<WorklogPrintTokenResponseDto> =
        Response.success(WorklogPrintTokenResponseDto(success = true, printToken = "ptok"))
    override suspend fun logout(): Response<ResponseBody> = Response.success("{}".toResponseBody(jsonMedia))
    override suspend fun login(body: LoginRequestDto): Response<LoginResponseDto> = error("unused")
    override suspend fun getUsersRaw(): Response<ResponseBody> = Response.success("[]".toResponseBody(jsonMedia))
    override suspend fun getLabelsRaw(): Response<ResponseBody> = Response.success("[]".toResponseBody(jsonMedia))
    override suspend fun getTaskDetailRaw(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun patchTask(id: Long, body: TaskPatchRequestDto): Response<ResponseBody> = Response.success("{}".toResponseBody(jsonMedia))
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
