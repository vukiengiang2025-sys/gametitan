package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.MechCatalog
import com.example.domain.model.MissionAndNovaCatalog
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.HealthyGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaPurple
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.SteelSurfaceHigh
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningGold
import com.example.ui.viewmodel.HangarUiState

@Composable
fun HangarHomeScreen(
    uiState: HangarUiState,
    onDeployMission: (String) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenCollection: () -> Unit,
    onOpenMissions: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeMech = uiState.activeMech
    val nextMission = MissionAndNovaCatalog.campaignMissions.firstOrNull { def ->
        val prog = uiState.missionProgress.find { it.missionId == def.id }
        prog != null && prog.isUnlocked && !prog.isCompleted
    } ?: MissionAndNovaCatalog.campaignMissions.first()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(215.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hangar_hero_1795625513651),
                    contentDescription = "Hangar chiến dịch Titan Vanguard",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x330B0F14), Color(0xCC0B0F14), ObsidianBg)
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "PILOT ${uiState.pilot.callsign} • LV.${uiState.pilot.level}",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyanSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianBg.copy(alpha = 0.78f))
                            .testTag("settings_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Cài đặt hệ thống",
                            tint = Color.White
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "TITAN: LAST PILOT",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Chế độ: Offline • Camera: ${uiState.settings.cameraMode.labelVi}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberPrimary
                    )
                }
            }
        }

        // Resource Inventory Strip
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ResourceStatPill("SCRAP", uiState.pilot.scrapMetal, AmberPrimary)
                    ResourceStatPill("ENERGY", uiState.pilot.energyCells, CyanSecondary)
                    ResourceStatPill("ALIEN", uiState.pilot.alienTech, PlasmaPurple)
                    ResourceStatPill("REPAIR", uiState.pilot.repairKits, HealthyGreen)
                }
            }
        }

        // Active Titan Readiness Card
        if (activeMech != null) {
            item {
                val mods = MechCatalog.computeOperationalModifiers(activeMech.parts)
                val integrityPct = (activeMech.totalIntegrityRatio * 100).toInt()
                val statusColor = when {
                    integrityPct >= 80 -> HealthyGreen
                    integrityPct >= 45 -> WarningGold
                    else -> CriticalRed
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = SteelSurface),
                    border = BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCustomize() }
                        .testTag("active_mech_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TITAN ĐANG TRIỂN KHAI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberPrimary
                                )
                                Text(
                                    text = "${activeMech.mechClass.displayName} (${activeMech.callsign})",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeMech.mechClass.roleTitle} • Cấp ${activeMech.level}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Surface(
                                color = statusColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, statusColor)
                            ) {
                                Text(
                                    text = "$integrityPct% HP",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { activeMech.totalIntegrityRatio },
                            color = statusColor,
                            trackColor = SteelSurfaceHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )

                        if (mods.activeWarnings.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Cảnh báo hư hại",
                                    tint = CriticalRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = mods.activeWarnings.first(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CriticalRed
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenCustomize,
                                border = BorderStroke(1.dp, CyanSecondary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("hangar_customize_button")
                            ) {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sửa & Ghép", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenCollection,
                                border = BorderStroke(1.dp, SteelBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("hangar_collection_button")
                            ) {
                                Icon(Icons.Default.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Đổi Mech", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Next Campaign Mission Deploy Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurfaceHigh),
                border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = CyanSecondary)
                        Text(
                            text = "NHIỆM VỤ TIẾP THEO • ${nextMission.district.codeName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyanSecondary
                        )
                    }
                    Text(
                        text = nextMission.titleVi,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = nextMission.objectiveVi,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onDeployMission(nextMission.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianBg),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(50.dp)
                                .testTag("deploy_mission_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("TRIỂN KHAI 3D", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenMissions,
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("all_missions_button")
                        ) {
                            Text("Chiến dịch")
                        }
                    }
                }
            }
        }

        // NOVA AI Companion Briefing
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.FlashOn,
                        contentDescription = "NOVA Companion",
                        tint = CyanSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "NOVA // TRỢ LÝ CHIẾN THUẬT NỘI BỘ",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyanSecondary
                        )
                        Text(
                            text = nextMission.briefingVi,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceStatPill(label: String, value: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = color
        )
    }
}
