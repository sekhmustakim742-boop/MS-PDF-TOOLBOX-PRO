package com.example.core.backup

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val autoBackupEnabled: Boolean = false,
    val defaultQuality: Int = 75,
    val defaultPageSize: String = "A4",
    val preferredLanguage: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBackupRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fileName: String = "",
    val originalSizeBytes: Long = 0L,
    val pageCount: Int = 0,
    val sha256Hash: String = "",
    val status: String = "SYNCED",
    val toolAction: String = "BACKUP",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class CloudBackupStatus {
    PENDING,
    SYNCED,
    FAILED,
    RESTORED;

    companion object {
        fun fromRaw(raw: String?): CloudBackupStatus =
            entries.firstOrNull { it.name == raw } ?: SYNCED
    }
}
