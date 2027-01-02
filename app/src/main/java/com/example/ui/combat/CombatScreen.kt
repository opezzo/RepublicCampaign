package com.example.ui.combat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.combat.CombatEngine
import com.example.combat.CombatOutcomeSummary
import com.example.combat.CombatPhase
import com.example.combat.DeployedSquadSpec
import com.example.combat.SquadDeployStatus
import com.example.combat.SquadHudState
import com.example.combat.StrategicCommand
import com.example.combat.TacticalOrder
import com.example.domain.MissionDef
import com.example.ui.audio.TacticalAudioManager
import com.example.ui.components.CinematicChapterIntroOverlay
import com.example.ui.components.PosterPanelCard
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterAtmosphericBlue
import com.example.ui.theme.PosterBorderInk
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterElectricCobalt
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterIceFlare
import com.example.ui.theme.PosterMidnightNavy
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterPanelNavy
import com.example.ui.theme.PosterSageHighlight
import com.example.ui.theme.PosterSeparatistDanger
import com.example.ui.theme.PosterSlateSurface
import com.example.ui.theme.PosterStarfieldBlack
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion
import kotlin.math.roundToInt

@Composable
fun CombatScreen(
    mission: MissionDef,
    deployedSquads: List<DeployedSquadSpec>,
    orbitalWingRank: Int,
    intelBonusAccuracy: Float,
    onExitBattle: () -> Unit,
    onOutcomeRecorded: (CombatOutcomeSummary) -> Unit,
) {
    BackHandler {
        onExitBattle()
    }

    val context = LocalContext.current
    val audio = remember(context) { TacticalAudioManager(context) }
    var isMuted by remember(audio) { mutableStateOf(audio.isMuted) }
    DisposableEffect(audio) {
        onDispose { audio.release() }
    }

    // Key strictly on mission.id so live Firestore syncs can never reset an active battle mid-match
    val engine = remember(mission.id) {
        CombatEngine(
            mission = mission,
            deployedSquads = deployedSquads,
            orbitalWingRank = orbitalWingRank,
            intelBonusAccuracy = intelBonusAccuracy,
        )
    }

    var snapshot by remember(engine) { mutableStateOf(engine.buildSnapshot()) }
    var outcomeDispatched by remember(engine) { mutableStateOf(false) }
    var showChapterIntro by remember(mission.id) { mutableStateOf(true) }

    LaunchedEffect(engine) {
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNanos = now
            val next = engine.step(dt)
            snapshot = next
            if (next.phase != CombatPhase.ACTIVE && next.outcome != null && !outcomeDispatched) {
                outcomeDispatched = true
                if (next.outcome.victory) audio.playVictory() else audio.playDefeat()
                onOutcomeRecorded(next.outcome)
            }
        }
    }

    val selectedSquad = snapshot.squadHudStates.firstOrNull { it.unitId == snapshot.selectedSquadId }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PosterStarfieldBlack),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Compact Silver Screen Mission & Objective Header
            Surface(
                color = PosterStarfieldBlack.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, PosterBorderInk.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(
                            onClick = onExitBattle,
                            modifier = Modifier.testTag("combat_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Retreat from sector",
                                tint = PosterAgedCream,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mission.title.uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = PosterAgedCream,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${snapshot.objective.label.uppercase()} • ${snapshot.objective.secondaryStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PosterGoldHighlight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            color = PosterDeepBadgeColor(snapshot.enemyTactic.label),
                            border = BorderStroke(1.dp, PosterVermilion.copy(alpha = 0.75f)),
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                text = snapshot.enemyTactic.label.take(12),
                                fontFamily = OswaldFamily,
                                fontSize = 9.sp,
                                color = PosterAgedCream,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                        IconButton(
                            onClick = { isMuted = audio.toggleMute() },
                            modifier = Modifier.testTag("combat_audio_toggle"),
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute tactical audio" else "Mute tactical audio",
                                tint = if (isMuted) PosterMutedCream else PosterIceFlare,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { snapshot.objective.progressFraction.coerceIn(0f, 1f) },
                        color = PosterSteelBlue,
                        trackColor = PosterSlateSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                    )
                }
            }

            // 2. Main Vertical Five-Lane Tug-of-War Battlefield
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                CombatCanvas(
                    snapshot = snapshot,
                    onLaneTap = { lane ->
                        val handled = engine.onLaneTapped(lane)
                        snapshot = engine.buildSnapshot()
                        if (handled) audio.playDeploy() else audio.playAlert()
                    },
                    onFocusTargetTap = { targetId ->
                        engine.setFocusTarget(targetId)
                        snapshot = engine.buildSnapshot()
                        audio.playOrder()
                    },
                )

                // Floating tactical guidance / status pill
                val hintText = snapshot.tacticalAlert ?: when (selectedSquad?.deployStatus) {
                    SquadDeployStatus.READY -> "TAP L1–L5 TO DEPLOY ${selectedSquad.roleCode} (${selectedSquad.deployCost} RES)"
                    SquadDeployStatus.DEPLOYED -> "TAP ANOTHER LANE TO TRANSFER ${selectedSquad.roleCode} • TAP ENEMY TO FOCUS"
                    SquadDeployStatus.TRANSFERRING -> "${selectedSquad.roleCode} MOVING TO LANE ${(selectedSquad.transferringToLane ?: 0) + 1}"
                    else -> "SELECT SQUAD • DEPLOY OR REDIRECT"
                }
                Surface(
                    color = PosterStarfieldBlack.copy(alpha = 0.84f),
                    border = BorderStroke(
                        1.dp,
                        if (snapshot.tacticalAlert != null) PosterGoldHighlight else PosterBorderInk.copy(alpha = 0.8f),
                    ),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp),
                ) {
                    Text(
                        text = hintText,
                        fontFamily = OswaldFamily,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp,
                        color = if (snapshot.tacticalAlert != null) PosterGoldHighlight else PosterIceFlare,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }

            // 3. Bottom Hybrid Real-Time Deployment & Tactical Command Deck
            Surface(
                color = PosterStarfieldBlack.copy(alpha = 0.98f),
                border = BorderStroke(1.dp, PosterBorderInk.copy(alpha = 0.78f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    // Dual Distinct Resource Bars: DEPLOY RES (Electric Cobalt) vs CMD RESERVE (Starburst Gold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ResourceMeter(
                            label = "DEPLOY RES ${snapshot.deploymentResource.roundToInt()}/${snapshot.maxDeploymentResource.roundToInt()} (+${"%.1f".format(snapshot.deploymentRegenPerSec)}/s)",
                            progress = (snapshot.deploymentResource / snapshot.maxDeploymentResource).coerceIn(0f, 1f),
                            barColor = PosterElectricCobalt,
                            modifier = Modifier.weight(1f),
                        )
                        ResourceMeter(
                            label = "CMD RESERVE ${snapshot.commandReserve.roundToInt()}/${snapshot.maxCommandReserve.roundToInt()}",
                            progress = (snapshot.commandReserve / snapshot.maxCommandReserve).coerceIn(0f, 1f),
                            barColor = PosterGoldHighlight,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Locked 4 Squad + 1 Leader Active Deployment Bar (all 5 slots visible simultaneously)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (squad in snapshot.squadHudStates) {
                            SquadDeploymentChip(
                                squad = squad,
                                isSelected = squad.unitId == snapshot.selectedSquadId,
                                canAfford = snapshot.deploymentResource >= squad.deployCost,
                                onSelect = {
                                    engine.selectSquad(squad.unitId)
                                    snapshot = engine.buildSnapshot()
                                },
                                onTriggerAbility = {
                                    val cast = engine.triggerSquadActive(squad.unitId)
                                    snapshot = engine.buildSnapshot()
                                    if (cast) audio.playAbility()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Contextual Ultimate & Retreat action row when a deployed/transferring squad is selected
                    if (selectedSquad != null && (selectedSquad.deployStatus == SquadDeployStatus.DEPLOYED || selectedSquad.deployStatus == SquadDeployStatus.TRANSFERRING)) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val ultReady = selectedSquad.ultimateCharge >= 100f
                            Surface(
                                color = if (ultReady) PosterGoldHighlight.copy(alpha = 0.25f) else PosterPanelNavy,
                                border = BorderStroke(1.dp, if (ultReady) PosterGoldHighlight else PosterBorderInk.copy(alpha = 0.65f)),
                                shape = MaterialTheme.shapes.extraSmall,
                                modifier = Modifier
                                    .weight(1.6f)
                                    .height(48.dp)
                                    .clickable(enabled = ultReady) {
                                        if (engine.triggerSquadUltimate(selectedSquad.unitId)) {
                                            audio.playUltimate()
                                        }
                                        snapshot = engine.buildSnapshot()
                                    }
                                    .testTag("squad_ultimate_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text(
                                        text = if (ultReady) "ULT: ${selectedSquad.ultimateName.uppercase()}" else "ULTIMATE ${selectedSquad.ultimateCharge.roundToInt()}%",
                                        fontFamily = OswaldFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (ultReady) PosterGoldHighlight else PosterMutedCream,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Surface(
                                color = PosterVermilion.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, PosterVermilion.copy(alpha = 0.78f)),
                                shape = MaterialTheme.shapes.extraSmall,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        if (engine.recallSquad(selectedSquad.unitId)) {
                                            audio.playOrder()
                                        }
                                        snapshot = engine.buildSnapshot()
                                    }
                                    .testTag("squad_retreat_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "RETREAT",
                                        fontFamily = OswaldFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosterAgedCream,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Tactical Order Deck (ADVANCE, HOLD, FLANK, FOCUS)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TacticalOrder.entries.forEach { order ->
                            val isActive = selectedSquad?.currentOrder == order
                            Surface(
                                color = if (isActive) PosterAtmosphericBlue else PosterSlateSurface,
                                border = BorderStroke(1.dp, if (isActive) PosterIceFlare else PosterBorderInk),
                                shape = MaterialTheme.shapes.extraSmall,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        engine.issueOrder(order)
                                        snapshot = engine.buildSnapshot()
                                        audio.playOrder()
                                    }
                                    .testTag("order_${order.name.lowercase()}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = order.label,
                                        fontFamily = OswaldFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = if (isActive) PosterAgedCream else PosterMutedCream,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    // Strategic Command Interventions (spending Command Reserve)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StrategicCommand.entries.forEach { cmd ->
                            val affordable = snapshot.commandReserve >= cmd.cost
                            Surface(
                                color = if (affordable) PosterBurntOrange.copy(alpha = 0.25f) else PosterPanelNavy,
                                border = BorderStroke(1.dp, if (affordable) PosterGoldHighlight.copy(alpha = 0.85f) else PosterBorderInk.copy(alpha = 0.5f)),
                                shape = MaterialTheme.shapes.extraSmall,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable(enabled = affordable) {
                                        if (engine.triggerStrategicCommand(cmd, snapshot.selectedLaneIndex)) {
                                            audio.playUltimate()
                                        }
                                        snapshot = engine.buildSnapshot()
                                    }
                                    .testTag("cmd_${cmd.name.lowercase()}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = if (affordable) PosterGoldHighlight else PosterMutedCream,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "${cmd.label} ${cmd.cost.toInt()}",
                                        fontFamily = OswaldFamily,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (affordable) PosterAgedCream else PosterMutedCream,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Skippable 1977 Silver Screen Episode Title Card + Circular Iris Reveal
        if (showChapterIntro && snapshot.phase == CombatPhase.ACTIVE) {
            CinematicChapterIntroOverlay(
                chapterIndex = mission.orderIndex,
                theaterLabel = mission.theater.label,
                missionTitle = mission.title,
                onFinished = { showChapterIntro = false },
            )
        }

        // Victory / Defeat Outcome Modal
        val finalOutcome = snapshot.outcome
        if (snapshot.phase != CombatPhase.ACTIVE && finalOutcome != null) {
            BattleOutcomeOverlay(
                mission = mission,
                outcome = finalOutcome,
                onContinue = onExitBattle,
            )
        }
    }
}

@Composable
private fun PosterDeepBadgeColor(label: String) =
    if (label.contains("DISRUPTED")) PosterSageHighlight.copy(alpha = 0.30f) else PosterVermilion.copy(alpha = 0.25f)

@Composable
private fun ResourceMeter(
    label: String,
    progress: Float,
    barColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontFamily = OswaldFamily,
            fontSize = 9.5.sp,
            letterSpacing = 0.5.sp,
            color = PosterAgedCream,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = barColor,
            trackColor = PosterSlateSurface,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
        )
    }
}

@Composable
private fun SquadDeploymentChip(
    squad: SquadHudState,
    isSelected: Boolean,
    canAfford: Boolean,
    onSelect: () -> Unit,
    onTriggerAbility: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = when {
        isSelected -> PosterGoldHighlight
        squad.isLeader && squad.deployStatus == SquadDeployStatus.READY && canAfford -> PosterGoldHighlight.copy(alpha = 0.78f)
        squad.deployStatus == SquadDeployStatus.READY && canAfford -> PosterSteelBlue
        squad.deployStatus == SquadDeployStatus.DEPLOYED -> PosterSageHighlight.copy(alpha = 0.78f)
        squad.deployStatus == SquadDeployStatus.TRANSFERRING -> PosterGoldHighlight.copy(alpha = 0.75f)
        else -> PosterBorderInk.copy(alpha = 0.65f)
    }
    val statusLine = when (squad.deployStatus) {
        SquadDeployStatus.READY -> "${squad.deployCost}"
        SquadDeployStatus.DEPLOYED -> "L${(squad.assignedLane ?: 0) + 1}"
        SquadDeployStatus.TRANSFERRING -> "→L${(squad.transferringToLane ?: 0) + 1}"
        SquadDeployStatus.COOLDOWN -> "${squad.redeployCooldownSec.roundToInt()}s"
    }
    val canCast = (squad.deployStatus == SquadDeployStatus.DEPLOYED || squad.deployStatus == SquadDeployStatus.TRANSFERRING) && squad.activeCooldown <= 0f

    Surface(
        color = if (isSelected) PosterSlateSurface else if (squad.isLeader) PosterMidnightNavy else PosterPanelNavy,
        border = BorderStroke(if (isSelected) 1.6.dp else 1.dp, borderColor),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable {
                if (isSelected && canCast) onTriggerAbility() else onSelect()
            }
            .testTag("squad_chip_${squad.unitId}"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = squad.roleCode,
                    fontFamily = OswaldFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (squad.isLeader) PosterGoldHighlight else PosterAgedCream,
                    maxLines = 1,
                )
                Text(
                    text = statusLine,
                    fontFamily = OswaldFamily,
                    fontSize = 9.sp,
                    color = when (squad.deployStatus) {
                        SquadDeployStatus.READY -> if (canAfford) PosterIceFlare else PosterSeparatistDanger
                        SquadDeployStatus.TRANSFERRING -> PosterGoldHighlight
                        else -> PosterMutedCream
                    },
                    maxLines = 1,
                )
            }
            Text(
                text = if (canCast && isSelected) "TAP: ${squad.activeName.take(9)}" else squad.roleSpecialty,
                fontFamily = OswaldFamily,
                fontSize = 8.sp,
                color = if (canCast) PosterGoldHighlight else PosterMutedCream,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            LinearProgressIndicator(
                progress = { squad.hpFraction.coerceIn(0f, 1f) },
                color = when (squad.deployStatus) {
                    SquadDeployStatus.COOLDOWN -> PosterSeparatistDanger
                    SquadDeployStatus.READY -> PosterElectricCobalt
                    else -> PosterSageHighlight
                },
                trackColor = PosterCharcoalInk,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
            )
        }
    }
}

@Composable
private fun BattleOutcomeOverlay(
    mission: MissionDef,
    outcome: CombatOutcomeSummary,
    onContinue: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(PosterMidnightNavy.copy(alpha = 0.88f))
            .padding(16.dp),
    ) {
        PosterPanelCard(
            containerColor = PosterCharcoalInk,
            accentBorder = if (outcome.victory) PosterGoldHighlight else PosterVermilion,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = if (outcome.victory) "SECTOR SECURED — VICTORY" else "FORMATION OVERRUN — DEFEAT",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (outcome.victory) PosterGoldHighlight else PosterVermilion,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${mission.title} • ${outcome.durationSec}s • AI: ${outcome.finalEnemyTactic.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PosterMutedCream,
                )
                Text(
                    text = outcome.resolutionReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = PosterAgedCream,
                )

                if (outcome.victory) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) { idx ->
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (idx < outcome.stars) PosterGoldHighlight else PosterBorderInk,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        color = PosterPanelNavy,
                        border = BorderStroke(1.dp, PosterBorderInk),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("REQUISITION CREDITS", style = MaterialTheme.typography.labelSmall, color = PosterMutedCream)
                            Text("+${outcome.creditsEarned}", style = MaterialTheme.typography.titleMedium, color = PosterGoldHighlight)
                        }
                    }
                    Surface(
                        color = PosterPanelNavy,
                        border = BorderStroke(1.dp, PosterBorderInk),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("ALLOY SALVAGE", style = MaterialTheme.typography.labelSmall, color = PosterMutedCream)
                            Text("+${outcome.salvageEarned}", style = MaterialTheme.typography.titleMedium, color = PosterSteelBlue)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "HYBRID XP & ROLE CONTRIBUTION",
                    style = MaterialTheme.typography.labelMedium,
                    color = PosterAgedCream,
                )
                Spacer(modifier = Modifier.height(6.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                ) {
                    items(outcome.unitContributions, key = { it.unitId }) { contrib ->
                        Surface(
                            color = PosterPanelNavy,
                            border = BorderStroke(1.dp, PosterBorderInk),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "${contrib.unitName} (${contrib.role.shortCode})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PosterAgedCream,
                                    )
                                    Text(
                                        text = "+${contrib.totalXp} XP",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PosterSageHighlight,
                                    )
                                }
                                Text(
                                    text = "Part ${contrib.participationXp} + Role ${contrib.contributionXp} • DMG ${contrib.damageDealt} • BLK ${contrib.damageBlocked} • SUP ${contrib.supportAndReconScore} • KO ${contrib.kills}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PosterMutedCream,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onContinue,
                    shape = MaterialTheme.shapes.extraSmall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (outcome.victory) PosterAtmosphericBlue else PosterVermilion,
                        contentColor = PosterAgedCream,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("outcome_continue_button"),
                ) {
                    Text(
                        text = "RETURN TO CAMPAIGN COMMAND",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
