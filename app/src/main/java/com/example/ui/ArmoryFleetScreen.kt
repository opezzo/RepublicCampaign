package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.UnitCatalog
import com.example.domain.UnitCategory
import com.example.domain.UnitTemplate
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

@Composable
fun ArmoryFleetScreen(
    hubState: CampaignHubState,
    onRecruitUnit: (UnitTemplate) -> Unit,
    onUpgradeOrbitalWing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ownedTemplateIds = hubState.units.map { it.template.id }.toSet()
    val recruitableUnits = UnitCatalog.allTemplates.filter { it.id !in ownedTemplateIds }
    val orbitalRank = hubState.profile.orbitalWingRank.toInt()
    val orbitalCost = 150 + orbitalRank * 80

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_fleet_orbital_1798594918221)
    } else null

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CharcoalPanel),
                border = BorderStroke(1.5.dp, HoloCyan.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    AsyncImage(
                        model = R.drawable.img_fleet_orbital_1798594918221,
                        contentDescription = "Republic Fleet Orbital Wing",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    )
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "REPUBLIC ORBITAL FLEET WING",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CloneArmorWhite,
                                )
                                Text(
                                    text = "LAAT/i Strafing Support Rank $orbitalRank/10 • Direct ground strike damage +${orbitalRank * 18}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HoloCyan,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onUpgradeOrbitalWing,
                            enabled = orbitalRank < 10 && hubState.profile.credits >= orbitalCost,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HoloCyan,
                                contentColor = ObsidianNight,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("upgrade_orbital_wing_button"),
                        ) {
                            Icon(Icons.Default.Upgrade, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (orbitalRank >= 10) "ORBITAL WING AT MAX RANK" else "UPGRADE ORBITAL SUPPORT ($orbitalCost Credits)",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }

        if (hubState.ships.isNotEmpty()) {
            item {
                Text(
                    text = "COMMISSIONED FLEET UNITS (SHARED ATTRIBUTE ARCHITECTURE)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TacticalAmber,
                )
            }
            items(hubState.ships, key = { it.doc.id }) { ship ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = CharcoalPanel),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Flight, contentDescription = null, tint = HoloCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${ship.template.name} (${ship.template.role.displayName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CloneArmorWhite,
                                )
                            }
                            Text(
                                text = "Lv.${ship.doc.level}",
                                style = MaterialTheme.typography.labelMedium,
                                color = JediEmerald,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "WIS ${ship.stats.totalAttributes.wisdom} • CON ${ship.stats.totalAttributes.constitution} • STR ${ship.stats.totalAttributes.strength} • CHA ${ship.stats.totalAttributes.charisma}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CloneArmorMuted,
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "REPUBLIC REQUISITION ARMORY (100% EARNABLE — ZERO MICROTRANSACTIONS)",
                style = MaterialTheme.typography.labelMedium,
                color = CloneArmorWhite,
            )
        }

        if (recruitableUnits.isEmpty()) {
            item {
                Surface(
                    color = GunmetalSurface,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "All Republic squads, leaders, and fleet wings have been commissioned!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JediEmerald,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        } else {
            items(recruitableUnits, key = { it.id }) { template ->
                val canAfford = hubState.profile.credits >= template.recruitCostCredits
                Card(
                    colors = CardDefaults.cardColors(containerColor = CharcoalPanel),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${template.name} • ${template.role.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CloneArmorWhite,
                                )
                                Text(
                                    text = "${template.category.name} • Squad Size x${template.squadSize}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HoloCyan,
                                )
                            }
                            Text(
                                text = "${template.recruitCostCredits} Cr",
                                style = MaterialTheme.typography.titleSmall,
                                color = TacticalAmber,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = template.loreSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = CloneArmorMuted,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onRecruitUnit(template) },
                            enabled = canAfford,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RepublicCrimson,
                                contentColor = CloneArmorWhite,
                                disabledContainerColor = GunmetalSurface,
                                disabledContentColor = CloneArmorMuted,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("recruit_${template.id}"),
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (canAfford) "COMMISSION INTO FORCES" else "NEED ${template.recruitCostCredits} CREDITS",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}
