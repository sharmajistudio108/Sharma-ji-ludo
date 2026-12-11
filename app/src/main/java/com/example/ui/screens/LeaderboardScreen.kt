package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LeaderboardEntry
import com.example.ui.components.RoyalAvatarBadge
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalNavyElevated
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.WarmIvory
import com.example.viewmodel.UiState

@Composable
fun LeaderboardScreen(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUserId: String,
) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(32.dp),
                    )
                    Column {
                        Text(
                            text = "Royal Leaderboard",
                            style = MaterialTheme.typography.headlineMedium,
                            color = SaffronGoldLight,
                        )
                        Text(
                            text = "Live rankings from real online & bot arena matches",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftSlate,
                        )
                    }
                }
            }

            when (leaderboardState) {
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = SaffronGold)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = RoyalNavyCard),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = leaderboardState.message,
                                color = WarmIvory,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val entries = leaderboardState.data
                    if (entries.isEmpty()) {
                        item {
                            Surface(
                                color = RoyalNavyCard,
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MilitaryTech,
                                        contentDescription = null,
                                        tint = SaffronGold,
                                        modifier = Modifier.size(48.dp),
                                    )
                                    Text(
                                        text = "No Ranked Matches Yet",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = WarmIvory,
                                    )
                                    Text(
                                        text = "Play online with friends or defeat Smart Bots to climb the live leaderboard!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SoftSlate,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(entries, key = { _, item -> item.userId }) { index, entry ->
                            val rank = index + 1
                            val isMe = entry.userId == currentUserId
                            val accent = when (rank) {
                                1 -> SaffronGold
                                2 -> Color(0xFFD8DEE9)
                                3 -> Color(0xFFE08D55)
                                else -> listOf(LudoRed, LudoGreen, LudoBlue)[index % 3]
                            }

                            AnimatedVisibility(
                                visible = visible,
                                enter = fadeIn(tween(260 + (index.coerceAtMost(8) * 45))) +
                                    slideInVertically(tween(260 + (index.coerceAtMost(8) * 45))) { 20 },
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isMe) RoyalNavyElevated else RoyalNavyCard,
                                    ),
                                    border = BorderStroke(
                                        width = if (isMe || rank <= 3) 1.5.dp else 1.dp,
                                        color = if (isMe) SaffronGold else accent.copy(alpha = 0.45f),
                                    ),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            color = accent.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.size(38.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "#$rank",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = accent,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }

                                        RoyalAvatarBadge(
                                            avatarKey = entry.avatarKey,
                                            accentColor = accent,
                                            size = 38.dp,
                                        )

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.displayName + if (isMe) " (You)" else "",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = WarmIvory,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${entry.wins} Wins • ${entry.matchesPlayed} Matches • ${entry.tokensCaptured} Captures",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SoftSlate,
                                            )
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "${entry.rating}",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = SaffronGoldLight,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = "PTS",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SoftSlate,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
