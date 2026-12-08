package com.example.domain.model

import androidx.compose.runtime.Immutable

const val DEACTIVATED_ACCOUNT_MESSAGE =
    "Akun Anda telah dinonaktifkan oleh administrator. Silakan hubungi tim IT/Admin."

class AccountDeactivatedException(
    override val message: String = DEACTIVATED_ACCOUNT_MESSAGE
) : IllegalStateException(message)

@Immutable
data class UserProfile(
    val id: Long,
    val username: String,
    val displayName: String,
    val role: String = "technician",
    val avatarUrl: String? = null,
    val department: String? = null,
    val subDepartment: String? = null,
    val isActive: Int = 1,
    val createdAtMillis: Long? = null,
    val updatedAtMillis: Long? = null
) {
    val isUserActive: Boolean
        get() = isActive == 1

    val isAdmin: Boolean
        get() = role.trim().equals("admin", ignoreCase = true)

    val isTechnician: Boolean
        get() = isAdmin || role.trim().equals("technician", ignoreCase = true)

    val isViewer: Boolean
        get() = role.trim().equals("viewer", ignoreCase = true)

    val resolvedName: String
        get() = displayName.trim().ifBlank { username.trim().ifBlank { "Teknisi" } }

    val roleDisplayName: String
        get() = formatRoleDisplayName(role)

    val systemIdLabel: String
        get() = if (id > 0L) "USR-$id" else "USR-LOCAL"

    val departmentDisplay: String?
        get() = formatDepartmentDisplay(department, subDepartment)
}

fun formatRoleDisplayName(role: String?): String {
    return when (role?.trim()?.lowercase()) {
        "admin" -> "Administrator"
        "technician" -> "Teknisi Lapangan"
        "viewer" -> "Viewer (Read Only)"
        null, "" -> "Teknisi Lapangan"
        else -> role.trim().replaceFirstChar { it.uppercase() }
    }
}

fun formatDepartmentDisplay(department: String?, subDepartment: String?): String? {
    val parts = listOfNotNull(
        department?.trim()?.takeIf { it.isNotEmpty() },
        subDepartment?.trim()?.takeIf { it.isNotEmpty() }
    )
    return if (parts.isNotEmpty()) parts.joinToString(" • ") else null
}

/**
 * Generates a readable strong random password with guaranteed uppercase, lowercase, digit, and symbol,
 * avoiding visually ambiguous characters (0, O, 1, l, I).
 */
fun generateStrongPassword(length: Int = 10): String {
    val safeLength = length.coerceIn(8, 24)
    val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    val lower = "abcdefghijkmnpqrstuvwxyz"
    val digits = "23456789"
    val symbols = "!@#$%&*"
    val allChars = upper + lower + digits + symbols
    val random = java.security.SecureRandom()
    val chars = mutableListOf(
        upper[random.nextInt(upper.length)],
        lower[random.nextInt(lower.length)],
        digits[random.nextInt(digits.length)],
        symbols[random.nextInt(symbols.length)]
    )
    repeat(safeLength - chars.size) {
        chars.add(allChars[random.nextInt(allChars.length)])
    }
    chars.shuffle(random)
    return chars.joinToString("")
}

/**
 * Resolves a relative server avatar path (e.g. "/api/avatars/avatar_10_1795372899.png")
 * into a full absolute URL using [serverBaseUrl]. Returns null when [avatarUrl] is null/blank.
 */
fun resolveAvatarUrl(serverBaseUrl: String, avatarUrl: String?): String? {
    val clean = avatarUrl?.trim()
    if (clean.isNullOrEmpty()) return null
    if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
        return clean
    }
    val cleanBase = serverBaseUrl.trim().trimEnd('/')
    val cleanPath = clean.trimStart('/')
    if (cleanBase.isEmpty()) return "/$cleanPath"
    return "$cleanBase/$cleanPath"
}

/**
 * Detects whether an HTTP 403 / error JSON payload indicates a soft-deactivated account (`is_active = 0`).
 */
fun isDeactivatedAccountErrorPayload(rawBody: String?): Boolean {
    if (rawBody.isNullOrBlank()) return false
    val lower = rawBody.lowercase()
    return lower.contains("dinonaktifkan") ||
        lower.contains("nonaktif") ||
        lower.contains("deactivated") ||
        lower.contains("account_disabled") ||
        lower.contains("account disabled") ||
        lower.contains("user is inactive") ||
        lower.contains("is_active")
}
