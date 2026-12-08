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

    val isTerminal: Boolean
        get() = this == DONE || this == CANCELED

    companion object {
        fun fromString(raw: String?): Stage {
            return when (raw?.trim()?.uppercase()) {
                "IN_PROGRESS", "INPROGRESS", "PROGRESS", "PROSES",
                "WAITING_USER", "WAITING", "PENDING_USER", "ON_HOLD" -> IN_PROGRESS
                "DONE", "COMPLETED", "SELESAI" -> DONE
                "CANCELED", "CANCELLED", "BATAL", "DIBATALKAN" -> CANCELED
                else -> BACKLOG
            }
        }
    }
}
