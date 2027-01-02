package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CampaignRepository
import com.example.ui.ArmoryFleetScreen
import com.example.ui.AuthScreen
import com.example.ui.CampaignScreen
import com.example.ui.CampaignViewModel
import com.example.ui.IntelHqScreen
import com.example.ui.RosterScreen
import com.example.ui.UiState
import com.example.ui.audio.TacticalAudioManager
import com.example.ui.combat.CombatScreen
import com.example.ui.components.CinematicWipeOverlay
import com.example.ui.components.PosterBackdropBox
import com.example.ui.components.RepublicStarburstMark
import com.example.ui.components.WipeStyle
import com.example.ui.signOutCommand
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterAtmosphericBlue
import com.example.ui.theme.PosterBorderInk
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterCreamRule
import com.example.ui.theme.PosterElectricCobalt
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterIceFlare
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterStarfieldBlack
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion
import com.example.ui.theme.RepublicCampaignTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class CommandTab(val label: String) {
    CAMPAIGN("Campaign"),
    FORMATION("Formation"),
    INTEL("Intel HQ"),
    ARMORY("Armory"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RepublicCampaignTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    Box(modifier = Modifier.fillMaxSize()) {
        if (user == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            key(user.uid) {
                AuthenticatedCommandRoot(
                    currentUserId = user.uid,
                    defaultCallsign = user.displayName ?: "Clone Commander",
                )
            }
        }
        CinematicWipeOverlay(
            triggerKey = user?.uid,
            wipeStyle = WipeStyle.CIRCULAR_IRIS,
        )
    }
}

@Composable
private fun AuthenticatedCommandRoot(
    currentUserId: String,
    defaultCallsign: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CampaignViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CampaignViewModel(
                    repository = CampaignRepository(db),
                    currentUserId = currentUserId,
                    defaultCallsign = defaultCallsign,
                )
            }
        },
    )

    val hubUiState by viewModel.hubState.collectAsStateWithLifecycle()
    val activeMission by viewModel.activeMission.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val audioManager = remember(context) { TacticalAudioManager(context) }
    var isMuted by remember(audioManager) { mutableStateOf(audioManager.isMuted) }
    DisposableEffect(audioManager) {
        onDispose { audioManager.release() }
    }

    LaunchedEffect(Unit) {
        val interruptedId = TacticalAudioManager.consumeInterruptedMission(context)
        if (interruptedId != null) {
            snackbarHostState.showSnackbar("Previous battle interrupted — ready to redeploy.")
        }
    }

    val loadedHub = (hubUiState as? UiState.Success)?.data
    val runningMission = activeMission
    val inCombat = runningMission != null && loadedHub != null

    LaunchedEffect(runningMission?.id) {
        TacticalAudioManager.saveActiveMission(context, runningMission?.id)
    }

    var selectedTab by rememberSaveable { mutableStateOf(CommandTab.CAMPAIGN) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (inCombat) {
            val mission = runningMission!!
            val hub = loadedHub!!
            val deployedSpecs = remember(mission.id) {
                viewModel.buildDeploymentSpecs(hub)
            }
            val intelDoc = hub.intel[mission.commanderId]
            val intelBonus = ((intelDoc?.intelConfidence ?: 40L) * 0.0015f).toFloat()

            CombatScreen(
                mission = mission,
                deployedSquads = deployedSpecs,
                orbitalWingRank = hub.profile.orbitalWingRank.toInt(),
                intelBonusAccuracy = intelBonus,
                onExitBattle = {
                    TacticalAudioManager.saveActiveMission(context, null)
                    viewModel.exitBattle()
                },
                onOutcomeRecorded = { outcome ->
                    TacticalAudioManager.saveActiveMission(context, null)
                    viewModel.recordBattleOutcome(mission, outcome)
                },
            )
        } else {
            PosterBackdropBox(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        Surface(
                            color = PosterStarfieldBlack.copy(alpha = 0.96f),
                            border = BorderStroke(1.dp, PosterBorderInk.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    RepublicStarburstMark(
                                        color = PosterSteelBlue,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = loadedHub?.profile?.callsign?.uppercase() ?: "REPUBLIC COMMANDER",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PosterAgedCream,
                                        )
                                        Text(
                                            text = if (loadedHub != null) {
                                                "${loadedHub.profile.credits} CR • ${loadedHub.profile.salvage} SALVAGE • ${loadedHub.profile.victories}/${loadedHub.profile.totalBattles} WINS"
                                            } else {
                                                "SYNCING REPUBLIC COMMAND UPLINK..."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PosterGoldHighlight,
                                        )
                                    }
                                    IconButton(
                                        onClick = { isMuted = audioManager.toggleMute() },
                                        modifier = Modifier.testTag("audio_mute_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = if (isMuted) "Unmute tactical audio" else "Mute tactical audio",
                                            tint = if (isMuted) PosterMutedCream else PosterIceFlare.copy(alpha = 0.85f),
                                        )
                                    }
                                    IconButton(
                                        onClick = { signOutCommand(credentialManager, scope) },
                                        modifier = Modifier.testTag("sign_out_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = "Sign out",
                                            tint = PosterIceFlare.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.5.dp)
                                        .background(PosterElectricCobalt),
                                )
                            }
                        }
                    },
                    bottomBar = {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(PosterBorderInk.copy(alpha = 0.85f)),
                            )
                            NavigationBar(
                                containerColor = PosterStarfieldBlack,
                                contentColor = PosterAgedCream,
                            ) {
                                CommandTab.entries.forEach { tab ->
                                    val icon = when (tab) {
                                        CommandTab.CAMPAIGN -> Icons.Default.Map
                                        CommandTab.FORMATION -> Icons.Default.Groups
                                        CommandTab.INTEL -> Icons.Default.Radar
                                        CommandTab.ARMORY -> Icons.Default.Flight
                                    }
                                    NavigationBarItem(
                                        selected = selectedTab == tab,
                                        onClick = { selectedTab = tab },
                                        icon = { Icon(icon, contentDescription = tab.label) },
                                        label = {
                                            Text(
                                                text = tab.label.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = PosterAgedCream,
                                            selectedTextColor = PosterGoldHighlight,
                                            indicatorColor = PosterAtmosphericBlue,
                                            unselectedIconColor = PosterMutedCream,
                                            unselectedTextColor = PosterMutedCream,
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (val state = hubUiState) {
                            is UiState.Loading -> {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = PosterBurntOrange)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "INITIALIZING GRAND ARMY COMMAND...",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PosterAgedCream,
                                        )
                                    }
                                }
                            }
                            is UiState.Error -> {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "COMMUNICATION INTERRUPTED",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PosterVermilion,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PosterMutedCream,
                                        )
                                    }
                                }
                            }
                            is UiState.Success -> {
                                when (selectedTab) {
                                    CommandTab.CAMPAIGN -> CampaignScreen(
                                        hubState = state.data,
                                        onDeployMission = { mission -> viewModel.startMission(mission) },
                                    )
                                    CommandTab.FORMATION -> RosterScreen(
                                        hubState = state.data,
                                        onToggleDeploy = { unit -> viewModel.toggleDeployment(unit) },
                                        onAllocateTraining = { unit, attr -> viewModel.allocateTraining(unit, attr) },
                                        onRespecTraining = { unit -> viewModel.respecTraining(unit) },
                                        onUpdateLoadout = { unit, w, a, c, act, pas ->
                                            viewModel.updateLoadout(unit, w, a, c, act, pas)
                                        },
                                        onUpgradeSlot = { unit, slotKey -> viewModel.upgradeSlot(unit, slotKey) },
                                    )
                                    CommandTab.INTEL -> IntelHqScreen(
                                        hubState = state.data,
                                        onToggleRecon = { intel -> viewModel.toggleRecon(intel) },
                                    )
                                    CommandTab.ARMORY -> ArmoryFleetScreen(
                                        hubState = state.data,
                                        onRecruitUnit = { tpl -> viewModel.recruitUnit(tpl) },
                                        onUpgradeOrbitalWing = { viewModel.upgradeOrbitalWing() },
                                    )
                                }
                            }
                        }

                        val tabWipe = when (selectedTab) {
                            CommandTab.CAMPAIGN -> WipeStyle.HORIZONTAL_LEFT
                            CommandTab.FORMATION -> WipeStyle.DIAGONAL_SWEEP
                            CommandTab.INTEL -> WipeStyle.CLOCK_WIPE
                            CommandTab.ARMORY -> WipeStyle.VERTICAL_DOWN
                        }
                        CinematicWipeOverlay(
                            triggerKey = selectedTab,
                            wipeStyle = tabWipe,
                        )
                    }
                }
            }
        }

        CinematicWipeOverlay(
            triggerKey = runningMission?.id,
            wipeStyle = WipeStyle.CIRCULAR_IRIS,
        )
    }
}
