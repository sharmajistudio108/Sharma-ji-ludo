package com.example.ludo

import kotlin.random.Random

object LudoEngine {

    fun createOfflineMatch(
        mode: GameMode,
        playerNames: List<String>,
        playerAvatars: List<String>,
        playerCount: Int,
        humanSeatColor: PlayerColor = PlayerColor.RED,
    ): LudoGameState {
        val activeSeatIndices = when (playerCount.coerceIn(2, 4)) {
            2 -> listOf(0, 2) // Opposite corners for balanced 2-player game
            3 -> listOf(0, 1, 2)
            else -> listOf(0, 1, 2, 3)
        }

        val orderedSeats = if (mode == GameMode.VS_BOTS && humanSeatColor.seatIndex in activeSeatIndices) {
            listOf(humanSeatColor.seatIndex) + activeSeatIndices.filter { it != humanSeatColor.seatIndex }
        } else {
            activeSeatIndices
        }

        val seatConfigs = (0..3).map { seatIdx ->
            val activePos = orderedSeats.indexOf(seatIdx)
            val isActive = activePos >= 0
            val defaultName = if (mode == GameMode.VS_BOTS && activePos > 0) {
                "Bot ${PlayerColor.fromSeat(seatIdx).label}"
            } else {
                "Player ${activePos + 1}"
            }
            val name = if (isActive) {
                playerNames.getOrNull(activePos)?.takeIf { it.isNotBlank() } ?: defaultName
            } else {
                ""
            }
            val avatar = if (isActive) {
                playerAvatars.getOrNull(activePos)?.takeIf { it.isNotBlank() }
                    ?: RoyalAvatars.all[seatIdx % RoyalAvatars.all.size].key
            } else {
                ""
            }
            LudoSeatConfig(
                seatIndex = seatIdx,
                color = PlayerColor.fromSeat(seatIdx),
                name = name,
                avatarKey = avatar,
                uid = "local_$seatIdx",
                isBot = mode == GameMode.VS_BOTS && activePos > 0,
                isActiveSeat = isActive,
            )
        }

        val firstSeat = orderedSeats.first()
        return LudoGameState(
            mode = mode,
            seats = seatConfigs,
            currentTurnSeat = firstSeat,
            turnPhase = TurnPhase.ROLL,
            diceValue = 0,
            consecutiveSixes = 0,
            tokenPositions = List(16) { -1 },
            winnerSeat = -1,
            lastEvent = "${seatConfigs[firstSeat].name}'s turn to roll",
            turnNumber = 1,
        )
    }

    fun rollDiceValue(): Int = Random.nextInt(1, 7)

    fun legalTokensForMove(state: LudoGameState, seat: Int, diceValue: Int): List<Int> {
        if (state.isFinished || diceValue !in 1..6) return emptyList()
        val seatTokens = state.tokensForSeat(seat)
        return seatTokens.mapIndexedNotNull { idx, pos ->
            when {
                pos == -1 && diceValue == 6 -> idx
                pos in 0..55 && pos + diceValue <= 56 -> idx
                else -> null
            }
        }
    }

    fun applyDiceRoll(state: LudoGameState, rolledValue: Int): LudoGameState {
        if (state.isFinished || state.turnPhase != TurnPhase.ROLL) return state
        val seat = state.currentTurnSeat
        val seatName = state.seatConfig(seat).name

        // Rule: Three consecutive 6s forfeit the turn
        if (rolledValue == 6 && state.consecutiveSixes >= 2) {
            val nextSeat = nextActiveSeat(state, seat)
            return state.copy(
                currentTurnSeat = nextSeat,
                turnPhase = TurnPhase.ROLL,
                diceValue = 0,
                consecutiveSixes = 0,
                turnNumber = state.turnNumber + 1,
                lastEvent = "$seatName rolled three 6s! Turn passed to ${state.seatConfig(nextSeat).name}",
            )
        }

        val legalMoves = legalTokensForMove(state, seat, rolledValue)
        if (legalMoves.isEmpty()) {
            val nextSeat = nextActiveSeat(state, seat)
            return state.copy(
                currentTurnSeat = nextSeat,
                turnPhase = TurnPhase.ROLL,
                diceValue = 0,
                consecutiveSixes = 0,
                turnNumber = state.turnNumber + 1,
                lastEvent = "$seatName rolled $rolledValue • No legal moves",
            )
        }

        val newSixes = if (rolledValue == 6) state.consecutiveSixes + 1 else 0
        return state.copy(
            turnPhase = TurnPhase.MOVE,
            diceValue = rolledValue,
            consecutiveSixes = newSixes,
            turnNumber = state.turnNumber + 1,
            lastEvent = "$seatName rolled $rolledValue! Choose a token",
        )
    }

