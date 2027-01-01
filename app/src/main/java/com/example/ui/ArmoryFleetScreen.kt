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
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.SilhouetteStyle
import com.example.domain.UnitCatalog
import com.example.domain.UnitCategory
import com.example.domain.UnitTemplate
import com.example.ui.components.IllustratedUnitPortrait
import com.example.ui.components.PosterHeroMode
import com.example.ui.components.PosterPanelCard
import com.example.ui.components.PosterSectionHeader
import com.example.ui.components.TheatricalHeroPoster
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterBorderInk
import com.example.ui.theme.PosterBurntOrange
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterPanelNavy
import com.example.ui.theme.PosterSageHighlight
import com.example.ui.theme.PosterSlateSurface
import com.example.ui.theme.PosterSteelBlue
import com.example.ui.theme.PosterVermilion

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

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            PosterPanelCard(
                accentBorder = PosterSteelBlue,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TheatricalHeroPoster(
                    mode = PosterHeroMode.ORBITAL_FLEET,
                    title = "ORBITAL FLEET ARMORY",
                    billingLine = "VENATOR & LAAT/i SUPPORT WING",
                    yearTag = "SILVER SCREEN EDITION",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9.4f),
                )
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "REPUBLIC ORBITAL FLEET WING",
                        style = MaterialTheme.typography.titleMedium,
                        color = PosterAgedCream,
                    )
                    Text(
                        text = "LAAT/i Strafing Support Rank $orbitalRank/10 • Direct ground strike damage +${orbitalRank * 18}",
                        style = MaterialTheme.typography.bodySmall,
                        color = PosterGoldHighlight,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onUpgradeOrbitalWing,
                        enabled = orbitalRank < 10 && hubState.profile.credits >= orbitalCost,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PosterSteelBlue.copy(alpha = 0.24f),
                            contentColor = PosterAgedCream,
                            disabledContainerColor = PosterSlateSurface,
                            disabledContentColor = PosterMutedCream,
                        ),
                        border = BorderStroke(1.dp, PosterSteelBlue.copy(alpha = 0.85f)),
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

        if (hubState.ships.isNotEmpty()) {
            item {
                PosterSectionHeader(
                    title = "Commissioned Fleet Units",
                    subtitle = "Shared four-attribute architecture across orbital assets.",
                    accentColor = PosterGoldHighlight,
                )
            }
            items(hubState.ships, key = { it.doc.id }) { ship ->
                PosterPanelCard(
                    containerColor = PosterPanelNavy,
                    accentBorder = PosterSteelBlue,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    ) {
                        IllustratedUnitPortrait(
                            silhouette = SilhouetteStyle.FLEET_SHIP,
                            isLeader = false,
                            accentColor = PosterSteelBlue,
                            modifier = Modifier.size(54.dp, 60.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "${ship.template.name.uppercase()} (${ship.template.role.displayName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PosterAgedCream,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Lv.${ship.doc.level}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PosterSageHighlight,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "WIS ${ship.stats.totalAttributes.wisdom} • CON ${ship.stats.totalAttributes.constitution} • STR ${ship.stats.totalAttributes.strength} • CHA ${ship.stats.totalAttributes.charisma}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PosterMutedCream,
                            )
                        }
                    }
                }
            }
        }

        item {
            PosterSectionHeader(
                title = "Republic Requisition Armory",
                subtitle = "100% earnable in campaign operations • Zero microtransactions.",
                accentColor = PosterVermilion,
            )
        }

        if (recruitableUnits.isEmpty()) {
            item {
                Surface(
                    color = PosterSlateSurface,
                    border = BorderStroke(1.dp, PosterSageHighlight),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "All Republic squads, leaders, and fleet wings have been commissioned!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PosterSageHighlight,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        } else {
            items(recruitableUnits, key = { it.id }) { template ->
                val canAfford = hubState.profile.credits >= template.recruitCostCredits
                val isLeader = template.category == UnitCategory.LEADER
                val portraitAccent = when (template.silhouette) {
                    SilhouetteStyle.ARC_TROOPER, SilhouetteStyle.CLONE_COMMANDER, SilhouetteStyle.SHOCK_TROOPER -> PosterVermilion
                    SilhouetteStyle.COMMANDO, SilhouetteStyle.SNIPER, SilhouetteStyle.ARF_RECON, SilhouetteStyle.FLEET_SHIP -> PosterSteelBlue
                    SilhouetteStyle.ANTI_ARMOR, SilhouetteStyle.AIRBORNE -> PosterGoldHighlight
                    SilhouetteStyle.JEDI_GENERAL -> PosterSageHighlight
                    else -> PosterBurntOrange
                }

                PosterPanelCard(
                    containerColor = PosterPanelNavy,
                    accentBorder = if (canAfford) portraitAccent else PosterBorderInk,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            IllustratedUnitPortrait(
                                silhouette = template.silhouette,
                                isLeader = isLeader,
                                accentColor = portraitAccent,
                                modifier = Modifier.size(56.dp, 66.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${template.name.uppercase()} • ${template.role.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PosterAgedCream,
                                )
                                Text(
                                    text = "${template.category.name} • Squad Size x${template.squadSize}",
                                    fontFamily = OswaldFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PosterSteelBlue,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = template.loreSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PosterMutedCream,
                                )
                            }
                            Text(
                                text = "${template.recruitCostCredits} Cr",
                                style = MaterialTheme.typography.titleSmall,
                                color = PosterGoldHighlight,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onRecruitUnit(template) },
                            enabled = canAfford,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PosterVermilion,
                                contentColor = PosterAgedCream,
                                disabledContainerColor = PosterSlateSurface,
                                disabledContentColor = PosterMutedCream,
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
