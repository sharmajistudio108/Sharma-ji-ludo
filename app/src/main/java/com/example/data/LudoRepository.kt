package com.example.data

import com.example.ludo.LudoEngine
import com.example.ludo.LudoGameState
import com.example.ludo.MoveOutcome
import com.example.ludo.PlayerColor
import com.example.ludo.TurnPhase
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
import kotlin.random.Random

class LudoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserInitialized(
        defaultDisplayName: String,
    ): Result<UserProfile> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val sanitizedName = defaultDisplayName.trim().ifBlank { "Sharma Player" }.take(30).let {
                if (it.length < 2) "Player $it" else it
            }
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val existingUser = userRef.get().await()
            val profile = if (!existingUser.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to sanitizedName,
                    "bio" to "",
                    "avatarKey" to "crown",
                    "preferredColor" to "RED",
                    "soundEnabled" to true,
                    "hapticsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.set(payload).await()
                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = sanitizedName,
                    bio = "",
                    avatarKey = "crown",
                    preferredColor = "RED",
                    soundEnabled = true,
                    hapticsEnabled = true,
                )
            } else {
                existingUser.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, displayName = sanitizedName)
            }

            val lbRef = db.collection("leaderboard").document(uid)
            docPath = lbRef.path
            if (!lbRef.get().await().exists()) {
                val lbPayload = mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName,
                    "avatarKey" to profile.avatarKey,
                    "publicVisible" to true,
                    "wins" to 0L,
                    "matchesPlayed" to 0L,
                    "tokensCaptured" to 0L,
                    "tokensHome" to 0L,
                    "rating" to 1000L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                lbRef.set(lbPayload).await()
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserProfile(
        displayName: String,
        bio: String,
        avatarKey: String,
        preferredColor: PlayerColor,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(30)
            require(cleanName.length >= 2) { "Display name must be at least 2 characters" }
            val cleanBio = bio.trim().take(140)
            val cleanAvatar = avatarKey.trim().ifBlank { "crown" }.take(30)

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "bio" to cleanBio,
                    "avatarKey" to cleanAvatar,
                    "preferredColor" to preferredColor.name,
                    "soundEnabled" to soundEnabled,
                    "hapticsEnabled" to hapticsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val lbRef = db.collection("leaderboard").document(uid)
            docPath = lbRef.path
            if (lbRef.get().await().exists()) {
                lbRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "avatarKey" to cleanAvatar,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicVisible", true)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<LeaderboardEntry> { it.rating }.thenByDescending { it.wins })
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

    suspend fun recordMatchStats(
        won: Boolean,
        capturesInMatch: Int,
        tokensHomeInMatch: Int,
    ): Result<Unit> {
        var docPath = "leaderboard/unauthenticated"
        return try {
            val uid = requireUserId()
            val lbRef = db.collection("leaderboard").document(uid)
            docPath = lbRef.path
            val snap = lbRef.get().await()
            val safeCaptures = capturesInMatch.coerceIn(0, 40).toLong()
            val safeHome = tokensHomeInMatch.coerceIn(0, 4).toLong()
            val ratingGain = (if (won) 35L else 8L) + (safeCaptures * 2L).coerceAtMost(15L)

            if (snap.exists()) {
                lbRef.update(
                    mapOf(
                        "wins" to FieldValue.increment(if (won) 1L else 0L),
                        "matchesPlayed" to FieldValue.increment(1L),
                        "tokensCaptured" to FieldValue.increment(safeCaptures),
                        "tokensHome" to FieldValue.increment(safeHome),
                        "rating" to FieldValue.increment(ratingGain.coerceIn(0L, 50L)),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observePublicWaitingRooms(): Flow<List<GameRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .whereEqualTo("status", "WAITING")
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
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

    fun observeMyRooms(uid: String): Flow<List<GameRoom>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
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

    fun observeRoom(roomCode: String): Flow<GameRoom?> = flow {
        val uid = requireUserId()
        val cleanCode = roomCode.trim().uppercase()
        require(cleanCode.length == 6) { "Invalid room code" }
        val path = "rooms/$cleanCode"
        emitAll(
            db.collection("rooms").document(cleanCode)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        displayName: String,
        avatarKey: String,
        maxPlayers: Int,
        isPublic: Boolean,
    ): Result<String> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Host" }.take(30)
            val cleanAvatar = avatarKey.ifBlank { "crown" }.take(30)
            val clampedMax = maxPlayers.coerceIn(2, 4).toLong()
            val code = generateRoomCode()
            val roomRef = db.collection("rooms").document(code)
            docPath = roomRef.path

            val payload = mapOf(
                "roomCode" to code,
                "hostId" to uid,
                "visibility" to if (isPublic) "PUBLIC" else "PRIVATE",
                "status" to "WAITING",
                "maxPlayers" to clampedMax,
                "memberUids" to listOf(uid),
                "seatUids" to listOf(uid, "", "", ""),
                "seatNames" to listOf(cleanName, "", "", ""),
                "seatAvatars" to listOf(cleanAvatar, "", "", ""),
                "currentTurnSeat" to 0L,
                "turnPhase" to "ROLL",
                "diceValue" to 0L,
                "consecutiveSixes" to 0L,
                "tokenPositions" to List(16) { -1L },
                "winnerSeat" to -1L,
                "winnerUid" to "",
                "lastEvent" to "$cleanName created room $code",
                "turnNumber" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            roomRef.set(payload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(
        roomCode: String,
        displayName: String,
        avatarKey: String,
    ): Result<String> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{6}$"))) { "Enter a valid 6-character room code" }
            val cleanName = displayName.trim().ifBlank { "Player" }.take(30)
            val cleanAvatar = avatarKey.ifBlank { "lion" }.take(30)
            val roomRef = db.collection("rooms").document(code)

            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) error("Room $code not found")
                val room = snap.toObject(GameRoom::class.java) ?: error("Invalid room data")
                if (uid in room.memberUids) {
                    return@runTransaction code
                }
                if (room.status != "WAITING") error("Match already started")
                if (room.memberUids.size >= room.maxPlayers) error("Room is full")

                val seatOrder = if (room.maxPlayers == 2L) listOf(0, 2, 1, 3) else listOf(0, 1, 2, 3)
                val seatUids = room.seatUids.toMutableList().apply { while (size < 4) add("") }
                val seatNames = room.seatNames.toMutableList().apply { while (size < 4) add("") }
                val seatAvatars = room.seatAvatars.toMutableList().apply { while (size < 4) add("") }

                val openSeat = seatOrder.firstOrNull { seatUids[it].isBlank() }
                    ?: error("No open seats available")

                seatUids[openSeat] = uid
                seatNames[openSeat] = cleanName
                seatAvatars[openSeat] = cleanAvatar
                val updatedMembers = room.memberUids + uid

                tx.update(
                    roomRef,
                    mapOf(
                        "memberUids" to updatedMembers,
                        "seatUids" to seatUids,
                        "seatNames" to seatNames,
                        "seatAvatars" to seatAvatars,
                        "lastEvent" to "$cleanName joined the room!",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                code
            }.await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveWaitingRoom(roomCode: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(code)
            val snap = roomRef.get().await()
            val room = snap.toObject(GameRoom::class.java) ?: return Result.success(Unit)
            if (room.status != "WAITING") return Result.success(Unit)
            if (room.hostId == uid) {
                roomRef.delete().await()
                return Result.success(Unit)
            }
            if (uid !in room.memberUids) return Result.success(Unit)

            val seatUids = room.seatUids.toMutableList()
            val seatNames = room.seatNames.toMutableList()
            val seatAvatars = room.seatAvatars.toMutableList()
            for (i in 0 until minOf(4, seatUids.size)) {
                if (seatUids[i] == uid) {
                    seatUids[i] = ""
                    seatNames[i] = ""
                    seatAvatars[i] = ""
                }
            }
            roomRef.update(
                mapOf(
                    "memberUids" to room.memberUids.filter { it != uid },
                    "seatUids" to seatUids,
                    "seatNames" to seatNames,
                    "seatAvatars" to seatAvatars,
                    "lastEvent" to "A player left the lobby",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startOnlineMatch(roomCode: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(code)
            db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(GameRoom::class.java) ?: error("Room missing")
                check(room.hostId == uid) { "Only host can start the match" }
                check(room.status == "WAITING") { "Match already started" }
                check(room.memberUids.size >= 2) { "Need at least 2 players to start" }
                val firstSeat = room.seatUids.indexOfFirst { it.isNotBlank() }.coerceAtLeast(0)
                val firstName = room.seatNames.getOrNull(firstSeat).orEmpty().ifBlank { "Player 1" }
                tx.update(
                    roomRef,
                    mapOf(
                        "status" to "PLAYING",
                        "currentTurnSeat" to firstSeat.toLong(),
                        "turnPhase" to "ROLL",
                        "diceValue" to 0L,
                        "consecutiveSixes" to 0L,
                        "tokenPositions" to List(16) { -1L },
                        "lastEvent" to "Match started! $firstName's turn",
                        "turnNumber" to 1L,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitOnlineDiceRoll(roomCode: String, rolledValue: Int): Result<LudoGameState> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(code)
            val nextState = db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(GameRoom::class.java) ?: error("Room missing")
                check(room.status == "PLAYING") { "Match is not active" }
                val currentSeat = room.currentTurnSeat.toInt()
                check(room.seatUids.getOrNull(currentSeat) == uid) { "Not your turn" }
                check(room.turnPhase == TurnPhase.ROLL.name) { "Already rolled this turn" }

                val domainState = room.toLudoGameState()
                val updated = LudoEngine.applyDiceRoll(domainState, rolledValue)

                tx.update(
                    roomRef,
                    mapOf(
                        "status" to if (updated.isFinished) "FINISHED" else "PLAYING",
                        "currentTurnSeat" to updated.currentTurnSeat.toLong(),
                        "turnPhase" to updated.turnPhase.name,
                        "diceValue" to updated.diceValue.toLong(),
                        "consecutiveSixes" to updated.consecutiveSixes.toLong(),
                        "tokenPositions" to updated.tokenPositions.map { it.toLong() },
                        "winnerSeat" to updated.winnerSeat.toLong(),
                        "winnerUid" to if (updated.isFinished) uid else "",
                        "lastEvent" to updated.lastEvent.take(120),
                        "turnNumber" to updated.turnNumber.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                updated
            }.await()
            Result.success(nextState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitOnlineTokenMove(roomCode: String, tokenIdx: Int): Result<MoveOutcome> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(code)
            val outcome = db.runTransaction { tx ->
                val room = tx.get(roomRef).toObject(GameRoom::class.java) ?: error("Room missing")
                check(room.status == "PLAYING") { "Match is not active" }
                val currentSeat = room.currentTurnSeat.toInt()
                check(room.seatUids.getOrNull(currentSeat) == uid) { "Not your turn" }
                check(room.turnPhase == TurnPhase.MOVE.name) { "Roll dice before moving" }

                val domainState = room.toLudoGameState()
                val moveOutcome = LudoEngine.applyTokenMove(domainState, tokenIdx)
                    ?: error("Illegal token move")
                val updated = moveOutcome.nextState

                tx.update(
                    roomRef,
                    mapOf(
                        "status" to if (updated.isFinished) "FINISHED" else "PLAYING",
                        "currentTurnSeat" to updated.currentTurnSeat.toLong(),
                        "turnPhase" to updated.turnPhase.name,
                        "diceValue" to updated.diceValue.toLong(),
                        "consecutiveSixes" to updated.consecutiveSixes.toLong(),
                        "tokenPositions" to updated.tokenPositions.map { it.toLong() },
                        "winnerSeat" to updated.winnerSeat.toLong(),
                        "winnerUid" to if (updated.isFinished) uid else "",
                        "lastEvent" to updated.lastEvent.take(120),
                        "turnNumber" to updated.turnNumber.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                moveOutcome
            }.await()
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }
}
