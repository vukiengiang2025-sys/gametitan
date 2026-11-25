package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.MissionAndNovaCatalog
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.HealthyGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaPurple
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningGold
import com.example.ui.viewmodel.HangarUiState

@Composable
fun MissionsScreen(
    uiState: HangarUiState,
    onDeployMission: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "CHIẾN DỊCH BẢO VỆ TRÁI ĐẤT",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "8 nhiệm vụ qua 5 phân khu thành phố đổ nát — kết hợp sinh tồn Human Mode và giao tranh Titan Mode.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        items(MissionAndNovaCatalog.campaignMissions, key = { it.id }) { mission ->
            val progress = uiState.missionProgress.find { it.missionId == mission.id }
            val unlocked = progress?.isUnlocked == true
            val completed = progress?.isCompleted == true

            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        mission.hasBoss && unlocked -> CriticalRed
                        completed -> HealthyGreen.copy(alpha = 0.6f)
                        unlocked -> CyanSecondary.copy(alpha = 0.5f)
                        else -> SteelBorder
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mission_card_${mission.id}")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = (if (mission.hasBoss) CriticalRed else CyanSecondary).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${mission.district.codeName} • ${mission.district.titleVi}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (mission.hasBoss) CriticalRed else CyanSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (completed) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                repeat(progress.stars) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = WarningGold)
                                }
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Default.CheckCircle, contentDescription = "Hoàn thành", tint = HealthyGreen)
                            }
                        } else if (!unlocked) {
                            Icon(Icons.Default.Lock, contentDescription = "Chưa mở khóa", tint = TextSecondary)
                        }
                    }

                    Text(
                        text = mission.titleVi,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (unlocked) Color.White else TextSecondary
                    )
                    Text(
                        text = mission.objectiveVi,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "+${mission.rewardScrap} Scrap",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberPrimary
                        )
                        Text(
                            text = "+${mission.rewardEnergyCells} Energy",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanSecondary
                        )
                        Text(
                            text = "+${mission.rewardAlienTech} Alien Tech",
                            style = MaterialTheme.typography.labelSmall,
                            color = PlasmaPurple
                        )
                    }

                    if (mission.unlockMechReward != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = WarningGold)
                            Text(
                                text = "Mở khóa Mech mới: ${mission.unlockMechReward.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningGold
                            )
                        }
                    }

                    Button(
                        onClick = { onDeployMission(mission.id) },
                        enabled = unlocked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (mission.hasBoss) CriticalRed else AmberPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_${mission.id}")
                    ) {
                        Icon(if (unlocked) Icons.Default.PlayArrow else Icons.Default.Lock, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                !unlocked -> "Hoàn thành nhiệm vụ trước để mở"
                                completed -> "Chơi lại nhiệm vụ (Điểm cao: ${progress.bestScore})"
                                else -> "Bắt đầu nhiệm vụ 3D"
                            }
                        )
                    }
                }
            }
        }
    }
}
