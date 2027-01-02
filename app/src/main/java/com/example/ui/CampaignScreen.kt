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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CampaignCatalog
import com.example.domain.DeploymentConfig
import com.example.domain.MissionDef
import com.example.domain.MissionResolver
import com.example.ui.components.PosterHeroMode
import com.example.ui.components.PosterPanelCard
import com.example.ui.components.PosterSectionHeader
import com.example.ui.components.TheatricalHeroPoster
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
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

@Composable
fun CampaignScreen(
    hubState: CampaignHubState,
    onDeployMission: (MissionDef) -> Unit,
    modifier: Modifier = Modifier,
) {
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
                    mode = PosterHeroMode.CAMPAIGN_WAR,
                    title = "GALACTIC WAR THEATERS",
                    billingLine = "UNLIMITED CAMPAIGN · ADAPTIVE SEPARATIST AI",
                    yearTag = "SILVER SCREEN EDITION",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9.4f),
                )
                Column(modifier = Modifier.padding(14.dp)) {
                    PosterSectionHeader(
                        title = "Formation Readiness",
                        subtitle = "Deploy up to ${DeploymentConfig.MAX_DEPLOYED_SQUADS} squads and ${DeploymentConfig.MAX_DEPLOYED_LEADERS} leader across active theaters.",
                        accentColor = PosterGoldHighlight,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ReadinessChip(
                            label = "SQUADS",
                            value = "${hubState.deployedSquads.size}/${DeploymentConfig.MAX_DEPLOYED_SQUADS}",
                            accent = PosterSteelBlue,
                            modifier = Modifier.weight(1f),
                        )
                        ReadinessChip(
                            label = "LEADER",
                            value = "${hubState.deployedLeaders.size}/${DeploymentConfig.MAX_DEPLOYED_LEADERS}",
                            accent = PosterGoldHighlight,
                            modifier = Modifier.weight(1f),
                        )
                        ReadinessChip(
                            label = "POWER",
                            value = "${hubState.totalDeployedPower}",
                            accent = PosterSageHighlight,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        val completedIds = hubState.missions.filterValues { it.completed }.keys
        items(CampaignCatalog.missions, key = { it.id }) { mission ->
            val progress = hubState.missions[mission.id]
            val prereqMet = MissionResolver.isMissionUnlocked(mission, completedIds)
            val commander = CampaignCatalog.commanderById(mission.commanderId)
            val intel = hubState.intel[mission.commanderId]

            MissionCard(
                mission = mission,
                commanderName = commander.name,
                personalityLabel = commander.personality.label,
                intelConfidence = intel?.intelConfidence?.toInt() ?: 40,
                unlocked = prereqMet,
                completed = progress?.completed == true,
                stars = progress?.stars?.toInt() ?: 0,
                bestTimeSec = progress?.bestTimeSec?.toInt() ?: 0,
                onDeploy = { onDeployMission(mission) },
            )
        }
    }
}

@Composable
private fun ReadinessChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = PosterSlateSurface,
        border = BorderStroke(1.dp, PosterCreamRule.copy(alpha = 0.7f)),
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = PosterMutedCream)
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = accent)
        }
    }
}

@Composable
private fun MissionCard(
    mission: MissionDef,
    commanderName: String,
    personalityLabel: String,
    intelConfidence: Int,
    unlocked: Boolean,
    completed: Boolean,
    stars: Int,
    bestTimeSec: Int,
    onDeploy: () -> Unit,
) {
    val theaterColor = Color(mission.theater.accentHex)
    val chapterNumeral = when (mission.orderIndex) {
        1 -> "OP I"
        2 -> "OP II"
        3 -> "OP III"
        4 -> "OP IV"
        5 -> "OP V"
        6 -> "OP VI"
        else -> "OP VII"
    }

    PosterPanelCard(
        containerColor = if (unlocked) PosterPanelNavy else PosterPanelNavy.copy(alpha = 0.62f),
        accentBorder = if (unlocked) theaterColor else PosterBorderInk,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    color = theaterColor.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, theaterColor),
                    shape = MaterialTheme.shapes.extraSmall,
                ) {
                    Text(
                        text = "$chapterNumeral • ${mission.theater.label.uppercase()} • ${mission.missionType.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PosterAgedCream,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                if (completed) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(3) { idx ->
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (idx < stars) PosterGoldHighlight else PosterBorderInk,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else {
                    Text(
                        text = "REC LV.${mission.recommendedLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PosterGoldHighlight,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = mission.title.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = PosterAgedCream,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = mission.objectiveSummary,
                style = MaterialTheme.typography.bodySmall,
                color = PosterMutedCream,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "OBJECTIVE: ${mission.objective.label.uppercase()}",
                fontFamily = OswaldFamily,
                style = MaterialTheme.typography.labelSmall,
                color = PosterSteelBlue,
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "ENEMY CO: $commanderName ($personalityLabel)",
                    fontFamily = OswaldFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = PosterGoldHighlight,
                )
                Text(
                    text = "INTEL $intelConfidence%",
                    fontFamily = OswaldFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = PosterSteelBlue,
                )
            }

            if (bestTimeSec > 0) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "BEST CLEAR: ${bestTimeSec}s • +${mission.rewardCredits} Cr / +${mission.rewardSalvage} Salvage",
                    style = MaterialTheme.typography.labelSmall,
                    color = PosterSageHighlight,
                )
            } else {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "REWARD: +${mission.rewardCredits} Credits • +${mission.rewardSalvage} Salvage • +${mission.baseXpReward} XP",
                    style = MaterialTheme.typography.labelSmall,
                    color = PosterMutedCream,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onDeploy,
                enabled = unlocked,
                shape = MaterialTheme.shapes.extraSmall,
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        !unlocked -> PosterBorderInk.copy(alpha = 0.5f)
                        completed -> PosterGoldHighlight.copy(alpha = 0.6f)
                        else -> PosterSteelBlue.copy(alpha = 0.9f)
                    },
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (completed) PosterBurntOrange.copy(alpha = 0.88f) else PosterSteelBlue.copy(alpha = 0.24f),
                    contentColor = PosterAgedCream,
                    disabledContainerColor = PosterSlateSurface,
                    disabledContentColor = PosterMutedCream,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("deploy_mission_${mission.id}"),
            ) {
                Icon(
                    imageVector = when {
                        !unlocked -> Icons.Default.Lock
                        completed -> Icons.Default.Refresh
                        else -> Icons.Default.PlayArrow
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        !unlocked -> "COMPLETE PREVIOUS SECTOR TO UNLOCK"
                        completed -> "REPLAY OPERATION (FREE)"
                        else -> "DEPLOY FORMATION"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
