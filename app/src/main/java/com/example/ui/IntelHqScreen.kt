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
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.components.IllustratedCommanderPortrait
import com.example.ui.components.PosterPanelCard
import com.example.ui.components.PosterSectionHeader
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterAtmosphericBlue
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
            PosterPanelCard(
                accentBorder = PosterSteelBlue,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    PosterSectionHeader(
                        title = "Republic Intelligence HQ",
                        subtitle = "Sector branches monitor Separatist commander doctrine and recon freshness.",
                        accentColor = PosterSteelBlue,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Assign Reconnaissance Teams to raise targeting accuracy and counter enemy maneuvers across each planetary theater.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PosterMutedCream,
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

            PosterPanelCard(
                containerColor = PosterPanelNavy,
                accentBorder = if (intelDoc.captured) PosterSageHighlight else PosterVermilion.copy(alpha = 0.78f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IllustratedCommanderPortrait(
                            personality = commander.personality,
                            captured = intelDoc.captured,
                            modifier = Modifier.size(62.dp, 74.dp),
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = commander.name.uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PosterAgedCream,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    color = if (intelDoc.captured) PosterSageHighlight.copy(alpha = 0.22f) else PosterVermilion.copy(alpha = 0.24f),
                                    border = BorderStroke(1.dp, if (intelDoc.captured) PosterSageHighlight else PosterVermilion),
                                    shape = MaterialTheme.shapes.extraSmall,
                                ) {
                                    Text(
                                        text = if (intelDoc.captured) "CAPTURED" else "AT LARGE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (intelDoc.captured) PosterSageHighlight else PosterAgedCream,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Text(
                                text = "${commander.title} • ${commander.intelBranch}",
                                fontFamily = OswaldFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = PosterGoldHighlight,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Doctrine: ${commander.personality.label} — ${commander.personality.description}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PosterMutedCream,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "COUNTERINTEL BRIEF: ${commander.counterIntelHint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = PosterSteelBlue,
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CONFIDENCE $confidence%", style = MaterialTheme.typography.labelSmall, color = PosterMutedCream)
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { confidence / 100f },
                                color = PosterAtmosphericBlue,
                                trackColor = PosterSlateSurface,
                                modifier = Modifier.fillMaxWidth().height(5.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("FRESHNESS $freshness%", style = MaterialTheme.typography.labelSmall, color = PosterMutedCream)
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { freshness / 100f },
                                color = PosterGoldHighlight,
                                trackColor = PosterSlateSurface,
                                modifier = Modifier.fillMaxWidth().height(5.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Encounters: ${intelDoc.encounters} • Defeats: ${intelDoc.defeats} • Last Observed: ${intelDoc.lastTactic}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PosterMutedCream,
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onToggleRecon(intelDoc) },
                        shape = MaterialTheme.shapes.extraSmall,
                        border = BorderStroke(1.dp, if (intelDoc.assignedRecon) PosterSageHighlight else PosterBorderInk),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (intelDoc.assignedRecon) PosterAtmosphericBlue else PosterSlateSurface,
                            contentColor = PosterAgedCream,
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
