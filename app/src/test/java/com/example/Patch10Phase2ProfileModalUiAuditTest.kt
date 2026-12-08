package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.presentation.profile.ProfileDetailSheetContent
import com.example.presentation.schedule.ScheduleScreen
import com.example.presentation.schedule.ScheduleUiState
import com.example.ui.theme.PingDuluFieldOpsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Patch Ke-10 Phase 2 Compose UI Audit Suite:
 * Verifies:
 * 1. TopBar Profile Badge (Avatar + Name + Role) opens Profile Detail Modal, NOT Settings;
 *    Gear icon opens Settings independently.
 * 2. View Mode displays 96dp avatar, @username, Role Chip, Department, Sub-Department,
 *    Active status, System ID (`USR-{id}`), Settings navigation, and Logout confirmation dialog.
 * 3. In-Place Edit Mode switches inside the same modal, locks `@username` and Role (disabled/readOnly),
 *    allows editing Name + Department + Sub-Department, supports the Change Password accordion with
 *    Random Strong Password Generator (🎲), and submits changes cleanly.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class Patch10Phase2ProfileModalUiAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun topBar_profileBadgeOpensProfileDetailModalWhileGearOpensSettingsIndependently() {
        var profileClicks = 0
        var settingsClicks = 0

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                ScheduleScreen(
                    uiState = ScheduleUiState(
                        currentUserId = 10L,
                        technicianUsername = "purnomo",
                        technicianName = "Teknisi Purnomo",
                        technicianRole = "technician",
                        technicianAvatarUrl = "/api/avatars/avatar_10.png",
                        technicianIsActive = true
                    ),
                    onDaySelected = {},
                    onStatusFilterSelected = {},
                    onLayoutModeSelected = {},
                    onTaskClicked = {},
                    onCompleteHeroTask = {},
                    onTriggerSync = {},
                    onToggleTheme = {},
                    onMarkNotificationRead = {},
                    onMarkAllNotificationsRead = {},
                    onOpenDrawer = {},
                    onResetDrawerFilters = {},
                    onOpenProfile = { profileClicks++ },
                    onOpenSettings = { settingsClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        // Clicking profile badge opens Profile Detail Modal (NOT Settings)
        composeRule.onNodeWithTag("top_profile_avatar_button")
            .assertIsDisplayed()
            .assertTextContains("Teknisi Purnomo")
            .performClick()
        assertEquals(1, profileClicks)
        assertEquals(0, settingsClicks)

        // Redundant top-bar settings gear icon was removed per user request (Pengaturan lives in BottomNav + Profile sheet)
        composeRule.onNodeWithTag("top_settings_gear_button").assertDoesNotExist()
    }

    @Test
    fun profileDetailModal_viewModeRendersIdentityCardSystemIdAndConfirmLogoutFlow() {
        var openedSettings = false
        var loggedOut = false

        val state = ScheduleUiState(
            currentUserId = 10L,
            technicianUsername = "purnomo",
            technicianName = "Teknisi Purnomo",
            technicianRole = "technician",
            technicianAvatarUrl = "/api/avatars/avatar_10.png",
            technicianDepartment = "IC",
            technicianSubDepartment = "Teknis",
            technicianIsActive = true
        )

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                ProfileDetailSheetContent(
                    uiState = state,
                    onDismissRequest = {},
                    onDeleteAvatar = {},
                    onSaveProfileEdits = { _, _, _, _, _, _ -> },
                    onOpenSettings = { openedSettings = true },
                    onLogout = { loggedOut = true },
                    onClearProfileError = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Verify View Mode identity & card details
        composeRule.onNodeWithTag("profile_large_avatar").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_display_name").assertTextContains("Teknisi Purnomo")
        composeRule.onNodeWithTag("profile_username").assertTextContains("@purnomo")
        composeRule.onNodeWithTag("profile_role_badge").assertTextContains("TEKNISI LAPANGAN")
        composeRule.onNodeWithTag("profile_active_status_pill").assertTextContains("● Aktif")
        composeRule.onNodeWithTag("profile_department_value").performScrollTo().assertTextContains("IC")
        composeRule.onNodeWithTag("profile_sub_department_value").performScrollTo().assertTextContains("Teknis")
        composeRule.onNodeWithTag("profile_system_id_value").performScrollTo().assertTextContains("USR-10")

        // Secondary button: Pengaturan Sistem
        composeRule.onNodeWithTag("profile_open_settings_button").performScrollTo().performClick()
        assertTrue(openedSettings)

        // Danger button: Keluar Akun -> opens confirmation dialog first
        composeRule.onNodeWithTag("profile_logout_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse("Must require confirmation before logging out", loggedOut)
        composeRule.onNodeWithTag("profile_logout_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_confirm_logout_button").performClick()
        composeRule.waitForIdle()
        assertTrue("Expected logout callback after confirmation", loggedOut)
    }

    @Test
    fun profileDetailModal_switchesToInPlaceEditModeLocksIdentityGeneratesPasswordAndSaves() {
        var savedName: String? = null
        var savedDept: String? = null
        var savedSubDept: String? = null
        var savedPassword: String? = null

        val state = ScheduleUiState(
            currentUserId = 1L,
            technicianUsername = "admin",
            technicianName = "Administrator",
            technicianRole = "admin",
            technicianAvatarUrl = "/api/avatars/avatar_1.jpg",
            technicianDepartment = "NOC",
            technicianSubDepartment = "Core",
            technicianIsActive = true
        )

        composeRule.setContent {
            PingDuluFieldOpsTheme {
                ProfileDetailSheetContent(
                    uiState = state,
                    onDismissRequest = {},
                    onDeleteAvatar = {},
                    onSaveProfileEdits = { name, dept, subDept, pwd, _, onSuccess ->
                        savedName = name
                        savedDept = dept
                        savedSubDept = subDept
                        savedPassword = pwd
                        onSuccess()
                    },
                    onOpenSettings = {},
                    onLogout = {},
                    onClearProfileError = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Click "Edit Profil & Foto" to switch in-place to Edit Mode
        composeRule.onNodeWithTag("profile_edit_mode_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_sheet_header_title").assertTextContains("Edit Profil Pengguna")
        composeRule.onNodeWithTag("profile_upload_avatar_button").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_delete_avatar_button").assertIsDisplayed()

        // 2. Identity protection: @username and Role fields MUST be locked (disabled)
        composeRule.onNodeWithTag("profile_locked_username_field")
            .performScrollTo()
            .assertIsNotEnabled()
            .assertTextContains("@admin")
        composeRule.onNodeWithTag("profile_locked_role_field")
            .performScrollTo()
            .assertIsNotEnabled()
            .assertTextContains("Administrator")

        // 3. Edit Full Name, Department, and Sub-Department
        composeRule.onNodeWithTag("profile_edit_name_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("profile_edit_name_input").performTextInput("Fajar Teknisi")

        composeRule.onNodeWithTag("profile_edit_department_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("profile_edit_department_input").performTextInput("IC")

        composeRule.onNodeWithTag("profile_edit_sub_department_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("profile_edit_sub_department_input").performTextInput("Teknis")

        // 4. Open Change Password Accordion & trigger Random Password Generator (🎲)
        composeRule.onNodeWithTag("profile_toggle_password_accordion").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_new_password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("profile_generate_password_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 5. Click Simpan -> submits edits and returns in-place to View Mode
        composeRule.onNodeWithTag("profile_save_changes_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("Fajar Teknisi", savedName)
        assertEquals("IC", savedDept)
        assertEquals("Teknis", savedSubDept)
        assertNotNull("Expected random generated password to be submitted", savedPassword)
        assertEquals(10, savedPassword?.length)

        // Verify returned to View Mode with success banner
        composeRule.onNodeWithTag("profile_sheet_header_title").assertTextContains("Detail Profil Pengguna")
        composeRule.onNodeWithTag("profile_success_banner").assertIsDisplayed()
    }
}
