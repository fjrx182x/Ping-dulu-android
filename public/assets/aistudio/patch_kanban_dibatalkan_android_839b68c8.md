# 📱 Patch Android #12: Penambahan Section & Stage "Dibatalkan" (CANCELED) di Kanban Board PingDulu Field Ops

Dokumen ini berisi panduan implementasi dan rincian perubahan kode untuk mengintegrasikan status/stage **"Dibatalkan" (`CANCELED`)** pada papan Kanban aplikasi Android **PingDulu Field Ops**, selaras dengan backend server PingDulu.

---

## 🎯 Ringkasan Perubahan
1. **Model Domain `Stage`**:
   - Menambahkan enum `CANCELED(apiValue = "CANCELED", displayLabel = "Dibatalkan")`.
   - Menambahkan parser toleran di `Stage.fromString()` untuk menangani string `"CANCELED"`, `"CANCELLED"`, `"BATAL"`, dan `"DIBATALKAN"`.
2. **Tema & Desain Visual**:
   - Menambahkan token warna `PillCanceledRose = Color(0xFFF87171)` (Rose/Red outdoor-contrast).
   - Menambahkan properti `pillCanceled` pada `PingDuluExtendedColors` serta pemetaan `accentForStage(Stage.CANCELED)`.
3. **Papan Kanban (`KanbanBoardScreen.kt`)**:
   - Menambahkan tab ke-4: **Dibatalkan (`canceledCount`)** di barisan tab atas.
   - Mengoptimalkan proporsi dan ukuran teks (10.5sp, padding 4dp) agar ke-4 tab muat presisi di berbagai ukuran layar.
   - Menambahkan tombol aksi cepat **"Batalkan"** pada setiap kartu tugas (saat kartu tidak dalam status Dibatalkan).
   - Saat kartu berada di kolom Dibatalkan, kartu menyediakan tombol untuk mengembalikan tiket ke **Antrean**, **Kerjakan**, atau **Selesai**.
4. **Filter Status & Bottom Sheet Detail Tiket**:
   - `ScheduleUiState` dan `ScheduleViewModel`: Mendukung filter status `StatusFilter.CANCELED`.
   - `StatusFilterPills`: Menampilkan pill chip filter status "Dibatalkan" beserta jumlah tiketnya.
   - `TaskDetailBottomSheet`: Tiket yang berstatus `CANCELED` menampilkan badge merah "Dibatalkan" dan menyediakan tombol aksi "Buka Kembali" (reopen).
   - `FieldOpsNavigationDrawer`: Menghitung tiket aktif dengan mengecualikan `DONE` dan `CANCELED` (konsisten dengan logika server `stage NOT IN ('DONE', 'CANCELED')`).

---

## 📂 Berkas yang Dimodifikasi

### 1. `app/src/main/java/com/example/domain/model/Stage.kt`
```kotlin
package com.example.domain.model

enum class Stage(
    val apiValue: String,
    val displayLabel: String
) {
    BACKLOG(
        apiValue = "BACKLOG",
        displayLabel = "Antrean"
    ),
    IN_PROGRESS(
        apiValue = "IN_PROGRESS",
        displayLabel = "Proses"
    ),
    DONE(
        apiValue = "DONE",
        displayLabel = "Selesai"
    ),
    CANCELED(
        apiValue = "CANCELED",
        displayLabel = "Dibatalkan"
    );

    companion object {
        fun fromString(raw: String?): Stage {
            return when (raw?.trim()?.uppercase()) {
                "IN_PROGRESS", "INPROGRESS", "PROGRESS", "PROSES" -> IN_PROGRESS
                "DONE", "COMPLETED", "SELESAI" -> DONE
                "CANCELED", "CANCELLED", "BATAL", "DIBATALKAN" -> CANCELED
                else -> BACKLOG
            }
        }
    }
}
```

---

### 2. `app/src/main/java/com/example/ui/theme/Color.kt`
```kotlin
// Behance Kanban Status Filter Pills
val PillBacklogLilac = Color(0xFF9B9AE1)
val PillProgressSky = Color(0xFF6DA7E8)
val PillDoneMint = Color(0xFF52C58F)
val PillCanceledRose = Color(0xFFF87171)
```

---

### 3. `app/src/main/java/com/example/ui/theme/Theme.kt`
```kotlin
data class PingDuluExtendedColors(
    ...
    val pillBacklog: Color,
    val pillInProgress: Color,
    val pillDone: Color,
    val pillCanceled: Color,
    ...
) {
    fun accentForStage(stage: Stage): Color = when (stage) {
        Stage.BACKLOG -> pillBacklog
        Stage.IN_PROGRESS -> pillInProgress
        Stage.DONE -> pillDone
        Stage.CANCELED -> pillCanceled
    }
}

// LightExtendedColors & DarkExtendedColors:
pillBacklog = PillBacklogLilac,
pillInProgress = PillProgressSky,
pillDone = PillDoneMint,
pillCanceled = PillCanceledRose,
```

---

