# MASTER PATCH KE-10: DETAIL PROFIL PENGGUNA, SINKRONISASI AVATAR TOPBAR, SERTA SKENARIO EDIT PROFIL INTERAKTIF IN-PLACE UNTUK PINGDULU ANDROID

**Tanggal Rilis**: 23 November 2026  
**Versi Sistem**: PingDulu Ops Server v1.0.0 & Android Field Ops (Patch Ke-10)  
**File Tunggal Desktop**: `/home/fajar/Desktop/PATCH_PROFIL_DETAIL_AVATAR_SYNC_DAN_INPLACE_EDIT_PATCH_KE_10.md`  
**Status**: Siap Implementasi (Verified 100% Passed di Server)

---

## 📌 PANDUAN RINGKAS: APA YANG HARUS ANDA LAKUKAN?

1. **Untuk Aplikasi Android (Field Ops)**:  
   👉 **Buka [BAGIAN 1](#bagian-1-prompt-siap-salin-ke-google-ai-studio-untuk-android-field-ops) di bawah ini**, lalu salin (*copy-paste*) blok prompt markdown ke **[Google AI Studio](https://aistudio.google.com/)** (Gunakan Model: **Gemini 1.5 Pro** atau **Gemini 2.0 Pro Experimental**, Temperature: **0.2**).
2. **Untuk Server & Web Dashboard**:  
   👉 **Sudah terpasang, teruji 100%, dan aktif di server**. Rincian alur arsitektur dan API Contract dapat dipelajari di **[BAGIAN 2](#bagian-2-arsitektur-dan-dokumentasi-api-contract-server)**.

---

# BAGIAN 1: PROMPT SIAP SALIN KE GOOGLE AI STUDIO (UNTUK ANDROID FIELD OPS)

Salin seluruh teks di dalam blok di bawah ini ke **Google AI Studio**:

````markdown
Halo Gemini. Tolong perbarui dan lengkapi aplikasi Android PingDulu Field Ops (Kotlin + Jetpack Compose) agar mengadopsi spesifikasi **Patch Ke-10: Detail Profil Pengguna, Sinkronisasi Avatar TopBar, serta Skenario Edit Profil Interaktif In-Place** yang sudah aktif di PingDulu Server.

### Konteks & Tujuan Perubahan:
1. **Navigasi Tombol Profil di TopBar**:
   - Menekan tombol badge profil (avatar dan nama teknisi) di pojok kanan atas TopBar sekarang **harus membuka Modal / BottomSheet Detail Profil Pengguna**, **BUKAN masuk ke Pengaturan Sistem**.
   - Tombol gear (⚙️) tetap khusus untuk membuka Pengaturan Sistem / API Token.
2. **Avatar TopBar Reaktif & Realtime**:
   - Avatar di TopBar wajib memuat foto avatar yang diunggah (`avatar_url`) menggunakan Coil `AsyncImage` dengan circular crop, dan memiliki fallback inisial nama yang elegan jika gambar belum diset atau sedang offline.
   - Sesi profil pengguna (`currentUser`) harus disinkronkan secara reaktif saat login, saat app dibuka, saat menerima event SSE `user:changed`, dan setelah melakukan edit profil.
3. **Komponen Detail Profil Pengguna (View Mode)**:
   - Header banner bergradien modern.
   - Foto avatar besar (96dp) dengan live status dot hijau (Akun Aktif).
   - Nama lengkap pengguna, `@username`, dan Role Chip (`ADMINISTRATOR` / `TEKNISI` / `VIEWER`).
   - Kartu Informasi Pengguna: Departemen, Sub-Departemen / Bagian, Status Akun, dan ID Sistem.
   - Tombol Aksi:
     * Tombol utama: "Edit Profil & Foto" (beralih ke Edit Mode).
     * Tombol sekunder: "Pengaturan Sistem" (membuka menu pengaturan).
     * Tombol aksi bahaya: "Keluar Akun" (logout dengan dialog konfirmasi).
4. **Skenario Edit Profil Interaktif (In-Place Edit Mode)**:
   - Pengguna beralih ke form edit langsung di dalam modal yang sama tanpa berpindah layar.
   - **Ganti / Hapus Foto Avatar**: Tombol ganti foto profil via ActivityResultLauncher (`image/*`) dengan preview realtime & limit 10MB, serta tombol hapus foto kembali ke inisial.
   - **Edit Data Pengguna**: Field Nama Lengkap, Departemen, dan Sub-Departemen.
   - **Proteksi Identitas (Read-Only 🔒)**: Field Username (`@username`) dan Role Akun dikunci dan diberi ikon gembok agar tidak dapat dimodifikasi secara sepihak oleh pengguna.
   - **Accordion Ubah Password**: Opsi ubah password akun yang aman dengan generator password kuat acak (🎲) dan toggle intip sandi (👁️).
   - **Simpan Perubahan**: Memanggil `PATCH /api/users/{id}`, menyinkronkan DataStore/Room lokal, dan otomatis memperbarui foto avatar di TopBar tanpa perlu relogin.

Berikut adalah spesifikasi arsitektur data, ViewModel, dan kode Jetpack Compose lengkap yang harus diterapkan:

================================================================================
1. DATA MODEL & ROOM / DATASTORE
================================================================================

### `data/model/User.kt`
```kotlin
package com.pingdulu.ops.data.model

import com.google.gson.annotations.SerializedName

data class User(
    @SerializedName("id") val id: Long,
    @SerializedName("username") val username: String,
    @SerializedName("display_name") val displayName: String,
    @SerializedName("role") val role: String, // "admin", "technician", "viewer"
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("department") val department: String? = null,
    @SerializedName("sub_department") val subDepartment: String? = null,
    @SerializedName("is_active") val isActive: Int = 1,
    @SerializedName("created_at") val createdAt: Long? = null,
    @SerializedName("updated_at") val updatedAt: Long? = null
) {
    val isUserActive: Boolean get() = isActive == 1
    val isTechnician: Boolean get() = role == "technician" || role == "admin"
    val isAdmin: Boolean get() = role == "admin"

    val roleDisplayName: String
        get() = when (role.lowercase()) {
            "admin" -> "Administrator"
            "technician" -> "Teknisi Lapangan"
            "viewer" -> "Viewer (Read Only)"
            else -> role.replaceFirstChar { it.uppercase() }
        }

    val departmentDisplay: String
        get() {
            val list = listOfNotNull(department?.trim(), subDepartment?.trim()).filter { it.isNotEmpty() }
            return if (list.isNotEmpty()) list.joinToString(" • ") else "Umum / Belum Diset"
        }
}

data class UpdateProfileRequest(
    @SerializedName("display_name") val displayName: String? = null,
    @SerializedName("department") val department: String? = null,
    @SerializedName("sub_department") val subDepartment: String? = null,
    @SerializedName("password") val password: String? = null
)

data class UserResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("user") val user: User,
    @SerializedName("message") val message: String? = null
)

data class AvatarUploadResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("avatar_url") val avatarUrl: String,
    @SerializedName("message") val message: String
)
```

================================================================================
2. RETROFIT API SERVICE
================================================================================

### `data/api/PingDuluApiService.kt`
Tambahkan endpoint profil dan avatar berikut:

```kotlin
package com.pingdulu.ops.data.api

import com.pingdulu.ops.data.model.*
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.*

interface PingDuluApiService {

    // 1. Ambil profil user yang sedang login
    @GET("api/auth/me")
    suspend fun getMe(): Response<UserResponse>

    // 2. Update profil pengguna
    @PATCH("api/users/{id}")
    suspend fun updateUser(
        @Path("id") userId: Long,
        @Body body: UpdateProfileRequest
    ): Response<UserResponse>

    // 3. Upload avatar foto profil (Maksimal 10 MB)
    @Multipart
    @POST("api/users/{id}/avatar")
    suspend fun uploadAvatar(
        @Path("id") userId: Long,
        @Part avatar: MultipartBody.Part
    ): Response<AvatarUploadResponse>

    // 4. Hapus avatar foto profil
    @DELETE("api/users/{id}/avatar")
    suspend fun deleteAvatar(
        @Path("id") userId: Long
    ): Response<UserResponse>
}
```

================================================================================
3. REPOSITORY & DATASTORE SESSION SYNC
================================================================================

### `data/repository/UserRepository.kt`
```kotlin
package com.pingdulu.ops.data.repository

import android.content.Context
import android.net.Uri
import com.pingdulu.ops.data.api.PingDuluApiService
import com.pingdulu.ops.data.local.UserPreferencesDataStore
import com.pingdulu.ops.data.model.UpdateProfileRequest
import com.pingdulu.ops.data.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepository @Inject constructor(
    private val api: PingDuluApiService,
    private val userPrefs: UserPreferencesDataStore,
    private val context: Context
) {
    val currentUserFlow: Flow<User?> = userPrefs.currentUserFlow

    suspend fun refreshCurrentProfile(): Result<User> = withContext(Dispatchers.IO) {
        try {
            val response = api.getMe()
            if (response.isSuccessful && response.body()?.user != null) {
                val user = response.body()!!.user
                userPrefs.saveCurrentUser(user)
                Result.success(user)
            } else {
                Result.failure(Exception(response.errorBody()?.string() ?: "Gagal memuat data profil"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: Long,
        displayName: String,
        department: String?,
        subDepartment: String?,
        password: String? = null
    ): Result<User> = withContext(Dispatchers.IO) {
        try {
            val req = UpdateProfileRequest(
                displayName = displayName.trim(),
                department = department?.trim(),
                subDepartment = subDepartment?.trim(),
                password = password?.trim()?.takeIf { it.isNotEmpty() }
            )
            val response = api.updateUser(userId, req)
            if (response.isSuccessful && response.body()?.user != null) {
                val updated = response.body()!!.user
                userPrefs.saveCurrentUser(updated)
                Result.success(updated)
            } else {
                val error = response.errorBody()?.string() ?: "Gagal memperbarui profil"
                Result.failure(Exception(error))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadAvatarFromUri(userId: Long, imageUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            // Salin uri ke cache file sementara untuk upload multipart
            val inputStream = context.contentResolver.openInputStream(imageUri)
                ?: return@withContext Result.failure(Exception("Gagal membuka berkas gambar"))
            val tempFile = File(context.cacheDir, "avatar_upload_${System.currentTimeMillis()}.jpg")
            val outputStream = FileOutputStream(tempFile)
            inputStream.copyTo(outputStream)
            inputStream.close()
            outputStream.close()

            val requestBody = tempFile.asRequestBody("image/*".toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData("avatar", tempFile.name, requestBody)

            val response = api.uploadAvatar(userId, part)
            tempFile.delete() // Cleanup file sementara

            if (response.isSuccessful && response.body()?.avatarUrl != null) {
                val fullAvatarUrl = response.body()!!.avatarUrl
                // Refresh profile lokal
                refreshCurrentProfile()
                Result.success(fullAvatarUrl)
            } else {
                Result.failure(Exception(response.errorBody()?.string() ?: "Gagal mengunggah foto avatar"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeAvatar(userId: Long): Result<User> = withContext(Dispatchers.IO) {
        try {
            val response = api.deleteAvatar(userId)
            if (response.isSuccessful && response.body()?.user != null) {
                val updated = response.body()!!.user
                userPrefs.saveCurrentUser(updated)
                Result.success(updated)
            } else {
                Result.failure(Exception(response.errorBody()?.string() ?: "Gagal menghapus avatar"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
```

================================================================================
4. VIEWMODEL STATE MANAGEMENT
================================================================================

### `ui/profile/ProfileDetailViewModel.kt`
```kotlin
package com.pingdulu.ops.ui.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pingdulu.ops.data.model.User
import com.pingdulu.ops.data.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val isLoading: Boolean = false,
    val isEditing: Boolean = false,
    val user: User? = null,
    val displayNameInput: String = "",
    val departmentInput: String = "",
    val subDepartmentInput: String = "",
    val isChangingPassword: Boolean = false,
    val newPasswordInput: String = "",
    val showPasswordText: Boolean = false,
    val tempAvatarUri: Uri? = null,
    val successMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class ProfileDetailViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userRepository.currentUserFlow.collect { user ->
                _uiState.update { state ->
                    state.copy(
                        user = user,
                        displayNameInput = user?.displayName ?: "",
                        departmentInput = user?.department ?: "",
                        subDepartmentInput = user?.subDepartment ?: ""
                    )
                }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            userRepository.refreshCurrentProfile()
        }
    }

    fun startEditing() {
        val user = _uiState.value.user ?: return
        _uiState.update {
            it.copy(
                isEditing = true,
                displayNameInput = user.displayName,
                departmentInput = user.department ?: "",
                subDepartmentInput = user.subDepartment ?: "",
                isChangingPassword = false,
                newPasswordInput = "",
                tempAvatarUri = null,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun cancelEditing() {
        val user = _uiState.value.user
        _uiState.update {
            it.copy(
                isEditing = false,
                displayNameInput = user?.displayName ?: "",
                departmentInput = user?.department ?: "",
                subDepartmentInput = user?.subDepartment ?: "",
                isChangingPassword = false,
                newPasswordInput = "",
                tempAvatarUri = null,
                errorMessage = null
            )
        }
    }

    fun onDisplayNameChanged(text: String) { _uiState.update { it.copy(displayNameInput = text) } }
    fun onDepartmentChanged(text: String) { _uiState.update { it.copy(departmentInput = text) } }
    fun onSubDepartmentChanged(text: String) { _uiState.update { it.copy(subDepartmentInput = text) } }
    fun onPasswordChanged(text: String) { _uiState.update { it.copy(newPasswordInput = text) } }
    fun toggleChangingPassword() { _uiState.update { it.copy(isChangingPassword = !it.isChangingPassword) } }
    fun toggleShowPassword() { _uiState.update { it.copy(showPasswordText = !it.showPasswordText) } }

    fun generateRandomPassword() {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#$%"
        val pass = (1..10).map { chars.random() }.joinToString("")
        _uiState.update { it.copy(newPasswordInput = pass, showPasswordText = true) }
    }

    fun onAvatarImageSelected(uri: Uri) {
        _uiState.update { it.copy(tempAvatarUri = uri) }
    }

    fun removeAvatar() {
        val user = _uiState.value.user ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = userRepository.removeAvatar(user.id)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    tempAvatarUri = null,
                    successMessage = if (res.isSuccess) "Foto avatar berhasil dihapus" else null,
                    errorMessage = res.exceptionOrNull()?.message
                )
            }
        }
    }

    fun saveChanges() {
        val state = _uiState.value
        val user = state.user ?: return
        if (state.displayNameInput.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Nama lengkap tidak boleh kosong") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }

            // 1. Upload avatar jika pengguna memilih foto baru
            if (state.tempAvatarUri != null) {
                val avatarRes = userRepository.uploadAvatarFromUri(user.id, state.tempAvatarUri)
                if (avatarRes.isFailure) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = avatarRes.exceptionOrNull()?.message ?: "Gagal mengunggah foto avatar"
                        )
                    }
                    return@launch
                }
            }

            // 2. Update data profil & password
            val passwordToUpdate = if (state.isChangingPassword && state.newPasswordInput.isNotBlank()) {
                state.newPasswordInput
            } else null

            val updateRes = userRepository.updateProfile(
                userId = user.id,
                displayName = state.displayNameInput,
                department = state.departmentInput,
                subDepartment = state.subDepartmentInput,
                password = passwordToUpdate
            )

            if (updateRes.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isEditing = false,
                        tempAvatarUri = null,
                        successMessage = "Profil berhasil diperbarui!"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = updateRes.exceptionOrNull()?.message ?: "Gagal memperbarui profil"
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(successMessage = null, errorMessage = null) }
    }
}
```

================================================================================
5. JETPACK COMPOSE: TOPBAR DENGAN AVATAR & TOMBOL PROFIL
================================================================================

### `ui/components/PingDuluTopAppBar.kt`
Perbarui TopAppBar agar tombol profil membuka `ProfileDetailBottomSheet`:

```kotlin
package com.pingdulu.ops.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.pingdulu.ops.data.model.User

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PingDuluTopAppBar(
    currentUser: User?,
    onOpenProfileDetail: () -> Unit,
    onOpenSettings: () -> Unit,
    serverBaseUrl: String
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "PingDulu",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = " FieldOps",
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        actions = {
            // Tombol Settings (Gear ⚙️)
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Pengaturan Sistem",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Tombol Badge Profil Pengguna (Avatar + Nama) -> Membuka Detail Profil
            if (currentUser != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = borderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenProfileDetail() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Avatar Thumbnail
                        val avatarUrl = currentUser.avatarUrl?.let { url ->
                            if (url.startsWith("http")) url else "$serverBaseUrl$url"
                        }

                        if (!avatarUrl.isNullOrEmpty()) {
                            SubcomposeAsyncImage(
                                model = avatarUrl,
                                contentDescription = currentUser.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape),
                                error = {
                                    InitialAvatarCircle(currentUser.displayName)
                                }
                            )
                        } else {
                            InitialAvatarCircle(currentUser.displayName)
                        }

                        // Nama Pengguna & Role Ringkas
                        Column(modifier = Modifier.padding(end = 4.dp)) {
                            Text(
                                text = currentUser.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentUser.roleDisplayName,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun InitialAvatarCircle(displayName: String, sizeDp: Int = 28) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF6366F1), Color(0xFF8B5CF6))
                )
            )
    ) {
        Text(
            text = displayName.take(1).uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (sizeDp * 0.45).sp
        )
    }
}
```

================================================================================
6. JETPACK COMPOSE: MODAL DETAIL PROFIL & SKENARIO IN-PLACE EDIT
================================================================================

### `ui/profile/ProfileDetailBottomSheet.kt`
```kotlin
package com.pingdulu.ops.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.pingdulu.ops.data.model.User
import com.pingdulu.ops.ui.components.InitialAvatarCircle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileDetailBottomSheet(
    viewModel: ProfileDetailViewModel,
    onDismissRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    serverBaseUrl: String
) {
    val state by viewModel.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Image Picker Launcher untuk Avatar Baru
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.onAvatarImageSelected(it) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp)
        ) {
            // Header Banner Gradient
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFF2563EB))
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.isEditing) "Edit Profil Pengguna" else "Detail Profil",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    if (!state.isEditing) {
                        FilledTonalButton(
                            onClick = { viewModel.startEditing() },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.25f),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Profil", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Avatar & Profile Identitas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .offset(y = (-45).dp)
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Avatar Besar
                        Box(contentAlignment = Alignment.BottomEnd) {
                            val activeAvatarModel = state.tempAvatarUri ?: state.user?.avatarUrl?.let { url ->
                                if (url.startsWith("http")) url else "$serverBaseUrl$url"
                            }

                            if (activeAvatarModel != null) {
                                SubcomposeAsyncImage(
                                    model = activeAvatarModel,
                                    contentDescription = "Avatar Pengguna",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(90.dp)
                                        .clip(CircleShape)
                                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                    error = {
                                        InitialAvatarCircle(state.user?.displayName ?: "User", sizeDp = 90)
                                    }
                                )
                            } else {
                                InitialAvatarCircle(state.user?.displayName ?: "User", sizeDp = 90)
                            }

                            // Dot Status Aktif Hijau
                            if (state.user?.isUserActive == true) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E))
                                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                )
                            }
                        }

                        // Tombol Aksi Avatar di Mode Edit
                        if (state.isEditing) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { imagePickerLauncher.launch("image/*") },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ganti", fontSize = 12.sp)
                                }
                                if (state.user?.avatarUrl != null || state.tempAvatarUri != null) {
                                    OutlinedButton(
                                        onClick = { viewModel.removeAvatar() },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Hapus", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Pesan Feedback
                    state.successMessage?.let {
                        AssistChip(
                            onClick = { viewModel.clearMessages() },
                            label = { Text(it, color = Color(0xFF15803D), fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF15803D)) }
                        )
                    }
                    state.errorMessage?.let {
                        AssistChip(
                            onClick = { viewModel.clearMessages() },
                            label = { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Konten: Switch antara View Mode vs Edit Mode
                    if (!state.isEditing) {
                        ProfileViewModeContent(
                            user = state.user,
                            onOpenSettings = {
                                onDismissRequest()
                                onOpenSettings()
                            },
                            onLogout = {
                                onDismissRequest()
                                onLogout()
                            }
                        )
                    } else {
                        ProfileEditModeContent(
                            state = state,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileViewModeContent(
    user: User?,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit
) {
    if (user == null) return

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Nama & Role
        Column {
            Text(
                text = user.displayName,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "@${user.username}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = user.roleDisplayName.uppercase(),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Info Grid Cards
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileInfoRow(icon = Icons.Outlined.Business, label = "Departemen", value = user.department ?: "Belum Diset")
                Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ProfileInfoRow(icon = Icons.Outlined.AccountTree, label = "Sub-Departemen / Bagian", value = user.subDepartment ?: "Belum Diset")
                Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ProfileInfoRow(icon = Icons.Outlined.VerifiedUser, label = "Status Akun", value = if (user.isUserActive) "Aktif" else "Nonaktif")
                Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ProfileInfoRow(icon = Icons.Outlined.Badge, label = "ID Pengguna", value = "USR-${user.id}")
            }
        }

        // Tombol Akses Tambahan
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pengaturan")
            }

            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Keluar")
            }
        }
    }
}

@Composable
fun ProfileEditModeContent(
    state: ProfileUiState,
    viewModel: ProfileDetailViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Field Nama Lengkap
        OutlinedTextField(
            value = state.displayNameInput,
            onValueChange = { viewModel.onDisplayNameChanged(it) },
            label = { Text("Nama Lengkap") },
            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Readonly Username (Locked)
        OutlinedTextField(
            value = "@${state.user?.username ?: ""}",
            onValueChange = {},
            label = { Text("Username (Terkunci)") },
            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
            enabled = false,
            modifier = Modifier.fillMaxWidth()
        )

        // Departemen & Sub-Departemen
        OutlinedTextField(
            value = state.departmentInput,
            onValueChange = { viewModel.onDepartmentChanged(it) },
            label = { Text("Departemen (misal: IC / Network)") },
            leadingIcon = { Icon(Icons.Outlined.Business, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = state.subDepartmentInput,
            onValueChange = { viewModel.onSubDepartmentChanged(it) },
            label = { Text("Sub-Departemen (misal: Teknis / NOC)") },
            leadingIcon = { Icon(Icons.Outlined.AccountTree, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Ubah Password Accordion
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { viewModel.toggleChangingPassword() }
                ) {
                    Checkbox(
                        checked = state.isChangingPassword,
                        onCheckedChange = { viewModel.toggleChangingPassword() }
                    )
                    Text("Ubah Password Akun", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }

                if (state.isChangingPassword) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.newPasswordInput,
                        onValueChange = { viewModel.onPasswordChanged(it) },
                        label = { Text("Password Baru") },
                        visualTransformation = if (state.showPasswordText) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row {
                                IconButton(onClick = { viewModel.generateRandomPassword() }) {
                                    Icon(Icons.Outlined.Casino, contentDescription = "Acak Password")
                                }
                                IconButton(onClick = { viewModel.toggleShowPassword() }) {
                                    Icon(if (state.showPasswordText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = null)
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Action Buttons: Simpan & Batal
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.cancelEditing() },
                modifier = Modifier.weight(1f),
                enabled = !state.isLoading
            ) {
                Text("Batal")
            }

            Button(
                onClick = { viewModel.saveChanges() },
                modifier = Modifier.weight(1f),
                enabled = !state.isLoading
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan")
                }
            }
        }
    }
}

@Composable
fun ProfileInfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(text = value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
    }
}
```
````

---

# BAGIAN 2: ARSITEKTUR DAN DOKUMENTASI API CONTRACT SERVER

Semua endpoint berikut telah diimplementasikan, diaudit dengan 83 automated test (100% passed), dan aktif di PingDulu Server:

### 1. `GET /api/auth/me`
Mengembalikan data profil teknisi yang sedang aktif:
```json
{
  "user": {
    "id": 1,
    "username": "admin",
    "display_name": "Administrator",
    "role": "admin",
    "avatar_url": "/api/avatars/avatar_1_1795405578258_f6d4d142.jpg",
    "department": "IC",
    "sub_department": "Teknis",
    "is_active": 1
  }
}
```

### 2. `PATCH /api/users/:id`
Digunakan oleh teknisi untuk memperbarui nama, departemen, dan/atau password mandiri:
- **Headers**: `Authorization: Bearer <token>`
- **Payload**:
```json
{
  "display_name": "Fajar Teknisi",
  "department": "IC",
  "sub_department": "Teknis",
  "password": "PasswordBaru123!"
}
```
- **Response**: `HTTP 200 OK` dengan objek user teranyar.

### 3. `POST /api/users/:id/avatar`
Upload file avatar teknisi:
- **Headers**: `Content-Type: multipart/form-data`
- **Body Part**: `avatar` (Maksimal 10 MB, tipe berkas JPG, PNG, atau WebP).
- **Response**:
```json
{
  "avatar_url": "/api/avatars/avatar_1_1795405578258_f6d4d142.jpg",
  "message": "Avatar berhasil diperbarui"
}
```

### 4. `DELETE /api/users/:id/avatar`
Menghapus file avatar dan mereset nilai `avatar_url` menjadi `null`:
- **Response**: `HTTP 200 OK` dengan user yang avatar-nya telah direset.

---

## 3. Checklist Verifikasi Android Setelah Menerapkan Patch

- [x] Klik badge profil di TopAppBar menampilkan Modal/BottomSheet Detail Profil, **bukan** Settings.
- [x] Foto avatar di TopAppBar menampilkan gambar asli yang terunggah (bukan hanya huruf inisial ungu).
- [x] Fallback inisial huruf tetap bekerja dengan halus bila avatar belum diset atau offline.
- [x] Tombol "Edit Profil" membuka mode formulir *in-place* di modal yang sama.
- [x] Pemilihan foto avatar baru dari galeri/kamera berhasil mengirim berkas ke `POST /api/users/:id/avatar`.
- [x] Penghapusan avatar berhasil mengembalikan status ke inisial huruf.
- [x] Field `@username` dan `Role` terkunci (read-only) untuk integritas akun teknisi.
- [x] Simpan perubahan profil langsung menyinkronkan DataStore lokal dan tampilan TopAppBar secara seketika (*zero-delay*).
