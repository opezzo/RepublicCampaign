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
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.CampaignCatalog
import com.example.domain.MissionDef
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
fun CampaignScreen(
    hubState: CampaignHubState,
    onDeployMission: (MissionDef) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_campaign_hero_1798594906241)
    } else null

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CharcoalPanel),
                border = BorderStroke(1.5.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    AsyncImage(
                        model = R.drawable.img_campaign_hero_1798594906241,
                        contentDescription = "Galactic Campaign Frontline",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    )
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "GALACTIC WAR THEATERS",
                            style = MaterialTheme.typography.headlineSmall,
                            color = CloneArmorWhite,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Unlimited replayability • No stamina locks • Adaptive Separatist Command AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = HoloCyan,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ReadinessChip(
                                label = "SQUADS",
                                value = "${hubState.deployedSquads.size}/6",
                                accent = HoloCyan,
                                modifier = Modifier.weight(1f),
                            )
                            ReadinessChip(
                                label = "LEADERS",
                                value = "${hubState.deployedLeaders.size}/2",
                                accent = TacticalAmber,
                                modifier = Modifier.weight(1f),
                            )
                            ReadinessChip(
                                label = "POWER",
                                value = "${hubState.totalDeployedPower}",
                                accent = JediEmerald,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        items(CampaignCatalog.missions, key = { it.id }) { mission ->
            val progress = hubState.missions[mission.id]
            val prereqMet = mission.prerequisiteMissionId == null ||
                (hubState.missions[mission.prerequisiteMissionId]?.completed == true)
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
        color = GunmetalSurface,
        border = BorderStroke(1.dp, SlateBorder),
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = CloneArmorMuted)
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
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (unlocked) CharcoalPanel else CharcoalPanel.copy(alpha = 0.55f),
        ),
        border = BorderStroke(1.2.dp, if (unlocked) theaterColor.copy(alpha = 0.7f) else SlateBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    color = theaterColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, theaterColor),
                    shape = MaterialTheme.shapes.extraSmall,
                ) {
                    Text(
                        text = "${mission.theater.label.uppercase()} • ${mission.missionType.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CloneArmorWhite,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                if (completed) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(3) { idx ->
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (idx < stars) TacticalAmber else SlateBorder,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else {
                    Text(
                        text = "REC LV.${mission.recommendedLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalAmber,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${mission.orderIndex}. ${mission.title}",
                style = MaterialTheme.typography.titleMedium,
                color = CloneArmorWhite,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = mission.objectiveSummary,
                style = MaterialTheme.typography.bodySmall,
                color = CloneArmorMuted,
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Enemy CO: $commanderName ($personalityLabel)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalAmber,
                )
                Text(
                    text = "Intel $intelConfidence%",
                    style = MaterialTheme.typography.labelSmall,
                    color = HoloCyan,
                )
            }

            if (bestTimeSec > 0) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Best Clear: ${bestTimeSec}s • Reward: +${mission.rewardCredits} Cr / +${mission.rewardSalvage} Salvage",
                    style = MaterialTheme.typography.labelSmall,
                    color = JediEmerald,
                )
            } else {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Reward: +${mission.rewardCredits} Credits • +${mission.rewardSalvage} Salvage • +${mission.baseXpReward} XP",
                    style = MaterialTheme.typography.labelSmall,
                    color = CloneArmorMuted,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onDeploy,
                enabled = unlocked,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (completed) HoloCyan else RepublicCrimson,
                    contentColor = if (completed) ObsidianNight else CloneArmorWhite,
                    disabledContainerColor = GunmetalSurface,
                    disabledContentColor = CloneArmorMuted,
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
