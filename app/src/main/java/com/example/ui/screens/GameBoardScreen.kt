package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ludo.BoardCoord
import com.example.ludo.GameMode
import com.example.ludo.LudoBoardGeometry
import com.example.ludo.LudoEngine
import com.example.ludo.LudoGameState
import com.example.ludo.LudoSeatConfig
import com.example.ludo.PlayerColor
import com.example.ludo.TurnPhase
import com.example.ui.components.AnimatedLudoDie
import com.example.ui.components.RoyalAvatarBadge
import com.example.ui.components.VictoryConfettiOverlay
import com.example.ui.theme.BoardCream
import com.example.ui.theme.BoardGridBorder
import com.example.ui.theme.BoardSafeTile
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalNavyElevated
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.WarmIvory
import com.example.viewmodel.VoiceUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameBoardScreen(
    gameState: LudoGameState?,
    currentUserId: String,
    isDiceRolling: Boolean,
    soundEnabled: Boolean,
    voiceUi: VoiceUiState,
    onRollDice: () -> Unit,
    onMoveToken: (Int) -> Unit,
    onToggleSound: () -> Unit,
    onToggleMic: (hasPermission: Boolean) -> Unit,
    onToggleSpeakerMute: () -> Unit,
    onReplayVictoryTune: () -> Unit,
    onOpenAiCoach: () -> Unit,
    onExitBoard: () -> Unit,
) {
    BackHandler(onBack = onExitBoard)

    if (gameState == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(RoyalNavyDeep),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("No active match", color = WarmIvory, style = MaterialTheme.typography.titleLarge)
                Button(onClick = onExitBoard) { Text("Back to Home") }
            }
        }
        return
    }

    val context = LocalContext.current
    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPerm = granted
        onToggleMic(granted)
    }

    val activeSeat = gameState.seatConfig(gameState.currentTurnSeat)
    val canLocalControlTurn = when (gameState.mode) {
        GameMode.PASS_AND_PLAY -> true
        GameMode.VS_BOTS -> !activeSeat.isBot
        GameMode.ONLINE_FRIENDS -> activeSeat.uid == currentUserId
    }
    val legalTokens = if (canLocalControlTurn && gameState.turnPhase == TurnPhase.MOVE && !gameState.isFinished) {
        LudoEngine.legalTokensForMove(gameState, gameState.currentTurnSeat, gameState.diceValue)
    } else {
        emptyList()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(RoyalNavyDeep, RoyalNavy, Color(0xFF0A142D)))
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Game Board Header featuring the 2nd User Image (Sharma Ji Board Logo)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onExitBoard,
                    modifier = Modifier.size(48.dp).testTag("board_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Leave Match", tint = WarmIvory)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(RoyalNavyCard)
                        .border(1.dp, SaffronGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.sharma_ji_board_logo),
                        contentDescription = "Sharma Ji Board Crest",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 64.dp, height = 34.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Column {
                        Text(
                            text = if (gameState.roomCode != null) "ROOM #${gameState.roomCode}" else "LUDO ARENA",
                            style = MaterialTheme.typography.labelLarge,
                            color = SaffronGoldLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when (gameState.mode) {
                                GameMode.ONLINE_FRIENDS -> "Online Sync"
                                GameMode.VS_BOTS -> "Offline vs Bots"
                                GameMode.PASS_AND_PLAY -> "Pass & Play"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenAiCoach,
                        modifier = Modifier.size(48.dp).testTag("board_ai_coach_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Ask Gemini Ludo Coach",
                            tint = SaffronGold,
                        )
                    }
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.size(48.dp).testTag("board_sound_button"),
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Toggle Sound",
                            tint = if (soundEnabled) OnlineEmerald else SoftSlate,
                        )
                    }
                }
            }

            // Top Row Player Cards (RED & GREEN)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SeatHudCard(
                    seat = gameState.seatConfig(0),
                    tokens = gameState.tokensForSeat(0),
                    isCurrentTurn = gameState.currentTurnSeat == 0 && !gameState.isFinished,
                    voiceStream = voiceUi.activeSpeakers[gameState.seatConfig(0).uid],
                    modifier = Modifier.weight(1f),
                )
                SeatHudCard(
                    seat = gameState.seatConfig(1),
                    tokens = gameState.tokensForSeat(1),
                    isCurrentTurn = gameState.currentTurnSeat == 1 && !gameState.isFinished,
                    voiceStream = voiceUi.activeSpeakers[gameState.seatConfig(1).uid],
                    modifier = Modifier.weight(1f),
                )
            }

            // 15x15 Ludo Board with 2nd User Image embedded in Center Home Crest
            LudoBoardCanvas(
                gameState = gameState,
                legalTokens = legalTokens,
                onTokenClick = onMoveToken,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .aspectRatio(1f),
            )

            // Bottom Row Player Cards (BLUE & YELLOW matching bottom-left & bottom-right corners)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SeatHudCard(
                    seat = gameState.seatConfig(3),
                    tokens = gameState.tokensForSeat(3),
                    isCurrentTurn = gameState.currentTurnSeat == 3 && !gameState.isFinished,
                    voiceStream = voiceUi.activeSpeakers[gameState.seatConfig(3).uid],
                    modifier = Modifier.weight(1f),
                )
                SeatHudCard(
                    seat = gameState.seatConfig(2),
                    tokens = gameState.tokensForSeat(2),
                    isCurrentTurn = gameState.currentTurnSeat == 2 && !gameState.isFinished,
                    voiceStream = voiceUi.activeSpeakers[gameState.seatConfig(2).uid],
                    modifier = Modifier.weight(1f),
                )
            }

            // Voice Chat Strip for Online Friends
            if (gameState.mode == GameMode.ONLINE_FRIENDS) {
                val activeSpeakerNames = voiceUi.activeSpeakers.values
                    .filter { it.speaking }
                    .joinToString(", ") { it.speakerName }

                Surface(
                    color = RoyalNavyCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, OnlineEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (voiceUi.isMicEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                contentDescription = null,
                                tint = if (voiceUi.isMicEnabled) OnlineEmerald else SoftSlate,
                            )
                            Text(
                                text = when {
                                    activeSpeakerNames.isNotBlank() -> "Speaking: $activeSpeakerNames"
                                    voiceUi.isMicEnabled -> "Voice Chat Live (Mic On)"
                                    else -> "Voice Chat Ready (Tap Mic)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarmIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    if (hasAudioPerm) {
                                        onToggleMic(true)
                                    } else {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                modifier = Modifier.size(48.dp).testTag("board_mic_button"),
                            ) {
                                Icon(
                                    imageVector = if (voiceUi.isMicEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                    contentDescription = "Toggle Voice Mic",
                                    tint = if (voiceUi.isMicEnabled) OnlineEmerald else SoftSlate,
                                )
                            }
                            IconButton(
                                onClick = onToggleSpeakerMute,
                                modifier = Modifier.size(48.dp).testTag("board_speaker_button"),
                            ) {
                                Icon(
                                    imageVector = if (voiceUi.isSpeakerMuted) Icons.Rounded.HeadsetOff else Icons.Rounded.Headset,
                                    contentDescription = "Mute Remote Voice Audio",
                                    tint = if (voiceUi.isSpeakerMuted) SoftSlate else SaffronGoldLight,
                                )
                            }
                        }
                    }
                }
            }

            // Dice & Live Turn Console
            Card(
                colors = CardDefaults.cardColors(containerColor = RoyalNavyElevated),
                border = BorderStroke(1.5.dp, activeSeat.color.primary.copy(alpha = 0.7f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (gameState.isFinished) {
                                "Winner: ${gameState.seatConfig(gameState.winnerSeat).name}!"
                            } else {
                                "${activeSeat.name}'s Turn"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = activeSeat.color.primary,
                        )
                        Text(
                            text = gameState.lastEvent,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WarmIvory,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (canLocalControlTurn && !gameState.isFinished) {
                            Text(
                                text = if (gameState.turnPhase == TurnPhase.ROLL) {
                                    "Tap the die to roll!"
                                } else {
                                    "Tap a glowing ${activeSeat.color.label} token to move ${gameState.diceValue}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SaffronGoldLight,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    AnimatedLudoDie(
                        value = gameState.diceValue,
                        isRolling = isDiceRolling,
                        isEnabled = canLocalControlTurn && gameState.turnPhase == TurnPhase.ROLL && !gameState.isFinished,
                        seatColor = activeSeat.color,
                        onClick = onRollDice,
                    )
                }
            }
        }

        // Victory Celebration Overlay + Cheer & Victory Tune
        AnimatedVisibility(
            visible = gameState.isFinished,
            enter = fadeIn(tween(350)) + scaleIn(tween(350), initialScale = 0.88f),
        ) {
            val winner = gameState.seatConfig(gameState.winnerSeat)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(RoyalNavyDeep.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center,
            ) {
                VictoryConfettiOverlay()

                Card(
                    colors = CardDefaults.cardColors(containerColor = RoyalNavyCard),
                    border = BorderStroke(2.dp, SaffronGold),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Victory Trophy",
                            tint = SaffronGold,
                            modifier = Modifier.size(64.dp),
                        )
                        Text(
                            text = "VICTORY!",
                            style = MaterialTheme.typography.displaySmall,
                            color = SaffronGoldLight,
                        )
                        RoyalAvatarBadge(
                            avatarKey = winner.avatarKey,
                            accentColor = winner.color.primary,
                            size = 64.dp,
                            isSpeaking = true,
                            speakingRms = 60,
                        )
                        Text(
                            text = "${winner.name} (${winner.color.label}) Won!",
                            style = MaterialTheme.typography.headlineSmall,
                            color = WarmIvory,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "All 4 royal tokens reached Home safely!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftSlate,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedButton(
                                onClick = onReplayVictoryTune,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Celebration, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cheer!")
                            }
                            Button(
                                onClick = onExitBoard,
                                colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = RoyalNavyDeep),
                                modifier = Modifier.weight(1f).testTag("victory_done_button"),
                            ) {
                                Text("Continue", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeatHudCard(
    seat: LudoSeatConfig,
    tokens: List<Int>,
    isCurrentTurn: Boolean,
    voiceStream: com.example.data.VoiceStream?,
    modifier: Modifier = Modifier,
) {
    val homeCount = tokens.count { it == 56 }
    Surface(
        color = if (!seat.isActiveSeat) {
            RoyalNavyCard.copy(alpha = 0.4f)
        } else if (isCurrentTurn) {
            RoyalNavyElevated
        } else {
            RoyalNavyCard
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isCurrentTurn) 2.dp else 1.dp,
            color = if (isCurrentTurn) seat.color.primary else seat.color.primary.copy(alpha = 0.25f),
        ),
        modifier = modifier.alpha(if (seat.isActiveSeat) 1f else 0.45f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoyalAvatarBadge(
                avatarKey = seat.avatarKey,
                accentColor = seat.color.primary,
                size = 32.dp,
                isSpeaking = voiceStream?.speaking == true,
                speakingRms = voiceStream?.rms?.toInt() ?: 0,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (seat.isActiveSeat) seat.name else "Empty",
                    style = MaterialTheme.typography.labelLarge,
                    color = WarmIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (seat.isActiveSeat) "Home: $homeCount/4" else seat.color.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = seat.color.primary,
                )
            }
        }
    }
}

@Composable
private fun LudoBoardCanvas(
    gameState: LudoGameState,
    legalTokens: List<Int>,
    onTokenClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseTransition = rememberInfiniteTransition(label = "legal_token_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "token_pulse",
    )

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(BoardCream)
            .border(3.dp, SaffronGold, RoundedCornerShape(18.dp)),
    ) {
        val boardPx = constraints.maxWidth.toFloat()
        val cellPx = boardPx / 15f
        val density = LocalDensity.current

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = size.width / 15f

            // Fill cream base
            drawRect(color = BoardCream)

            // Draw 52 outer track cells & 4 home stretches
            for (r in 0..14) {
                for (c in 0..14) {
                    val inTopLeft = c < 6 && r < 6
                    val inTopRight = c >= 9 && r < 6
                    val inBottomRight = c >= 9 && r >= 9
                    val inBottomLeft = c < 6 && r >= 9
                    val inCenter = c in 6..8 && r in 6..8
                    if (inTopLeft || inTopRight || inBottomRight || inBottomLeft || inCenter) continue

                    val cellColor = when {
                        r == 7 && c in 1..5 -> LudoRed.copy(alpha = 0.85f)
                        c == 1 && r == 6 -> LudoRed.copy(alpha = 0.85f)
                        c == 7 && r in 1..5 -> LudoGreen.copy(alpha = 0.85f)
                        c == 8 && r == 1 -> LudoGreen.copy(alpha = 0.85f)
                        r == 7 && c in 9..13 -> LudoYellow.copy(alpha = 0.88f)
                        c == 13 && r == 8 -> LudoYellow.copy(alpha = 0.88f)
                        c == 7 && r in 9..13 -> LudoBlue.copy(alpha = 0.85f)
                        c == 6 && r == 13 -> LudoBlue.copy(alpha = 0.85f)
                        else -> BoardCream
                    }
                    drawRect(
                        color = cellColor,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell),
                    )
                    drawRect(
                        color = BoardGridBorder,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell),
                        style = Stroke(width = 1.2f),
                    )
                }
            }

            // Draw star icons on the 4 star safe tiles + 4 start squares
            LudoBoardGeometry.STAR_GLOBAL_INDICES.forEach { globalIdx ->
                val (c, r) = LudoBoardGeometry.OUTER_TRACK[globalIdx]
                drawRect(
                    color = BoardSafeTile,
                    topLeft = Offset(c * cell + 1.5f, r * cell + 1.5f),
                    size = Size(cell - 3f, cell - 3f),
                )
                drawStar(
                    center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                    outerRadius = cell * 0.34f,
                    color = RoyalNavyElevated.copy(alpha = 0.72f),
                )
            }
            // White star accents on start squares
            listOf(1 to 6, 8 to 1, 13 to 8, 6 to 13).forEach { (c, r) ->
                drawStar(
                    center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                    outerRadius = cell * 0.30f,
                    color = Color.White.copy(alpha = 0.92f),
                )
            }

            // Draw 4 corner base yards
            drawCornerYard(0, 0, LudoRed, cell)
            drawCornerYard(9, 0, LudoGreen, cell)
            drawCornerYard(9, 9, LudoYellow, cell)
            drawCornerYard(0, 9, LudoBlue, cell)

            // Draw Center Home Triangles (6..9, 6..9)
            val cx = 7.5f * cell
            val cy = 7.5f * cell
            val left = 6f * cell
            val right = 9f * cell
            val top = 6f * cell
            val bottom = 9f * cell

            drawTriangle(Offset(left, top), Offset(left, bottom), Offset(cx, cy), LudoRed)
            drawTriangle(Offset(left, top), Offset(right, top), Offset(cx, cy), LudoGreen)
            drawTriangle(Offset(right, top), Offset(right, bottom), Offset(cx, cy), LudoYellow)
            drawTriangle(Offset(left, bottom), Offset(right, bottom), Offset(cx, cy), LudoBlue)
            drawRect(
                color = RoyalNavyDeep,
                topLeft = Offset(left, top),
                size = Size(3f * cell, 3f * cell),
                style = Stroke(width = 2.5f),
            )
        }

        // 2nd User Image (Sharma Ji Board Logo) framed cleanly in the Center Home Crest!
        val centerBadgeSizeDp = with(density) { (cellPx * 2.15f).toDp() }
        Image(
            painter = painterResource(id = R.drawable.sharma_ji_board_logo),
            contentDescription = "Sharma Ji Center Board Crest",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .align(Alignment.Center)
                .size(centerBadgeSizeDp)
                .clip(CircleShape)
                .border(2.dp, SaffronGold, CircleShape),
        )

        // Group overlapping tokens on the same cell so they fan out cleanly
        val activeTokens = buildList {
            for (seat in 0..3) {
                if (!gameState.seatConfig(seat).isActiveSeat) continue
                for (tokIdx in 0..3) {
                    val relPos = gameState.tokensForSeat(seat)[tokIdx]
                    val coord = LudoBoardGeometry.coordForToken(seat, tokIdx, relPos)
                    add(Triple(seat, tokIdx, coord))
                }
            }
        }
        val groupedBySpot = activeTokens.groupBy { (_, _, coord) ->
            "${(coord.col * 10).roundToInt()}_${(coord.row * 10).roundToInt()}"
        }

        val tokenSizePx = cellPx * 0.72f
        val tokenSizeDp = with(density) { tokenSizePx.toDp() }

        activeTokens.forEach { (seat, tokIdx, baseCoord) ->
            val spotKey = "${(baseCoord.col * 10).roundToInt()}_${(baseCoord.row * 10).roundToInt()}"
            val group = groupedBySpot[spotKey].orEmpty()
            val idxInGroup = group.indexOfFirst { it.first == seat && it.second == tokIdx }.coerceAtLeast(0)
            val spreadOffset: BoardCoord = if (group.size <= 1) {
                baseCoord
            } else {
                val angle = (2.0 * PI * idxInGroup / group.size)
                BoardCoord(
                    col = baseCoord.col + (cos(angle) * 0.19f).toFloat(),
                    row = baseCoord.row + (sin(angle) * 0.19f).toFloat(),
                )
            }

            val animCol by animateFloatAsState(
                targetValue = spreadOffset.col,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                label = "tok_col_${seat}_$tokIdx",
            )
            val animRow by animateFloatAsState(
                targetValue = spreadOffset.row,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                label = "tok_row_${seat}_$tokIdx",
            )

            val isMovable = seat == gameState.currentTurnSeat && tokIdx in legalTokens
            val seatColor = PlayerColor.fromSeat(seat)
            val scaleFactor = if (group.size > 1 && !isMovable) 0.80f else 1f

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (animCol * cellPx - tokenSizePx / 2f).roundToInt(),
                            y = (animRow * cellPx - tokenSizePx / 2f).roundToInt(),
                        )
                    }
                    .size(tokenSizeDp)
                    .scale(if (isMovable) pulseScale else scaleFactor)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White, seatColor.primary, seatColor.dark)
                        )
                    )
                    .border(
                        width = if (isMovable) 3.dp else 2.dp,
                        color = if (isMovable) SaffronGoldLight else Color.White,
                        shape = CircleShape,
                    )
                    .clickable(enabled = isMovable) { onTokenClick(tokIdx) }
                    .testTag("token_${seat}_$tokIdx"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(tokenSizeDp * 0.42f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.85f))
                )
            }
        }
    }
}

