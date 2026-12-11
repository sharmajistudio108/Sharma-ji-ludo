package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ludo.LudoBoardGeometry
import com.example.ludo.LudoEngine
import com.example.ludo.LudoGameState
import com.example.ludo.TurnPhase
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "LudoAiCoachVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiResponseState {
    data object Idle : AiResponseState
    data object Loading : AiResponseState
    data class Streaming(val text: String) : AiResponseState
    data class Success(val text: String) : AiResponseState
    data class Error(val message: String) : AiResponseState
}

data class CoachChatMessage(
    val id: Long,
    val isFromUser: Boolean,
    val text: String,
)

class LudoAiCoachViewModel : ViewModel() {

    private val coachSystemInstruction: Content by lazy {
        content {
            text(
                "You are Sharma Ji Ludo Coach, an expert, friendly Ludo strategist. " +
                    "Give concise, practical Ludo tactical advice (safe stars, capturing risks, " +
                    "spreading tokens vs racing home, exact roll rules). Keep replies crisp, " +
                    "energetic, and under 120 words unless asked for details."
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = coachSystemInstruction,
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val _coachState = MutableStateFlow<AiResponseState>(AiResponseState.Idle)
    val coachState: StateFlow<AiResponseState> = _coachState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<CoachChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<CoachChatMessage>> = _chatMessages.asStateFlow()

    private val history = mutableListOf<Content>()
    private var nextMessageId = 1L

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun analyzeBoardState(gameState: LudoGameState) {
        val boardSummary = buildBoardPrompt(gameState)
        sendCoachPrompt(
            displayQuestion = "Analyze my current Ludo board & suggest the smartest move!",
            promptText = boardSummary,
        )
    }

    fun askCoach(question: String, currentGameState: LudoGameState? = null) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        val fullPrompt = if (currentGameState != null && !currentGameState.isFinished) {
            "${buildBoardPrompt(currentGameState)}\n\nPlayer asks: $clean"
        } else {
            clean
        }
        sendCoachPrompt(displayQuestion = clean, promptText = fullPrompt)
    }

    private fun sendCoachPrompt(displayQuestion: String, promptText: String) {
        if (_coachState.value is AiResponseState.Loading || _coachState.value is AiResponseState.Streaming) {
            return
        }
        val userMsg = CoachChatMessage(id = nextMessageId++, isFromUser = true, text = displayQuestion)
        _chatMessages.value = _chatMessages.value + userMsg

        viewModelScope.launch {
            _coachState.value = AiResponseState.Loading
            try {
                val replyText = runWithFallback { model ->
                    val chat = model.startChat(history = history.toList())
                    val accumulated = StringBuilder()
                    chat.sendMessageStream(promptText).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            _coachState.value = AiResponseState.Streaming(accumulated.toString())
                        }
                    }
                    accumulated.toString()
                }

                if (replyText.isNotBlank()) {
                    history.add(content("user") { text(promptText) })
                    history.add(content("model") { text(replyText) })
                    if (history.size > 12) {
                        history.removeAt(0)
                        history.removeAt(0)
                    }
                    _chatMessages.value = _chatMessages.value + CoachChatMessage(
                        id = nextMessageId++,
                        isFromUser = false,
                        text = replyText,
                    )
                    _coachState.value = AiResponseState.Success(replyText)
                } else {
                    _coachState.value = AiResponseState.Error("Gemini returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out after fallback attempt", e)
                _coachState.value = AiResponseState.Error("Coach timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini AI Coach failed", e)
                _coachState.value = AiResponseState.Error(
                    e.localizedMessage ?: "Unable to reach Gemini Coach."
                )
            }
        }
    }

    fun clearError() {
        if (_coachState.value is AiResponseState.Error) {
            _coachState.value = AiResponseState.Idle
        }
    }

    private fun buildBoardPrompt(state: LudoGameState): String {
        val activeSeat = state.seatConfig(state.currentTurnSeat)
        val legal = if (state.turnPhase == TurnPhase.MOVE) {
            LudoEngine.legalTokensForMove(state, state.currentTurnSeat, state.diceValue)
        } else emptyList()

        return buildString {
            appendLine("Live Ludo Board Snapshot:")
            appendLine("Turn: ${activeSeat.name} (${activeSeat.color.label}), Phase: ${state.turnPhase.name}, Dice: ${state.diceValue}")
            if (legal.isNotEmpty()) {
                appendLine("Legal movable tokens for ${activeSeat.color.label}: ${legal.joinToString { "Token #${it + 1}" }}")
            }
            for (seatIdx in 0..3) {
                val seat = state.seatConfig(seatIdx)
                if (!seat.isActiveSeat) continue
                val tokens = state.tokensForSeat(seatIdx).mapIndexed { idx, rel ->
                    val safeTag = if (rel in 0..55 && LudoBoardGeometry.isSafePosition(seatIdx, rel)) " [SAFE]" else ""
                    val desc = when {
                        rel < 0 -> "Base"
                        rel == 56 -> "Home(56)"
                        else -> "Step $rel/56$safeTag"
                    }
                    "T${idx + 1}:$desc"
                }
                appendLine("- ${seat.name} (${seat.color.label}): ${tokens.joinToString(", ")}")
            }
            append("Recommend the best strategy or exact token choice right now.")
        }
    }
}
