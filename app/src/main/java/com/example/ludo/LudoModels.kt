package com.example.ludo

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoBlueDark
import com.example.ui.theme.LudoBlueTint
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoGreenDark
import com.example.ui.theme.LudoGreenTint
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoRedDark
import com.example.ui.theme.LudoRedTint
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.LudoYellowDark
import com.example.ui.theme.LudoYellowTint

enum class PlayerColor(
    val seatIndex: Int,
    val label: String,
    val primary: Color,
    val dark: Color,
    val tint: Color,
    val startGlobalIndex: Int,
) {
    RED(0, "Red", LudoRed, LudoRedDark, LudoRedTint, 0),
    GREEN(1, "Green", LudoGreen, LudoGreenDark, LudoGreenTint, 13),
    YELLOW(2, "Yellow", LudoYellow, LudoYellowDark, LudoYellowTint, 26),
    BLUE(3, "Blue", LudoBlue, LudoBlueDark, LudoBlueTint, 39);

    companion object {
        fun fromSeat(seat: Int): PlayerColor =
            entries.firstOrNull { it.seatIndex == seat } ?: RED

        fun fromNameOrDefault(raw: String): PlayerColor =
            entries.firstOrNull { it.name == raw.uppercase() } ?: RED
    }
}

enum class GameMode {
    PASS_AND_PLAY,
    VS_BOTS,
    ONLINE_FRIENDS,
}

enum class TurnPhase {
    ROLL,
    MOVE;

    companion object {
        fun fromRaw(raw: String): TurnPhase =
            entries.firstOrNull { it.name == raw } ?: ROLL
    }
}

data class LudoSeatConfig(
    val seatIndex: Int,
    val color: PlayerColor,
    val name: String,
    val avatarKey: String,
    val uid: String = "",
    val isBot: Boolean = false,
    val isActiveSeat: Boolean = true,
)

data class MoveOutcome(
    val nextState: LudoGameState,
    val movedSeat: Int,
    val movedTokenIndex: Int,
    val capturedCount: Int,
    val landedOnSafeTile: Boolean,
    val reachedHome: Boolean,
    val isMatchWon: Boolean,
)

data class LudoGameState(
    val mode: GameMode,
    val roomCode: String? = null,
    val seats: List<LudoSeatConfig>,
    val currentTurnSeat: Int = 0,
    val turnPhase: TurnPhase = TurnPhase.ROLL,
    val diceValue: Int = 0,
    val consecutiveSixes: Int = 0,
    val tokenPositions: List<Int> = List(16) { -1 },
    val winnerSeat: Int = -1,
    val lastEvent: String = "Roll the dice to begin!",
    val turnNumber: Int = 0,
    val localCapturesBySeat: List<Int> = List(4) { 0 },
) {
    val isFinished: Boolean get() = winnerSeat in 0..3

    fun tokensForSeat(seat: Int): List<Int> {
        val start = seat * 4
        return tokenPositions.subList(start, start + 4)
    }

    fun seatConfig(seat: Int): LudoSeatConfig =
        seats.firstOrNull { it.seatIndex == seat }
            ?: LudoSeatConfig(seat, PlayerColor.fromSeat(seat), "Seat ${seat + 1}", "crown", isActiveSeat = false)
}

object RoyalAvatars {
    data class AvatarOption(val key: String, val label: String, val badgeText: String)

    val all = listOf(
        AvatarOption("crown", "Royal Crown", "CR"),
        AvatarOption("lion", "Golden Lion", "LN"),
        AvatarOption("tiger", "Bengal Tiger", "TG"),
        AvatarOption("eagle", "Sky Eagle", "EG"),
        AvatarOption("phoenix", "Sun Phoenix", "PX"),
        AvatarOption("star", "Star Knight", "SK"),
    )

    fun byKey(key: String): AvatarOption =
        all.firstOrNull { it.key == key } ?: all.first()
}
