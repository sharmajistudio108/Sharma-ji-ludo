package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiResponseState
import com.example.ai.CoachChatMessage
import com.example.ludo.LudoGameState
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalNavyElevated
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.WarmIvory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LudoAiCoachSheet(
    coachState: AiResponseState,
    messages: List<CoachChatMessage>,
    activeGameState: LudoGameState?,
    onAnalyzeBoard: (LudoGameState) -> Unit,
    onAskQuestion: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var input by remember { mutableStateOf("") }
    val isBusy = coachState is AiResponseState.Loading || coachState is AiResponseState.Streaming

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = RoyalNavyCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(26.dp),
                    )
                    Column {
                        Text(
                            text = "Gemini Ludo Coach",
                            style = MaterialTheme.typography.titleLarge,
                            color = SaffronGoldLight,
                        )
                        Text(
                            text = "Real-time strategy, rules & live board tactics",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftSlate,
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close AI Coach", tint = SoftSlate)
                }
            }

            if (activeGameState != null && !activeGameState.isFinished) {
                Button(
                    onClick = { onAnalyzeBoard(activeGameState) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = RoyalNavyDeep),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ai_analyze_board_button"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Analyze Live Board & Best Move", fontWeight = FontWeight.Bold)
                }
            }

            val quickPrompts = listOf(
                "Best opening move?",
                "When to stay on Safe Star?",
                "How to beat Smart Bots?",
                "Explain 3-sixes rule",
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { prompt ->
                    AssistChip(
                        onClick = { if (!isBusy) onAskQuestion(prompt) },
                        label = { Text(prompt, color = WarmIvory) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = RoyalNavyElevated),
                        border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.35f)),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 320.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (messages.isEmpty() && coachState is AiResponseState.Idle) {
                    item {
                        Surface(
                            color = RoyalNavyElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Ask me anything about Ludo strategy, safe squares, or tap 'Analyze Live Board' during a match!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoftSlate,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isFromUser) Arrangement.End else Arrangement.Start,
                    ) {
                        Surface(
                            color = if (msg.isFromUser) SaffronGold else RoyalNavyElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(0.88f),
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isFromUser) RoyalNavyDeep else WarmIvory,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                if (coachState is AiResponseState.Streaming) {
                    item(key = "streaming_bubble") {
                        Surface(
                            color = RoyalNavyElevated,
                            border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(0.88f),
                        ) {
                            Text(
                                text = coachState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarmIvory,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                if (coachState is AiResponseState.Loading) {
                    item(key = "loading_indicator") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SaffronGold, strokeWidth = 2.dp)
                            Text("Gemini Coach is thinking...", style = MaterialTheme.typography.bodyMedium, color = SoftSlate)
                        }
                    }
                }

                if (coachState is AiResponseState.Error) {
                    item(key = "error_banner") {
                        Surface(
                            color = ErrorCrimson.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = coachState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarmIvory,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(300) },
                    placeholder = { Text("Ask Ludo strategy or rules...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ai_coach_input"),
                )
                IconButton(
                    onClick = {
                        val msg = input.trim()
                        if (msg.isNotEmpty() && !isBusy) {
                            input = ""
                            onAskQuestion(msg)
                        }
                    },
                    enabled = input.isNotBlank() && !isBusy,
                    modifier = Modifier
                        .size(50.dp)
                        .background(SaffronGold, RoundedCornerShape(14.dp))
                        .testTag("ai_coach_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Ask Gemini Coach",
                        tint = RoyalNavyDeep,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