private fun DrawScope.drawCornerYard(startCol: Int, startRow: Int, color: Color, cell: Float) {
    val left = startCol * cell
    val top = startRow * cell
    val yardSize = 6f * cell
    drawRect(color = color, topLeft = Offset(left, top), size = Size(yardSize, yardSize))
    drawRect(
        color = RoyalNavyDeep.copy(alpha = 0.4f),
        topLeft = Offset(left, top),
        size = Size(yardSize, yardSize),
        style = Stroke(width = 2f),
    )
    val pad = cell * 0.9f
    drawRoundRect(
        color = BoardCream,
        topLeft = Offset(left + pad, top + pad),
        size = Size(yardSize - 2 * pad, yardSize - 2 * pad),
        cornerRadius = CornerRadius(cell * 0.55f, cell * 0.55f),
    )
    val slotOffsets = listOf(
        1.8f to 1.8f,
        4.2f to 1.8f,
        1.8f to 4.2f,
        4.2f to 4.2f,
    )
    slotOffsets.forEach { (oc, or) ->
        drawCircle(
            color = color.copy(alpha = 0.25f),
            radius = cell * 0.54f,
            center = Offset((startCol + oc) * cell, (startRow + or) * cell),
        )
        drawCircle(
            color = color,
            radius = cell * 0.54f,
            center = Offset((startCol + oc) * cell, (startRow + or) * cell),
            style = Stroke(width = 2.5f),
        )
    }
}

private fun DrawScope.drawTriangle(p1: Offset, p2: Offset, p3: Offset, color: Color) {
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path = path, color = color)
    drawPath(path = path, color = Color.White.copy(alpha = 0.45f), style = Stroke(width = 1.5f))
}

private fun DrawScope.drawStar(center: Offset, outerRadius: Float, color: Color) {
    val innerRadius = outerRadius * 0.45f
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = -PI / 2.0 + i * PI / 5.0
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}
