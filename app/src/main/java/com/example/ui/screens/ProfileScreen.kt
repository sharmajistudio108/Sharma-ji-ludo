package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LeaderboardEntry
import com.example.data.LocalAudioSettings
import com.example.data.UserProfile
import com.example.ludo.PlayerColor
import com.example.ludo.RoyalAvatars
import com.example.ui.components.RoyalAvatarBadge
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalNavyElevated
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.WarmIvory

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    myStats: LeaderboardEntry?,
    audioSettings: LocalAudioSettings,
    onSaveProfile: (
        displayName: String,
        bio: String,
        avatarKey: String,
        preferredColor: PlayerColor,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
    ) -> Unit,
    onPreviewVictoryTune: () -> Unit,
    onSignOut: () -> Unit,
) {
    var displayName by remember(profile?.userId, profile?.displayName) {
        mutableStateOf(profile?.displayName.orEmpty().ifBlank { "Player" })
    }
    var bio by remember(profile?.userId, profile?.bio) {
        mutableStateOf(profile?.bio.orEmpty())
    }
    var selectedAvatar by remember(profile?.userId, profile?.avatarKey) {
        mutableStateOf(profile?.avatarKey.orEmpty().ifBlank { "crown" })
    }
    var selectedColor by remember(profile?.userId, profile?.preferredColor) {
        mutableStateOf(PlayerColor.fromNameOrDefault(profile?.preferredColor ?: "RED"))
    }
    var soundEnabled by remember(audioSettings.soundEnabled) {
        mutableStateOf(audioSettings.soundEnabled)
    }
    var hapticsEnabled by remember(audioSettings.hapticsEnabled) {
        mutableStateOf(audioSettings.hapticsEnabled)
    }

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
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(360)) + slideInVertically(tween(360)) { -20 },
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RoyalNavyCard),
                        border = BorderStroke(1.5.dp, selectedColor.primary.copy(alpha = 0.65f)),
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RoyalAvatarBadge(
                                avatarKey = selectedAvatar,
                                accentColor = selectedColor.primary,
                                size = 72.dp,
                            )
                            Text(
                                text = displayName.ifBlank { "Player" },
                                style = MaterialTheme.typography.headlineSmall,
                                color = WarmIvory,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                StatPill("Rating", "${myStats?.rating ?: 1000}")
                                StatPill("Wins", "${myStats?.wins ?: 0}")
                                StatPill("Matches", "${myStats?.matchesPlayed ?: 0}")
                                StatPill("Captures", "${myStats?.tokensCaptured ?: 0}")
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RoyalNavyCard),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text("Customize Player", style = MaterialTheme.typography.titleLarge, color = SaffronGoldLight)

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(30) },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                        )

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it.take(140) },
                            label = { Text("Player Tagline / Bio") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("profile_bio_input"),
                        )

                        Text("Royal Avatar", style = MaterialTheme.typography.labelLarge, color = SoftSlate)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(RoyalAvatars.all, key = { it.key }) { option ->
                                val selected = option.key == selectedAvatar
                                Surface(
                                    color = if (selected) SaffronGold.copy(alpha = 0.2f) else RoyalNavyElevated,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) SaffronGold else SoftSlate.copy(alpha = 0.25f),
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { selectedAvatar = option.key },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        RoyalAvatarBadge(
                                            avatarKey = option.key,
                                            accentColor = selectedColor.primary,
                                            size = 38.dp,
                                        )
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmIvory,
                                        )
                                    }
                                }
                            }
                        }

                        Text("Preferred Token Color", style = MaterialTheme.typography.labelLarge, color = SoftSlate)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            PlayerColor.entries.forEach { color ->
                                val selected = color == selectedColor
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(color.primary)
                                        .border(
                                            width = if (selected) 4.dp else 1.dp,
                                            color = if (selected) WarmIvory else ColorWhiteTransparent,
                                            shape = CircleShape,
                                        )
                                        .clickable { selectedColor = color }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RoyalNavyCard),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Audio & Feedback", style = MaterialTheme.typography.titleLarge, color = SaffronGoldLight)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Sound Effects & Victory Tunes", style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                Text("Dice rolls, captures, cheers & fanfare", style = MaterialTheme.typography.bodyMedium, color = SoftSlate)
                            }
                            Switch(checked = soundEnabled, onCheckedChange = { soundEnabled = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Haptic Vibrations", style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                                Text("Tactile buzz on rolls and captures", style = MaterialTheme.typography.bodyMedium, color = SoftSlate)
                            }
                            Switch(checked = hapticsEnabled, onCheckedChange = { hapticsEnabled = it })
                        }

                        OutlinedButton(
                            onClick = onPreviewVictoryTune,
                            modifier = Modifier.fillMaxWidth().testTag("preview_victory_tune_button"),
                        ) {
                            Icon(Icons.Rounded.Celebration, contentDescription = null, tint = SaffronGold)
                            Spacer(Modifier.width(8.dp))
                            Text("Preview Cheer & Victory Tune", color = SaffronGoldLight)
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onSaveProfile(
                            displayName,
                            bio,
                            selectedAvatar,
                            selectedColor,
                            soundEnabled,
                            hapticsEnabled,
                        )
                    },
                    enabled = displayName.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = RoyalNavyDeep),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_profile_button"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Profile & Preferences", fontWeight = FontWeight.Bold)
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = ErrorCrimson)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", color = ErrorCrimson, fontWeight = FontWeight.Bold)
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

private val ColorWhiteTransparent = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f)

@Composable
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = SaffronGoldLight, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = SoftSlate)
    }
}