    fun applyTokenMove(state: LudoGameState, tokenIdx: Int): MoveOutcome? {
        if (state.isFinished || state.turnPhase != TurnPhase.MOVE) return null
        val seat = state.currentTurnSeat
        val legal = legalTokensForMove(state, seat, state.diceValue)
        if (tokenIdx !in legal) return null

        val positions = state.tokenPositions.toMutableList()
        val globalSlot = seat * 4 + tokenIdx
        val oldPos = positions[globalSlot]
        val newPos = if (oldPos == -1) 0 else oldPos + state.diceValue
        positions[globalSlot] = newPos

        var capturedCount = 0
        val newGlobalIdx = LudoBoardGeometry.toGlobalTrackIndex(seat, newPos)
        val landedSafe = LudoBoardGeometry.isSafePosition(seat, newPos)

        if (newGlobalIdx != null && !landedSafe) {
            for (otherSeat in 0..3) {
                if (otherSeat == seat || !state.seatConfig(otherSeat).isActiveSeat) continue
                for (otherTok in 0..3) {
                    val otherSlot = otherSeat * 4 + otherTok
                    val otherRel = positions[otherSlot]
                    val otherGlobal = LudoBoardGeometry.toGlobalTrackIndex(otherSeat, otherRel)
                    if (otherGlobal == newGlobalIdx) {
                        positions[otherSlot] = -1
                        capturedCount++
                    }
                }
            }
        }

        val reachedHome = newPos == 56
        val allHome = (0..3).all { positions[seat * 4 + it] == 56 }
        val capturesList = state.localCapturesBySeat.toMutableList()
        capturesList[seat] = capturesList[seat] + capturedCount

        val seatName = state.seatConfig(seat).name
        if (allHome) {
            val wonState = state.copy(
                tokenPositions = positions,
                winnerSeat = seat,
                turnPhase = TurnPhase.ROLL,
                diceValue = 0,
                consecutiveSixes = 0,
                turnNumber = state.turnNumber + 1,
                lastEvent = "$seatName won the match!",
                localCapturesBySeat = capturesList,
            )
            return MoveOutcome(
                nextState = wonState,
                movedSeat = seat,
                movedTokenIndex = tokenIdx,
                capturedCount = capturedCount,
                landedOnSafeTile = landedSafe,
                reachedHome = reachedHome,
                isMatchWon = true,
            )
        }

        val bonusTurn = state.diceValue == 6 || capturedCount > 0 || reachedHome
        val nextSeat = if (bonusTurn) seat else nextActiveSeat(state, seat)
        val nextSixes = if (bonusTurn && state.diceValue == 6) state.consecutiveSixes else 0

        val eventMsg = buildString {
            append(seatName)
            when {
                capturedCount > 0 -> append(" captured an opponent! Bonus roll!")
                reachedHome -> append(" reached Home! Bonus roll!")
                oldPos == -1 -> append(" deployed a token! Roll again!")
                state.diceValue == 6 -> append(" rolled 6! Roll again!")
                landedSafe -> append(" landed on a Safe Star")
                else -> append(" moved • ${state.seatConfig(nextSeat).name}'s turn")
            }
        }

        val nextState = state.copy(
            currentTurnSeat = nextSeat,
            turnPhase = TurnPhase.ROLL,
            diceValue = 0,
            consecutiveSixes = nextSixes,
            tokenPositions = positions,
            turnNumber = state.turnNumber + 1,
            lastEvent = eventMsg,
            localCapturesBySeat = capturesList,
        )

        return MoveOutcome(
            nextState = nextState,
            movedSeat = seat,
            movedTokenIndex = tokenIdx,
            capturedCount = capturedCount,
            landedOnSafeTile = landedSafe,
            reachedHome = reachedHome,
            isMatchWon = false,
        )
    }

    fun chooseSmartBotToken(state: LudoGameState, botSeat: Int): Int? {
        val legal = legalTokensForMove(state, botSeat, state.diceValue)
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal.first()

        return legal.maxByOrNull { tokIdx ->
            val currentPos = state.tokensForSeat(botSeat)[tokIdx]
            val targetPos = if (currentPos == -1) 0 else currentPos + state.diceValue
            var score = targetPos * 3

            if (targetPos == 56) score += 1200
            if (currentPos == -1 && state.diceValue == 6) score += 450
            if (targetPos in 51..55 && currentPos <= 50) score += 260
            if (LudoBoardGeometry.isSafePosition(botSeat, targetPos)) score += 220

            val targetGlobal = LudoBoardGeometry.toGlobalTrackIndex(botSeat, targetPos)
            if (targetGlobal != null && !LudoBoardGeometry.isSafePosition(botSeat, targetPos)) {
                var captures = 0
                for (otherSeat in 0..3) {
                    if (otherSeat == botSeat || !state.seatConfig(otherSeat).isActiveSeat) continue
                    for (otherTok in 0..3) {
                        val otherRel = state.tokensForSeat(otherSeat)[otherTok]
                        val otherGlobal = LudoBoardGeometry.toGlobalTrackIndex(otherSeat, otherRel)
                        if (otherGlobal == targetGlobal) captures++
                    }
                }
                if (captures > 0) score += 900 * captures
            }

            // Bonus for escaping an opponent 1..6 steps behind
            val curGlobal = LudoBoardGeometry.toGlobalTrackIndex(botSeat, currentPos)
            if (curGlobal != null && !LudoBoardGeometry.isSafePosition(botSeat, currentPos)) {
                for (otherSeat in 0..3) {
                    if (otherSeat == botSeat || !state.seatConfig(otherSeat).isActiveSeat) continue
                    for (otherTok in 0..3) {
                        val otherRel = state.tokensForSeat(otherSeat)[otherTok]
                        val otherGlobal = LudoBoardGeometry.toGlobalTrackIndex(otherSeat, otherRel) ?: continue
                        val dist = (curGlobal - otherGlobal + 52) % 52
                        if (dist in 1..6) score += 140
                    }
                }
            }
            score
        }
    }

    fun nextActiveSeat(state: LudoGameState, currentSeat: Int): Int {
        for (offset in 1..4) {
            val candidate = (currentSeat + offset) % 4
            if (state.seatConfig(candidate).isActiveSeat) return candidate
        }
        return currentSeat
    }
}
