package com.example.presentation.profile

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.formatRoleDisplayName
import com.example.domain.model.generateStrongPassword
import com.example.presentation.components.UserAvatar
import com.example.presentation.schedule.ScheduleUiState
import com.example.ui.theme.ActiveStatusEmerald
import com.example.ui.theme.HeroNavyGradient
import com.example.ui.theme.InactiveStatusSlate
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.P1Crimson
import com.example.ui.theme.PingDuluNavy

/**
 * Patch Ke-10: Modal / BottomSheet Detail Profil Pengguna & In-Place Edit Mode.
 *
 * View Mode:
 * - Modern gradient header banner + 96dp UserAvatar with live green status dot
 * - Full Name, @username, Role Chip (ADMINISTRATOR / TEKNISI LAPANGAN / VIEWER), Active status pill
 * - User Information Card: Departemen, Sub-Departemen / Bagian, Status Akun, ID Sistem (USR-{id})
 * - Actions: "Edit Profil & Foto" (switches in-place to Edit Mode), "Pengaturan Sistem", "Keluar Akun" (with confirmation dialog)
 *
 * In-Place Edit Mode:
 * - Staged Photo Picker (`PickVisualMedia`, max 10 MB) with realtime preview + conditional "Hapus Foto"
 * - Editable Nama Lengkap, Departemen, Sub-Departemen
 * - Locked Read-Only `@username` and Role Akun with lock icons (🔒)
 * - Accordion "Ubah Password Akun" with random strong password generator (🎲) and show/hide toggle (👁️)
 * - "Simpan" syncs `PATCH /api/users/{id}` + staged avatar upload + DataStore & TopBar avatar instantaneously.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileDetailBottomSheet(
    uiState: ScheduleUiState,
    onDismissRequest: () -> Unit,
    onRefreshProfile: () -> Unit,
    onDeleteAvatar: () -> Unit,
    onSaveProfileEdits: (
        displayName: String,
        department: String?,
        subDepartment: String?,
        newPassword: String?,
        stagedAvatarUri: Uri?,
        onSuccess: () -> Unit
    ) -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    onClearProfileError: () -> Unit,
    initialEditMode: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        onRefreshProfile()
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("profile_detail_bottom_sheet")
    ) {
        ProfileDetailSheetContent(
            uiState = uiState,
            onDismissRequest = onDismissRequest,
            onDeleteAvatar = onDeleteAvatar,
            onSaveProfileEdits = onSaveProfileEdits,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
            onClearProfileError = onClearProfileError,
            initialEditMode = initialEditMode
        )
    }
}

@Composable
internal fun ProfileDetailSheetContent(
    uiState: ScheduleUiState,
    onDismissRequest: () -> Unit,
    onDeleteAvatar: () -> Unit,
    onSaveProfileEdits: (
        displayName: String,
        department: String?,
        subDepartment: String?,
        newPassword: String?,
        stagedAvatarUri: Uri?,
        onSuccess: () -> Unit
    ) -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    onClearProfileError: () -> Unit,
    initialEditMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    var isEditing by rememberSaveable { mutableStateOf(initialEditMode) }
    var displayNameInput by rememberSaveable(uiState.technicianName) {
        mutableStateOf(uiState.technicianName)
    }
    var departmentInput by rememberSaveable(uiState.technicianDepartment) {
        mutableStateOf(uiState.technicianDepartment.orEmpty())
    }
    var subDepartmentInput by rememberSaveable(uiState.technicianSubDepartment) {
        mutableStateOf(uiState.technicianSubDepartment.orEmpty())
    }
    var isChangingPassword by rememberSaveable { mutableStateOf(false) }
    var newPasswordInput by rememberSaveable { mutableStateOf("") }
    var showPasswordText by rememberSaveable { mutableStateOf(false) }
    var stagedAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var localErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var localSuccessMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showLogoutConfirmDialog by rememberSaveable { mutableStateOf(false) }

    // Back press while in Edit Mode returns to View Mode instead of closing the modal immediately
    BackHandler(enabled = isEditing) {
        isEditing = false
        stagedAvatarUri = null
        isChangingPassword = false
        newPasswordInput = ""
        localErrorMessage = null
        onClearProfileError()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            stagedAvatarUri = uri
            localErrorMessage = null
            onClearProfileError()
        }
    }

    val isBusy = uiState.isUploadingAvatar || uiState.isUpdatingProfile
    val hasExistingOrStagedAvatar =
        stagedAvatarUri != null || !uiState.technicianAvatarUrl.isNullOrBlank()
    val roleLabel = remember(uiState.technicianRole) {
        formatRoleDisplayName(uiState.technicianRole)
    }
    val systemIdLabel = remember(uiState.currentUserId) {
        uiState.currentUserId?.takeIf { it > 0L }?.let { "USR-$it" } ?: "USR-LOCAL"
    }
    val activeError = localErrorMessage ?: uiState.profileErrorMessage

    fun enterEditMode() {
        displayNameInput = uiState.technicianName
        departmentInput = uiState.technicianDepartment.orEmpty()
        subDepartmentInput = uiState.technicianSubDepartment.orEmpty()
        isChangingPassword = false
        newPasswordInput = ""
        showPasswordText = false
        stagedAvatarUri = null
        localErrorMessage = null
        localSuccessMessage = null
        onClearProfileError()
        isEditing = true
    }

    fun cancelEditMode() {
        displayNameInput = uiState.technicianName
        departmentInput = uiState.technicianDepartment.orEmpty()
        subDepartmentInput = uiState.technicianSubDepartment.orEmpty()
        isChangingPassword = false
        newPasswordInput = ""
        showPasswordText = false
        stagedAvatarUri = null
        localErrorMessage = null
        onClearProfileError()
        isEditing = false
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
            .testTag("profile_detail_sheet_content")
    ) {
        // 1. Modern Gradient Header Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
                .background(HeroNavyGradient)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isEditing) "Edit Profil Pengguna" else "Detail Profil Pengguna",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.testTag("profile_sheet_header_title")
                    )
                    Text(
                        text = if (isEditing) {
                            "Perbarui identitas lapangan, foto & keamanan akun"
                        } else {
                            "Identitas resmi teknisi PingDulu Field Ops"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isEditing) {
                        FilledTonalButton(
                            onClick = { enterEditMode() },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.22f),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("profile_header_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Edit Profil",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismissRequest,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("profile_sheet_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup detail profil",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // 2. Overlapping 96dp Avatar + Live Status Dot + In-Place Photo Actions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .offset(y = (-42).dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    UserAvatar(
                        avatarUrl = uiState.technicianAvatarUrl,
                        displayName = uiState.technicianName,
                        size = 96.dp,
                        isActive = uiState.technicianIsActive,
                        showActiveBadge = true,
                        serverBaseUrl = uiState.serverBaseUrl,
                        previewModel = stagedAvatarUri,
                        ringColor = MaterialTheme.colorScheme.surface,
                        ringWidth = 3.5.dp,
                        modifier = Modifier.testTag("profile_large_avatar")
                    )
                    if (uiState.isUploadingAvatar) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            color = Color.White,
                            strokeWidth = 3.dp
                        )
                    }
                }

                if (isEditing) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PingDuluNavy,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("profile_upload_avatar_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Ganti Foto",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (hasExistingOrStagedAvatar) {
                                OutlinedButton(
                                    onClick = {
                                        if (stagedAvatarUri != null && uiState.technicianAvatarUrl.isNullOrBlank()) {
                                            stagedAvatarUri = null
                                        } else {
                                            stagedAvatarUri = null
                                            onDeleteAvatar()
                                        }
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, P1Crimson.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = P1Crimson),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag("profile_delete_avatar_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Hapus Foto",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Maksimal 10 MB (JPEG, PNG, WebP)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("profile_upload_limit_caption")
                        )
                    }
                }
            }

            // 3. Feedback Banner (Success or Error)
            if (!localSuccessMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ActiveStatusEmerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ActiveStatusEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag("profile_success_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ActiveStatusEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = localSuccessMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!activeError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = P1Crimson.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, P1Crimson.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag("profile_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = P1Crimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = activeError,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = P1Crimson,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Switch between View Mode and In-Place Edit Mode
            if (!isEditing) {
                ProfileViewModeSection(
                    uiState = uiState,
                    roleLabel = roleLabel,
                    systemIdLabel = systemIdLabel,
                    onEditClick = { enterEditMode() },
                    onOpenSettings = {
                        onDismissRequest()
                        onOpenSettings()
                    },
                    onRequestLogout = { showLogoutConfirmDialog = true }
                )
            } else {
                ProfileInPlaceEditSection(
                    uiState = uiState,
                    roleLabel = roleLabel,
                    displayNameInput = displayNameInput,
                    onDisplayNameChange = {
                        displayNameInput = it
                        localErrorMessage = null
                    },
                    departmentInput = departmentInput,
                    onDepartmentChange = {
                        departmentInput = it
                        localErrorMessage = null
                    },
                    subDepartmentInput = subDepartmentInput,
                    onSubDepartmentChange = {
                        subDepartmentInput = it
                        localErrorMessage = null
                    },
                    isChangingPassword = isChangingPassword,
                    onToggleChangingPassword = {
                        isChangingPassword = !isChangingPassword
                        if (!isChangingPassword) {
                            newPasswordInput = ""
                        }
                        localErrorMessage = null
                    },
                    newPasswordInput = newPasswordInput,
                    onNewPasswordChange = {
                        newPasswordInput = it
                        localErrorMessage = null
                    },
                    showPasswordText = showPasswordText,
                    onToggleShowPassword = { showPasswordText = !showPasswordText },
                    onGenerateRandomPassword = {
                        newPasswordInput = generateStrongPassword(10)
                        showPasswordText = true
                        localErrorMessage = null
                    },
                    isBusy = isBusy,
                    onCancel = { cancelEditMode() },
                    onSave = {
                        val cleanName = displayNameInput.trim()
                        if (cleanName.isEmpty()) {
                            localErrorMessage = "Nama lengkap tidak boleh kosong."
                            return@ProfileInPlaceEditSection
                        }
                        val passwordToSend = if (isChangingPassword && newPasswordInput.isNotBlank()) {
                            if (newPasswordInput.length < 8) {
                                localErrorMessage = "Kata sandi baru minimal 8 karakter."
                                return@ProfileInPlaceEditSection
                            }
                            newPasswordInput
                        } else {
                            null
                        }
                        localErrorMessage = null
                        onSaveProfileEdits(
                            cleanName,
                            departmentInput.trim(),
                            subDepartmentInput.trim(),
                            passwordToSend,
                            stagedAvatarUri
                        ) {
                            stagedAvatarUri = null
                            isChangingPassword = false
                            newPasswordInput = ""
                            isEditing = false
                            localSuccessMessage = "Profil berhasil diperbarui!"
                        }
                    }
                )
            }
        }
    }

    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            title = {
                Text(
                    text = "Keluar dari Akun?",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "Sesi aktif akan ditutup. Seluruh perubahan task offline yang belum tersinkronisasi tetap aman tersimpan di perangkat."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmDialog = false
                        onDismissRequest()
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = P1Crimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("profile_confirm_logout_button")
                ) {
                    Text("Ya, Keluar Akun", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutConfirmDialog = false },
                    modifier = Modifier.testTag("profile_cancel_logout_button")
                ) {
                    Text("Batal")
                }
            },
            modifier = Modifier.testTag("profile_logout_confirm_dialog")
        )
    }
}

@Composable
private fun ProfileViewModeSection(
    uiState: ScheduleUiState,
    roleLabel: String,
    systemIdLabel: String,
    onEditClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestLogout: () -> Unit
) {
    val handleText = remember(uiState.technicianUsername, uiState.technicianName) {
        val raw = uiState.technicianUsername.trim().ifBlank {
            uiState.technicianName.trim().lowercase().replace(" ", ".")
        }
        "@$raw"
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Name, @username, Role Chip & Status Pill
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = uiState.technicianName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("profile_display_name")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = handleText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("profile_username")
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {}
                        .testTag("profile_role_badge")
                ) {
                    Text(
                        text = roleLabel.uppercase(),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                val statusColor = if (uiState.technicianIsActive) ActiveStatusEmerald else InactiveStatusSlate
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {}
                        .testTag("profile_active_status_pill")
                ) {
                    Text(
                        text = if (uiState.technicianIsActive) "● Aktif" else "○ Nonaktif",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }
        }

        // 2. User Information Grid Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_info_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProfileDetailInfoRow(
                    icon = Icons.Rounded.Apartment,
                    label = "Departemen",
                    value = uiState.technicianDepartment?.takeIf { it.isNotBlank() } ?: "Belum Diset",
                    valueTestTag = "profile_department_value"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                ProfileDetailInfoRow(
                    icon = Icons.Rounded.AccountTree,
                    label = "Sub-Departemen / Bagian",
                    value = uiState.technicianSubDepartment?.takeIf { it.isNotBlank() } ?: "Belum Diset",
                    valueTestTag = "profile_sub_department_value"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                ProfileDetailInfoRow(
                    icon = Icons.Rounded.VerifiedUser,
                    label = "Status Akun",
                    value = if (uiState.technicianIsActive) "Aktif" else "Nonaktif",
                    valueTestTag = "profile_status_value"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                ProfileDetailInfoRow(
                    icon = Icons.Rounded.Badge,
                    label = "ID Sistem",
                    value = systemIdLabel,
                    valueTestTag = "profile_system_id_value"
                )
            }
        }

        // 3. Primary & Secondary Actions
        Button(
            onClick = onEditClick,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PingDuluNavy,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("profile_edit_mode_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Edit Profil & Foto",
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("profile_open_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Pengaturan Sistem",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onRequestLogout,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("profile_logout_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Keluar Akun",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProfileInPlaceEditSection(
    uiState: ScheduleUiState,
    roleLabel: String,
    displayNameInput: String,
    onDisplayNameChange: (String) -> Unit,
    departmentInput: String,
    onDepartmentChange: (String) -> Unit,
    subDepartmentInput: String,
    onSubDepartmentChange: (String) -> Unit,
    isChangingPassword: Boolean,
    onToggleChangingPassword: () -> Unit,
    newPasswordInput: String,
    onNewPasswordChange: (String) -> Unit,
    showPasswordText: Boolean,
    onToggleShowPassword: () -> Unit,
    onGenerateRandomPassword: () -> Unit,
    isBusy: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    val lockedUsername = remember(uiState.technicianUsername, uiState.technicianName) {
        val raw = uiState.technicianUsername.trim().ifBlank {
            uiState.technicianName.trim().lowercase().replace(" ", ".")
        }
        "@$raw"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Editable Display Name
        OutlinedTextField(
            value = displayNameInput,
            onValueChange = onDisplayNameChange,
            enabled = !isBusy,
            singleLine = true,
            label = { Text("Nama Lengkap") },
            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_edit_name_input")
        )

        // 2. Identity Protection (Read-Only Username & Role with Lock Icons 🔒)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = lockedUsername,
                onValueChange = {},
                enabled = false,
                readOnly = true,
                singleLine = true,
                label = { Text("Username (Terkunci)") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("profile_locked_username_field")
            )

            OutlinedTextField(
                value = roleLabel,
                onValueChange = {},
                enabled = false,
                readOnly = true,
                singleLine = true,
                label = { Text("Role Akun (Terkunci)") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("profile_locked_role_field")
            )
        }

        // 3. Editable Department & Sub-Department
        OutlinedTextField(
            value = departmentInput,
            onValueChange = onDepartmentChange,
            enabled = !isBusy,
            singleLine = true,
            label = { Text("Departemen (misal: IC / Network)") },
            leadingIcon = { Icon(Icons.Rounded.Apartment, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_edit_department_input")
        )

        OutlinedTextField(
            value = subDepartmentInput,
            onValueChange = onSubDepartmentChange,
            enabled = !isBusy,
            singleLine = true,
            label = { Text("Sub-Departemen (misal: Teknis / NOC)") },
            leadingIcon = { Icon(Icons.Rounded.AccountTree, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_edit_sub_department_input")
        )

        // 4. Change Password Accordion with Random Strong Password Generator (🎲) & Show/Hide (👁️)
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_password_accordion_card")
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(enabled = !isBusy) { onToggleChangingPassword() }
                        .testTag("profile_toggle_password_accordion")
                ) {
                    Checkbox(
                        checked = isChangingPassword,
                        onCheckedChange = { onToggleChangingPassword() },
                        enabled = !isBusy
                    )
                    Text(
                        text = "Ubah Password Akun",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isChangingPassword) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = onNewPasswordChange,
                        enabled = !isBusy,
                        singleLine = true,
                        label = { Text("Password Baru") },
                        placeholder = { Text("Minimal 8 karakter atau ketuk dadu acak") },
                        visualTransformation = if (showPasswordText) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onGenerateRandomPassword,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("profile_generate_password_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Casino,
                                        contentDescription = "Acak password kuat"
                                    )
                                }
                                IconButton(
                                    onClick = onToggleShowPassword,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("profile_toggle_password_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (showPasswordText) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = "Tampilkan atau sembunyikan password"
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_new_password_input")
                    )
                }
            }
        }

        // 5. Action Buttons: Batal & Simpan
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("profile_cancel_edit_button")
            ) {
                Text("Batal", fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onSave,
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PingDuluNavy,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("profile_save_changes_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ProfileDetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueTestTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag(valueTestTag)
        )
    }
}
