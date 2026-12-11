package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicLong

class VoiceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val seqCounter = AtomicLong(1L)

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before using voice chat.")
    }

    fun observeVoiceStreams(roomCode: String): Flow<List<VoiceStream>> = flow {
        val uid = requireUserId()
        val code = roomCode.trim().uppercase()
        val path = "rooms/$code/voice_streams"
        emitAll(
            db.collection("rooms").document(code).collection("voice_streams")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VoiceStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun publishVoiceFrame(
        roomCode: String,
        speakerName: String,
        memberUids: List<String>,
        audioB64: String,
        rms: Int,
        speaking: Boolean,
    ): Result<Unit> {
        val code = roomCode.trim().uppercase()
        var docPath = "rooms/$code/voice_streams/unauthenticated"
        return try {
            val uid = requireUserId()
            if (uid !in memberUids || memberUids.isEmpty()) return Result.success(Unit)
            val ref = db.collection("rooms").document(code).collection("voice_streams").document(uid)
            docPath = ref.path
            val cleanName = speakerName.trim().ifBlank { "Player" }.take(30)
            val safeAudio = audioB64.take(8000)
            val safeRms = rms.coerceIn(0, 100).toLong()
            val seq = seqCounter.getAndIncrement()

            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "speakerUid" to uid,
                        "speakerName" to cleanName,
                        "memberUids" to memberUids.take(4),
                        "seq" to seq,
                        "audioB64" to safeAudio,
                        "rms" to safeRms,
                        "speaking" to speaking,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "speakerName" to cleanName,
                        "memberUids" to memberUids.take(4),
                        "seq" to seq,
                        "audioB64" to safeAudio,
                        "rms" to safeRms,
                        "speaking" to speaking,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearVoiceStream(roomCode: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        var docPath = "rooms/$code/voice_streams/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(code).collection("voice_streams").document(uid)
            docPath = ref.path
            if (ref.get().await().exists()) {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
