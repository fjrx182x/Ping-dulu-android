package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.example.data.remote.dto.WorklogResponseDto
import com.example.data.repository.WorklogRepositoryImpl
import com.example.domain.model.AccountDeactivatedException
import com.example.domain.model.WorklogData
import com.example.domain.model.WorklogItem
import com.example.domain.model.WorklogPeriodUtil
import com.example.domain.model.WorklogStage
import com.example.presentation.components.FieldOpsDrawerSheet
import com.example.presentation.schedule.ScheduleUiState
import com.example.presentation.settings.SettingsSyncScreen
import com.example.presentation.worklog.WorklogPreviewSheetContent
import com.example.presentation.worklog.WorklogPrintHelper
import com.example.ui.theme.PingDuluFieldOpsTheme
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

/**
 * Patch Ke-11 & Drawer Profile Sync Comprehensive Audit Suite:
 * 1. Moshi deserialization against partial server JSON payload (verifying null-safe defaults).
 * 2. WorklogRepositoryImpl mapping (8-column items, CANCELED stage, 403 deactivated account guard).
 * 3. WorklogPeriodUtil dynamic month navigation & Indonesian label formatting.
 * 4. WorklogPrintHelper URL builder (URL encoding, auto_print flag).
 * 5. SettingsSyncScreen Monthly Worklog card UI + month switcher + Preview/Print actions.
 * 6. WorklogPreviewSheetContent 8-column table, 4 KPI cards, audit hash, Print/Browser buttons.
 * 7. FieldOpsDrawerSheet synced profile header (avatar, role, department/sub-department, click action).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class Patch11WorklogAndDrawerProfileAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Test
    fun moshi_parsesPartialServerWorklogPayloadWithoutMissingFieldCrash() {
        val exactSpecJson = """
            {
              "success": true,
              "period": {
                "month": "2026-11",
                "month_name": "November 2026",
                "year": 2026,
                "active_days_count": 3
              },
              "technician": {
                "id": 10,
                "username": "fajar",
                "display_name": "fajar teknisi",
                "role": "technician",
                "department": "IC",
                "sub_department": "Teknis",
                "supervisor": "Budi Santoso, S.T. (NOC Lead)"
              },
              "kpi": {
                "total_tasks": 5,
                "completed_tasks": 3,
                "in_progress_tasks": 1,
                "canceled_tasks": 1,
                "total_hours": "6.5h",
                "avg_hours_per_day": "2.2h/d",
                "completion_rate": 60.0
              },
              "tasks": [
                {
                  "no": 1,
                  "ticket_code": "PNG-1",
                  "title": "Instalasi UniFi AP Gedung B",
                  "site_location": "Gedung B Lt 2",
                  "stage": "DONE",
                  "priority": "P3",
                  "formatted_date": "26 Nov",
                  "formatted_time": "09:00 - 11:30",
                  "formatted_duration": "2h 30m",
                  "technical_notes": "Pemasangan kembali UniFi AP selesai, sinyal -52 dBm"
                },
                {
                  "no": 2,
                  "ticket_code": "PNG-2",
                  "title": "Batal Tarik Kabel Cadangan",
                  "location": "Ruang Server A",
                  "stage": "CANCELED",
                  "priority": "P4",
                  "formatted_date": "27 Nov",
                  "formatted_time": "13:00",
                  "technical_notes": ""
                }
              ],
              "document_meta": {
                "doc_id": "WL-MON-202611-010",
                "hash": "E990444F75D5"
              }
            }
        """.trimIndent()

        val adapter = moshi.adapter(WorklogResponseDto::class.java)
        val parsed = adapter.fromJson(exactSpecJson)

        assertNotNull("WorklogResponseDto should parse cleanly with omitted optional fields", parsed)
        assertEquals(true, parsed?.success)
        assertEquals("fajar teknisi", parsed?.technician?.resolvedName)
        assertEquals("IC", parsed?.technician?.department)
        assertEquals("Teknis", parsed?.technician?.subDepartment)
        assertEquals("November 2026", parsed?.period?.monthName)
        assertEquals(5, parsed?.kpi?.totalTasks)
        assertEquals(60.0, parsed?.kpi?.completionRate ?: 0.0, 0.001)
        assertEquals(2, parsed?.tasks?.size)
        assertEquals("Gedung B Lt 2", parsed?.tasks?.get(0)?.siteLocation)
        assertEquals("Ruang Server A", parsed?.tasks?.get(1)?.location)
        assertEquals("E990444F75D5", parsed?.documentMeta?.hash)
    }

    @Test
    fun worklogRepositoryImpl_mapsDtoCorrectlyAndDetects403DeactivatedAccount() = runTest {
        val adapter = moshi.adapter(WorklogResponseDto::class.java)
        val dto = adapter.fromJson(
            """
            {
              "success": true,
              "period": { "month": "2026-11", "month_name": "November 2026", "year": 2026, "active_days_count": 3 },
              "technician": {
                "id": 10,
                "username": "fajar",
                "display_name": "fajar teknisi",
                "role": "technician",
                "department": "IC",
                "sub_department": "Teknis",
                "avatar_url": "/api/avatars/avatar_10.png",
                "supervisor": "Administrator PingDulu"
              },
              "kpi": {
                "total_tasks": 5,
                "completed_tasks": 3,
                "in_progress_tasks": 1,
                "canceled_tasks": 1,
                "completion_rate": 60.0,
                "total_hours": "6.5h",
                "avg_hours_per_day": "2.2h/d"
              },
              "tasks": [
                {
                  "no": 1,
                  "ticket_code": "PNG-1",
                  "title": "Instalasi UniFi AP Gedung B",
                  "stage": "DONE",
                  "priority": "P3",
                  "formatted_date": "26 Nov",
                  "formatted_time": "09:00 - 11:30",
                  "formatted_duration": "2h 30m",
                  "site_location": "Gedung B Lt 2",
                  "technical_notes": "Sinyal -52 dBm"
                },
                {
                  "no": 2,
                  "ticket_code": "PNG-2",
                  "title": "Jadwal Dibatalkan",
                  "stage": "CANCELED",
                  "priority": "P2",
                  "formatted_date": "27 Nov",
                  "location": "Ruang NOC"
                }
              ],
              "document_meta": {
                "doc_id": "WL-202611-010",
                "hash": "E990444F75D5"
              }
            }
            """.trimIndent()
        )!!

        var requestedMonth: String? = null
        val successRepo = WorklogRepositoryImpl {
            Patch11FakeApiService(
                worklogHandler = { month ->
                    requestedMonth = month
                    Response.success(dto)
                }
            )
        }

        val result = successRepo.getMonthlyWorklog("2026-11")
        assertTrue(result.isSuccess)
        assertEquals("2026-11", requestedMonth)

        val data = result.getOrThrow()
        assertEquals("fajar teknisi", data.technicianName)
        assertEquals("IC • Teknis", data.departmentDisplay)
        assertEquals("/api/avatars/avatar_10.png", data.technicianAvatarUrl)
        assertEquals(2, data.tasks.size)
        assertEquals(WorklogStage.DONE, data.tasks[0].stage)
        assertEquals("Gedung B Lt 2", data.tasks[0].location)
        assertEquals(WorklogStage.CANCELED, data.tasks[1].stage)
        assertEquals("Ruang NOC", data.tasks[1].location)

        // Verify 403 deactivated account triggers AccountDeactivatedException
        val deactivatedRepo = WorklogRepositoryImpl {
            Patch11FakeApiService(
                worklogHandler = {
                    Response.error(
                        403,
                        """{"error":"Akun dinonaktifkan"}""".toResponseBody("application/json".toMediaType())
                    )
                }
            )
        }
        val deactivatedResult = deactivatedRepo.getMonthlyWorklog("2026-11")
        assertTrue(deactivatedResult.isFailure)
        assertTrue(deactivatedResult.exceptionOrNull() is AccountDeactivatedException)
    }

    @Test
    fun worklogPeriodUtil_andPrintHelperUrlBuilder_handleEdgeCasesCleanly() {
        assertEquals("November 2026", WorklogPeriodUtil.formatMonthLabel("2026-11"))
        assertEquals("2026-10", WorklogPeriodUtil.shiftMonth("2026-11", -1))
        assertEquals("2027-01", WorklogPeriodUtil.shiftMonth("2026-11", 2))
        assertEquals("2025-12", WorklogPeriodUtil.shiftMonth("2026-01", -1))

        val autoPrintUrl = WorklogPrintHelper.buildRenderUrl(
            serverBaseUrl = "https://ping.fjrx.my.id",
            month = "2026-11",
            token = "abc+123/xyz==",
            autoPrint = true
        )
        assertEquals(
            "https://ping.fjrx.my.id/api/worklog/render?month=2026-11&token=abc%2B123%2Fxyz%3D%3D&auto_print=1",
            autoPrintUrl
        )

        val browserUrl = WorklogPrintHelper.buildRenderUrl(
            serverBaseUrl = "https://ping.fjrx.my.id/",
            month = "2026-11",
            token = "tok123",
            autoPrint = false
        )
        assertEquals(
            "https://ping.fjrx.my.id/api/worklog/render?month=2026-11&token=tok123",
            browserUrl
        )
    }

    @Test
    fun settingsSyncScreen_displaysMonthlyWorklogCardWithMonthSwitcherAndActions() {
        var shiftedDelta = 0
        var previewClicked = 0
        var printClicked = 0

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                SettingsSyncScreen(
                    uiState = ScheduleUiState(
                        authToken = "test_token_123",
                        technicianName = "fajar teknisi",
                        technicianRole = "technician",
                        technicianDepartment = "IC",
                        technicianSubDepartment = "Teknis",
                        selectedWorklogMonth = "2026-11"
                    ),
                    onTriggerSync = {},
                    onLogout = {},
                    onToggleTheme = {},
                    onShiftWorklogMonth = { delta -> shiftedDelta = delta },
                    onPreviewWorklog = { previewClicked++ },
                    onPrintWorklog = { printClicked++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_monthly_worklog_card").assertIsDisplayed()
        composeRule.onNodeWithText("Laporan & Worklog Bulanan").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_worklog_month_badge")
            .assertTextContains("November 2026 (2026-11)")

        composeRule.onNodeWithTag("settings_worklog_prev_month_button").performClick()
        assertEquals(-1, shiftedDelta)

        composeRule.onNodeWithTag("settings_worklog_next_month_button").performClick()
        assertEquals(1, shiftedDelta)

        composeRule.onNodeWithTag("settings_worklog_preview_button").performClick()
        assertEquals(1, previewClicked)

        composeRule.onNodeWithTag("settings_worklog_print_button").performClick()
        assertEquals(1, printClicked)
    }

    @Test
    fun worklogPreviewSheetContent_rendersBannerKpi8ColumnTableAndActionButtons() {
        var printClicks = 0
        var browserClicks = 0

        val sampleWorklog = WorklogData(
            month = "2026-11",
            monthName = "November 2026",
            year = 2026,
            activeDaysCount = 3,
            technicianName = "fajar teknisi",
            technicianRole = "technician",
            technicianAvatarUrl = "/api/avatars/avatar_10.png",
            department = "IC",
            subDepartment = "Teknis",
            supervisor = "Administrator PingDulu",
            totalTasks = 5,
            completedTasks = 3,
            inProgressTasks = 1,
            canceledTasks = 0,
            totalHours = "6.5h",
            avgHoursPerDay = "2.2h/d",
            completionRate = 60.0,
            docId = "WL-202611-010",
            auditHash = "E990444F75D5",
            isMultiPage = false,
            tasks = listOf(
                WorklogItem(
                    no = 1,
                    id = 1L,
                    ticketCode = "PNG-1",
                    title = "Instalasi UniFi AP Gedung B",
                    location = "Gedung B Lt 2",
                    formattedDate = "26 Nov",
                    formattedTime = "09:00 - 11:30",
                    formattedDuration = "2h 30m",
                    technicalNotes = "Selesai rapi -52 dBm",
                    stage = WorklogStage.DONE
                )
            )
        )

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                WorklogPreviewSheetContent(
                    worklog = sampleWorklog,
                    isLoading = false,
                    errorMessage = null,
                    onDismiss = {},
                    onPrintPdf = { printClicks++ },
                    onOpenBrowser = { browserClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("worklog_preview_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("worklog_audit_hash_badge").assertTextContains("E990444F75D5")
        composeRule.onNodeWithTag("worklog_kpi_row").assertIsDisplayed()
        composeRule.onNodeWithTag("worklog_8col_table").assertIsDisplayed()
        composeRule.onNodeWithText("PNG-1").assertIsDisplayed()
        composeRule.onNodeWithText("NO. TIKET").assertIsDisplayed()
        composeRule.onNodeWithText("LOKASI / RUANGAN").assertIsDisplayed()
        composeRule.onNodeWithText("Dokumen: WL-202611-010").assertIsDisplayed()
        composeRule.onNodeWithText("Verifikator", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Administrator PingDulu", substring = true).assertDoesNotExist()

        composeRule.onNodeWithTag("worklog_open_browser_button").performClick()
        assertEquals(1, browserClicks)

        composeRule.onNodeWithTag("worklog_print_pdf_button").performClick()
        assertEquals(1, printClicks)
    }

    @Test
    fun navigationDrawer_displaysSyncedDepartmentAndOpensProfileOnClick() {
        var profileOpened = false

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                FieldOpsDrawerSheet(
                    uiState = ScheduleUiState(
                        technicianName = "fajar teknisi",
                        technicianRole = "technician",
                        technicianAvatarUrl = "/api/avatars/avatar_10.png",
                        technicianDepartment = "IC",
                        technicianSubDepartment = "Teknis",
                        technicianIsActive = true
                    ),
                    onSelectShiftStatus = {},
                    onToggleOnlyMyTickets = {},
                    onToggleOnlyCriticalP1 = {},
                    onSelectCategory = {},
                    onResetFilters = {},
                    onOpenToolkit = {},
                    onOpenTask = {},
                    onTriggerSync = {},
                    onOpenProfile = { profileOpened = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("drawer_profile_name", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("fajar teknisi")
        composeRule.onNodeWithTag("drawer_profile_department", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("IC • Teknis")

        composeRule.onNodeWithTag("drawer_profile_header_card")
            .performScrollTo()
            .performClick()
        assertTrue("Expected drawer profile card tap to open Profile Detail Modal", profileOpened)
    }
}

private class Patch11FakeApiService(
    private val worklogHandler: suspend (String?) -> Response<WorklogResponseDto>
) : PingDuluApiService {
    private val jsonMedia = "application/json".toMediaType()
    override suspend fun getIndividualWorklog(month: String?): Response<WorklogResponseDto> =
        worklogHandler(month)
    override suspend fun logout(): Response<ResponseBody> = Response.success("{}".toResponseBody(jsonMedia))
    override suspend fun createWorklogPrintToken(body: com.example.data.remote.dto.WorklogPrintTokenRequestDto): Response<com.example.data.remote.dto.WorklogPrintTokenResponseDto> =
        Response.success(com.example.data.remote.dto.WorklogPrintTokenResponseDto(success = true))
    override suspend fun login(body: LoginRequestDto): Response<LoginResponseDto> = error("unused")
    override suspend fun getUsersRaw(): Response<ResponseBody> = Response.success("[]".toResponseBody(jsonMedia))
    override suspend fun getLabelsRaw(): Response<ResponseBody> = Response.success("[]".toResponseBody(jsonMedia))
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
    override suspend fun postSpeedTestRecord(body: SpeedTestRecordRequestDto): Response<ResponseBody> = error("unused")
    override suspend fun getSpeedTestRecordsRaw(): Response<ResponseBody> = error("unused")
    override suspend fun getMyProfile(): Response<AuthMeResponseDto> = error("unused")
    override suspend fun uploadUserAvatar(userId: Long, file: MultipartBody.Part): Response<AvatarUploadResponseDto> = error("unused")
    override suspend fun deleteUserAvatar(userId: Long): Response<UserMutationResponseDto> = error("unused")
    override suspend fun updateUserProfile(userId: Long, request: UpdateUserRequestDto): Response<UserMutationResponseDto> = error("unused")
}
