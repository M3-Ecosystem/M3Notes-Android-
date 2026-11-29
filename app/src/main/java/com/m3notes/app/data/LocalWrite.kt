package com.m3notes.app.data

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Firestore timestamps are stored at microsecond precision. A distinct value per write
// prevents an older cached snapshot from being mistaken for this local mutation.
private val lastWriteMicros = AtomicLong(0)
internal fun nextLocalWriteTimestamp(): Timestamp {
    val now = Timestamp.now()
    val micros = now.seconds * 1_000_000L + now.nanoseconds / 1_000
    val next = lastWriteMicros.updateAndGet { previous -> maxOf(micros, previous + 1) }
    return Timestamp(next / 1_000_000L, ((next % 1_000_000L) * 1_000L).toInt())
}

/** Wait for this mutation to appear locally, not for the server acknowledgement.
 * Firestore persists queued writes; server rejection may happen later and is reported separately.
 */
internal suspend fun awaitLocalWrite(
    ref: DocumentReference,
    marker: Timestamp,
    onSyncError: (String) -> Unit,
    write: () -> Task<Void>
) = suspendCancellableCoroutine<Unit> { continuation ->
    val completed = AtomicBoolean(false)
    val registration = AtomicReference<ListenerRegistration?>(null)
    fun stopListening() { registration.getAndSet(null)?.remove() }
    fun finish() {
        if (completed.compareAndSet(false, true)) {
            stopListening()
            if (continuation.isActive) continuation.resume(Unit)
        }
    }
    continuation.invokeOnCancellation { stopListening() }
    try {
        val task = write()
        task.addOnSuccessListener { finish() }
        task.addOnFailureListener { error ->
            if (completed.compareAndSet(false, true)) {
                stopListening()
                if (continuation.isActive) continuation.resumeWithException(error)
                else onSyncError("La synchronisation a échoué : ${error.localizedMessage ?: "erreur inconnue"}")
            } else {
                onSyncError("La synchronisation a échoué : ${error.localizedMessage ?: "erreur inconnue"}. Vérifiez la note.")
            }
        }
        val listener = ref.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                if (completed.compareAndSet(false, true)) {
                    stopListening()
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
            } else if (snapshot != null && snapshot.exists() && snapshot.metadata.hasPendingWrites() && snapshot.getTimestamp("updatedAt") == marker) {
                finish()
            }
        }
        registration.set(listener)
        // Handles callbacks/cancellation racing listener registration.
        if (completed.get() || !continuation.isActive) stopListening()
    } catch (error: Exception) {
        if (completed.compareAndSet(false, true) && continuation.isActive) continuation.resumeWithException(error)
        stopListening()
    }
}
