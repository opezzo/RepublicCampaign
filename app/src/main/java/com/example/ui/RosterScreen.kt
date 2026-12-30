package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.EquipSlot
import com.example.domain.ProgressionRules
import com.example.domain.SilhouetteStyle
import com.example.domain.UnitCatalog
import com.example.domain.UnitCategory
import com.example.ui.components.IllustratedUnitPortrait
import com.example.ui.components.PosterPanelCard
import com.example.ui.components.PosterSectionHeader
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterAtmosphericBlue
import com.example.ui.theme.PosterBorderInk
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterCharcoalInk
import com.example.ui.theme.PosterCreamRule
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterPanelNavy
import com.example.ui.theme.PosterSageHighlight
import com.example.ui.theme.PosterSlateSurface
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion

private fun portraitAccentFor(silhouette: SilhouetteStyle): Color = when (silhouette) {
    SilhouetteStyle.ARC_TROOPER,
    SilhouetteStyle.CLONE_COMMANDER,
    SilhouetteStyle.SHOCK_TROOPER -> PosterVermilion
    SilhouetteStyle.COMMANDO,
    SilhouetteStyle.SNIPER,
    SilhouetteStyle.ARF_RECON,
    SilhouetteStyle.FLEET_SHIP -> PosterSteelBlue
    SilhouetteStyle.ANTI_ARMOR,
    SilhouetteStyle.AIRBORNE -> PosterGoldHighlight
    SilhouetteStyle.JEDI_GENERAL -> PosterSageHighlight
    else -> PosterBurntOrange
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RosterScreen(
    hubState: CampaignHubState,
    onToggleDeploy: (ResolvedUnit) -> Unit,
    onAllocateTraining: (ResolvedUnit, String) -> Unit,
    onRespecTraining: (ResolvedUnit) -> Unit,
    onUpdateLoadout: (ResolvedUnit, String, String, String, String, String) -> Unit,
    onUpgradeSlot: (ResolvedUnit, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var inspectedUnitId by remember { mutableStateOf<String?>(null) }
    val inspectedUnit = hubState.units.firstOrNull { it.doc.id == inspectedUnitId }

    val groundUnits = hubState.units.filter { it.template.category != UnitCategory.SHIP }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            PosterPanelCard(
                accentBorder = PosterBurntOrange,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    PosterSectionHeader(
                        title = "Active Battle Formation",
                        subtitle = "Deploy up to 6 Clone Squads and 2 Leaders. Troopers anchor the line.",
                        accentColor = PosterBurntOrange,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "CLONE SQUADS (${hubState.deployedSquads.size}/6)",
                        fontFamily = OswaldFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = PosterSteelBlue,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (slot in 0..5) {
                            val assigned = hubState.deployedSquads.firstOrNull { it.doc.deployedSlot.toInt() == slot }
                            Surface(
                                color = if (assigned != null) PosterAtmosphericBlue.copy(alpha = 0.28f) else PosterSlateSurface,
                                border = BorderStroke(1.dp, if (assigned != null) PosterSteelBlue else PosterBorderInk),
                                shape = MaterialTheme.shapes.extraSmall,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clickable(enabled = assigned != null) {
                                        assigned?.let { inspectedUnitId = it.doc.id }
                                    },
                            ) {
                                if (assigned != null) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(2.dp),
                                    ) {
                                        IllustratedUnitPortrait(
                                            silhouette = assigned.template.silhouette,
                                            isLeader = false,
                                            accentColor = portraitAccentFor(assigned.template.silhouette),
                                            modifier = Modifier.size(26.dp, 28.dp),
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = assigned.template.role.shortCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PosterAgedCream,
                                            maxLines = 1,
                                        )
                                    }
                                } else {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(2.dp)) {
                                        Text(
                                            text = "---",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PosterMutedCream,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "COMMAND LEADERS (${hubState.deployedLeaders.size}/2)",
                        fontFamily = OswaldFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = PosterGoldHighlight,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (slot in 6..7) {
                            val assigned = hubState.deployedLeaders.firstOrNull { it.doc.deployedSlot.toInt() == slot }
                            Surface(
                                color = if (assigned != null) PosterGoldHighlight.copy(alpha = 0.18f) else PosterSlateSurface,
                                border = BorderStroke(1.dp, if (assigned != null) PosterGoldHighlight else PosterBorderInk),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .clickable(enabled = assigned != null) {
                                        assigned?.let { inspectedUnitId = it.doc.id }
                                    },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                ) {
                                    if (assigned != null) {
                                        IllustratedUnitPortrait(
                                            silhouette = assigned.template.silhouette,
                                            isLeader = true,
                                            accentColor = portraitAccentFor(assigned.template.silhouette),
                                            modifier = Modifier.size(30.dp, 36.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = assigned.template.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PosterAgedCream,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    } else {
                                        Text(
                                            text = "OPEN LEADER SLOT",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PosterMutedCream,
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
        }

        items(groundUnits, key = { it.doc.id }) { unit ->
            UnitRosterCard(
                unit = unit,
                onInspect = { inspectedUnitId = unit.doc.id },
                onToggleDeploy = { onToggleDeploy(unit) },
            )
        }
    }

    if (inspectedUnit != null) {
        ModalBottomSheet(
            onDismissRequest = { inspectedUnitId = null },
            containerColor = PosterCharcoalInk,
        ) {
            UnitDossierSheet(
                unit = inspectedUnit,
                credits = hubState.profile.credits,
                salvage = hubState.profile.salvage,
                onAllocateTraining = { attr -> onAllocateTraining(inspectedUnit, attr) },
                onRespecTraining = { onRespecTraining(inspectedUnit) },
                onUpdateLoadout = { w, a, c, act, pas -> onUpdateLoadout(inspectedUnit, w, a, c, act, pas) },
                onUpgradeSlot = { slotKey -> onUpgradeSlot(inspectedUnit, slotKey) },
                onClose = { inspectedUnitId = null },
            )
        }
    }
}

@Composable
private fun UnitRosterCard(
    unit: ResolvedUnit,
    onInspect: () -> Unit,
    onToggleDeploy: () -> Unit,
) {
    val deployed = unit.doc.deployedSlot >= 0L
    val isLeader = unit.template.category == UnitCategory.LEADER
    val lv = unit.doc.level.toInt()
    val xpNeeded = ProgressionRules.xpRequiredForLevel(lv).coerceAtLeast(1)
    val accentColor = portraitAccentFor(unit.template.silhouette)

    PosterPanelCard(
        containerColor = PosterPanelNavy,
        accentBorder = if (deployed) (if (isLeader) PosterGoldHighlight else PosterSteelBlue) else PosterBorderInk,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("unit_card_${unit.template.id}"),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                IllustratedUnitPortrait(
                    silhouette = unit.template.silhouette,
                    isLeader = isLeader,
                    accentColor = accentColor,
                    modifier = Modifier.size(58.dp, 68.dp),
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = if (isLeader) PosterGoldHighlight.copy(alpha = 0.22f) else accentColor.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, if (isLeader) PosterGoldHighlight else accentColor),
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                text = unit.template.role.shortCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLeader) PosterGoldHighlight else PosterAgedCream,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = unit.template.name.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = PosterAgedCream,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${unit.template.callsign} • Squad x${unit.template.squadSize} • Lv.$lv/${ProgressionRules.MAX_LEVEL}",
                        style = MaterialTheme.typography.bodySmall,
                        color = PosterMutedCream,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (unit.doc.xp.toFloat() / xpNeeded).coerceIn(0f, 1f) },
                        color = PosterSageHighlight,
                        trackColor = PosterSlateSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                    )
                }

                OutlinedButton(
                    onClick = onToggleDeploy,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.2.dp, if (deployed) PosterVermilion else PosterBurntOrange),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_deploy_${unit.template.id}"),
                ) {
                    Text(
                        text = if (deployed) "BENCH" else "DEPLOY",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (deployed) PosterVermilion else PosterGoldHighlight,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "PWR ${unit.stats.powerRating} • HP ${unit.stats.maxHp.toInt()} • DMG ${unit.stats.attackDamage.toInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PosterAgedCream,
                )
                if (unit.stats.unspentTrainingPoints > 0) {
                    Text(
                        text = "+${unit.stats.unspentTrainingPoints} TRAIN PTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = PosterGoldHighlight,
                    )
                } else {
                    Text(
                        text = "INSPECT DOSSIER",
                        style = MaterialTheme.typography.labelSmall,
                        color = PosterSteelBlue,
                    )
                }
            }
        }
    }
}

@Composable
fun UnitDossierSheet(
    unit: ResolvedUnit,
    credits: Long,
    salvage: Long,
    onAllocateTraining: (String) -> Unit,
    onRespecTraining: () -> Unit,
    onUpdateLoadout: (String, String, String, String, String) -> Unit,
    onUpgradeSlot: (String) -> Unit,
    onClose: () -> Unit,
) {
    val isLeader = unit.template.category == UnitCategory.LEADER
    val accentColor = portraitAccentFor(unit.template.silhouette)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            IllustratedUnitPortrait(
                silhouette = unit.template.silhouette,
                isLeader = isLeader,
                accentColor = accentColor,
                modifier = Modifier.size(74.dp, 86.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = unit.template.name.uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = PosterAgedCream,
                )
                Text(
                    text = "${unit.template.role.displayName} • Level ${unit.doc.level}/100 • Battles ${unit.doc.battlesFought}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PosterGoldHighlight,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = unit.template.loreSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = PosterMutedCream,
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close dossier", tint = PosterAgedCream)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = PosterCreamRule.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Text(
                    text = "UNIVERSAL ATTRIBUTES",
                    style = MaterialTheme.typography.titleSmall,
                    color = PosterAgedCream,
                )
                Text(
                    text = "Unspent Training Points: ${unit.stats.unspentTrainingPoints} • Credits $credits • Salvage $salvage",
                    style = MaterialTheme.typography.labelSmall,
                    color = PosterGoldHighlight,
                )
            }
            OutlinedButton(
                onClick = onRespecTraining,
                enabled = credits >= ProgressionRules.RESPEC_COST_CREDITS,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, PosterBurntOrange),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("respec_training_button"),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = PosterGoldHighlight, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "RESPEC (${ProgressionRules.RESPEC_COST_CREDITS} Cr)",
                    style = MaterialTheme.typography.labelSmall,
                    color = PosterAgedCream,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        AttributeRow(
            label = "WISDOM (Precision / Targeting / Tech)",
            natural = unit.stats.naturalAttributes.wisdom,
            trained = unit.stats.trainedAttributes.wisdom,
            gearAndPassive = unit.stats.equipmentAttributes.wisdom + unit.stats.passiveAttributes.wisdom,
            ceiling = unit.template.growth.ceiling.wisdom,
            canTrain = unit.stats.unspentTrainingPoints > 0 &&
                (unit.stats.naturalAttributes.wisdom + unit.stats.trainedAttributes.wisdom) < unit.template.growth.ceiling.wisdom,
            onTrain = { onAllocateTraining("WISDOM") },
        )
        AttributeRow(
            label = "CONSTITUTION (HP / Shields / Endurance)",
            natural = unit.stats.naturalAttributes.constitution,
            trained = unit.stats.trainedAttributes.constitution,
            gearAndPassive = unit.stats.equipmentAttributes.constitution + unit.stats.passiveAttributes.constitution,
            ceiling = unit.template.growth.ceiling.constitution,
            canTrain = unit.stats.unspentTrainingPoints > 0 &&
                (unit.stats.naturalAttributes.constitution + unit.stats.trainedAttributes.constitution) < unit.template.growth.ceiling.constitution,
            onTrain = { onAllocateTraining("CONSTITUTION") },
        )
        AttributeRow(
            label = "STRENGTH (Weapon DMG / Armor Pen)",
            natural = unit.stats.naturalAttributes.strength,
            trained = unit.stats.trainedAttributes.strength,
            gearAndPassive = unit.stats.equipmentAttributes.strength + unit.stats.passiveAttributes.strength,
            ceiling = unit.template.growth.ceiling.strength,
            canTrain = unit.stats.unspentTrainingPoints > 0 &&
                (unit.stats.naturalAttributes.strength + unit.stats.trainedAttributes.strength) < unit.template.growth.ceiling.strength,
            onTrain = { onAllocateTraining("STRENGTH") },
        )
        AttributeRow(
            label = "CHARISMA (Leadership / Squad Synergy)",
            natural = unit.stats.naturalAttributes.charisma,
            trained = unit.stats.trainedAttributes.charisma,
            gearAndPassive = unit.stats.equipmentAttributes.charisma + unit.stats.passiveAttributes.charisma,
            ceiling = unit.template.growth.ceiling.charisma,
            canTrain = unit.stats.unspentTrainingPoints > 0 &&
                (unit.stats.naturalAttributes.charisma + unit.stats.trainedAttributes.charisma) < unit.template.growth.ceiling.charisma,
            onTrain = { onAllocateTraining("CHARISMA") },
        )

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = PosterCreamRule.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "EQUIPMENT & LOADOUT (SWAP FREELY)",
            style = MaterialTheme.typography.titleSmall,
            color = PosterAgedCream,
        )
        Spacer(modifier = Modifier.height(8.dp))

        val weapon = UnitCatalog.equipmentById(unit.doc.equippedWeaponId)
        val armor = UnitCatalog.equipmentById(unit.doc.equippedArmorId)
        val chip = UnitCatalog.equipmentById(unit.doc.equippedChipId)

        UpgradeSlotRow(
            title = "Weapon: ${weapon.name}",
            rank = unit.doc.weaponRank.toInt(),
            maxRank = 20,
            detail = weapon.description,
            onCycle = {
                val options = UnitCatalog.equipmentForSlot(EquipSlot.WEAPON)
                val next = options[(options.indexOfFirst { it.id == weapon.id } + 1) % options.size]
                onUpdateLoadout(next.id, armor.id, chip.id, unit.activeDef.id, unit.passiveDef.id)
            },
            onUpgrade = { onUpgradeSlot("WEAPON") },
        )
        UpgradeSlotRow(
            title = "Armor: ${armor.name}",
            rank = unit.doc.armorRank.toInt(),
            maxRank = 20,
            detail = armor.description,
            onCycle = {
                val options = UnitCatalog.equipmentForSlot(EquipSlot.ARMOR)
                val next = options[(options.indexOfFirst { it.id == armor.id } + 1) % options.size]
                onUpdateLoadout(weapon.id, next.id, chip.id, unit.activeDef.id, unit.passiveDef.id)
            },
            onUpgrade = { onUpgradeSlot("ARMOR") },
        )
        UpgradeSlotRow(
            title = "Tactical Chip: ${chip.name}",
            rank = unit.doc.chipRank.toInt(),
            maxRank = 20,
            detail = chip.description,
            onCycle = {
                val options = UnitCatalog.equipmentForSlot(EquipSlot.CHIP)
                val next = options[(options.indexOfFirst { it.id == chip.id } + 1) % options.size]
                onUpdateLoadout(weapon.id, armor.id, next.id, unit.activeDef.id, unit.passiveDef.id)
            },
            onUpgrade = { onUpgradeSlot("CHIP") },
        )

        Spacer(modifier = Modifier.height(6.dp))
        UpgradeSlotRow(
            title = "Active: ${unit.activeDef.name}",
            rank = unit.doc.activeRank.toInt(),
            maxRank = 10,
            detail = unit.activeDef.description,
            onCycle = if (unit.template.activeOptions.size > 1) {
                {
                    val opts = unit.template.activeOptions
                    val next = opts[(opts.indexOfFirst { it.id == unit.activeDef.id } + 1) % opts.size]
                    onUpdateLoadout(weapon.id, armor.id, chip.id, next.id, unit.passiveDef.id)
                }
            } else null,
            onUpgrade = { onUpgradeSlot("ACTIVE") },
        )
        UpgradeSlotRow(
            title = "Passive: ${unit.passiveDef.name}",
            rank = unit.doc.passiveRank.toInt(),
            maxRank = 10,
            detail = unit.passiveDef.description,
            onCycle = if (unit.template.passiveOptions.size > 1) {
                {
                    val opts = unit.template.passiveOptions
                    val next = opts[(opts.indexOfFirst { it.id == unit.passiveDef.id } + 1) % opts.size]
                    onUpdateLoadout(weapon.id, armor.id, chip.id, unit.activeDef.id, next.id)
                }
            } else null,
            onUpgrade = { onUpgradeSlot("PASSIVE") },
        )
        UpgradeSlotRow(
            title = "Ultimate: ${unit.template.ultimate.name}",
            rank = unit.doc.ultimateRank.toInt(),
            maxRank = 10,
            detail = unit.template.ultimate.description,
            onCycle = null,
            onUpgrade = { onUpgradeSlot("ULTIMATE") },
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun AttributeRow(
    label: String,
    natural: Int,
    trained: Int,
    gearAndPassive: Int,
    ceiling: Int,
    canTrain: Boolean,
    onTrain: () -> Unit,
) {
    Surface(
        color = PosterPanelNavy,
        border = BorderStroke(1.dp, PosterBorderInk),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = PosterAgedCream)
                Text(
                    text = "Nat $natural + Train $trained + Gear $gearAndPassive (Cap $ceiling)",
                    style = MaterialTheme.typography.labelSmall,
                    color = PosterMutedCream,
                )
            }
            IconButton(
                onClick = onTrain,
                enabled = canTrain,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Train $label",
                    tint = if (canTrain) PosterGoldHighlight else PosterBorderInk,
                )
            }
        }
    }
}

@Composable
private fun UpgradeSlotRow(
    title: String,
    rank: Int,
    maxRank: Int,
    detail: String,
    onCycle: (() -> Unit)?,
    onUpgrade: () -> Unit,
) {
    val creditCost = 65 + rank * 35
    val salvageCost = 15 + rank * 10
    Surface(
        color = PosterPanelNavy,
        border = BorderStroke(1.dp, PosterBorderInk),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "$title (Rk $rank/$maxRank)",
                    style = MaterialTheme.typography.titleSmall,
                    color = PosterAgedCream,
                    modifier = Modifier.weight(1f),
                )
                if (onCycle != null) {
                    OutlinedButton(
                        onClick = onCycle,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, PosterSteelBlue),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("SWAP", style = MaterialTheme.typography.labelSmall, color = PosterSteelBlue)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Button(
                    onClick = onUpgrade,
                    enabled = rank < maxRank,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PosterVermilion,
                        contentColor = PosterAgedCream,
                        disabledContainerColor = PosterSlateSurface,
                        disabledContentColor = PosterMutedCream,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Default.Upgrade, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (rank >= maxRank) "MAX" else "${creditCost}C/${salvageCost}S",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = PosterMutedCream)
        }
    }
}
