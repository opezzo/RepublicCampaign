package com.example.ui.combat

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.material.icons.filled.DoubleArrow
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.combat.CombatEngine
import com.example.combat.CombatOutcomeSummary
import com.example.combat.CombatPhase
import com.example.combat.DeployedSquadSpec
import com.example.combat.SquadHudState
import com.example.combat.StrategicCommand
import com.example.combat.TacticalOrder
import com.example.domain.MissionDef
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CloneArmorMuted
import com.example.ui.theme.CloneArmorWhite
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.JediEmerald
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.RepublicCrimson
import com.example.ui.theme.SeparatistDanger
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.TacticalAmber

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
            .background(ObsidianNight)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Tactical Telemetry Bar
            Surface(
                color = CharcoalPanel.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, SlateBorder),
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
                                tint = CloneArmorWhite,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mission.title.uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = CloneArmorWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${mission.missionType.label} • AI: ${snapshot.enemyTactic.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "REP ${snapshot.friendlyAliveCount}/${snapshot.friendlyTotalCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = HoloCyan,
                            )
                            Text(
                                text = "CIS ${snapshot.enemyAliveCount} • W${snapshot.wavesSpawned}/${snapshot.totalWaves}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SeparatistDanger,
                            )
                        }
                    }

                    snapshot.tacticalAlert?.let { alert ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = RepublicCrimson.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, RepublicCrimson.copy(alpha = 0.65f)),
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
                                    tint = TacticalAmber,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = alert,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CloneArmorWhite,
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

                // Subtle lateral drag hint in bottom corner of battlefield
                Surface(
                    color = ObsidianNight.copy(alpha = 0.7f),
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
                            tint = HoloCyan,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "DRAG TO MANEUVER • TAP ENEMY TO FOCUS",
                            style = MaterialTheme.typography.labelSmall,
                            color = CloneArmorMuted,
                        )
                    }
                }
            }

            // Compact Real-Time Tactical Command Deck (never pauses combat)
            Surface(
                color = CharcoalPanel,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    // 1. Squad & Leader Selector Chips (Free, 0 Reserve)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        item {
                            val allSelected = snapshot.selectedSquadId == null
                            Surface(
                                color = if (allSelected) HoloCyan.copy(alpha = 0.22f) else GunmetalSurface,
                                border = BorderStroke(1.dp, if (allSelected) HoloCyan else SlateBorder),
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
                                        color = if (allSelected) HoloCyan else CloneArmorWhite,
                                    )
                                    Text(
                                        text = "ARMY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CloneArmorMuted,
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

                    // 2. Basic Orders Row (0 Reserve cost)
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
                                color = if (isActive) RepublicCrimson.copy(alpha = 0.28f) else GunmetalSurface,
                                border = BorderStroke(1.dp, if (isActive) RepublicCrimson else SlateBorder),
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
                                        color = CloneArmorWhite,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 3. Command Reserve + Strategic Commands + Selected Unit Active/Ult
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // Reserve Gauge
                        Column(modifier = Modifier.width(74.dp)) {
                            Text(
                                text = "CMD ${snapshot.commandReserve.toInt()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TacticalAmber,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { (snapshot.commandReserve / snapshot.maxCommandReserve).coerceIn(0f, 1f) },
                                color = TacticalAmber,
                                trackColor = GunmetalSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                            )
                        }

                        // Strategic Commands (Cost Reserve)
                        StrategicCommand.entries.forEach { cmd ->
                            val affordable = snapshot.commandReserve >= cmd.cost
                            Surface(
                                color = if (affordable) HoloCyan.copy(alpha = 0.16f) else GunmetalSurface.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, if (affordable) HoloCyan else SlateBorder),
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
                                        color = if (affordable) CloneArmorWhite else CloneArmorMuted,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "${cmd.cost.toInt()} CR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (affordable) TacticalAmber else CloneArmorMuted,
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HoloCyan,
                                    contentColor = ObsidianNight,
                                    disabledContainerColor = GunmetalSurface,
                                    disabledContentColor = CloneArmorMuted,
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RepublicCrimson,
                                    contentColor = CloneArmorWhite,
                                    disabledContainerColor = GunmetalSurface,
                                    disabledContentColor = CloneArmorMuted,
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
        dead -> SeparatistDanger.copy(alpha = 0.4f)
        isSelected -> HoloCyan
        squad.ultimateCharge >= 100f -> TacticalAmber
        else -> SlateBorder
    }
    Surface(
        color = if (isSelected) HoloCyan.copy(alpha = 0.18f) else GunmetalSurface,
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
                    color = if (dead) CloneArmorMuted else if (squad.isLeader) TacticalAmber else CloneArmorWhite,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${squad.aliveCount}/${squad.totalCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dead) SeparatistDanger else HoloCyan,
                )
            }
            LinearProgressIndicator(
                progress = { squad.hpFraction },
                color = if (dead) SeparatistDanger else JediEmerald,
                trackColor = ObsidianNight,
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
            .background(ObsidianNight.copy(alpha = 0.86f))
            .padding(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CharcoalPanel),
            border = BorderStroke(2.dp, if (outcome.victory) HoloCyan else RepublicCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = if (outcome.victory) "SECTOR SECURED — VICTORY" else "FORMATION OVERRUN — DEFEAT",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (outcome.victory) HoloCyan else RepublicCrimson,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${mission.title} • ${outcome.durationSec}s • AI Tactic: ${outcome.finalEnemyTactic.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = CloneArmorMuted,
                )

                if (outcome.victory) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) { idx ->
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (idx < outcome.stars) TacticalAmber else SlateBorder,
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
                        color = GunmetalSurface,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("REQUISITION CREDITS", style = MaterialTheme.typography.labelSmall, color = CloneArmorMuted)
                            Text("+${outcome.creditsEarned}", style = MaterialTheme.typography.titleMedium, color = TacticalAmber)
                        }
                    }
                    Surface(
                        color = GunmetalSurface,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("ALLOY SALVAGE", style = MaterialTheme.typography.labelSmall, color = CloneArmorMuted)
                            Text("+${outcome.salvageEarned}", style = MaterialTheme.typography.titleMedium, color = HoloCyan)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "HYBRID XP & ROLE CONTRIBUTION",
                    style = MaterialTheme.typography.labelMedium,
                    color = CloneArmorWhite,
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
                            color = GunmetalSurface,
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
                                        color = CloneArmorWhite,
                                    )
                                    Text(
                                        text = "+${contrib.totalXp} XP",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = JediEmerald,
                                    )
                                }
                                Text(
                                    text = "Part ${contrib.participationXp} + Role ${contrib.contributionXp} • DMG ${contrib.damageDealt} • BLK ${contrib.damageBlocked} • SUP ${contrib.supportAndReconScore} • KO ${contrib.kills}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CloneArmorMuted,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onContinue,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (outcome.victory) HoloCyan else RepublicCrimson,
                        contentColor = if (outcome.victory) ObsidianNight else CloneArmorWhite,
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
