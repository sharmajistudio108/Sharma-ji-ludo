package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEffectsManager
import com.example.audio.VoiceChatEngine
import com.example.data.GameRoom
import com.example.data.LeaderboardEntry
import com.example.data.LocalAudioSettings
import com.example.data.LudoRepository
import com.example.data.PreferencesRepository
import com.example.data.UserProfile
import com.example.data.VoiceRepository
import com.example.data.VoiceStream
import com.example.data.unwrapFirestoreException
import com.example.ludo.GameMode
import com.example.ludo.LudoEngine
import com.example.ludo.LudoGameState
import com.example.ludo.PlayerColor
import com.example.ludo.TurnPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppDestination {
    HOME,
    FRIENDS_LOBBY,
    ROOM_WAITING,
    GAME_BOARD,
    LEADERBOARD,
    PROFILE,
}

data class VoiceUiState(
    val isMicEnabled: Boolean = false,
    val isSpeakerMuted: Boolean = false,
    val activeSpeakers: Map<String, VoiceStream> = emptyMap(),
)

class MainAppViewModel(
    val currentUserId: String,
    private val defaultDisplayName: String,
    private val repository: LudoRepository,
    private val voiceRepository: VoiceRepository,
    private val preferencesRepository: PreferencesRepository,
    private val soundEffects: SoundEffectsManager,
    private val voiceChatEngine: VoiceChatEngine,
) : ViewModel() {

    private val _currentDestination = MutableStateFlow(AppDestination.HOME)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isDiceRolling = MutableStateFlow(false)
    val isDiceRolling: StateFlow<Boolean> = _isDiceRolling.asStateFlow()

    private val _localGameState = MutableStateFlow<LudoGameState?>(null)
    private val _activeOnlineRoomCode = MutableStateFlow<String?>(null)
    private val _activeRoom = MutableStateFlow<GameRoom?>(null)
    val activeRoom: StateFlow<GameRoom?> = _activeRoom.asStateFlow()

    private val _gameState = MutableStateFlow<LudoGameState?>(null)
    val gameState: StateFlow<LudoGameState?> = _gameState.asStateFlow()

    private val _voiceUi = MutableStateFlow(VoiceUiState())
    val voiceUi: StateFlow<VoiceUiState> = _voiceUi.asStateFlow()

    private var roomJob: Job? = null
    private var voiceJob: Job? = null
    private var botTurnJob: Job? = null
    private var activeMatchId: String = ""
    private val recordedMatches = mutableSetOf<String>()
    private var previousOnlineState: LudoGameState? = null

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { profile ->
            profile?.let {
                soundEffects.soundEnabled = it.soundEnabled
                soundEffects.hapticsEnabled = it.hapticsEnabled
            }
            UiState.Success(profile)
        }
        .catch { error ->
            val root = unwrapFirestoreException(error)
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Unable to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val leaderboard: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreException(error)
            Log.w(TAG, "Error observing leaderboard", root)
            emit(UiState.Error(root.message ?: "Unable to load leaderboard"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val publicWaitingRooms: StateFlow<UiState<List<GameRoom>>> = repository.observePublicWaitingRooms()
        .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreException(error)
            Log.w(TAG, "Error observing public rooms", root)
            emit(UiState.Error(root.message ?: "Unable to load open rooms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val myRooms: StateFlow<UiState<List<GameRoom>>> = repository.observeMyRooms(currentUserId)
        .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreException(error)
            Log.w(TAG, "Error observing my rooms", root)
            emit(UiState.Error(root.message ?: "Unable to load your rooms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val localAudioSettings: StateFlow<LocalAudioSettings> = preferencesRepository.audioSettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LocalAudioSettings(),
        )

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized(defaultDisplayName)
        }
        viewModelScope.launch {
            localAudioSettings.collectLatest { settings ->
                soundEffects.soundEnabled = settings.soundEnabled
                soundEffects.hapticsEnabled = settings.hapticsEnabled
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _currentDestination.value = destination
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    fun startOfflinePassAndPlay(playerCount: Int, names: List<String>) {
        detachOnlineRoom()
        val profile = (userProfile.value as? UiState.Success)?.data
        val firstName = names.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: profile?.displayName
            ?: defaultDisplayName
        val filledNames = List(playerCount) { idx ->
            names.getOrNull(idx)?.takeIf { it.isNotBlank() }
                ?: if (idx == 0) firstName else "Player ${idx + 1}"
        }
        val avatars = listOf("crown", "lion", "tiger", "eagle")
        val state = LudoEngine.createOfflineMatch(
            mode = GameMode.PASS_AND_PLAY,
            playerNames = filledNames,
            playerAvatars = avatars,
            playerCount = playerCount,
        )
        activeMatchId = UUID.randomUUID().toString()
        _localGameState.value = state
        _gameState.value = state
        _currentDestination.value = AppDestination.GAME_BOARD
    }

    fun startOfflineVsBots(playerCount: Int) {
        detachOnlineRoom()
        val profile = (userProfile.value as? UiState.Success)?.data
        val humanName = profile?.displayName ?: defaultDisplayName
        val humanAvatar = profile?.avatarKey ?: "crown"
        val humanColor = PlayerColor.fromNameOrDefault(profile?.preferredColor ?: "RED")

        val state = LudoEngine.createOfflineMatch(
            mode = GameMode.VS_BOTS,
            playerNames = listOf(humanName),
            playerAvatars = listOf(humanAvatar),
            playerCount = playerCount,
            humanSeatColor = humanColor,
        )
        activeMatchId = UUID.randomUUID().toString()
        _localGameState.value = state
        _gameState.value = state
        _currentDestination.value = AppDestination.GAME_BOARD
        scheduleBotTurnIfNeeded(state)
    }

    fun createOnlineRoom(maxPlayers: Int, isPublic: Boolean) {
        val profile = (userProfile.value as? UiState.Success)?.data
        val name = profile?.displayName ?: defaultDisplayName
        val avatar = profile?.avatarKey ?: "crown"
        viewModelScope.launch {
            val result = repository.createRoom(name, avatar, maxPlayers, isPublic)
            result.onSuccess { code ->
                attachOnlineRoom(code, goToLobby = true)
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to create room"
            }
        }
    }

    fun joinOnlineRoom(roomCode: String) {
        val profile = (userProfile.value as? UiState.Success)?.data
        val name = profile?.displayName ?: defaultDisplayName
        val avatar = profile?.avatarKey ?: "lion"
        viewModelScope.launch {
            val result = repository.joinRoomByCode(roomCode, name, avatar)
            result.onSuccess { code ->
                attachOnlineRoom(code, goToLobby = true)
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to join room"
            }
        }
    }

    fun openExistingRoom(roomCode: String) {
        attachOnlineRoom(roomCode, goToLobby = true)
    }

    fun startOnlineMatch() {
        val code = _activeOnlineRoomCode.value ?: return
        viewModelScope.launch {
            repository.startOnlineMatch(code).onFailure { err ->
                _statusBanner.value = err.message ?: "Could not start match"
            }
        }
    }

    fun leaveWaitingRoomAndReturn() {
        val code = _activeOnlineRoomCode.value
        val room = _activeRoom.value
        detachOnlineRoom()
        if (code != null && room?.status == "WAITING") {
            viewModelScope.launch {
                repository.leaveWaitingRoom(code)
            }
        }
        _currentDestination.value = AppDestination.FRIENDS_LOBBY
    }

    fun leaveGameBoard() {
        botTurnJob?.cancel()
        if (_gameState.value?.mode == GameMode.ONLINE_FRIENDS) {
            detachOnlineRoom()
            _currentDestination.value = AppDestination.FRIENDS_LOBBY
        } else {
            _gameState.value = null
            _localGameState.value = null
            _currentDestination.value = AppDestination.HOME
        }
    }

    fun rollDice() {
        val state = _gameState.value ?: return
        if (state.isFinished || state.turnPhase != TurnPhase.ROLL || _isDiceRolling.value) return

        val currentSeat = state.seatConfig(state.currentTurnSeat)
        if (state.mode == GameMode.ONLINE_FRIENDS && currentSeat.uid != currentUserId) {
            _statusBanner.value = "Wait for ${currentSeat.name}'s turn"
            return
        }
        if (state.mode == GameMode.VS_BOTS && currentSeat.isBot) return

        performDiceRoll(state)
    }

    private fun performDiceRoll(state: LudoGameState) {
        viewModelScope.launch {
            _isDiceRolling.value = true
            soundEffects.playDiceRoll()
            delay(360L)
            val rolled = LudoEngine.rollDiceValue()
            _isDiceRolling.value = false

            if (state.mode == GameMode.ONLINE_FRIENDS) {
                val code = state.roomCode ?: return@launch
                repository.submitOnlineDiceRoll(code, rolled).onFailure { err ->
                    _statusBanner.value = err.message ?: "Sync failed, please retry"
                }
            } else {
                val updated = LudoEngine.applyDiceRoll(state, rolled)
                _localGameState.value = updated
                _gameState.value = updated
                scheduleBotTurnIfNeeded(updated)
            }
        }
    }

    fun moveToken(tokenIdx: Int) {
        val state = _gameState.value ?: return
        if (state.isFinished || state.turnPhase != TurnPhase.MOVE || _isDiceRolling.value) return
        val currentSeat = state.seatConfig(state.currentTurnSeat)
        if (state.mode == GameMode.ONLINE_FRIENDS && currentSeat.uid != currentUserId) return
        if (state.mode == GameMode.VS_BOTS && currentSeat.isBot) return

        performTokenMove(state, tokenIdx)
    }

    private fun performTokenMove(state: LudoGameState, tokenIdx: Int) {
        if (state.mode == GameMode.ONLINE_FRIENDS) {
            val code = state.roomCode ?: return
            viewModelScope.launch {
                repository.submitOnlineTokenMove(code, tokenIdx).onSuccess { outcome ->
                    playSoundForOutcome(outcome.capturedCount, outcome.landedOnSafeTile, outcome.reachedHome, outcome.isMatchWon)
                }.onFailure { err ->
                    _statusBanner.value = err.message ?: "Move sync failed"
                }
            }
        } else {
            val outcome = LudoEngine.applyTokenMove(state, tokenIdx) ?: return
            _localGameState.value = outcome.nextState
            _gameState.value = outcome.nextState
            playSoundForOutcome(outcome.capturedCount, outcome.landedOnSafeTile, outcome.reachedHome, outcome.isMatchWon)
            if (outcome.isMatchWon && state.mode == GameMode.VS_BOTS) {
                recordLocalVsBotsResult(outcome.nextState)
            } else {
                scheduleBotTurnIfNeeded(outcome.nextState)
            }
        }
    }

    private fun scheduleBotTurnIfNeeded(state: LudoGameState) {
        botTurnJob?.cancel()
        if (state.mode != GameMode.VS_BOTS || state.isFinished) return
        val seat = state.seatConfig(state.currentTurnSeat)
        if (!seat.isBot) return

        botTurnJob = viewModelScope.launch {
            delay(650L)
            val current = _localGameState.value ?: return@launch
            if (current.isFinished || !current.seatConfig(current.currentTurnSeat).isBot) return@launch
            if (current.turnPhase == TurnPhase.ROLL) {
                _isDiceRolling.value = true
                soundEffects.playDiceRoll()
                delay(340L)
                val rolled = LudoEngine.rollDiceValue()
                _isDiceRolling.value = false
                val afterRoll = LudoEngine.applyDiceRoll(current, rolled)
                _localGameState.value = afterRoll
                _gameState.value = afterRoll

                if (!afterRoll.isFinished &&
                    afterRoll.seatConfig(afterRoll.currentTurnSeat).isBot &&
                    afterRoll.turnPhase == TurnPhase.MOVE
                ) {
                    delay(500L)
                    val chosenToken = LudoEngine.chooseSmartBotToken(afterRoll, afterRoll.currentTurnSeat)
                    if (chosenToken != null) {
                        performTokenMove(afterRoll, chosenToken)
                    }
                } else {
                    scheduleBotTurnIfNeeded(afterRoll)
                }
            }
        }
    }

    private fun playSoundForOutcome(
        capturedCount: Int,
        landedSafe: Boolean,
        reachedHome: Boolean,
        isMatchWon: Boolean,
    ) {
        when {
            isMatchWon -> soundEffects.playCheerAndVictoryTune()
            capturedCount > 0 -> soundEffects.playCapture()
            reachedHome -> soundEffects.playTokenHome()
            landedSafe -> soundEffects.playSafeStar()
            else -> soundEffects.playTokenStep()
        }
    }

    fun toggleMic(hasRecordPermission: Boolean) {
        if (!hasRecordPermission) {
            _statusBanner.value = "Microphone permission is required for live voice chat"
            return
        }
        val room = _activeRoom.value ?: return
        val code = room.roomCode
        val nextEnabled = !_voiceUi.value.isMicEnabled
        _voiceUi.value = _voiceUi.value.copy(isMicEnabled = nextEnabled)

        if (nextEnabled) {
            val profile = (userProfile.value as? UiState.Success)?.data
            val speakerName = profile?.displayName ?: defaultDisplayName
            voiceChatEngine.startCapturing { audioB64, rms, speaking ->
                val latestRoom = _activeRoom.value ?: return@startCapturing
                voiceRepository.publishVoiceFrame(
                    roomCode = code,
                    speakerName = speakerName,
                    memberUids = latestRoom.memberUids,
                    audioB64 = audioB64,
                    rms = rms,
                    speaking = speaking,
                )
            }
        } else {
            val profile = (userProfile.value as? UiState.Success)?.data
            val speakerName = profile?.displayName ?: defaultDisplayName
            voiceChatEngine.stopCapturing {
                voiceRepository.publishVoiceFrame(
                    roomCode = code,
                    speakerName = speakerName,
                    memberUids = room.memberUids,
                    audioB64 = "",
                    rms = 0,
                    speaking = false,
                )
            }
        }
    }

    fun toggleSpeakerMute() {
        val nextMuted = !_voiceUi.value.isSpeakerMuted
        voiceChatEngine.isSpeakerMuted = nextMuted
        _voiceUi.value = _voiceUi.value.copy(isSpeakerMuted = nextMuted)
    }

    fun saveProfile(
        displayName: String,
        bio: String,
        avatarKey: String,
        preferredColor: PlayerColor,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
    ) {
        viewModelScope.launch {
            soundEffects.soundEnabled = soundEnabled
            soundEffects.hapticsEnabled = hapticsEnabled
            preferencesRepository.setAudioSettings(soundEnabled, hapticsEnabled)
            repository.updateUserProfile(
                displayName = displayName,
                bio = bio,
                avatarKey = avatarKey,
                preferredColor = preferredColor,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
            ).onSuccess {
                _statusBanner.value = "Profile saved!"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to update profile"
            }
        }
    }

    fun toggleQuickSound() {
        val current = localAudioSettings.value
        val nextSound = !current.soundEnabled
        viewModelScope.launch {
            soundEffects.soundEnabled = nextSound
            preferencesRepository.setAudioSettings(nextSound, current.hapticsEnabled)
            val profile = (userProfile.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateUserProfile(
                    displayName = profile.displayName,
                    bio = profile.bio,
                    avatarKey = profile.avatarKey,
                    preferredColor = PlayerColor.fromNameOrDefault(profile.preferredColor),
                    soundEnabled = nextSound,
                    hapticsEnabled = current.hapticsEnabled,
                )
            }
        }
    }

    fun previewVictorySound() {
        soundEffects.playCheerAndVictoryTune()
    }

    private fun attachOnlineRoom(roomCode: String, goToLobby: Boolean) {
        detachOnlineRoom()
        val cleanCode = roomCode.trim().uppercase()
        _activeOnlineRoomCode.value = cleanCode
        activeMatchId = "online_$cleanCode"
        previousOnlineState = null

        roomJob = viewModelScope.launch {
            repository.observeRoom(cleanCode)
                .catch { error ->
                    val root = unwrapFirestoreException(error)
                    Log.w(TAG, "Error observing room $cleanCode", root)
                    _statusBanner.value = root.message ?: "Lost connection to room"
                }
                .collectLatest { room ->
                    if (room == null) {
                        _activeRoom.value = null
                        if (_currentDestination.value == AppDestination.ROOM_WAITING) {
                            _currentDestination.value = AppDestination.FRIENDS_LOBBY
                            _statusBanner.value = "Room was closed by host"
                        }
                        return@collectLatest
                    }
                    _activeRoom.value = room
                    if (room.status == "WAITING") {
                        if (goToLobby && _currentDestination.value != AppDestination.ROOM_WAITING) {
                            _currentDestination.value = AppDestination.ROOM_WAITING
                        }
                    } else {
                        val mapped = room.toLudoGameState()
                        val prev = previousOnlineState
                        if (prev != null && mapped.turnNumber > prev.turnNumber) {
                            handleRemoteTransitionEffects(prev, mapped)
                        }
                        previousOnlineState = mapped
                        _gameState.value = mapped
                        if (_currentDestination.value == AppDestination.ROOM_WAITING ||
                            _currentDestination.value == AppDestination.FRIENDS_LOBBY
                        ) {
                            _currentDestination.value = AppDestination.GAME_BOARD
                        }
                        if (mapped.isFinished) {
                            recordOnlineMatchResult(room, mapped)
                        }
                    }
                }
        }

        voiceJob = viewModelScope.launch {
            voiceRepository.observeVoiceStreams(cleanCode)
                .catch { error ->
                    val root = unwrapFirestoreException(error)
                    Log.w(TAG, "Voice stream error", root)
                }
                .collectLatest { streams ->
                    val map = streams.associateBy { it.speakerUid }
                    _voiceUi.value = _voiceUi.value.copy(activeSpeakers = map)
                    for (stream in streams) {
                        if (stream.speakerUid != currentUserId) {
                            voiceChatEngine.playRemoteFrame(
                                speakerUid = stream.speakerUid,
                                seq = stream.seq,
                                audioB64 = stream.audioB64,
                                speaking = stream.speaking,
                            )
                        }
                    }
                }
        }

        if (goToLobby) {
            _currentDestination.value = AppDestination.ROOM_WAITING
        }
    }

    private fun handleRemoteTransitionEffects(prev: LudoGameState, next: LudoGameState) {
        val lastEvent = next.lastEvent.lowercase()
        when {
            next.isFinished && !prev.isFinished -> soundEffects.playCheerAndVictoryTune()
            "captured" in lastEvent -> soundEffects.playCapture()
            "home" in lastEvent -> soundEffects.playTokenHome()
            "safe star" in lastEvent -> soundEffects.playSafeStar()
            next.turnPhase == TurnPhase.MOVE && prev.turnPhase == TurnPhase.ROLL -> soundEffects.playDiceRoll()
            next.tokenPositions != prev.tokenPositions -> soundEffects.playTokenStep()
        }
    }

    private fun recordOnlineMatchResult(room: GameRoom, state: LudoGameState) {
        val matchKey = "online_${room.roomCode}"
        if (!recordedMatches.add(matchKey)) return
        val mySeat = room.seatUids.indexOf(currentUserId)
        if (mySeat < 0) return
        val tokensHome = state.tokensForSeat(mySeat).count { it == 56 }
        val won = state.winnerSeat == mySeat
        viewModelScope.launch {
            repository.recordMatchStats(
                won = won,
                capturesInMatch = 0,
                tokensHomeInMatch = tokensHome,
            )
        }
    }

    private fun recordLocalVsBotsResult(state: LudoGameState) {
        val matchKey = "local_$activeMatchId"
        if (!recordedMatches.add(matchKey)) return
        val humanSeat = state.seats.firstOrNull { it.isActiveSeat && !it.isBot }?.seatIndex ?: 0
        val won = state.winnerSeat == humanSeat
        val tokensHome = state.tokensForSeat(humanSeat).count { it == 56 }
        val captures = state.localCapturesBySeat.getOrElse(humanSeat) { 0 }
        viewModelScope.launch {
            repository.recordMatchStats(
                won = won,
                capturesInMatch = captures,
                tokensHomeInMatch = tokensHome,
            )
        }
    }

    private fun detachOnlineRoom() {
        val oldCode = _activeOnlineRoomCode.value
        roomJob?.cancel()
        voiceJob?.cancel()
        roomJob = null
        voiceJob = null
        voiceChatEngine.stopCapturing()
        if (oldCode != null && _voiceUi.value.isMicEnabled) {
            viewModelScope.launch {
                voiceRepository.clearVoiceStream(oldCode)
            }
        }
        _voiceUi.value = VoiceUiState(isSpeakerMuted = _voiceUi.value.isSpeakerMuted)
        _activeOnlineRoomCode.value = null
        _activeRoom.value = null
        previousOnlineState = null
    }

    override fun onCleared() {
        super.onCleared()
        roomJob?.cancel()
        voiceJob?.cancel()
        botTurnJob?.cancel()
        voiceChatEngine.release()
    }

    private companion object {
        const val TAG = "MainAppVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
