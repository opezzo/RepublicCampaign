package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CommanderIntelDoc
import com.example.domain.CampaignCatalog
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
fun IntelHqScreen(
    hubState: CampaignHubState,
    onToggleRecon: (CommanderIntelDoc) -> Unit,
    modifier: Modifier = Modifier,
) {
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
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Radar,
                            contentDescription = "Republic Intelligence HQ",
                            tint = HoloCyan,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "REPUBLIC INTELLIGENCE HEADQUARTERS",
                            style = MaterialTheme.typography.titleMedium,
                            color = CloneArmorWhite,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Regional branches track Separatist commander doctrine, counterintelligence threats, and recon freshness. Assign Recon to raise combat targeting accuracy in that theater.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CloneArmorMuted,
                    )
                }
            }
        }

        items(CampaignCatalog.commanders, key = { it.id }) { commander ->
            val intelDoc = hubState.intel[commander.id] ?: CommanderIntelDoc(
                id = commander.id,
                commanderId = commander.id,
            )
            val confidence = intelDoc.intelConfidence.toInt()
            val freshness = intelDoc.intelFreshness.toInt()

            Card(
                colors = CardDefaults.cardColors(containerColor = CharcoalPanel),
                border = BorderStroke(1.dp, if (intelDoc.captured) JediEmerald else SlateBorder),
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
                                text = commander.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = CloneArmorWhite,
                            )
                            Text(
                                text = "${commander.title} • ${commander.intelBranch}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TacticalAmber,
                            )
                        }
                        Surface(
                            color = if (intelDoc.captured) JediEmerald.copy(alpha = 0.2f) else RepublicCrimson.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, if (intelDoc.captured) JediEmerald else RepublicCrimson),
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                text = if (intelDoc.captured) "CAPTURED" else "AT LARGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (intelDoc.captured) JediEmerald else CloneArmorWhite,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Doctrine: ${commander.personality.label} — ${commander.personality.description}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CloneArmorMuted,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Counterintel Brief: ${commander.counterIntelHint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = HoloCyan,
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CONFIDENCE $confidence%", style = MaterialTheme.typography.labelSmall, color = CloneArmorMuted)
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { confidence / 100f },
                                color = HoloCyan,
                                trackColor = GunmetalSurface,
                                modifier = Modifier.fillMaxWidth().height(5.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("FRESHNESS $freshness%", style = MaterialTheme.typography.labelSmall, color = CloneArmorMuted)
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { freshness / 100f },
                                color = JediEmerald,
                                trackColor = GunmetalSurface,
                                modifier = Modifier.fillMaxWidth().height(5.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Encounters: ${intelDoc.encounters} • Defeats: ${intelDoc.defeats} • Last Observed: ${intelDoc.lastTactic}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CloneArmorMuted,
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onToggleRecon(intelDoc) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (intelDoc.assignedRecon) JediEmerald else GunmetalSurface,
                            contentColor = if (intelDoc.assignedRecon) ObsidianNight else CloneArmorWhite,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("recon_toggle_${commander.id}"),
                    ) {
                        Icon(
                            imageVector = if (intelDoc.assignedRecon) Icons.Default.VerifiedUser else Icons.Default.GpsFixed,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (intelDoc.assignedRecon) "RECON TEAMS ACTIVE (+FRESHNESS ON SORTIES)" else "ASSIGN RECONNAISSANCE TEAMS",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}
