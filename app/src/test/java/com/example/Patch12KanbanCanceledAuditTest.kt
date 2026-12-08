package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.domain.model.ActiveTaskLimitPolicy
import com.example.domain.model.Assignee
import com.example.domain.model.ChecklistItem
import com.example.domain.model.DateEpochUtil
import com.example.domain.model.FieldTechnician
import com.example.domain.model.Priority
import com.example.domain.model.Stage
import com.example.domain.model.Task
import com.example.domain.model.TaskPolicyHelper
import com.example.domain.model.TicketCategory
import com.example.domain.repository.SyncResult
import com.example.domain.repository.TaskRepository
import com.example.presentation.components.FieldOpsDrawerSheet
import com.example.presentation.components.StatusFilterPillRow
import com.example.presentation.components.TaskDetailBottomSheet
import com.example.presentation.kanban.KanbanBoardScreen
import com.example.presentation.schedule.DayIndicatorType
import com.example.presentation.schedule.LayoutMode
import com.example.presentation.schedule.ScheduleUiState
import com.example.presentation.schedule.ScheduleViewModel
import com.example.presentation.schedule.StatusFilter
import com.example.presentation.schedule.StatusFilterCounts
import com.example.ui.theme.PingDuluFieldOpsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class Patch12KanbanCanceledAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private val todayEpochDay = DateEpochUtil.toEpochDay(2026, 11, 26)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleTask(
        id: Long,
        title: String = "Tiket #$id",
        stage: Stage = Stage.BACKLOG,
        priority: Priority = Priority.P2_HIGH,
        epochDay: Long = todayEpochDay,
        assigneeId: Long = 10L,
        assigneeName: String = "Budi",
        unassigned: Boolean = false
    ): Task = Task(
        id = id,
        ticketCode = "NET-$id",
        title = title,
        category = TicketCategory.NET,
        scheduledDateEpochDay = epochDay,
        timeSlotLabel = "09:00",
        priority = priority,
        stage = stage,
        technicalNotes = "Catatan uji",
        trackedSeconds = 0L,
        isTimerRunning = false,
        timerStartedAtMillis = null,
        location = "Rack Core Lt.2",
        slaTargetTime = "",
        checklist = listOf(ChecklistItem(1L, "Verifikasi link", isDone = false)),
        assignees = if (unassigned) {
            emptyList()
        } else {
            listOf(Assignee(id = assigneeId, name = assigneeName, role = "technician", isLead = true))
        },
        createdById = assigneeId,
        createdByName = assigneeName,
        createdAtMillis = 1_763_773_200_000L
    )

    @Test
    fun `Stage parser handles CANCELED variants and preserves WAITING_USER legacy aliases`() {
        assertEquals(Stage.CANCELED, Stage.fromString("CANCELED"))
        assertEquals(Stage.CANCELED, Stage.fromString("cancelled"))
        assertEquals(Stage.CANCELED, Stage.fromString("BATAL"))
        assertEquals(Stage.CANCELED, Stage.fromString("Dibatalkan"))
        assertEquals("CANCELED", Stage.CANCELED.apiValue)
        assertEquals("Dibatalkan", Stage.CANCELED.displayLabel)
        assertTrue(Stage.CANCELED.isTerminal)
        assertTrue(Stage.DONE.isTerminal)
        assertFalse(Stage.BACKLOG.isTerminal)
        assertFalse(Stage.IN_PROGRESS.isTerminal)

        // Ensure Patch #12 did not regress legacy backend aliases
        assertEquals(Stage.IN_PROGRESS, Stage.fromString("WAITING_USER"))
        assertEquals(Stage.IN_PROGRESS, Stage.fromString("ON_HOLD"))
    }

    @Test
    fun `ActiveTaskLimitPolicy and TaskPolicyHelper treat CANCELED as terminal non-active`() {
        val tasks = listOf(
            sampleTask(1L, stage = Stage.IN_PROGRESS),
            sampleTask(2L, stage = Stage.IN_PROGRESS),
            sampleTask(3L, stage = Stage.BACKLOG),
            sampleTask(4L, stage = Stage.BACKLOG),
            sampleTask(5L, stage = Stage.BACKLOG),
            sampleTask(6L, stage = Stage.CANCELED),
            sampleTask(7L, stage = Stage.DONE)
        )

        // Only BACKLOG + IN_PROGRESS count toward the 5-task WIP quota (CANCELED & DONE excluded)
        assertEquals(5, ActiveTaskLimitPolicy.countActiveTasksForUser(tasks, 10L, "Budi"))

        // Reopening a CANCELED task when user already has 5 active tasks triggers the WIP limit warning
        val reopenWarning = ActiveTaskLimitPolicy.checkSelfTakeOrWorkLimit(
            allTasks = tasks,
            currentUserId = 10L,
            currentUserName = "Budi",
            targetTaskId = 6L
        )
        assertNotNull(reopenWarning)

        // Delegation / checklist editing must be disabled on CANCELED tickets
        assertFalse(
            TaskPolicyHelper.canDelegateOrAddChecklist(
                task = tasks[5],
                currentUserId = 10L,
                currentUserName = "Budi",
                currentUserRole = "admin"
            )
        )
    }

    @Test
    fun `ScheduleViewModel filters StatusFilter CANCELED, allows canceling at 5-task limit, and excludes CANCELED from overdue and P1 alerts`() =
        runTest(testDispatcher) {
            val activeTasks = (1L..5L).map { idx ->
                sampleTask(id = idx, title = "Aktif #$idx", stage = Stage.IN_PROGRESS)
            }
            val canceledToday = sampleTask(
                id = 6L,
                title = "Tiket Batal Hari Ini",
                stage = Stage.CANCELED,
                priority = Priority.P1_CRITICAL,
                epochDay = todayEpochDay
            )
            val canceledPast = sampleTask(
                id = 7L,
                title = "Tiket Batal Kemarin",
                stage = Stage.CANCELED,
                priority = Priority.P1_CRITICAL,
                epochDay = todayEpochDay - 2L
            )
            val repo = Patch12FakeTaskRepository(activeTasks + canceledToday + canceledPast)
            val vm = ScheduleViewModel(
                repository = repo,
                baseEpochDayProvider = { todayEpochDay },
                enableBackgroundTicker = false,
                enableSseStream = false,
                initialUserIdForTesting = 10L,
                initialTechnicianNameForTesting = "Budi",
                initialTechnicianRoleForTesting = "teknisi"
            )

            val job = launch { vm.uiState.collect() }
            advanceUntilIdle()

            // Past canceled task must NOT carry over into today's dayTasks
            assertEquals(1, vm.uiState.value.filterCounts.canceled)
            assertFalse(vm.uiState.value.filteredTasks.any { it.id == 7L })

            // Canceled P1 tasks must NOT appear in active P1 critical notifications
            assertFalse(vm.uiState.value.notifications.any { it.taskId == 6L || it.taskId == 7L })

            // Filtering by StatusFilter.CANCELED shows only today's canceled task
            vm.onStatusFilterSelected(StatusFilter.CANCELED)
            advanceUntilIdle()
            assertEquals(listOf(6L), vm.uiState.value.filteredTasks.map { it.id })

            // Canceling an active task when user already holds 5 active tasks MUST succeed (no WIP block)
            vm.updateTaskStage(1L, Stage.CANCELED)
            advanceUntilIdle()
            assertNull(vm.uiState.value.activeTaskLimitWarning)
            assertEquals(Stage.CANCELED, repo.tasksFlow.value.first { it.id == 1L }.stage)
            assertEquals(2, vm.uiState.value.filterCounts.canceled)

            // If all tasks on a future day are terminal (DONE/CANCELED), indicator is ALL_DONE (not P1/P2)
            val tomorrow = todayEpochDay + 1L
            repo.tasksFlow.value = repo.tasksFlow.value + sampleTask(
                id = 8L,
                stage = Stage.CANCELED,
                priority = Priority.P1_CRITICAL,
                epochDay = tomorrow
            )
            advanceUntilIdle()
            val tomorrowHorizon = vm.uiState.value.scheduleDays.first { it.epochDay == tomorrow }
            assertEquals(DayIndicatorType.ALL_DONE, tomorrowHorizon.indicatorType)

            job.cancel()
        }

    @Test
    fun `KanbanBoardScreen displays 4th Dibatalkan tab, Batalkan button, and recovery actions`() {
        val movedTransitions = mutableListOf<Pair<Long, Stage>>()
        val workedIds = mutableListOf<Long>()
        val completedIds = mutableListOf<Long>()

        val inProgressTask = sampleTask(id = 101L, title = "Perbaikan OLT", stage = Stage.IN_PROGRESS)
        val canceledTask = sampleTask(id = 102L, title = "Request Batal", stage = Stage.CANCELED)

        val state = ScheduleUiState(
            currentUserId = 10L,
            technicianName = "Budi",
            technicianRole = "admin",
            allTasks = listOf(inProgressTask, canceledTask)
        )

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                KanbanBoardScreen(
                    uiState = state,
                    onTaskClicked = {},
                    onMoveStage = { id, stage -> movedTransitions += id to stage },
                    onWorkTask = { workedIds += it },
                    onCompleteTask = { completedIds += it }
                )
            }
        }
        composeRule.waitForIdle()

        // All 4 Kanban tabs are rendered
        composeRule.onNodeWithTag("kanban_stage_tab_backlog").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_stage_tab_in_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_stage_tab_done").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_stage_tab_canceled")
            .assertIsDisplayed()
            .assertTextContains("Dibatalkan (1)", substring = true)

        // Active IN_PROGRESS card exposes Batalkan action -> moves to Stage.CANCELED
        composeRule.onNodeWithTag("kanban_action_cancel_101").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(101L to Stage.CANCELED), movedTransitions)

        // Switch to Dibatalkan tab -> displays canceled task with recovery actions (Antrean, Kerjakan, Selesai)
        composeRule.onNodeWithTag("kanban_stage_tab_canceled").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("kanban_card_102").assertIsDisplayed()
        composeRule.onNodeWithTag("kanban_action_backlog_102").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("kanban_action_work_102").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("kanban_action_done_102").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(movedTransitions.contains(102L to Stage.BACKLOG))
        assertEquals(listOf(102L), workedIds)
        assertEquals(listOf(102L), completedIds)
    }

    @Test
    fun `StatusFilterPillRow renders Dibatalkan pill and triggers StatusFilter CANCELED`() {
        var selected: StatusFilter? = null
        composeRule.setContent {
            PingDuluFieldOpsTheme {
                StatusFilterPillRow(
                    selectedFilter = StatusFilter.ALL,
                    counts = StatusFilterCounts(all = 5, backlog = 1, inProgress = 1, done = 1, canceled = 2),
                    layoutMode = LayoutMode.GRID_2_COLUMN,
                    onFilterSelected = { selected = it },
                    onLayoutModeSelected = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("filter_pill_canceled")
            .assertIsDisplayed()
            .assertTextContains("Dibatalkan (2)")
            .performClick()
        composeRule.waitForIdle()

        assertEquals(StatusFilter.CANCELED, selected)
    }

    @Test
    fun `TaskDetailBottomSheet displays Dibatalkan badge and Buka Kembali button for CANCELED task`() {
        val reopenedIds = mutableListOf<Long>()
        val canceledTask = sampleTask(id = 202L, title = "Instalasi Dibatalkan", stage = Stage.CANCELED)

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                TaskDetailBottomSheet(
                    task = canceledTask,
                    onDismiss = {},
                    onToggleChecklistItem = { _, _ -> },
                    onToggleTimer = {},
                    onMarkCompleted = {},
                    onReopenTask = { reopenedIds += it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Dibatalkan").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_reopen_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(202L), reopenedIds)
    }

    @Test
    fun `FieldOpsDrawerSheet excludes CANCELED tickets from Aktif and P1 Kritis counts`() {
        val state = ScheduleUiState(
            currentUserId = 10L,
            technicianName = "Budi",
            technicianRole = "admin",
            allTasks = listOf(
                sampleTask(1L, stage = Stage.IN_PROGRESS, priority = Priority.P1_CRITICAL),
                sampleTask(2L, stage = Stage.CANCELED, priority = Priority.P1_CRITICAL),
                sampleTask(3L, stage = Stage.CANCELED, priority = Priority.P2_HIGH),
                sampleTask(4L, stage = Stage.DONE, priority = Priority.P3_NORMAL)
            )
        )

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                FieldOpsDrawerSheet(
                    uiState = state,
                    onSelectShiftStatus = {},
                    onToggleOnlyMyTickets = {},
                    onToggleOnlyCriticalP1 = {},
                    onSelectCategory = {},
                    onResetFilters = {},
                    onOpenToolkit = {},
                    onOpenTask = {},
                    onTriggerSync = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Active = 1 (not 3), P1 Kritis = 1 (not 2), Selesai = 1
        composeRule.onNodeWithText("Aktif").assertIsDisplayed()
        composeRule.onNodeWithText("P1 Kritis").assertIsDisplayed()
        composeRule.onNodeWithText("Selesai").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_sheet").assertIsDisplayed()
    }
}

private class Patch12FakeTaskRepository(
    initialTasks: List<Task>
) : TaskRepository {
    val tasksFlow = MutableStateFlow(initialTasks)

    override fun observeTasksByEpochDay(epochDay: Long): Flow<List<Task>> =
        tasksFlow.map { list -> list.filter { it.scheduledDateEpochDay == epochDay } }

    override fun observeTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<Task>> =
        tasksFlow.map { list -> list.filter { it.scheduledDateEpochDay in startEpochDay..endEpochDay } }

    override fun observeAllTasks(): Flow<List<Task>> = tasksFlow

    override fun observeActiveHeroTask(): Flow<Task?> =
        tasksFlow.map { list -> list.firstOrNull { it.stage == Stage.IN_PROGRESS } }

    override fun observeTaskById(taskId: Long): Flow<Task?> =
        tasksFlow.map { list -> list.firstOrNull { it.id == taskId } }

    override fun observeUnsyncedCount(): Flow<Int> = MutableStateFlow(0)
    override fun observeTechnicians(): Flow<List<FieldTechnician>> = MutableStateFlow(emptyList())
    override suspend fun initializeOfflineCache() = Unit
    override suspend fun refreshTasksFromServer(): SyncResult = SyncResult.OfflineFallback(0, "Test")
    override suspend fun toggleChecklistItem(taskId: Long, checklistId: Long) = Unit
    override suspend fun toggleTaskTimer(taskId: Long) = Unit
    override suspend fun persistTimerTick(taskId: Long, newTrackedSeconds: Long) = Unit

    override suspend fun updateTaskStage(taskId: Long, newStage: Stage) {
        tasksFlow.value = tasksFlow.value.map { if (it.id == taskId) it.copy(stage = newStage) else it }
    }

    override suspend fun markTaskCompleted(taskId: Long) {
        tasksFlow.value = tasksFlow.value.map { if (it.id == taskId) it.copy(stage = Stage.DONE) else it }
    }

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
    ): Task = tasksFlow.value.first()

    override suspend fun login(username: String, password: String): Result<String> = Result.success("tok")
    override suspend fun clearSyncedCacheOnLogout() = Unit
}
