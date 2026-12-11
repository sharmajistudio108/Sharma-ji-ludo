package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.LudoAiCoachViewModel
import com.example.ai.configureAppCheck
import com.example.audio.SoundEffectsManager
import com.example.audio.VoiceChatEngine
import com.example.data.LudoRepository
import com.example.data.PreferencesRepository
import com.example.data.VoiceRepository
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.ui.components.LudoAiCoachSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FriendsLobbyScreen
import com.example.ui.screens.GameBoardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoomWaitingScreen
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SharmaJiLudoTheme
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.WarmIvory
import com.example.viewmodel.AppDestination
import com.example.viewmodel.MainAppViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            SharmaJiLudoTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val displayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Sharma Player"
            AuthenticatedAppShell(
                currentUserId = user.uid,
                defaultDisplayName = displayName,
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    defaultDisplayName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainAppViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainAppViewModel(
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName,
                    repository = LudoRepository(db),
                    voiceRepository = VoiceRepository(db),
                    preferencesRepository = PreferencesRepository(app),
                    soundEffects = SoundEffectsManager(app),
                    voiceChatEngine = VoiceChatEngine(),
                )
            }
        },
    )

    val coachViewModel: LudoAiCoachViewModel = viewModel(key = currentUserId)
    var showAiCoach by remember { mutableStateOf(false) }

    val destination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboard.collectAsStateWithLifecycle()
    val publicRoomsState by viewModel.publicWaitingRooms.collectAsStateWithLifecycle()
    val myRoomsState by viewModel.myRooms.collectAsStateWithLifecycle()
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val isDiceRolling by viewModel.isDiceRolling.collectAsStateWithLifecycle()
    val voiceUi by viewModel.voiceUi.collectAsStateWithLifecycle()
    val audioSettings by viewModel.localAudioSettings.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val coachState by coachViewModel.coachState.collectAsStateWithLifecycle()
    val coachMessages by coachViewModel.chatMessages.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val myLeaderboardEntry = (leaderboardState as? UiState.Success)?.data?.firstOrNull { it.userId == currentUserId }

    val showPrimaryNav = destination in setOf(
        AppDestination.HOME,
        AppDestination.FRIENDS_LOBBY,
        AppDestination.LEADERBOARD,
        AppDestination.PROFILE,
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = RoyalNavyDeep,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showPrimaryNav && !useNavRail) {
                    NavigationBar(containerColor = RoyalNavy) {
                        PrimaryNavItems.forEach { item ->
                            val selected = destination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.destination) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RoyalNavyDeep,
                                    selectedTextColor = SaffronGold,
                                    indicatorColor = SaffronGold,
                                    unselectedIconColor = SoftSlate,
                                    unselectedTextColor = SoftSlate,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showPrimaryNav && useNavRail) {
                    NavigationRail(containerColor = RoyalNavy) {
                        PrimaryNavItems.forEach { item ->
                            val selected = destination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.destination) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = RoyalNavyDeep,
                                    selectedTextColor = SaffronGold,
                                    indicatorColor = SaffronGold,
                                    unselectedIconColor = SoftSlate,
                                    unselectedTextColor = SoftSlate,
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Crossfade(
                        targetState = destination,
                        animationSpec = tween(240),
                        label = "destination_crossfade",
                    ) { dest ->
                        when (dest) {
                            AppDestination.HOME -> HomeScreen(
                                profile = profile,
                                audioSettings = audioSettings,
                                onToggleSound = { viewModel.toggleQuickSound() },
                                onOpenFriendsLobby = { viewModel.navigateTo(AppDestination.FRIENDS_LOBBY) },
                                onStartVsBots = { count -> viewModel.startOfflineVsBots(count) },
                                onStartPassAndPlay = { count, names -> viewModel.startOfflinePassAndPlay(count, names) },
                                onOpenLeaderboard = { viewModel.navigateTo(AppDestination.LEADERBOARD) },
                                onOpenProfile = { viewModel.navigateTo(AppDestination.PROFILE) },
                                onOpenAiCoach = { showAiCoach = true },
                            )

                            AppDestination.FRIENDS_LOBBY -> FriendsLobbyScreen(
                                publicRoomsState = publicRoomsState,
                                myRoomsState = myRoomsState,
                                onCreateRoom = { maxPlayers, isPublic -> viewModel.createOnlineRoom(maxPlayers, isPublic) },
                                onJoinByCode = { code -> viewModel.joinOnlineRoom(code) },
                                onOpenRoom = { code -> viewModel.openExistingRoom(code) },
                                onBack = { viewModel.navigateTo(AppDestination.HOME) },
                            )

                            AppDestination.ROOM_WAITING -> RoomWaitingScreen(
                                room = activeRoom,
                                currentUserId = currentUserId,
                                voiceUi = voiceUi,
                                onToggleMic = { hasPerm -> viewModel.toggleMic(hasPerm) },
                                onStartMatch = { viewModel.startOnlineMatch() },
                                onLeaveRoom = { viewModel.leaveWaitingRoomAndReturn() },
                                onCopiedMessage = { msg -> viewModel.showBanner(msg) },
                            )

                            AppDestination.GAME_BOARD -> GameBoardScreen(
                                gameState = gameState,
                                currentUserId = currentUserId,
                                isDiceRolling = isDiceRolling,
                                soundEnabled = audioSettings.soundEnabled,
                                voiceUi = voiceUi,
                                onRollDice = { viewModel.rollDice() },
                                onMoveToken = { idx -> viewModel.moveToken(idx) },
                                onToggleSound = { viewModel.toggleQuickSound() },
                                onToggleMic = { hasPerm -> viewModel.toggleMic(hasPerm) },
                                onToggleSpeakerMute = { viewModel.toggleSpeakerMute() },
                                onReplayVictoryTune = { viewModel.previewVictorySound() },
                                onOpenAiCoach = { showAiCoach = true },
                                onExitBoard = { viewModel.leaveGameBoard() },
                            )

                            AppDestination.LEADERBOARD -> LeaderboardScreen(
                                leaderboardState = leaderboardState,
                                currentUserId = currentUserId,
                            )

                            AppDestination.PROFILE -> ProfileScreen(
                                profile = profile,
                                myStats = myLeaderboardEntry,
                                audioSettings = audioSettings,
                                onSaveProfile = { name, bio, avatar, color, sound, haptics ->
                                    viewModel.saveProfile(name, bio, avatar, color, sound, haptics)
                                },
                                onPreviewVictoryTune = { viewModel.previewVictorySound() },
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        if (showAiCoach) {
            val activeGameState = if (destination == AppDestination.GAME_BOARD) gameState else null
            LudoAiCoachSheet(
                coachState = coachState,
                messages = coachMessages,
                activeGameState = activeGameState,
                onAnalyzeBoard = { state -> coachViewModel.analyzeBoardState(state) },
                onAskQuestion = { question -> coachViewModel.askCoach(question, activeGameState) },
                onDismiss = { showAiCoach = false },
            )
        }
    }
}

private data class NavItem(
    val destination: AppDestination,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val testTag: String,
)

private val PrimaryNavItems = listOf(
    NavItem(AppDestination.HOME, "Home", Icons.Rounded.Home, "nav_home"),
    NavItem(AppDestination.FRIENDS_LOBBY, "Friends", Icons.Rounded.Groups, "nav_friends"),
    NavItem(AppDestination.LEADERBOARD, "Ranks", Icons.Rounded.EmojiEvents, "nav_leaderboard"),
    NavItem(AppDestination.PROFILE, "Profile", Icons.Rounded.Person, "nav_profile"),
)