### 4. `app/src/main/java/com/example/presentation/kanban/KanbanBoardScreen.kt`
```kotlin
// Hitung jumlah untuk 4 tab
val backlogCount = uiState.allTasks.count { it.stage == Stage.BACKLOG }
val inProgressCount = uiState.allTasks.count { it.stage == Stage.IN_PROGRESS }
val doneCount = uiState.allTasks.count { it.stage == Stage.DONE }
val canceledCount = uiState.allTasks.count { it.stage == Stage.CANCELED }

// 4 Stage Selector Tabs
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

// Quick Stage Transition Pills di setiap kartu Kanban:
Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
    if (task.stage != Stage.BACKLOG) {
        QuickStageActionButton(
            label = "Ke Antrean",
            icon = Icons.Rounded.Schedule,
            tint = extendedColors.pillBacklog,
            onClick = { onMoveStage(Stage.BACKLOG) },
            modifier = Modifier.weight(1f)
        )
    }
    if (task.stage != Stage.IN_PROGRESS) {
        QuickStageActionButton(
            label = "Kerjakan",
            icon = Icons.Rounded.PlayArrow,
            tint = extendedColors.pillInProgress,
            onClick = { onMoveStage(Stage.IN_PROGRESS) },
            modifier = Modifier.weight(1f)
        )
    }
    if (task.stage != Stage.DONE) {
        QuickStageActionButton(
            label = "Selesai",
            icon = Icons.Rounded.CheckCircle,
            tint = extendedColors.pillDone,
            onClick = { onMoveStage(Stage.DONE) },
            modifier = Modifier.weight(1f)
        )
    }
    if (task.stage != Stage.CANCELED) {
        QuickStageActionButton(
            label = "Batalkan",
            icon = Icons.Rounded.Close,
            tint = extendedColors.pillCanceled,
            onClick = { onMoveStage(Stage.CANCELED) },
            modifier = Modifier.weight(1f)
        )
    }
}
```

---

### 5. `app/src/main/java/com/example/presentation/schedule/ScheduleUiState.kt`
```kotlin
enum class StatusFilter(val label: String) {
    ALL("Semua"),
    BACKLOG("Antrean"),
    IN_PROGRESS("Proses"),
    DONE("Selesai"),
    CANCELED("Dibatalkan")
}

@Immutable
data class StatusFilterCounts(
    val all: Int = 0,
    val backlog: Int = 0,
    val inProgress: Int = 0,
    val done: Int = 0,
    val canceled: Int = 0
)
```

---

### 6. `app/src/main/java/com/example/presentation/schedule/ScheduleViewModel.kt`
```kotlin
val counts = StatusFilterCounts(
    all = dayTasks.size,
    backlog = dayTasks.count { it.stage == Stage.BACKLOG },
    inProgress = dayTasks.count { it.stage == Stage.IN_PROGRESS },
    done = dayTasks.count { it.stage == Stage.DONE },
    canceled = dayTasks.count { it.stage == Stage.CANCELED }
)

val filtered = when (controls.statusFilter) {
    StatusFilter.ALL -> dayTasks
    StatusFilter.BACKLOG -> dayTasks.filter { it.stage == Stage.BACKLOG }
    StatusFilter.IN_PROGRESS -> dayTasks.filter { it.stage == Stage.IN_PROGRESS }
    StatusFilter.DONE -> dayTasks.filter { it.stage == Stage.DONE }
    StatusFilter.CANCELED -> dayTasks.filter { it.stage == Stage.CANCELED }
}
```

---

### 7. `app/src/main/java/com/example/presentation/components/TaskCard.kt`
```kotlin
val borderStroke = when (task.stage) {
    Stage.IN_PROGRESS -> BorderStroke(1.5.dp, extendedColors.pillInProgress)
    Stage.DONE -> BorderStroke(1.2.dp, extendedColors.pillDone)
    Stage.BACKLOG -> BorderStroke(1.dp, extendedColors.cardBorderSubtle)
    Stage.CANCELED -> BorderStroke(1.dp, extendedColors.pillCanceled.copy(alpha = 0.5f))
}
```

---

### 8. `app/src/main/java/com/example/presentation/components/TaskDetailBottomSheet.kt`
```kotlin
// Tombol aksi di sheet: jika DONE atau CANCELED, tampilkan "Buka Kembali"
if (task.stage != Stage.DONE && task.stage != Stage.CANCELED) {
    Button(
        onClick = {
            onMarkCompleted(task.id)
            onDismiss()
        },
        ...
    ) {
        Text("Tandai Selesai")
    }
} else {
    Button(
        onClick = { onReopenTask(task.id) },
        ...
    ) {
        Text("Buka Kembali")
    }
}
```

---

### 9. `app/src/main/java/com/example/presentation/components/FieldOpsNavigationDrawer.kt`
```kotlin
val activeCount = uiState.allTasks.count { it.stage != Stage.DONE && it.stage != Stage.CANCELED }
val p1Count = uiState.allTasks.count {
    it.priority == Priority.P1_CRITICAL && it.stage != Stage.DONE && it.stage != Stage.CANCELED
}
```
