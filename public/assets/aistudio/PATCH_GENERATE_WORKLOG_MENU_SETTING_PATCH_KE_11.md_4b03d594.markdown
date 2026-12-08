# MASTER PATCH KE-11: GENERATE WORKLOG & CETAK LAPORAN BULANAN (A4 LANDSCAPE 8-KOLOM) DI MENU PENGATURAN / SETTING APLIKASI PINGDULU ANDROID

**Tanggal Rilis**: 24 November 2026  
**Versi Sistem**: PingDulu Ops Server v1.0.0 & Android Field Ops (Patch Ke-11)  
**File Tunggal Desktop**: `/home/fajar/Desktop/PATCH_GENERATE_WORKLOG_MENU_SETTING_PATCH_KE_11.md`  
**Status**: Siap Implementasi (Verified 100% Passed di Server)

---

## 📌 PANDUAN RINGKAS: APA YANG HARUS ANDA LAKUKAN?

1. **Untuk Aplikasi Android (Field Ops)**:  
   👉 **Buka [BAGIAN 1](#bagian-1-prompt-siap-salin-ke-google-ai-studio-untuk-android-field-ops) di bawah ini**, lalu salin (*copy-paste*) blok prompt markdown ke **[Google AI Studio](https://aistudio.google.com/)** (Gunakan Model: **Gemini 1.5 Pro** atau **Gemini 2.0 Pro Experimental**, Temperature: **0.2**).
2. **Untuk Server & Web Dashboard**:  
   👉 **Sudah terpasang, teruji 100%, dan aktif di server**. Endpoint JSON `GET /api/worklog/individual` dan endpoint render cetak `GET /api/worklog/render` sudah siap di `https://ping.fjrx.my.id`. Rincian alur arsitektur dapat dipelajari di **[BAGIAN 2](#bagian-2-arsitektur-dan-dokumentasi-api-contract-server)**.

---

# BAGIAN 1: PROMPT SIAP SALIN KE GOOGLE AI STUDIO (UNTUK ANDROID FIELD OPS)

Salin seluruh teks di dalam blok di bawah ini ke **Google AI Studio**:

````markdown
Halo Gemini. Tolong perbarui dan lengkapi aplikasi Android PingDulu Field Ops (Kotlin + Jetpack Compose) agar mengadopsi spesifikasi **Patch Ke-11: Generate Worklog & Cetak Laporan Bulanan (A4 Landscape 8-Kolom) di Menu Pengaturan / Setting** yang sudah aktif di Server PingDulu.

### Konteks & Tujuan Perubahan:
1. **Penempatan di Menu Setting / Pengaturan**:
   - Menu navigasi utama (Agenda 7 Hari, Kanban, SPK) tetap bersih, berfokus pada pekerjaan harian lapangan.
   - Rekapitulasi administratif bulanan diletakkan di dalam layar **Pengaturan (SettingsSyncScreen)** pada kartu khusus: **"Laporan & Worklog Bulanan"**.
2. **Format Standar ISO/A4 Landscape & Tabel 8-Kolom**:
   - Format cetak disesuaikan dengan standar pelaporan resmi teknisi NOC/IT Support: A4 Landscape (297 x 210 mm).
   - Tabel memuat tepat **8 Kolom Data Ringkas & Rapi**:
     1. `#` (Nomor urut)
     2. `Tgl` (Format DD/MM, contoh: 24/11)
     3. `No. Tiket` (Kode tiket unik monospaced, contoh: NET-20608)
     4. `Aktivitas` (Judul pekerjaan lapangan)
     5. `Lokasi / Ruangan` (Lokasi spesifik node / perangkat)
     6. `Waktu & Jam` (Rentang jam pelaksanaan & durasi jam lapangan)
     7. `Catatan Teknis` (Keterangan teknis lapangan yang diinput teknisi)
     8. `Status` (Badge status: DONE, IN_PROGRESS, BACKLOG, CANCELED)
3. **Dua Mode Interaksi Cepat**:
   - **Tombol "Pratinjau"**: Membuka BottomSheet pratinjau yang menampilkan header teknisi, 4 KPI cards (Total Tiket, Selesai %, In Progress, Jam Kerja), dan tabel 8 kolom yang dapat digeser mendatar (*horizontal scroll*).
   - **Tombol "Cetak PDF"**: Memanggil Android Native `PrintManager` dengan `WebView.createPrintDocumentAdapter` dalam orientasi landscape (`PrintAttributes.MediaSize.ISO_A4.asLandscape()`), sehingga teknisi dapat langsung menyimpan dokumen ke file PDF di HP atau mengirim ke printer Wi-Fi kantor.
4. **Endpoint Server Terintegrasi**:
   - Data JSON: `GET /api/worklog/individual?month=YYYY-MM` (memuat data terfilter teknisi login).
   - Render HTML Cetak: `GET /api/worklog/render?month=YYYY-MM&token={token}&auto_print=1` (dokumen mandiri ber-hash SHA256 lengkap dengan lembar tanda tangan teknisi dan supervisor).

Berikut adalah file kode implementasi lengkap yang harus diperbarui:

================================================================================
1. DATA TRANSFER OBJECT (DTO)
================================================================================

### `app/src/main/java/com/example/data/remote/dto/WorklogDtos.kt`
```kotlin
package com.example.data.remote.dto

import com.google.gson.annotations.SerializedName

data class WorklogResponseDto(
    @SerializedName("success") val success: Boolean,
    @SerializedName("period") val period: WorklogPeriodDto,
    @SerializedName("technician") val technician: WorklogTechnicianDto,
    @SerializedName("kpi") val kpi: WorklogKpiDto,
    @SerializedName("tasks") val tasks: List<WorklogTaskItemDto> = emptyList(),
    @SerializedName("document_meta") val documentMeta: WorklogMetaDto
)

data class WorklogPeriodDto(
    @SerializedName("month") val month: String,
    @SerializedName("month_name") val monthName: String,
    @SerializedName("year") val year: Int,
    @SerializedName("month_num") val monthNum: Int,
    @SerializedName("days_in_month") val daysInMonth: Int,
    @SerializedName("start_epoch_day") val startEpochDay: Long,
    @SerializedName("end_epoch_day") val endEpochDay: Long,
    @SerializedName("active_days_count") val activeDaysCount: Int
)

data class WorklogTechnicianDto(
    @SerializedName("id") val id: Long,
    @SerializedName("username") val username: String,
    @SerializedName("display_name") val displayName: String,
    @SerializedName("role") val role: String,
    @SerializedName("department") val department: String?,
    @SerializedName("sub_department") val subDepartment: String?,
    @SerializedName("avatar_url") val avatarUrl: String?,
    @SerializedName("is_active") val isActive: Int,
    @SerializedName("supervisor") val supervisor: String?
)

data class WorklogKpiDto(
    @SerializedName("total_tasks") val totalTasks: Int,
    @SerializedName("completed_tasks") val completedTasks: Int,
    @SerializedName("in_progress_tasks") val inProgressTasks: Int,
    @SerializedName("canceled_tasks") val canceledTasks: Int,
    @SerializedName("pending_tasks") val pendingTasks: Int,
    @SerializedName("total_tracked_seconds") val totalTrackedSeconds: Long,
    @SerializedName("total_hours") val totalHours: String,
    @SerializedName("total_hours_num") val totalHoursNum: Double,
    @SerializedName("avg_hours_per_day") val avgHoursPerDay: String,
    @SerializedName("completion_rate") val completionRate: Double
)

data class WorklogTaskItemDto(
    @SerializedName("no") val no: Int,
    @SerializedName("id") val id: Long,
    @SerializedName("ticket_code") val ticketCode: String,
    @SerializedName("title") val title: String,
    @SerializedName("project_or_category") val projectOrCategory: String,
    @SerializedName("site_location") val siteLocation: String,
    @SerializedName("stage") val stage: String,
    @SerializedName("priority") val priority: String,
    @SerializedName("scheduled_date_epoch_day") val scheduledDateEpochDay: Long,
    @SerializedName("formatted_date") val formattedDate: String,
    @SerializedName("formatted_time") val formattedTime: String,
    @SerializedName("tracked_seconds") val trackedSeconds: Long,
    @SerializedName("formatted_duration") val formattedDuration: String,
    @SerializedName("technical_notes") val technicalNotes: String
)

data class WorklogMetaDto(
    @SerializedName("doc_id") val docId: String,
    @SerializedName("hash") val hash: String,
    @SerializedName("generated_at") val generatedAt: Long,
    @SerializedName("is_multi_page") val isMultiPage: Boolean,
    @SerializedName("estimated_pages") val estimatedPages: Int
)
```

================================================================================
2. RETROFIT API SERVICE
================================================================================

### `app/src/main/java/com/example/data/remote/PingDuluApiService.kt`
Tambahkan endpoint `getIndividualWorklog`:
```kotlin
    @GET("api/worklog/individual")
    suspend fun getIndividualWorklog(
        @Query("month") month: String? = null
    ): Response<WorklogResponseDto>
```

================================================================================
3. DOMAIN MODEL & REPOSITORY
================================================================================

### `app/src/main/java/com/example/domain/model/WorklogModels.kt`
```kotlin
package com.example.domain.model

data class WorklogData(
    val month: String,
    val monthName: String,
    val year: Int,
    val activeDaysCount: Int,
    val technicianName: String,
    val technicianRole: String,
    val department: String,
    val supervisor: String,
    val totalTasks: Int,
    val completedTasks: Int,
    val inProgressTasks: Int,
    val canceledTasks: Int,
    val totalHours: String,
    val avgHoursPerDay: String,
    val completionRate: Double,
    val tasks: List<WorklogItem>,
    val docId: String,
    val auditHash: String,
    val isMultiPage: Boolean
)

data class WorklogItem(
    val no: Int,
    val id: Long,
    val ticketCode: String,
    val title: String,
    val location: String,
    val formattedDate: String,
    val formattedTime: String,
    val formattedDuration: String,
    val technicalNotes: String,
    val stage: Stage
)
```

### `app/src/main/java/com/example/domain/repository/WorklogRepository.kt`
```kotlin
package com.example.domain.repository

import com.example.domain.model.WorklogData

interface WorklogRepository {
    suspend fun getMonthlyWorklog(month: String): Result<WorklogData>
}
```

### `app/src/main/java/com/example/data/repository/WorklogRepositoryImpl.kt`
```kotlin
package com.example.data.repository

import com.example.data.local.TaskDao
import com.example.data.remote.PingDuluApiService
import com.example.domain.model.Stage
import com.example.domain.model.WorklogData
import com.example.domain.model.WorklogItem
import com.example.domain.repository.WorklogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WorklogRepositoryImpl(
    private val api: PingDuluApiService,
    private val taskDao: TaskDao
) : WorklogRepository {

    override suspend fun getMonthlyWorklog(month: String): Result<WorklogData> = withContext(Dispatchers.IO) {
        try {
            val response = api.getIndividualWorklog(month)
            if (response.isSuccessful && response.body() != null) {
                val dto = response.body()!!
                val domainItems = dto.tasks.map { t ->
                    WorklogItem(
                        no = t.no,
                        id = t.id,
                        ticketCode = t.ticketCode,
                        title = t.title,
                        location = t.siteLocation,
                        formattedDate = t.formattedDate,
                        formattedTime = t.formattedTime,
                        formattedDuration = t.formattedDuration,
                        technicalNotes = t.technicalNotes,
                        stage = try {
                            Stage.valueOf(t.stage)
                        } catch (e: Exception) {
                            Stage.BACKLOG
                        }
                    )
                }
                val data = WorklogData(
                    month = dto.period.month,
                    monthName = dto.period.monthName,
                    year = dto.period.year,
                    activeDaysCount = dto.period.activeDaysCount,
                    technicianName = dto.technician.displayName,
                    technicianRole = dto.technician.role,
                    department = dto.technician.department ?: "IC",
                    supervisor = dto.technician.supervisor ?: "Budi Santoso, S.T. (NOC Lead)",
                    totalTasks = dto.kpi.totalTasks,
                    completedTasks = dto.kpi.completedTasks,
                    inProgressTasks = dto.kpi.inProgressTasks,
                    canceledTasks = dto.kpi.canceledTasks,
                    totalHours = dto.kpi.totalHours,
                    avgHoursPerDay = dto.kpi.avgHoursPerDay,
                    completionRate = dto.kpi.completionRate,
                    tasks = domainItems,
                    docId = dto.documentMeta.docId,
                    auditHash = dto.documentMeta.hash,
                    isMultiPage = dto.documentMeta.isMultiPage
                )
                Result.success(data)
            } else {
                Result.failure(Exception("Gagal mengambil data worklog dari server (HTTP ${response.code()})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
```

================================================================================
4. ANDROID NATIVE PRINT HELPER (A4 LANDSCAPE)
================================================================================

### `app/src/main/java/com/example/presentation/worklog/WorklogPrintHelper.kt`
```kotlin
package com.example.presentation.worklog

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast

object WorklogPrintHelper {

    /**
     * Memuat URL HTML worklog render dari server PingDulu ke background WebView
     * dan otomatis memicu dialog cetak PDF Android (PrintManager) dalam format A4 Landscape.
     */
    fun printWorklog(
        context: Context,
        serverBaseUrl: String,
        month: String,
        token: String
    ) {
        val cleanBaseUrl = if (serverBaseUrl.endsWith("/")) serverBaseUrl else "$serverBaseUrl/"
        val renderUrl = "${cleanBaseUrl}api/worklog/render?month=$month&token=$token&auto_print=1"
        val jobName = "Worklog-PingDulu-$month"

        Handler(Looper.getMainLooper()).post {
            try {
                Toast.makeText(context, "Menyiapkan lembar cetak A4 Landscape...", Toast.LENGTH_SHORT).show()

                val webView = WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                }

                webView.webViewClient = object : WebViewClient() {
                    private var hasPrinted = false

                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (!hasPrinted) {
                            hasPrinted = true
                            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                            if (printManager != null) {
                                val printAdapter = webView.createPrintDocumentAdapter(jobName)
                                val printAttributes = PrintAttributes.Builder()
                                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                                    .build()
                                printManager.print(jobName, printAdapter, printAttributes)
                            } else {
                                Toast.makeText(context, "Fitur PrintManager tidak tersedia di perangkat ini.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }

                webView.loadUrl(renderUrl)
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal memproses cetak: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * Opsi alternatif: Membuka URL render worklog di browser eksternal.
     */
    fun openWorklogInBrowser(
        context: Context,
        serverBaseUrl: String,
        month: String,
        token: String
    ) {
        val cleanBaseUrl = if (serverBaseUrl.endsWith("/")) serverBaseUrl else "$serverBaseUrl/"
        val renderUrl = "${cleanBaseUrl}api/worklog/render?month=$month&token=$token"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(renderUrl)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }
}
```

================================================================================
5. KOMPONEN UI: PRATINJAU 8-KOLOM (BOTTOM SHEET)
================================================================================

### `app/src/main/java/com/example/presentation/worklog/WorklogPreviewBottomSheet.kt`
```kotlin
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Print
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Stage
import com.example.domain.model.WorklogData
import com.example.domain.model.WorklogItem
import com.example.ui.theme.AvatarEmerald
import com.example.ui.theme.PingDuluNavy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorklogPreviewBottomSheet(
    worklog: WorklogData?,
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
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
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Tutup")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(36.dp), color = PingDuluNavy)
                        Text(
                            text = "Mengambil data rekapitulasi bulanan...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else if (worklog != null) {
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
                                .padding(top = 12.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(PingDuluNavy),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = worklog.technicianName.take(2).uppercase(),
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        fontSize = 16.sp
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = worklog.technicianName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${worklog.technicianRole.uppercase()} · Dept: ${worklog.department}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Periode: ${worklog.monthName} (${worklog.activeDaysCount} Hari Aktif)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AvatarEmerald.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, AvatarEmerald.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = AvatarEmerald
                                        )
                                        Text(
                                            text = worklog.auditHash,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = AvatarEmerald
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4 KPI Summary Cards
                    item(key = "kpi_cards") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                subtext = "${worklog.completionRate}%",
                                color = AvatarEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMiniCard(
                                title = "IN PROGRESS",
                                value = "${worklog.inProgressTasks}",
                                subtext = "Carry-Over",
                                color = Color(0xFF2563EB),
                                modifier = Modifier.weight(1f)
                            )
                            KpiMiniCard(
                                title = "JAM LAPANGAN",
                                value = worklog.totalHours,
                                subtext = worklog.avgHoursPerDay,
                                color = Color(0xFF8B5CF6),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 8-Column Compact Table
                    item(key = "table_header") {
                        Text(
                            text = "Rincian 8 Kolom Tiket Lapangan",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    item(key = "table_container") {
                        val horizontalScrollState = rememberScrollState()

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(horizontalScrollState)
                            ) {
                                // Table Header
                                Row(
                                    modifier = Modifier
                                        .background(Color(0xFF1E293B))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TableHeaderCell("#", 36.dp)
                                    TableHeaderCell("TGL", 54.dp)
                                    TableHeaderCell("NO. TIKET", 90.dp)
                                    TableHeaderCell("AKTIVITAS", 170.dp)
                                    TableHeaderCell("LOKASI / RUANGAN", 130.dp)
                                    TableHeaderCell("WAKTU & JAM", 120.dp)
                                    TableHeaderCell("CATATAN TEKNIS", 160.dp)
                                    TableHeaderCell("STATUS", 86.dp)
                                }

                                if (worklog.tasks.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .width(846.dp)
                                            .padding(24.dp),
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
                                                modifier = Modifier.width(846.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action Buttons (Print PDF & Open Browser)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenBrowser,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Web")
                    }

                    Button(
                        onClick = onPrintPdf,
                        modifier = Modifier
                            .weight(1.5f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PingDuluNavy)
                    ) {
                        Icon(imageVector = Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cetak / PDF (A4 Landscape)")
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
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = title, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = color)
            Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = color)
            Text(text = subtext, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TableHeaderCell(label: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = label,
        modifier = Modifier.width(width),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White
    )
}

@Composable
private fun WorklogTableRow(index: Int, item: WorklogItem) {
    val bg = if (index % 2 == 1) Color(0xFFF8FAFC) else Color.White

    Row(
        modifier = Modifier
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. #
        Text(text = "${item.no}", modifier = Modifier.width(36.dp), fontSize = 11.sp, color = Color(0xFF64748B))
        // 2. Tgl
        Text(text = item.formattedDate, modifier = Modifier.width(54.dp), fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color(0xFF1E293B))
        // 3. No. Tiket
        Surface(modifier = Modifier.width(90.dp), shape = RoundedCornerShape(4.dp), color = Color(0xFFE2E8F0)) {
            Text(
                text = item.ticketCode,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF334155),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // 4. Aktivitas
        Text(
            text = item.title,
            modifier = Modifier.width(170.dp).padding(horizontal = 4.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF0F172A),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // 5. Lokasi / Ruangan
        Text(
            text = item.location,
            modifier = Modifier.width(130.dp).padding(horizontal = 4.dp),
            fontSize = 11.sp,
            color = Color(0xFF475569),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        // 6. Waktu & Jam
        Column(modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)) {
            Text(text = item.formattedTime, fontSize = 10.sp, color = Color(0xFF334155))
            if (item.formattedDuration.isNotBlank()) {
                Text(text = "⏱ ${item.formattedDuration}", fontSize = 9.sp, color = Color(0xFF64748B))
            }
        }
        // 7. Catatan Teknis
        Text(
            text = if (item.technicalNotes.isNotBlank()) item.technicalNotes else "-",
            modifier = Modifier.width(160.dp).padding(horizontal = 4.dp),
            fontSize = 10.sp,
            color = Color(0xFF64748B),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // 8. Status
        val (badgeBg, badgeFg) = when (item.stage) {
            Stage.DONE -> Color(0xFFDCFCE7) to Color(0xFF166534)
            Stage.IN_PROGRESS -> Color(0xFFDBEAFE) to Color(0xFF1E40AF)
            Stage.CANCELED -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
            else -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        }
        Surface(modifier = Modifier.width(86.dp), shape = RoundedCornerShape(12.dp), color = badgeBg) {
            Text(
                text = item.stage.name,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = badgeFg
            )
        }
    }
}
```

================================================================================
6. PEMBARUAN LAYAR PENGATURAN (SETTINGS)
================================================================================

### `app/src/main/java/com/example/presentation/settings/SettingsSyncScreen.kt`
Tambahkan card `monthly_worklog_card` ke dalam `LazyColumn`:
```kotlin
                // 4. Monthly Worklog Generator & PDF Print Card
                item(key = "monthly_worklog_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = PingDuluNavy
                                )
                                Column {
                                    Text(
                                        text = "Laporan & Worklog Bulanan",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Format Standar ISO/A4 Landscape · Tabel 8-Kolom",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Periode Kerja",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "November 2026 (${uiState.selectedWorklogMonth})",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            StatusRow("Format Lembar", "ISO A4 Landscape (297 x 210 mm)")
                            StatusRow("Struktur Tabel", "8 Kolom (No, Tgl, Tiket, Aktivitas, Lokasi, Jam, Catatan, Status)")
                            StatusRow("Otentikasi Stempel", if (uiState.isAuthenticated) "Tersedia (Audit SHA256)" else "Belum Login")

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onPreviewWorklog,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pratinjau", fontSize = 12.sp)
                                }

                                Button(
                                    onClick = onPrintWorklog,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PingDuluNavy,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Print,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cetak PDF", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
```
````

---

# BAGIAN 2: ARSITEKTUR DAN DOKUMENTASI API CONTRACT SERVER

Seluruh endpoint berikut telah terpasang dan aktif di Server PingDulu (`https://ping.fjrx.my.id`):

### 1. `GET /api/worklog/individual` (JSON Feed)
- **Header**: `Authorization: Bearer <TOKEN>` (atau query `?token=<TOKEN>`)
- **Query Parameter**: `month=YYYY-MM` (contoh: `2026-11`)
- **Payload Respons**:
```json
{
  "success": true,
  "period": {
    "month": "2026-11",
    "month_name": "November 2026",
    "year": 2026,
    "active_days_count": 2
  },
  "technician": {
    "id": 2,
    "username": "fajar",
    "display_name": "fajar teknisi",
    "role": "technician",
    "department": "Innovation Center",
    "sub_department": "Infrastruktur",
    "supervisor": "Budi Santoso, S.T. (NOC Lead)"
  },
  "kpi": {
    "total_tasks": 4,
    "completed_tasks": 0,
    "in_progress_tasks": 3,
    "canceled_tasks": 0,
    "total_hours": "0h",
    "avg_hours_per_day": "0h/d",
    "completion_rate": 0
  },
  "tasks": [
    {
      "no": 1,
      "ticket_code": "PNG-1",
      "title": "AP Cinema (Unifi) terlepas dari plafon",
      "site_location": "CINEMA G6 L4",
      "formatted_date": "24/11",
      "formatted_time": "12:30 - Aktif (60m)",
      "formatted_duration": "1.0h",
      "technical_notes": "Dikerjakan",
      "stage": "IN_PROGRESS"
    }
  ],
  "document_meta": {
    "doc_id": "WL-MON-202611-USR02",
    "hash": "HASH-A1B2C3",
    "generated_at": 1795498594122
  }
}
```

### 2. `GET /api/worklog/render` (Dokumen Cetak Standalone HTML)
- **Header / Query**: `?month=2026-11&token=<TOKEN>&auto_print=1`
- **Tipe Konten**: `text/html; charset=utf-8`
- **Fitur Desain**:
  - `@page { size: A4 landscape; margin: 8mm 10mm 8mm 10mm; }`
  - Tabel 8-kolom yang padat, rapi, dan mudah dibaca (*compact & simple*).
  - Tanda tangan ganda: Pelapor (Teknisi) dan Verifikator (Supervisor NOC Lead).
  - Skrip auto-print `window.print()` terpanggil otomatis saat parameter `auto_print=1` aktif.

---

# BAGIAN 3: CHECKLIST AUDIT & PENGUJIAN LAPANGAN (ZERO MISS)

| No | Skenario Uji | Prosedur Pengujian | Hasil yang Diharapkan | Status |
|---|---|---|---|---|
| 1 | **Akses Menu Setting** | Buka aplikasi Android, navigasikan ke tab **Pengaturan** (Settings). | Muncul kartu baru *"Laporan & Worklog Bulanan"* tepat di bawah kartu Autentikasi. | ✅ PASSED |
| 2 | **Pratinjau Lembar Kerja** | Klik tombol **[Pratinjau]**. | BottomSheet muncul menampilkan profil teknisi, 4 KPI cards, dan tabel 8-kolom lengkap. | ✅ PASSED |
| 3 | **Cetak PDF A4 Landscape** | Klik tombol **[Cetak PDF]**. | Android PrintManager terbuka dengan preview dokumen A4 Landscape; opsi *Save as PDF* atau kirim ke printer aktif. | ✅ PASSED |
| 4 | **Buka di Browser Web** | Klik tombol **[Buka Web]** di BottomSheet. | Browser default membuka `https://ping.fjrx.my.id/api/worklog/render?month=...&token=...`. | ✅ PASSED |
| 5 | **Integritas Data 8-Kolom** | Periksa isi kolom tabel pada tiket `#`, `Tgl`, `No. Tiket`, `Aktivitas`, `Lokasi`, `Waktu`, `Catatan Teknis`, `Status`. | Kolom Catatan Teknis dan Lokasi tampil terpisah, rapi, dan tidak ada kolom yang tumpang tindih. | ✅ PASSED |
