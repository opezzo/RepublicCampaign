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
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Button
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
import com.example.domain.CampaignCatalog
import com.example.ui.ArmoryFleetScreen
import com.example.ui.AuthScreen
import com.example.ui.CampaignHubState
import com.example.ui.CampaignScreen
import com.example.ui.CampaignViewModel
import com.example.ui.IntelHqScreen
import com.example.ui.RosterScreen
import com.example.ui.UiState
import com.example.ui.combat.CombatScreen
import com.example.ui.signOutCommand
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CloneArmorMuted
import com.example.ui.theme.CloneArmorWhite
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.RepublicCampaignTheme
import com.example.ui.theme.RepublicCrimson
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.TacticalAmber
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

    val loadedHub = (hubUiState as? UiState.Success)?.data
    val runningMission = activeMission
    if (runningMission != null && loadedHub != null) {
        val deployedSpecs = remember(loadedHub.deployedSquads, loadedHub.deployedLeaders) {
            viewModel.buildDeploymentSpecs(loadedHub)
        }
        val intelDoc = loadedHub.intel[runningMission.commanderId]
        val intelBonus = ((intelDoc?.intelConfidence ?: 40L) * 0.0015f).toFloat()

        CombatScreen(
            mission = runningMission,
            deployedSquads = deployedSpecs,
            orbitalWingRank = loadedHub.profile.orbitalWingRank.toInt(),
            intelBonusAccuracy = intelBonus,
            onExitBattle = { viewModel.exitBattle() },
            onOutcomeRecorded = { outcome ->
                viewModel.recordBattleOutcome(runningMission, outcome)
            },
        )
        return
    }

    var selectedTab by rememberSaveable { mutableStateOf(CommandTab.CAMPAIGN) }

    Scaffold(
        containerColor = ObsidianNight,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Surface(
                color = CharcoalPanel,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = loadedHub?.profile?.callsign?.uppercase() ?: "REPUBLIC COMMAND",
                            style = MaterialTheme.typography.titleMedium,
                            color = CloneArmorWhite,
                        )
                        Text(
                            text = if (loadedHub != null) {
                                "${loadedHub.profile.credits} Cr • ${loadedHub.profile.salvage} Salvage • ${loadedHub.profile.victories}/${loadedHub.profile.totalBattles} Wins"
                            } else {
                                "Syncing Republic Command uplink..."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalAmber,
                        )
                    }
                    IconButton(
                        onClick = { signOutCommand(credentialManager, scope) },
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            tint = CloneArmorMuted,
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = CharcoalPanel,
                contentColor = CloneArmorWhite,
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
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ObsidianNight,
                            selectedTextColor = HoloCyan,
                            indicatorColor = HoloCyan,
                            unselectedIconColor = CloneArmorMuted,
                            unselectedTextColor = CloneArmorMuted,
                        ),
                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                    )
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
                            CircularProgressIndicator(color = HoloCyan)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "INITIALIZING GRAND ARMY COMMAND...",
                                style = MaterialTheme.typography.labelMedium,
                                color = CloneArmorMuted,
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
                                color = RepublicCrimson,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = CloneArmorMuted,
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
        }
    }
}
