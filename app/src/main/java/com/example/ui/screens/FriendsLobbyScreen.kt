package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.GameRoom
import com.example.ludo.PlayerColor
import com.example.ui.components.RoyalAvatarBadge
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalNavyElevated
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.WarmIvory
import com.example.viewmodel.UiState
import com.example.viewmodel.VoiceUiState

@Composable
fun FriendsLobbyScreen(
    publicRoomsState: UiState<List<GameRoom>>,
    myRoomsState: UiState<List<GameRoom>>,
    onCreateRoom: (maxPlayers: Int, isPublic: Boolean) -> Unit,
    onJoinByCode: (String) -> Unit,
    onOpenRoom: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var roomCodeInput by remember { mutableStateOf("") }
    var maxPlayers by remember { mutableIntStateOf(4) }
    var isPublicRoom by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RoyalNavyDeep, RoyalNavy))),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp).testTag("friends_lobby_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = WarmIvory,
                        )
                    }
                    Column {
                        Text(
                            text = "Play with Friends",
                            style = MaterialTheme.typography.headlineSmall,
                            color = SaffronGoldLight,
                        )
                        Text(
                            text = "Real-time multiplayer rooms with live voice chat",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftSlate,
                        )
                    }
                }
            }

            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { 25 },
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RoyalNavyCard),
                        border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.4f)),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Create a Friend Room", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 4).forEach { count ->
                                    FilterChip(
                                        selected = maxPlayers == count,
                                        onClick = { maxPlayers = count },
                                        label = { Text("$count Players") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SaffronGold,
                                            selectedLabelColor = RoyalNavyDeep,
                                        ),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Public Lobby Visibility", style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                    Text(
                                        if (isPublicRoom) "Visible in Open Rooms + invite code" else "Private: invite code only",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SoftSlate,
                                    )
                                }
                                Switch(
                                    checked = isPublicRoom,
                                    onCheckedChange = { isPublicRoom = it },
                                )
                            }
                            Button(
                                onClick = { onCreateRoom(maxPlayers, isPublicRoom) },
                                colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = RoyalNavyDeep),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("create_room_button"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Create Room & Get Code", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RoyalNavyCard),
                    border = BorderStroke(1.dp, LudoGreen.copy(alpha = 0.4f)),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Join with Room Code", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = roomCodeInput,
                                onValueChange = { roomCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
                                singleLine = true,
                                placeholder = { Text("e.g. A7K92P") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("join_room_code_input"),
                            )
                            Button(
                                onClick = { onJoinByCode(roomCodeInput) },
                                enabled = roomCodeInput.length == 6,
                                colors = ButtonDefaults.buttonColors(containerColor = LudoGreen, contentColor = Color.White),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("join_room_button"),
                            ) {
                                Icon(Icons.Rounded.Login, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Join")
                            }
                        }
                    }
                }
            }

            // User's active rooms (resume waiting or playing matches)
            val myActive = (myRoomsState as? UiState.Success)?.data?.filter { it.status != "FINISHED" }.orEmpty()
            if (myActive.isNotEmpty()) {
                item {
                    Text("YOUR ACTIVE ROOMS", style = MaterialTheme.typography.labelLarge, color = SaffronGoldLight)
                }
                items(myActive, key = { "my_${it.roomCode}" }) { room ->
                    RoomListItemCard(
                        room = room,
                        actionLabel = if (room.status == "PLAYING") "Resume" else "Enter Lobby",
                        onClick = { onOpenRoom(room.roomCode) },
                    )
                }
            }

            item {
                Text("OPEN PUBLIC ROOMS", style = MaterialTheme.typography.labelLarge, color = SaffronGoldLight)
            }

            when (publicRoomsState) {
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = SaffronGold)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(publicRoomsState.message, color = SoftSlate, modifier = Modifier.padding(8.dp))
                    }
                }
                is UiState.Success -> {
                    val rooms = publicRoomsState.data
                    if (rooms.isEmpty()) {
                        item {
                            Surface(
                                color = RoyalNavyCard,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = null,
                                        tint = SoftSlate,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text(
                                        text = "No public rooms waiting right now",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WarmIvory,
                                    )
                                    Text(
                                        text = "Create a room above and share the 6-character code with your friends!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SoftSlate,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        items(rooms, key = { "pub_${it.roomCode}" }) { room ->
                            RoomListItemCard(
                                room = room,
                                actionLabel = "Join",
                                onClick = { onJoinByCode(room.roomCode) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomListItemCard(
    room: GameRoom,
    actionLabel: String,
    onClick: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RoyalNavyElevated),
        border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.3f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Room #${room.roomCode}",
                    style = MaterialTheme.typography.titleMedium,
                    color = SaffronGoldLight,
                )
                Text(
                    text = "${room.memberUids.size}/${room.maxPlayers} Players • ${room.status}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftSlate,
                )
            }
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = RoyalNavyDeep),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun RoomWaitingScreen(
    room: GameRoom?,
    currentUserId: String,
    voiceUi: VoiceUiState,
    onToggleMic: (hasPermission: Boolean) -> Unit,
    onStartMatch: () -> Unit,
    onLeaveRoom: () -> Unit,
    onCopiedMessage: (String) -> Unit,
) {
    BackHandler(onBack = onLeaveRoom)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RoyalNavyDeep, RoyalNavy)))
            .padding(20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (room == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SaffronGold)
            }
            return@Box
        }

        val isHost = room.hostId == currentUserId

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onLeaveRoom, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Leave Lobby", tint = WarmIvory)
                }
                Text("Friend Room Lobby", style = MaterialTheme.typography.titleLarge, color = SaffronGoldLight)
                IconButton(
                    onClick = {
                        if (hasAudioPerm) {
                            onToggleMic(true)
                        } else {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.size(48.dp).testTag("lobby_mic_button"),
                ) {
                    Icon(
                        imageVector = if (voiceUi.isMicEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = "Toggle Voice Chat Mic",
                        tint = if (voiceUi.isMicEnabled) OnlineEmerald else SoftSlate,
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = RoyalNavyCard),
                border = BorderStroke(1.5.dp, SaffronGold.copy(alpha = 0.6f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("SHARE ROOM CODE", style = MaterialTheme.typography.labelLarge, color = SoftSlate)
                    Text(
                        text = room.roomCode,
                        style = MaterialTheme.typography.displaySmall,
                        color = SaffronGoldLight,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(room.roomCode))
                                onCopiedMessage("Room code ${room.roomCode} copied!")
                            },
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my Sharma Ji Ludo room! Code: ${room.roomCode}",
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Invite Friends"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = RoyalNavyDeep),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Invite Friends")
                        }
                    }
                }
            }

            Text(
                text = "PLAYERS (${room.memberUids.size}/${room.maxPlayers})",
                style = MaterialTheme.typography.labelLarge,
                color = SaffronGoldLight,
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                for (seatIdx in 0..3) {
                    val uid = room.seatUids.getOrNull(seatIdx).orEmpty()
                    val name = room.seatNames.getOrNull(seatIdx).orEmpty()
                    val avatar = room.seatAvatars.getOrNull(seatIdx).orEmpty()
                    val seatColor = PlayerColor.fromSeat(seatIdx)
                    val voiceStream = voiceUi.activeSpeakers[uid]

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (uid.isNotBlank()) RoyalNavyElevated else RoyalNavyCard.copy(alpha = 0.55f),
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (uid.isNotBlank()) seatColor.primary.copy(alpha = 0.65f) else SoftSlate.copy(alpha = 0.2f),
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RoyalAvatarBadge(
                                avatarKey = avatar.ifBlank { "star" },
                                accentColor = if (uid.isNotBlank()) seatColor.primary else SoftSlate.copy(alpha = 0.3f),
                                size = 40.dp,
                                isSpeaking = voiceStream?.speaking == true,
                                speakingRms = voiceStream?.rms?.toInt() ?: 0,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uid.isNotBlank()) name else "Waiting for friend...",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (uid.isNotBlank()) WarmIvory else SoftSlate,
                                )
                                Text(
                                    text = "${seatColor.label} Corner" + if (uid == room.hostId) " • Host" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = seatColor.primary,
                                )
                            }
                            if (voiceStream?.speaking == true) {
                                Surface(
                                    color = OnlineEmerald.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        "Speaking",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnlineEmerald,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isHost) {
                Button(
                    onClick = onStartMatch,
                    enabled = room.memberUids.size >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = OnlineEmerald, contentColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_online_match_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (room.memberUids.size >= 2) "Start Ludo Match" else "Need at least 2 players",
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                Surface(
                    color = RoyalNavyCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Waiting for host to start the match...",
                        style = MaterialTheme.typography.titleMedium,
                        color = SaffronGoldLight,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}
