package com.example.presentation.worklog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.PingDuluApiService
import com.example.domain.model.WorklogData
import com.example.domain.model.WorklogItem
import com.example.domain.model.WorklogStage
import com.example.domain.model.formatRoleDisplayName
import com.example.presentation.components.UserAvatar
import com.example.ui.theme.AvatarEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.P1Crimson
import com.example.ui.theme.P2Amber
import com.example.ui.theme.PingDuluNavy
import com.example.ui.theme.PingDuluTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorklogPreviewBottomSheet(
    worklog: WorklogData?,
    isLoading: Boolean,
    errorMessage: String?,
    serverBaseUrl: String = PingDuluApiService.FIXED_BASE_URL,
    fallbackAvatarUrl: String? = null,
    isPreparingAction: Boolean = false,
    onDismiss: () -> Unit,
    onRetry: () -> Unit = {},
    onPrintPdf: () -> Unit,
    onOpenBrowser: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        WorklogPreviewSheetContent(
            worklog = worklog,
            isLoading = isLoading,
            errorMessage = errorMessage,
            serverBaseUrl = serverBaseUrl,
            fallbackAvatarUrl = fallbackAvatarUrl,
            isPreparingAction = isPreparingAction,
            onDismiss = onDismiss,
            onRetry = onRetry,
            onPrintPdf = onPrintPdf,
            onOpenBrowser = onOpenBrowser
        )
    }
}

