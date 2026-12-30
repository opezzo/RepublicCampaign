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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.combat.CombatEngine
import com.example.combat.CombatOutcomeSummary
import com.example.combat.CombatPhase
import com.example.combat.DeployedSquadSpec
import com.example.combat.RewardKind
import com.example.combat.SquadHudState
import com.example.combat.StrategicCommand
import com.example.combat.TacticalOrder
import com.example.domain.MissionDef
import com.example.ui.components.CinematicChapterIntroOverlay
import com.example.ui.components.PosterPanelCard
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterBorderInk
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterCreamRule
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterMidnightNavy
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterPanelNavy
import com.example.ui.theme.PosterSageHighlight
import com.example.ui.theme.PosterSeparatistDanger
import com.example.ui.theme.PosterSlateSurface
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion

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

    val engine = remember(mission.id, deployedSquads) {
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
                onOutcomeRecorded(next.outcome)
            }
        }
    }

    val selectedSquadHud = snapshot.squadHudStates.firstOrNull { it.unitId == snapshot.selectedSquadId }
        ?: snapshot.squadHudStates.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PosterCharcoalInk)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Theatrical Telemetry Bar
            Surface(
                color = PosterCharcoalInk.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, PosterCreamRule.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(
                            onClick = onExitBattle,
                            modifier = Modifier.testTag("combat_retreat_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Retreat from battle",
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
                                text = "${mission.missionType.label} • AI: ${snapshot.enemyTactic.label}",
                                fontFamily = OswaldFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = PosterGoldHighlight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "REP ${snapshot.friendlyAliveCount}/${snapshot.friendlyTotalCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PosterSteelBlue,
                            )
                            Text(
                                text = "CIS ${snapshot.enemyAliveCount} • W${snapshot.wavesSpawned}/${snapshot.totalWaves}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PosterSeparatistDanger,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "ADVANCE ${(snapshot.sectorProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = PosterAgedCream,
                            modifier = Modifier.testTag("combat_sector_progress_label"),
                        )
                        LinearProgressIndicator(
                            progress = { snapshot.sectorProgress.coerceIn(0f, 1f) },
                            color = PosterBurntOrange,
                            trackColor = PosterSlateSurface,
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .testTag("combat_sector_progress_bar"),
                        )
                    }

                    snapshot.tacticalAlert?.let { alert ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = PosterVermilion.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, PosterVermilion.copy(alpha = 0.78f)),
                            shape = MaterialTheme.shapes.extraSmall,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = PosterGoldHighlight,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = alert,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PosterAgedCream,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Live Interactive Rear-3/4 Perspective Battlefield
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                CombatCanvas(
                    snapshot = snapshot,
                    onLateralDrag = { delta -> engine.setFormationLateralTarget(delta) },
                    onTapEnemyFocus = { wx, wy -> engine.focusEnemyNear(wx, wy) },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("combat_battlefield_canvas"),
                )

                // Active battlefield boost duration chips
                if (snapshot.activeBuffs.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        snapshot.activeBuffs.forEach { buff ->
                            val buffColor = when (buff.kind) {
                                RewardKind.ABILITY_CHARGE -> PosterSteelBlue
                                RewardKind.FIRE_RATE_BOOST -> PosterGoldHighlight
                                RewardKind.DAMAGE_BOOST -> PosterVermilion
                                RewardKind.DEFENSIVE_BOOST -> PosterSageHighlight
                                RewardKind.COMMAND_RESERVE_BOOST -> PosterBurntOrange
                            }
                            Surface(
                                color = PosterCharcoalInk.copy(alpha = 0.86f),
                                border = BorderStroke(1.dp, buffColor),
                                shape = MaterialTheme.shapes.extraSmall,
                                modifier = Modifier.testTag("active_buff_${buff.kind.name.lowercase()}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = "${buff.kind.shortLabel} ${buff.remainingSec.toInt() + 1}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = buffColor,
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtle lateral drag hint in top-right corner
                Surface(
                    color = PosterCharcoalInk.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, PosterCreamRule.copy(alpha = 0.45f)),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Swipe,
                            contentDescription = "Drag horizontally to steer formation",
                            tint = PosterGoldHighlight,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "DRAG TO STEER • TAP ENEMY TO FOCUS",
                            style = MaterialTheme.typography.labelSmall,
                            color = PosterAgedCream,
                        )
                    }
                }
            }

            // Compact Real-Time Tactical Command Deck (never pauses combat)
            Surface(
                color = PosterCharcoalInk,
                border = BorderStroke(1.2.dp, PosterCreamRule.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    // 1. Squad & Leader Selector Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        item {
                            val allSelected = snapshot.selectedSquadId == null
                            Surface(
                                color = if (allSelected) PosterBurntOrange.copy(alpha = 0.30f) else PosterPanelNavy,
                                border = BorderStroke(1.dp, if (allSelected) PosterBurntOrange else PosterBorderInk),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { engine.selectSquad(null) }
                                    .testTag("squad_chip_all"),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                ) {
                                    Text(
                                        text = "ALL",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (allSelected) PosterGoldHighlight else PosterAgedCream,
                                    )
                                    Text(
                                        text = "ARMY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PosterMutedCream,
                                    )
                                }
                            }
                        }

                        items(snapshot.squadHudStates, key = { it.unitId }) { sq ->
                            SquadChipItem(
                                squad = sq,
                                isSelected = snapshot.selectedSquadId == sq.unitId,
                                onClick = { engine.selectSquad(sq.unitId) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 2. Basic Orders Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TacticalOrder.entries.forEach { order ->
                            val isActive = if (snapshot.selectedSquadId == null) {
                                snapshot.squadHudStates.all { it.currentOrder == order }
                            } else {
                                selectedSquadHud?.currentOrder == order
                            }
                            Surface(
                                color = if (isActive) PosterVermilion.copy(alpha = 0.34f) else PosterPanelNavy,
                                border = BorderStroke(1.dp, if (isActive) PosterVermilion else PosterBorderInk),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { engine.issueOrder(order) }
                                    .testTag("order_btn_${order.name.lowercase()}"),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = order.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PosterAgedCream,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 3. Command Reserve + Strategic Commands
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.width(74.dp)) {
                            Text(
                                text = "CMD ${snapshot.commandReserve.toInt()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PosterGoldHighlight,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { (snapshot.commandReserve / snapshot.maxCommandReserve).coerceIn(0f, 1f) },
                                color = PosterGoldHighlight,
                                trackColor = PosterSlateSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                            )
                        }

                        StrategicCommand.entries.forEach { cmd ->
                            val affordable = snapshot.commandReserve >= cmd.cost
                            Surface(
                                color = if (affordable) PosterBurntOrange.copy(alpha = 0.24f) else PosterPanelNavy.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, if (affordable) PosterBurntOrange else PosterBorderInk),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable(enabled = affordable) { engine.triggerStrategicCommand(cmd) }
                                    .testTag("strat_btn_${cmd.name.lowercase()}"),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                ) {
                                    Text(
                                        text = cmd.label.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (affordable) PosterAgedCream else PosterMutedCream,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "${cmd.cost.toInt()} CR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (affordable) PosterGoldHighlight else PosterMutedCream,
                                    )
                                }
                            }
                        }
                    }

                    if (selectedSquadHud != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val activeReady = selectedSquadHud.activeCooldown <= 0f && selectedSquadHud.aliveCount > 0
                            Button(
                                onClick = { engine.triggerSquadActive(selectedSquadHud.unitId) },
                                enabled = activeReady,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PosterBurntOrange,
                                    contentColor = PosterAgedCream,
                                    disabledContainerColor = PosterSlateSurface,
                                    disabledContentColor = PosterMutedCream,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("active_ability_button"),
                            ) {
                                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (activeReady) selectedSquadHud.activeName else "${selectedSquadHud.activeCooldown.toInt() + 1}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            val ultReady = selectedSquadHud.ultimateCharge >= 100f && selectedSquadHud.aliveCount > 0
                            Button(
                                onClick = { engine.triggerSquadUltimate(selectedSquadHud.unitId) },
                                enabled = ultReady,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PosterVermilion,
                                    contentColor = PosterAgedCream,
                                    disabledContainerColor = PosterSlateSurface,
                                    disabledContentColor = PosterMutedCream,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ultimate_ability_button"),
                            ) {
                                Icon(Icons.Default.MilitaryTech, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (ultReady) "ULT: ${selectedSquadHud.ultimateName}" else "ULT ${selectedSquadHud.ultimateCharge.toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Brief Theatrical 1977 Chapter Iris Reveal on mission start (tap-to-skip, never pauses engine)
        if (showChapterIntro) {
            CinematicChapterIntroOverlay(
                chapterIndex = mission.orderIndex,
                theaterLabel = mission.theater.label,
                missionTitle = mission.title,
                onFinished = { showChapterIntro = false },
            )
        }

        // Victory / Defeat After-Action Report Overlay
        snapshot.outcome?.let { outcome ->
            BattleOutcomeOverlay(
                mission = mission,
                outcome = outcome,
                onContinue = onExitBattle,
            )
        }
    }
}

@Composable
private fun SquadChipItem(
    squad: SquadHudState,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val dead = squad.aliveCount == 0
    val borderColor = when {
        dead -> PosterSeparatistDanger.copy(alpha = 0.4f)
        isSelected -> PosterBurntOrange
        squad.ultimateCharge >= 100f -> PosterGoldHighlight
        else -> PosterBorderInk
    }
    Surface(
        color = if (isSelected) PosterBurntOrange.copy(alpha = 0.24f) else PosterPanelNavy,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .height(48.dp)
            .clickable(enabled = !dead, onClick = onClick)
            .testTag("squad_chip_${squad.unitId}"),
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .widthIn(min = 64.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = squad.roleCode,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (dead) PosterMutedCream else if (squad.isLeader) PosterGoldHighlight else PosterAgedCream,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${squad.aliveCount}/${squad.totalCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dead) PosterSeparatistDanger else PosterSteelBlue,
                )
            }
            LinearProgressIndicator(
                progress = { squad.hpFraction },
                color = if (dead) PosterSeparatistDanger else PosterSageHighlight,
                trackColor = PosterCharcoalInk,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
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
            .padding(16.dp)
    ) {
        PosterPanelCard(
            containerColor = PosterCharcoalInk,
            accentBorder = if (outcome.victory) PosterGoldHighlight else PosterVermilion,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = if (outcome.victory) "SECTOR SECURED — VICTORY" else "FORMATION OVERRUN — DEFEAT",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (outcome.victory) PosterGoldHighlight else PosterVermilion,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${mission.title} • ${outcome.durationSec}s • AI Tactic: ${outcome.finalEnemyTactic.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PosterMutedCream,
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
                        .height(190.dp),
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
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (outcome.victory) PosterBurntOrange else PosterVermilion,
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
