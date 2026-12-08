package com.example.presentation.kanban

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AssignmentInd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.DateEpochUtil
import com.example.domain.model.Stage
import com.example.domain.model.Task
import com.example.domain.model.TaskPolicyHelper
import com.example.presentation.components.CategoryPill
import com.example.presentation.components.PlannedWorkBadge
import com.example.presentation.components.PriorityBadge
import com.example.presentation.components.StackedAvatarGroup
import com.example.presentation.components.TaskLabelRow
import com.example.presentation.schedule.ScheduleUiState
import com.example.ui.theme.PingDuluNavy
import com.example.ui.theme.PingDuluTheme

@Composable
fun KanbanBoardScreen(
    uiState: ScheduleUiState,
    onTaskClicked: (Long) -> Unit,
    onMoveStage: (Long, Stage) -> Unit,
    modifier: Modifier = Modifier,
    onWorkTask: (Long) -> Unit = { onMoveStage(it, Stage.IN_PROGRESS) },
    onClaimTask: (Long) -> Unit = {},
    onCompleteTask: (Long) -> Unit = { onMoveStage(it, Stage.DONE) }
) {
    var selectedStage by rememberSaveable { mutableStateOf(Stage.IN_PROGRESS) }
    val extendedColors = PingDuluTheme.extendedColors

    val backlogCount = uiState.allTasks.count { it.stage == Stage.BACKLOG }
    val inProgressCount = uiState.allTasks.count { it.stage == Stage.IN_PROGRESS }
    val doneCount = uiState.allTasks.count { it.stage == Stage.DONE }
    val canceledCount = uiState.allTasks.count { it.stage == Stage.CANCELED }

    val stageTasks = uiState.allTasks
        .filter { it.stage == selectedStage }
        .sortedWith(
            compareBy<Task> { it.scheduledDateEpochDay }
                .thenBy { it.scheduledTimeMinutes ?: 9999 }
                .thenBy { it.priority.sortRank }
                .thenByDescending { it.createdAtMillis }
                .thenByDescending { it.id }
        )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("kanban_board_screen")
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Papan Kanban Lapangan",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Semua tiket lintas jadwal 7 hari · Pindahkan stage langsung secara offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 4 Behance Stage Selector Tabs (Antrean, Proses, Selesai, Dibatalkan)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StageBoardPill(
                        stage = Stage.BACKLOG,
                        count = backlogCount,
                        dotColor = extendedColors.pillBacklog,
                        selected = selectedStage == Stage.BACKLOG,
                        onClick = { selectedStage = Stage.BACKLOG },
                        modifier = Modifier.weight(1f)
                    )
                    StageBoardPill(
                        stage = Stage.IN_PROGRESS,
                        count = inProgressCount,
                        dotColor = extendedColors.pillInProgress,
                        selected = selectedStage == Stage.IN_PROGRESS,
                        onClick = { selectedStage = Stage.IN_PROGRESS },
                        modifier = Modifier.weight(1f)
                    )
                    StageBoardPill(
                        stage = Stage.DONE,
                        count = doneCount,
                        dotColor = extendedColors.pillDone,
                        selected = selectedStage == Stage.DONE,
                        onClick = { selectedStage = Stage.DONE },
                        modifier = Modifier.weight(1f)
                    )
                    StageBoardPill(
                        stage = Stage.CANCELED,
                        count = canceledCount,
                        dotColor = extendedColors.pillCanceled,
                        selected = selectedStage == Stage.CANCELED,
                        onClick = { selectedStage = Stage.CANCELED },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = 104.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (stageTasks.isEmpty()) {
                    item(key = "kanban_empty") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Kolom ${selectedStage.displayLabel} kosong",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pindahkan tiket dari kolom lain atau tambah tiket baru.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(items = stageTasks, key = { it.id }) { task ->
                        KanbanStageTaskCard(
                            task = task,
                            currentUserId = uiState.currentUserId,
                            currentUserName = uiState.technicianName,
                            currentUserRole = uiState.technicianRole,
                            onCardClick = { onTaskClicked(task.id) },
                            onMoveStage = { nextStage -> onMoveStage(task.id, nextStage) },
                            onWorkTask = { onWorkTask(task.id) },
                            onClaimTask = { onClaimTask(task.id) },
                            onCompleteTask = { onCompleteTask(task.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StageBoardPill(
    stage: Stage,
    count: Int,
    dotColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("kanban_stage_tab_${stage.name.lowercase()}"),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) PingDuluNavy else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (selected) PingDuluNavy else MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = " ${stage.displayLabel} ($count)",
                fontSize = 10.5.sp,
                letterSpacing = (-0.2).sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KanbanStageTaskCard(
    task: Task,
    currentUserId: Long,
    currentUserName: String,
    currentUserRole: String,
    onCardClick: () -> Unit,
    onMoveStage: (Stage) -> Unit,
    onWorkTask: () -> Unit,
    onClaimTask: () -> Unit,
    onCompleteTask: () -> Unit
) {
    val extendedColors = PingDuluTheme.extendedColors
    val accentColor = extendedColors.accentForStage(task.stage)
    val isUnassigned = TaskPolicyHelper.isUnassigned(task)
    val canComplete = TaskPolicyHelper.canCompleteOrDelete(
        task = task,
        currentUserId = currentUserId,
        currentUserName = currentUserName,
        currentUserRole = currentUserRole
    )

    Surface(
        onClick = onCardClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kanban_card_${task.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.65f)),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryPill(category = task.category, text = task.ticketCode)
                    PriorityBadge(priority = task.priority)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = "Waktu lapor",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = DateEpochUtil.formatReportedTimeCompact(task.createdAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlannedWorkBadge(
                    task = task,
                    compact = true,
                    showDateWhenFuture = true
                )
                TaskLabelRow(
                    labels = task.resolvedLabels,
                    maxVisible = if (task.isPlannedWork()) 2 else 3,
                    compact = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${task.location} · Checklist ${task.completedChecklistCount}/${task.totalChecklistCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                StackedAvatarGroup(
                    assignees = task.assignees,
                    avatarSize = 22.dp,
                    ringColor = MaterialTheme.colorScheme.surface
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Quick Stage Transition Pills (Patch Ke-2 Policy-Aware + Patch Ke-12 Canceled)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!task.stage.isTerminal && isUnassigned) {
                    QuickStageActionButton(
                        label = "Ambil Task",
                        icon = Icons.Rounded.AssignmentInd,
                        tint = PingDuluNavy,
                        onClick = onClaimTask,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kanban_action_claim_${task.id}")
                    )
                } else {
                    if (task.stage != Stage.BACKLOG) {
                        QuickStageActionButton(
                            label = "Ke Antrean",
                            icon = Icons.Rounded.Schedule,
                            tint = extendedColors.pillBacklog,
                            onClick = { onMoveStage(Stage.BACKLOG) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kanban_action_backlog_${task.id}")
                        )
                    }
                    if (task.stage != Stage.IN_PROGRESS) {
                        QuickStageActionButton(
                            label = "Kerjakan",
                            icon = Icons.Rounded.Handyman,
                            tint = extendedColors.pillInProgress,
                            onClick = onWorkTask,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kanban_action_work_${task.id}")
                        )
                    }
                }
                if (task.stage != Stage.DONE && canComplete) {
                    QuickStageActionButton(
                        label = "Selesai",
                        icon = Icons.Rounded.CheckCircle,
                        tint = extendedColors.pillDone,
                        onClick = onCompleteTask,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kanban_action_done_${task.id}")
                    )
                }
                if (task.stage != Stage.CANCELED && canComplete) {
                    QuickStageActionButton(
                        label = "Batalkan",
                        icon = Icons.Rounded.Close,
                        tint = extendedColors.pillCanceled,
                        onClick = { onMoveStage(Stage.CANCELED) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kanban_action_cancel_${task.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickStageActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(10.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.40f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = " $label",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