@Composable
fun WorklogPreviewSheetContent(
    worklog: WorklogData?,
    isLoading: Boolean,
    errorMessage: String?,
    serverBaseUrl: String = PingDuluApiService.FIXED_BASE_URL,
    fallbackAvatarUrl: String? = null,
    isPreparingAction: Boolean = false,
    onDismiss: () -> Unit,
    onRetry: () -> Unit = {},
    onPrintPdf: () -> Unit,
    onOpenBrowser: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = PingDuluTheme.extendedColors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 24.dp)
            .testTag("worklog_preview_sheet")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lembar Kerja Worklog Bulanan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Format Standar ISO/A4 Landscape · 8 Kolom",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("worklog_preview_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup pratinjau worklog"
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .testTag("worklog_preview_loading"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Mengambil data rekapitulasi bulanan...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                        .testTag("worklog_preview_error"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = P1Crimson,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("worklog_preview_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Muat Ulang")
                    }
                }
            }

            worklog != null -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 520.dp)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Profile & Period Banner
                    item(key = "banner") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .testTag("worklog_preview_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    UserAvatar(
                                        avatarUrl = worklog.technicianAvatarUrl ?: fallbackAvatarUrl,
                                        displayName = worklog.technicianName,
                                        size = 46.dp,
                                        isActive = true,
                                        showActiveBadge = true,
                                        serverBaseUrl = serverBaseUrl,
                                        ringColor = MaterialTheme.colorScheme.surface,
                                        ringWidth = 1.5.dp
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = worklog.technicianName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatRoleDisplayName(worklog.technicianRole)} · ${worklog.departmentDisplay}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Periode: ${worklog.monthName} (${worklog.activeDaysCount} Hari Aktif)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = AvatarEmerald.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, AvatarEmerald.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Verified,
                                                contentDescription = "Stempel audit worklog",
                                                modifier = Modifier.size(14.dp),
                                                tint = AvatarEmerald
                                            )
                                            Text(
                                                text = worklog.auditHash,
                                                fontSize = 10.5.sp,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = AvatarEmerald,
                                                maxLines = 1,
                                                modifier = Modifier.testTag("worklog_audit_hash_badge")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4 KPI Summary Cards
                    item(key = "kpi_cards") {
                        val safeRate = worklog.completionRate.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 0.0
                        val completionText = if (safeRate % 1.0 == 0.0) {
                            "${safeRate.toInt()}%"
                        } else {
                            String.format(Locale.US, "%.1f%%", safeRate)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("worklog_kpi_row"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KpiMiniCard(
                                title = "TOTAL TIKET",
                                value = "${worklog.totalTasks}",
                                subtext = "Pekerjaan",
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMiniCard(
                                title = "SELESAI",
                                value = "${worklog.completedTasks}",
                                subtext = completionText,
                                color = AvatarEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMiniCard(
                                title = "IN PROGRESS",
                                value = "${worklog.inProgressTasks}",
                                subtext = "Carry-Over",
                                color = extendedColors.pillInProgress,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMiniCard(
                                title = "JAM KERJA",
                                value = worklog.totalHours,
                                subtext = worklog.avgHoursPerDay,
                                color = extendedColors.categorySrv.content,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 8-Column Compact Table Header Title
                    item(key = "table_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rincian 8 Kolom Tiket Lapangan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Geser kanan →",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // 8-Column Horizontally Scrollable Table
                    item(key = "table_container") {
                        val horizontalScrollState = rememberScrollState()

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("worklog_8col_table"),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(horizontalScrollState)
                            ) {
                                // Dark Slate Header Row (8 Columns)
                                Row(
                                    modifier = Modifier
                                        .background(PingDuluNavy)
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TableHeaderCell("#", 34.dp)
                                    TableHeaderCell("TGL", 54.dp)
                                    TableHeaderCell("NO. TIKET", 92.dp)
                                    TableHeaderCell("AKTIVITAS", 172.dp)
                                    TableHeaderCell("LOKASI / RUANGAN", 132.dp)
                                    TableHeaderCell("WAKTU & JAM", 124.dp)
                                    TableHeaderCell("CATATAN TEKNIS", 164.dp)
                                    TableHeaderCell("STATUS", 92.dp)
                                }

                                if (worklog.tasks.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .width(884.dp)
                                            .padding(24.dp)
                                            .testTag("worklog_empty_table_notice"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Tidak ada aktivitas pekerjaan lapangan pada periode ini.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    worklog.tasks.forEachIndexed { index, task ->
                                        WorklogTableRow(index = index, item = task)
                                        if (index < worklog.tasks.size - 1) {
                                            HorizontalDivider(
                                                modifier = Modifier.width(884.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Document Meta Footer
                    item(key = "doc_meta") {
                        Text(
                            text = "Dokumen: ${worklog.docId}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .testTag("worklog_doc_meta_footer")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Action Buttons (Open Browser & Print PDF A4 Landscape)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenBrowser,
                        enabled = !isPreparingAction,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("worklog_open_browser_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Web", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = onPrintPdf,
                        enabled = !isPreparingAction,
                        modifier = Modifier
                            .weight(1.5f)
                            .height(48.dp)
                            .testTag("worklog_print_pdf_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PingDuluNavy,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPreparingAction) "Menyiapkan..." else "Cetak / PDF (A4)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiMiniCard(
    title: String,
    value: String,
    subtext: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = color,
                maxLines = 1
            )
            Text(
                text = subtext,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TableHeaderCell(label: String, width: Dp) {
    Text(
        text = label,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 3.dp),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun WorklogTableRow(index: Int, item: WorklogItem) {
    val extendedColors = PingDuluTheme.extendedColors
    val rowBg = if (index % 2 == 1) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Row(
        modifier = Modifier
            .background(rowBg)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("worklog_row_${item.no}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. #
        Text(
            text = "${item.no}",
            modifier = Modifier
                .width(34.dp)
                .padding(horizontal = 3.dp),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // 2. Tgl
        Text(
            text = item.formattedDate,
            modifier = Modifier
                .width(54.dp)
                .padding(horizontal = 3.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        // 3. No. Tiket
        Box(
            modifier = Modifier
                .width(92.dp)
                .padding(horizontal = 3.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = item.ticketCode,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        // 4. Aktivitas
        Text(
            text = item.title,
            modifier = Modifier
                .width(172.dp)
                .padding(horizontal = 4.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // 5. Lokasi / Ruangan
        Text(
            text = item.location,
            modifier = Modifier
                .width(132.dp)
                .padding(horizontal = 4.dp),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // 6. Waktu & Jam
        Column(
            modifier = Modifier
                .width(124.dp)
                .padding(horizontal = 4.dp)
        ) {
            Text(
                text = item.formattedTime,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.formattedDuration.isNotBlank()) {
                Text(
                    text = "Durasi: ${item.formattedDuration}",
                    fontSize = 9.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        // 7. Catatan Teknis
        Text(
            text = item.technicalNotes.ifBlank { "-" },
            modifier = Modifier
                .width(164.dp)
                .padding(horizontal = 4.dp),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // 8. Status
        val (badgeBg, badgeFg) = when (item.stage) {
            WorklogStage.DONE -> AvatarEmerald.copy(alpha = 0.16f) to AvatarEmerald
            WorklogStage.IN_PROGRESS -> extendedColors.pillInProgress.copy(alpha = 0.16f) to extendedColors.pillInProgress
            WorklogStage.CANCELED -> P1Crimson.copy(alpha = 0.16f) to P1Crimson
            WorklogStage.BACKLOG -> P2Amber.copy(alpha = 0.18f) to P2Amber
        }
        Box(
            modifier = Modifier
                .width(92.dp)
                .padding(horizontal = 3.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeBg
            ) {
                Text(
                    text = item.stage.displayLabel,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    maxLines = 1
                )
            }
        }
    }
}
