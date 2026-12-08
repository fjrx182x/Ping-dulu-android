package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.data.remote.PingDuluApiService
import com.example.data.remote.SseConnectionState
import com.example.data.remote.SseEvent
import com.example.data.remote.SseEventClient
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
import com.example.data.remote.dto.UserDto
import com.example.data.remote.dto.UserMutationResponseDto
import com.example.data.remote.dto.WorkTaskResponseDto
import com.example.data.repository.TaskRepositoryImpl
import com.example.domain.model.UserProfile
import com.example.domain.model.formatRoleDisplayName
import com.example.domain.model.generateStrongPassword
import com.example.presentation.schedule.ScheduleViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import retrofit2.Response

/**
 * Patch Ke-10 Phase 1 Audit Suite:
 * Verifies role/password helpers, SSE `user:changed` realtime profile/avatar sync,
 * multipart field name `"avatar"`, and atomic in-place `saveProfileEdits`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Patch10Phase1ProfileSyncAuditTest {

    @Test
    fun userProfile_formatsAllRolesIncludingViewerAndGeneratesStrongRandomPasswords() {
        assertEquals("Administrator", formatRoleDisplayName("admin"))
        assertEquals("Teknisi Lapangan", formatRoleDisplayName("technician"))
        assertEquals("Viewer (Read Only)", formatRoleDisplayName("viewer"))

        val profile = UserProfile(
            id = 10L,
            username = "purnomo",
            displayName = "Teknisi Purnomo",
            role = "viewer",
            department = "IC",
            subDepartment = "Teknis"
        )
        assertTrue(profile.isViewer)
        assertEquals("Viewer (Read Only)", profile.roleDisplayName)
        assertEquals("USR-10", profile.systemIdLabel)

        val generated = generateStrongPassword(12)
        assertEquals(12, generated.length)
        assertTrue("Must contain uppercase", generated.any { it.isUpperCase() })
        assertTrue("Must contain lowercase", generated.any { it.isLowerCase() })
        assertTrue("Must contain digit", generated.any { it.isDigit() })
        assertTrue("Must contain symbol", generated.any { !it.isLetterOrDigit() })
        assertFalse("Must avoid ambiguous 0/O/1/l/I", generated.any { it in setOf('0', 'O', '1', 'l', 'I') })
    }

    @Test
    fun sseEventClient_recognizesUserChangedEventsAndIgnoresTaskOrHeartbeatNoise() {
        assertTrue(SseEventClient.isUserChangedEvent("user:changed", """{"userId":10}"""))
        assertTrue(SseEventClient.isUserChangedEvent("message", """{"type":"user:changed","id":10}"""))
        assertTrue(SseEventClient.isUserChangedEvent("message", """{"event":"profile:updated"}"""))
        assertFalse(SseEventClient.isUserChangedEvent("task:updated", """{"id":55}"""))
        assertFalse(SseEventClient.isUserChangedEvent("ping", """{"type":"heartbeat"}"""))
    }

    @Test
    fun sseUserChangedEvent_refreshesAuthMeAndUpdatesTopBarAvatarInRealtime() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = AppPreferences(context)
        prefs.saveAuthSession(
            token = "jwt-patch10-sse",
            technicianName = "Fajar Awal",
            role = "technician",
            userId = 10L,
            username = "fajar",
            avatarUrl = null,
            department = "NOC",
            subDepartment = "L1",
            isActive = 1
        )

        var meCallCount = 0
        val fakeApi = Patch10FakeApiService(
            getMyProfileHandler = {
                meCallCount++
                val avatar = if (meCallCount >= 2) "/api/avatars/avatar_10_live_sse.webp" else null
                val name = if (meCallCount >= 2) "Fajar Live SSE" else "Fajar Awal"
                val dept = if (meCallCount >= 2) "IC" else "NOC"
                Response.success(
                    AuthMeResponseDto(
                        success = true,
                        user = UserDto(
                            id = 10L,
                            username = "fajar",
                            displayName = name,
                            role = "admin",
                            avatarUrl = avatar,
                            department = dept,
                            subDepartment = "Teknis",
                            isActive = 1
                        )
                    )
                )
            }
        )

        val sseFlow = MutableSharedFlow<SseEvent>(extraBufferCapacity = 8)
        val fakeSseClient = object : SseEventClient(OkHttpClient()) {
            override fun observeEvents(
                baseUrlProvider: () -> String,
                reconnectDelayMillis: Long,
                maxReconnectDelayMillis: Long
            ): Flow<SseEvent> = sseFlow
        }

        val repo = TaskRepositoryImpl(
            taskDao = Patch10InMemoryDao(),
            apiServiceProvider = { fakeApi },
            appPreferences = prefs
        )
        val vm = ScheduleViewModel(
            repository = repo,
            appPreferences = prefs,
            sseEventClient = fakeSseClient,
            enableBackgroundTicker = false,
            enableSseStream = true,
            enableAutoSyncRetry = false
        )

        val collector = launch(Dispatchers.Unconfined) { vm.uiState.collect {} }
        try {
            // Wait for initial /api/auth/me AND SSE stream subscription to attach
            withTimeout(4_000L) {
                while (meCallCount < 1 || sseFlow.subscriptionCount.value == 0) {
                    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
                    delay(20)
                }
            }

            // Emit SSE user:changed event from server
            sseFlow.emit(SseEvent.StateChanged(SseConnectionState.CONNECTED_LIVE))
            sseFlow.emit(SseEvent.DataMessage("user:changed", """{"type":"user:changed","userId":10}"""))

            // Wait for reactive refresh (400ms debounce) to update uiState TopBar avatar & name
            withTimeout(5_000L) {
                while (vm.uiState.value.technicianAvatarUrl != "/api/avatars/avatar_10_live_sse.webp") {
                    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100))
                    delay(25)
                }
            }
            assertEquals("Fajar Live SSE", vm.uiState.value.technicianName)
            assertEquals("IC", vm.uiState.value.technicianDepartment)
            assertEquals("admin", vm.uiState.value.technicianRole)
        } finally {
            vm.stopBackgroundJobs()
            collector.cancel()
            prefs.clearAuthToken()
        }
    }

    @Test
    fun avatarMultipartUpload_usesAvatarFieldNameAndAtomicSaveUpdatesDataStoreZeroDelay() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = AppPreferences(context)
        prefs.saveAuthSession(
            token = "jwt-patch10-edit",
            technicianName = "Teknisi Lama",
            role = "technician",
            userId = 15L,
            username = "fajar_ops",
            avatarUrl = null,
            department = "Field",
            subDepartment = "OSP",
            isActive = 1
        )

        var capturedPartDisposition: String? = null
        var capturedPatchReq: UpdateUserRequestDto? = null
        val fakeApi = Patch10FakeApiService(
            uploadAvatarHandler = { _, part ->
                capturedPartDisposition = part.headers?.get("Content-Disposition")
                Response.success(
                    AvatarUploadResponseDto(
                        success = true,
                        avatarUrl = "/api/avatars/avatar_15_new.png",
                        message = "Avatar berhasil diperbarui"
                    )
                )
            },
            updateProfileHandler = { userId, req ->
                capturedPatchReq = req
                Response.success(
                    UserMutationResponseDto(
                        success = true,
                        user = UserDto(
                            id = userId,
                            username = "fajar_ops",
                            displayName = req.displayName ?: "Fajar Baru",
                            role = "technician",
                            avatarUrl = "/api/avatars/avatar_15_new.png",
                            department = req.department,
                            subDepartment = req.subDepartment,
                            isActive = 1
                        )
                    )
                )
            }
        )

        val repo = TaskRepositoryImpl(
            taskDao = Patch10InMemoryDao(),
            apiServiceProvider = { fakeApi },
            appPreferences = prefs
        )
        val vm = ScheduleViewModel(
            repository = repo,
            appPreferences = prefs,
            enableBackgroundTicker = false,
            enableSseStream = false,
            enableAutoSyncRetry = false
        )

        val collector = launch(Dispatchers.Unconfined) { vm.uiState.collect {} }
        try {
            // 1. Reject blank display name locally without hitting API
            vm.saveProfileEditsWithBytes(
                displayName = "   ",
                department = "IC",
                subDepartment = "Teknis",
                newPassword = null
            )
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals("Nama lengkap tidak boleh kosong.", vm.uiState.value.profileErrorMessage)

            // 2. Atomic staged avatar + profile + password save
            var onSuccessCalled = false
            vm.saveProfileEditsWithBytes(
                displayName = "Fajar Teknisi",
                department = "IC",
                subDepartment = "Teknis",
                newPassword = "StrongPass!9",
                stagedAvatarFileName = "profile.png",
                stagedAvatarMimeType = "image/png",
                stagedAvatarBytes = ByteArray(128) { 0x42 },
                onSuccess = { onSuccessCalled = true }
            )

            withTimeout(5_000L) {
                while (!onSuccessCalled) {
                    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                    delay(25)
                }
            }
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

            assertNotNull("Expected multipart Content-Disposition header", capturedPartDisposition)
            assertTrue(
                "Expected multipart field name 'avatar', got: $capturedPartDisposition",
                capturedPartDisposition!!.contains("name=\"avatar\"")
            )
            assertEquals("Fajar Teknisi", capturedPatchReq?.displayName)
            assertEquals("IC", capturedPatchReq?.department)
            assertEquals("Teknis", capturedPatchReq?.subDepartment)
            assertEquals("StrongPass!9", capturedPatchReq?.password)

            // DataStore & TopBar UiState updated instantaneously
            val savedPrefs = prefs.sessionFlow.first()
            assertEquals("Fajar Teknisi", savedPrefs.technicianName)
            assertEquals("/api/avatars/avatar_15_new.png", savedPrefs.avatarUrl)
            assertEquals("IC", savedPrefs.department)
            assertEquals("Teknis", savedPrefs.subDepartment)
        } finally {
            vm.stopBackgroundJobs()
            collector.cancel()
            prefs.clearAuthToken()
        }
    }
}

private class Patch10InMemoryDao : TaskDao {
    private val map = LinkedHashMap<Long, TaskEntity>()
    private val flow = MutableStateFlow<List<TaskEntity>>(emptyList())

    override fun getTasksByEpochDay(epochDay: Long): Flow<List<TaskEntity>> = flow.map { emptyList() }
    override fun getTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<TaskEntity>> = flow
    override fun getAllTasks(): Flow<List<TaskEntity>> = flow
    override fun getActiveHeroTask(): Flow<TaskEntity?> = flow.map { null }
    override fun getTaskById(taskId: Long): Flow<TaskEntity?> = flow.map { map[taskId] }
    override suspend fun getTaskByIdOnce(taskId: Long): TaskEntity? = map[taskId]
    override suspend fun getTaskByClientSyncId(clientSyncId: String): TaskEntity? = null
    override suspend fun getUnsyncedTasks(): List<TaskEntity> = emptyList()
    override fun getUnsyncedCount(): Flow<Int> = flow.map { 0 }
    override suspend fun countTasks(): Int = map.size
    override suspend fun upsertTasks(tasks: List<TaskEntity>) = Unit
    override suspend fun upsertTask(task: TaskEntity) = Unit
    override suspend fun updateChecklist(taskId: Long, checklistJson: String, isSynced: Boolean, updatedAtMillis: Long) = Unit
    override suspend fun updateTaskTimer(taskId: Long, seconds: Long, isRunning: Boolean, timerStartedAtMillis: Long?, isSynced: Boolean, updatedAtMillis: Long) = Unit
    override suspend fun pauseAllOtherTimers(excludeTaskId: Long, updatedAtMillis: Long) = Unit
    override suspend fun updateTaskStage(taskId: Long, stage: String, isRunning: Boolean, timerStartedAtMillis: Long?, isSynced: Boolean, updatedAtMillis: Long) = Unit
    override suspend fun markTaskSynced(taskId: Long) = Unit
    override suspend fun deleteTaskById(taskId: Long) = Unit
    override suspend fun deletePendingByClientSyncId(clientSyncId: String) = Unit
    override suspend fun deleteStaleSyncedTasks(activeIds: List<Long>) = Unit
    override suspend fun deleteAllSyncedTasks() = Unit
}

private class Patch10FakeApiService(
    private val getMyProfileHandler: suspend () -> Response<AuthMeResponseDto> = {
        Response.success(AuthMeResponseDto(success = true, user = UserDto(id = 10L, username = "fajar", displayName = "Fajar", role = "technician", isActive = 1)))
    },
    private val uploadAvatarHandler: suspend (Long, MultipartBody.Part) -> Response<AvatarUploadResponseDto> = { _, _ ->
        Response.success(AvatarUploadResponseDto(success = true, avatarUrl = "/api/avatars/default.png"))
    },
    private val updateProfileHandler: suspend (Long, UpdateUserRequestDto) -> Response<UserMutationResponseDto> = { id, req ->
        Response.success(UserMutationResponseDto(success = true, user = UserDto(id = id, username = "fajar", displayName = req.displayName ?: "Fajar", role = "technician", isActive = 1)))
    }
) : PingDuluApiService {
    private val jsonMedia = "application/json".toMediaType()
    override suspend fun getMyProfile(): Response<AuthMeResponseDto> = getMyProfileHandler()
    override suspend fun uploadUserAvatar(userId: Long, file: MultipartBody.Part): Response<AvatarUploadResponseDto> = uploadAvatarHandler(userId, file)
    override suspend fun deleteUserAvatar(userId: Long): Response<UserMutationResponseDto> = Response.success(UserMutationResponseDto(success = true))
    override suspend fun updateUserProfile(userId: Long, request: UpdateUserRequestDto): Response<UserMutationResponseDto> = updateProfileHandler(userId, request)
    override suspend fun login(body: LoginRequestDto): Response<LoginResponseDto> = error("unused")
    override suspend fun getUsersRaw(): Response<ResponseBody> = Response.success("""{"users":[]}""".toResponseBody(jsonMedia))
    override suspend fun getLabelsRaw(): Response<ResponseBody> = Response.success("""{"labels":[]}""".toResponseBody(jsonMedia))
    override suspend fun getTasks(): Response<TaskResponseDto> = Response.success(TaskResponseDto())
    override suspend fun getTaskDetailRaw(taskId: Long): Response<ResponseBody> = error("unused")
    override suspend fun createTask(body: CreateTaskRequestDto): Response<CreateTaskResponseDto> = error("unused")
    override suspend fun patchTask(id: Long, body: TaskPatchRequestDto): Response<ResponseBody> = error("unused")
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
    override suspend fun postSpeedTestRecord(body: SpeedTestRecordRequestDto): Response<ResponseBody> = Response.success("""{"success":true}""".toResponseBody(jsonMedia))
    override suspend fun getSpeedTestRecordsRaw(): Response<ResponseBody> = Response.success("""[]""".toResponseBody(jsonMedia))
    override suspend fun getIndividualWorklog(month: String?): Response<com.example.data.remote.dto.WorklogResponseDto> = Response.success(com.example.data.remote.dto.WorklogResponseDto(success = true))
    override suspend fun logout(): Response<ResponseBody> = Response.success(ResponseBody.create(null, "{}"))
    override suspend fun createWorklogPrintToken(body: com.example.data.remote.dto.WorklogPrintTokenRequestDto): Response<com.example.data.remote.dto.WorklogPrintTokenResponseDto> = Response.success(com.example.data.remote.dto.WorklogPrintTokenResponseDto(success = true))
}
