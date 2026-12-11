package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LocalAudioSettings
import com.example.data.UserProfile
import com.example.ludo.PlayerColor
import com.example.ui.components.RoyalAvatarBadge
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

@Composable
fun HomeScreen(
    profile: UserProfile?,
    audioSettings: LocalAudioSettings,
    onToggleSound: () -> Unit,
    onOpenFriendsLobby: () -> Unit,
    onStartVsBots: (playerCount: Int) -> Unit,
    onStartPassAndPlay: (playerCount: Int, names: List<String>) -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAiCoach: () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    var showBotSetup by remember { mutableStateOf(false) }
    var showPassPlaySetup by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { visible = true }

    val pulseTransition = rememberInfiniteTransition(label = "home_logo_pulse")
    val glowScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_scale",
    )

    val userColor = PlayerColor.fromNameOrDefault(profile?.preferredColor ?: "RED")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(RoyalNavyDeep, RoyalNavy, Color(0xFF0A132C))
                )
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                // Top Profile & Sound Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        color = RoyalNavyCard,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_profile_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RoyalAvatarBadge(
                                avatarKey = profile?.avatarKey ?: "crown",
                                accentColor = userColor.primary,
                                size = 34.dp,
                            )
                            Column {
                                Text(
                                    text = profile?.displayName?.ifBlank { "Player" } ?: "Player",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WarmIvory,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Tap to customize",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SaffronGoldLight,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onOpenLeaderboard,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(RoyalNavyCard)
                                .testTag("home_leaderboard_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Open Leaderboard",
                                tint = SaffronGold,
                            )
                        }
                        IconButton(
                            onClick = onToggleSound,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(RoyalNavyCard)
                                .testTag("home_sound_toggle"),
                        ) {
                            Icon(
                                imageVector = if (audioSettings.soundEnabled) {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                },
                                contentDescription = "Toggle Sound Effects",
                                tint = if (audioSettings.soundEnabled) OnlineEmerald else SoftSlate,
                            )
                        }
                    }
                }
            }

            item {
                // Hero Banner featuring 1st User Image (Sharma Ji Home Logo)
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { -30 },
                ) {
                    Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = RoyalNavyCard),
                        border = BorderStroke(1.5.dp, SaffronGold.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            SaffronGold.copy(alpha = 0.18f),
                                            RoyalNavyCard,
                                        )
                                    )
                                )
                                .padding(20.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(168.dp)
                                            .scale(glowScale)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    listOf(SaffronGold.copy(alpha = 0.42f), Color.Transparent)
                                                )
                                            )
                                    )
                                    Image(
                                        painter = painterResource(id = R.drawable.sharma_ji_home_logo),
                                        contentDescription = "Sharma Ji Official Home Emblem",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(144.dp)
                                            .clip(CircleShape)
                                            .border(3.dp, SaffronGold, CircleShape),
                                    )
                                }

                                Text(
                                    text = "SHARMA JI LUDO",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = SaffronGoldLight,
                                )
                                Surface(
                                    color = OnlineEmerald.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, OnlineEmerald.copy(alpha = 0.45f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = null,
                                            tint = OnlineEmerald,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Real-Time Online Sync + Voice Chat Ready",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = WarmIvory,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "CHOOSE GAME MODE",
                    style = MaterialTheme.typography.labelLarge,
                    color = SaffronGoldLight,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(520)) + slideInVertically(tween(520)) { 30 },
                ) {
                    ModeActionCard(
                        title = "Play Online with Friends",
                        subtitle = "Create or join a room code • Live Voice Chat & real-time turns",
                        badge = "ONLINE + VOICE",
                        accent = LudoGreen,
                        icon = Icons.Rounded.Groups,
                        testTag = "play_online_friends_card",
                        onClick = onOpenFriendsLobby,
                    )
                }
            }

            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(620)) + slideInVertically(tween(620)) { 40 },
                ) {
                    ModeActionCard(
                        title = "Play Offline vs Smart Bots",
                        subtitle = "Zero internet needed • Challenge intelligent AI opponents",
                        badge = "OFFLINE SOLO",
                        accent = LudoBlue,
                        icon = Icons.Rounded.SmartToy,
                        testTag = "play_vs_bots_card",
                        onClick = { showBotSetup = true },
                    )
                }
            }

            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(720)) + slideInVertically(tween(720)) { 50 },
                ) {
                    ModeActionCard(
                        title = "Pass & Play (Local Friends)",
                        subtitle = "2 to 4 players on one phone • Classic board & cheers",
                        badge = "OFFLINE PARTY",
                        accent = LudoRed,
                        icon = Icons.Rounded.People,
                        testTag = "play_pass_and_play_card",
                        onClick = { showPassPlaySetup = true },
                    )
                }
            }

            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(800)) + slideInVertically(tween(800)) { 55 },
                ) {
                    ModeActionCard(
                        title = "Gemini AI Ludo Coach",
                        subtitle = "Real-time strategy tips, safe star tactics & rule Q&A",
                        badge = "GEMINI AI STRATEGY",
                        accent = SaffronGold,
                        icon = Icons.Rounded.AutoAwesome,
                        testTag = "open_ai_coach_card",
                        onClick = onOpenAiCoach,
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showBotSetup) {
        var playerCount by remember { mutableIntStateOf(4) }
        AlertDialog(
            onDismissRequest = { showBotSetup = false },
            containerColor = RoyalNavyCard,
            title = { Text("Offline vs Smart Bots", color = SaffronGoldLight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Select total players on the board (you + AI bots):",
                        color = SoftSlate,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 4).forEach { count ->
                            FilterChip(
                                selected = playerCount == count,
                                onClick = { playerCount = count },
                                label = { Text("$count Players") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SaffronGold,
                                    selectedLabelColor = RoyalNavyDeep,
                                ),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBotSetup = false
                        onStartVsBots(playerCount)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = RoyalNavyDeep),
                    modifier = Modifier.testTag("confirm_bots_start"),
                ) {
                    Icon(Icons.Rounded.Casino, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Start Match")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBotSetup = false }) {
                    Text("Cancel", color = SoftSlate)
                }
            },
        )
    }

    if (showPassPlaySetup) {
        var playerCount by remember { mutableIntStateOf(2) }
        val names = remember {
            mutableStateListOf(
                profile?.displayName?.ifBlank { "Player 1" } ?: "Player 1",
                "Player 2",
                "Player 3",
                "Player 4",
            )
        }
        AlertDialog(
            onDismissRequest = { showPassPlaySetup = false },
            containerColor = RoyalNavyCard,
            title = { Text("Pass & Play Setup", color = SaffronGoldLight) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 4).forEach { count ->
                            FilterChip(
                                selected = playerCount == count,
                                onClick = { playerCount = count },
                                label = { Text("$count Players") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SaffronGold,
                                    selectedLabelColor = RoyalNavyDeep,
                                ),
                            )
                        }
                    }
                    for (i in 0 until playerCount) {
                        val colorLabel = when {
                            playerCount == 2 && i == 1 -> LudoYellow
                            i == 0 -> LudoRed
                            i == 1 -> LudoGreen
                            i == 2 -> LudoYellow
                            else -> LudoBlue
                        }
                        OutlinedTextField(
                            value = names[i],
                            onValueChange = { names[i] = it.take(20) },
                            singleLine = true,
                            label = { Text("Player ${i + 1} Name", color = colorLabel) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPassPlaySetup = false
                        onStartPassAndPlay(playerCount, names.take(playerCount))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = RoyalNavyDeep),
                    modifier = Modifier.testTag("confirm_pass_play_start"),
                ) {
                    Text("Play Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPassPlaySetup = false }) {
                    Text("Cancel", color = SoftSlate)
                }
            },
        )
    }
}

@Composable
private fun ModeActionCard(
    title: String,
    subtitle: String,
    badge: String,
    accent: Color,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = RoyalNavyElevated),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = accent.copy(alpha = 0.2f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    color = accent.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = WarmIvory,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftSlate,
                )
            }
        }
    }
}
