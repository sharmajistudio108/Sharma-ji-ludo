package com.example.data

import androidx.annotation.Keep
import com.example.ludo.GameMode
import com.example.ludo.LudoGameState
import com.example.ludo.LudoSeatConfig
import com.example.ludo.PlayerColor
import com.example.ludo.TurnPhase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarKey: String = "crown",
    val preferredColor: String = "RED",
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarKey: String = "crown",
    val publicVisible: Boolean = true,
    val wins: Long = 0L,
    val matchesPlayed: Long = 0L,
    val tokensCaptured: Long = 0L,
    val tokensHome: Long = 0L,
    val rating: Long = 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostId: String = "",
    val visibility: String = "PRIVATE",
    val status: String = "WAITING",
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val seatUids: List<String> = listOf("", "", "", ""),
    val seatNames: List<String> = listOf("", "", "", ""),
    val seatAvatars: List<String> = listOf("", "", "", ""),
    val currentTurnSeat: Long = 0L,
    val turnPhase: String = "ROLL",
    val diceValue: Long = 0L,
    val consecutiveSixes: Long = 0L,
    val tokenPositions: List<Long> = List(16) { -1L },
    val winnerSeat: Long = -1L,
    val winnerUid: String = "",
    val lastEvent: String = "",
    val turnNumber: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toLudoGameState(): LudoGameState {
        val seats = (0..3).map { idx ->
            val uid = seatUids.getOrNull(idx).orEmpty()
            val name = seatNames.getOrNull(idx).orEmpty()
            val avatar = seatAvatars.getOrNull(idx).orEmpty()
            LudoSeatConfig(
                seatIndex = idx,
                color = PlayerColor.fromSeat(idx),
                name = name.ifBlank { "Seat ${idx + 1}" },
                avatarKey = avatar.ifBlank { "crown" },
                uid = uid,
                isBot = false,
                isActiveSeat = uid.isNotBlank(),
            )
        }
        val normalizedTokens = List(16) { i -> tokenPositions.getOrNull(i)?.toInt() ?: -1 }
        return LudoGameState(
            mode = GameMode.ONLINE_FRIENDS,
            roomCode = roomCode,
            seats = seats,
            currentTurnSeat = currentTurnSeat.toInt().coerceIn(0, 3),
            turnPhase = TurnPhase.fromRaw(turnPhase),
            diceValue = diceValue.toInt().coerceIn(0, 6),
            consecutiveSixes = consecutiveSixes.toInt().coerceIn(0, 3),
            tokenPositions = normalizedTokens,
            winnerSeat = winnerSeat.toInt(),
            lastEvent = lastEvent.ifBlank { "Match ready!" },
            turnNumber = turnNumber.toInt(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class VoiceStream(
    @DocumentId val id: String = "",
    val speakerUid: String = "",
    val speakerName: String = "",
    val memberUids: List<String> = emptyList(),
    val seq: Long = 0L,
    val audioB64: String = "",
    val rms: Long = 0L,
    val speaking: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
