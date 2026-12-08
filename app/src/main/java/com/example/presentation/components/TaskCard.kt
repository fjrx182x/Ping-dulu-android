package com.example.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.DateEpochUtil
import com.example.domain.model.Stage
import com.example.domain.model.Task
import com.example.ui.theme.PingDuluTheme

@Composable
fun TaskGridCard(
    task: Task,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = PingDuluTheme.extendedColors
    val borderStroke = when (task.stage) {
        Stage.IN_PROGRESS -> BorderStroke(1.5.dp, extendedColors.pillInProgress)
        Stage.DONE -> BorderStroke(1.2.dp, extendedColors.pillDone)
        Stage.BACKLOG -> BorderStroke(1.dp, extendedColors.cardBorderSubtle)
        Stage.CANCELED -> BorderStroke(1.dp, extendedColors.pillCanceled.copy(alpha = 0.5f))
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 178.dp)
            .testTag("task_grid_card_${task.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = borderStroke,
        shadowElevation = if (task.stage == Stage.IN_PROGRESS) 3.dp else 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 178.dp)
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Top Row: Ticket Code Category Pill + Priority Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryPill(
                        category = task.category,
                        text = task.ticketCode
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!task.isSynced) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = "Menunggu sinkronisasi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        PriorityBadge(priority = task.priority)
                    }
                }

                // Task Title (2 lines clamp)
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 16.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Planned Work Badge ("Terjadwal · 10:00") when scheduled for a clock time or future date
                PlannedWorkBadge(
                    task = task,
                    compact = true
                )

                // Colored Label Badges (e.g., Wi-Fi, Jaringan, Urgent)
                TaskLabelRow(
                    labels = task.resolvedLabels,
                    maxVisible = 2,
                    compact = true
                )

                // Location line
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = task.location,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val reportedCompact = DateEpochUtil.formatReportedTimeCompact(task.createdAtMillis)
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val footerIcon = when (task.stage) {
                            Stage.DONE -> Icons.Rounded.CheckCircle
                            Stage.CANCELED -> Icons.Rounded.Cancel
                            else -> Icons.Rounded.AccessTime
                        }
                        val footerDescription = when (task.stage) {
                            Stage.DONE -> "Selesai · Waktu lapor"
                            Stage.CANCELED -> "Dibatalkan · Waktu lapor"
                            else -> "Waktu lapor"
                        }
                        val footerTint = when (task.stage) {
                            Stage.DONE -> extendedColors.pillDone
                            Stage.CANCELED -> extendedColors.pillCanceled
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Icon(
                            imageVector = footerIcon,
                            contentDescription = footerDescription,
                            tint = footerTint,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = reportedCompact,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = footerTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    StackedAvatarGroup(
                        assignees = task.assignees,
                        maxVisible = 2,
                        avatarSize = 20.dp,
                        ringColor = MaterialTheme.colorScheme.surface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskListCard(
    task: Task,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = PingDuluTheme.extendedColors
    val borderStroke = when (task.stage) {
        Stage.IN_PROGRESS -> BorderStroke(1.5.dp, extendedColors.pillInProgress)
        Stage.DONE -> BorderStroke(1.2.dp, extendedColors.pillDone)
        Stage.BACKLOG -> BorderStroke(1.dp, extendedColors.cardBorderSubtle)
        Stage.CANCELED -> BorderStroke(1.dp, extendedColors.pillCanceled.copy(alpha = 0.5f))
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_list_card_${task.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = borderStroke,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryPill(category = task.category, text = task.ticketCode)
                    PriorityBadge(priority = task.priority)
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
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
                            text = DateEpochUtil.formatReportedTime(task.createdAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PlannedWorkBadge(
                        task = task,
                        compact = false
                    )
                    TaskLabelRow(
                        labels = task.resolvedLabels,
                        maxVisible = if (task.isPlannedWork()) 2 else 3,
                        compact = true
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = task.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${task.completedChecklistCount}/${task.totalChecklistCount}",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                StackedAvatarGroup(
                    assignees = task.assignees,
                    maxVisible = 3,
                    avatarSize = 22.dp,
                    ringColor = MaterialTheme.colorScheme.surface
                )
            }
        }
    }
}
