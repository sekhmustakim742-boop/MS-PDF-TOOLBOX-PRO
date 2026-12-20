package com.example.core.backup

import android.content.Context
import com.example.R
import com.example.core.database.DocumentEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudBackupRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use cloud backup.")
    }

    fun observeBackupRecords(expectedUid: String): Flow<List<CloudBackupRecord>> = flow {
        if (expectedUid.isBlank() || auth.currentUser?.uid != expectedUid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$expectedUid/backups"
        emitAll(
            db.collection("users").document(expectedUid).collection("backups")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudBackupRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    suspend fun syncUserProfile(
        displayName: String,
        autoBackupEnabled: Boolean,
        defaultQuality: Int,
        defaultPageSize: String,
        preferredLanguage: String
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val safeName = displayName.trim().ifBlank { "MS PDF User" }.take(80)
            val safePage = if (defaultPageSize in setOf("A4", "A3", "A5", "LETTER", "LEGAL")) defaultPageSize else "A4"
            val safeLang = if (preferredLanguage in setOf("en", "bn", "hi")) preferredLanguage else "en"
            val safeQuality = defaultQuality.coerceIn(10, 100)

            val snap = ref.get().await()
            if (snap.exists()) {
                val updateMap = mapOf(
                    "displayName" to safeName,
                    "autoBackupEnabled" to autoBackupEnabled,
                    "defaultQuality" to safeQuality,
                    "defaultPageSize" to safePage,
                    "preferredLanguage" to safeLang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "autoBackupEnabled" to autoBackupEnabled,
                    "defaultQuality" to safeQuality,
                    "defaultPageSize" to safePage,
                    "preferredLanguage" to safeLang,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun backupDocumentMetadata(doc: DocumentEntity, notes: String? = null): Result<Unit> {
        var path = "users/unauthenticated/backups"
        return try {
            val uid = requireUserId()
            val safeId = "doc_${doc.id}_${doc.sha256Hash.take(12).ifBlank { "00000000" }}"
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .take(100)
            val ref = db.collection("users").document(uid).collection("backups").document(safeId)
            path = ref.path
            val safeHash = doc.sha256Hash.ifBlank { "local_hash_${doc.id}" }.take(128)
            val safeName = doc.name.ifBlank { "document.pdf" }.take(180)
            val safeTool = doc.lastToolUsed.ifBlank { "IMPORT" }.take(60)
            val safeNotes = notes?.take(500)

            val existing = ref.get().await()
            if (existing.exists()) {
                val updatePayload = mutableMapOf<String, Any?>(
                    "fileName" to safeName,
                    "status" to CloudBackupStatus.SYNCED.name,
                    "notes" to safeNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updatePayload).await()
            } else {
                val createPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "fileName" to safeName,
                    "originalSizeBytes" to doc.sizeBytes.coerceIn(0L, Int.MAX_VALUE.toLong()),
                    "pageCount" to doc.pageCount.coerceIn(0, 100000),
                    "sha256Hash" to safeHash,
                    "status" to CloudBackupStatus.SYNCED.name,
                    "toolAction" to safeTool,
                    "notes" to safeNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBackupRecord(backupId: String): Result<Unit> {
        var path = "users/unauthenticated/backups/$backupId"
        return try {
            val uid = requireUserId()
            require(backupId.isNotBlank()) { "Backup ID cannot be blank." }
            val ref = db.collection("users").document(uid).collection("backups").document(backupId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
