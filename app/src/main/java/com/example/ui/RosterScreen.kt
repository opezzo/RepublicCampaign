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
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.EquipSlot
import com.example.domain.ProgressionRules
import com.example.domain.UnitCatalog
import com.example.domain.UnitCategory
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CloneArmorMuted
import com.example.ui.theme.CloneArmorWhite
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.JediEmerald
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.RepublicCrimson
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.TacticalAmber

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
            Card(
                colors = CardDefaults.cardColors(containerColor = CharcoalPanel),
                border = BorderStroke(1.5.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "ACTIVE BATTLE FORMATION",
                        style = MaterialTheme.typography.titleMedium,
                        color = CloneArmorWhite,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Deploy up to 6 Clone Squads and 2 Leaders. Clone Troopers anchor the core line.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CloneArmorMuted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "CLONE SQUADS (${hubState.deployedSquads.size}/6)",
                        style = MaterialTheme.typography.labelSmall,
                        color = HoloCyan,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (slot in 0..5) {
                            val assigned = hubState.deployedSquads.firstOrNull { it.doc.deployedSlot.toInt() == slot }
                            Surface(
                                color = if (assigned != null) HoloCyan.copy(alpha = 0.18f) else GunmetalSurface,
                                border = BorderStroke(1.dp, if (assigned != null) HoloCyan else SlateBorder),
                                shape = MaterialTheme.shapes.extraSmall,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable(enabled = assigned != null) {
                                        assigned?.let { inspectedUnitId = it.doc.id }
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(2.dp)) {
                                    Text(
                                        text = assigned?.template?.role?.shortCode ?: "---",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (assigned != null) CloneArmorWhite else CloneArmorMuted,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "COMMAND LEADERS (${hubState.deployedLeaders.size}/2)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalAmber,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (slot in 6..7) {
                            val assigned = hubState.deployedLeaders.firstOrNull { it.doc.deployedSlot.toInt() == slot }
                            Surface(
                                color = if (assigned != null) TacticalAmber.copy(alpha = 0.16f) else GunmetalSurface,
                                border = BorderStroke(1.dp, if (assigned != null) TacticalAmber else SlateBorder),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable(enabled = assigned != null) {
                                        assigned?.let { inspectedUnitId = it.doc.id }
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text(
                                        text = assigned?.template?.name ?: "OPEN LEADER SLOT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (assigned != null) CloneArmorWhite else CloneArmorMuted,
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
            containerColor = CharcoalPanel,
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

    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalPanel),
        border = BorderStroke(1.dp, if (deployed) (if (isLeader) TacticalAmber else HoloCyan) else SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("unit_card_${unit.template.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = if (isLeader) TacticalAmber.copy(alpha = 0.2f) else RepublicCrimson.copy(alpha = 0.22f),
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                text = unit.template.role.shortCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLeader) TacticalAmber else CloneArmorWhite,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = unit.template.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = CloneArmorWhite,
                        )
                    }
                    Text(
                        text = "${unit.template.callsign} • Squad x${unit.template.squadSize} • Lv.$lv/${ProgressionRules.MAX_LEVEL}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CloneArmorMuted,
                    )
                }

                OutlinedButton(
                    onClick = onToggleDeploy,
                    border = BorderStroke(1.dp, if (deployed) RepublicCrimson else HoloCyan),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_deploy_${unit.template.id}"),
                ) {
                    Text(
                        text = if (deployed) "BENCH" else "DEPLOY",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (deployed) RepublicCrimson else HoloCyan,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (unit.doc.xp.toFloat() / xpNeeded).coerceIn(0f, 1f) },
                color = JediEmerald,
                trackColor = GunmetalSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "PWR ${unit.stats.powerRating} • HP ${unit.stats.maxHp.toInt()} • DMG ${unit.stats.attackDamage.toInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CloneArmorWhite,
                )
                if (unit.stats.unspentTrainingPoints > 0) {
                    Text(
                        text = "+${unit.stats.unspentTrainingPoints} TRAIN PTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalAmber,
                    )
                } else {
                    Text(
                        text = "INSPECT DOSSIER",
                        style = MaterialTheme.typography.labelSmall,
                        color = HoloCyan,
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = unit.template.name.uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CloneArmorWhite,
                )
                Text(
                    text = "${unit.template.role.displayName} • Level ${unit.doc.level}/100 • Battles ${unit.doc.battlesFought}",
                    style = MaterialTheme.typography.bodySmall,
                    color = HoloCyan,
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close dossier", tint = CloneArmorWhite)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = unit.template.loreSummary,
            style = MaterialTheme.typography.bodySmall,
            color = CloneArmorMuted,
        )

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = SlateBorder)
        Spacer(modifier = Modifier.height(10.dp))

        // Universal 4 Attributes + Reversible Training
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Text(
                    text = "UNIVERSAL ATTRIBUTES",
                    style = MaterialTheme.typography.titleSmall,
                    color = CloneArmorWhite,
                )
                Text(
                    text = "Unspent Training Points: ${unit.stats.unspentTrainingPoints}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalAmber,
                )
            }
            OutlinedButton(
                onClick = onRespecTraining,
                enabled = credits >= ProgressionRules.RESPEC_COST_CREDITS,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("respec_training_button"),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "RESPEC (${ProgressionRules.RESPEC_COST_CREDITS} Cr)",
                    style = MaterialTheme.typography.labelSmall,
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
        HorizontalDivider(color = SlateBorder)
        Spacer(modifier = Modifier.height(10.dp))

        // Equipment & Ability Loadouts (Never resets XP)
        Text(
            text = "EQUIPMENT & LOADOUT (SWAP FREELY)",
            style = MaterialTheme.typography.titleSmall,
            color = CloneArmorWhite,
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
        color = GunmetalSurface,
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
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = CloneArmorWhite)
                Text(
                    text = "Nat $natural + Train $trained + Gear $gearAndPassive (Cap $ceiling)",
                    style = MaterialTheme.typography.labelSmall,
                    color = CloneArmorMuted,
                )
            }
            IconButton(
                onClick = onTrain,
                enabled = canTrain,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Train $label",
                    tint = if (canTrain) TacticalAmber else SlateBorder,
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
        color = GunmetalSurface,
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
                    color = CloneArmorWhite,
                    modifier = Modifier.weight(1f),
                )
                if (onCycle != null) {
                    OutlinedButton(
                        onClick = onCycle,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("SWAP", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Button(
                    onClick = onUpgrade,
                    enabled = rank < maxRank,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RepublicCrimson,
                        contentColor = CloneArmorWhite,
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
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = CloneArmorMuted)
        }
    }
}
