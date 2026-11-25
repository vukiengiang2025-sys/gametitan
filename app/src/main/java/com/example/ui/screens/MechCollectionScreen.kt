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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.MechOwnershipState
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.HealthyGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.SteelSurfaceHigh
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningGold
import com.example.ui.viewmodel.HangarUiState

@Composable
fun MechCollectionScreen(
    uiState: HangarUiState,
    onSetActiveMech: (String) -> Unit,
    onRestoreMech: (String) -> Unit,
    onInspectAndCustomize: (String) -> Unit,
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
                    text = "BỘ SƯU TẬP TITAN (${uiState.mechs.count { it.ownershipState != MechOwnershipState.LOCKED }}/${uiState.mechs.size})",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "Mỗi cỗ máy sở hữu vai trò chiến đấu, quán tính di chuyển, kỹ năng và ngưỡng giáp riêng.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        items(uiState.mechs, key = { it.id }) { mech ->
            val accent = Color(mech.mechClass.accentColorHex)
            val stateColor = when (mech.ownershipState) {
                MechOwnershipState.ACTIVE -> HealthyGreen
                MechOwnershipState.STORED -> CyanSecondary
                MechOwnershipState.DAMAGED -> WarningGold
                MechOwnershipState.LOCKED -> CriticalRed
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(
                    width = if (mech.ownershipState == MechOwnershipState.ACTIVE) 1.5.dp else 1.dp,
                    color = if (mech.ownershipState == MechOwnershipState.ACTIVE) AmberPrimary else SteelBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mech_card_${mech.id}")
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
                                text = mech.mechClass.displayName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = accent
                            )
                            Text(
                                text = "${mech.callsign} • ${mech.mechClass.roleTitle} • Lv.${mech.level}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Surface(
                            color = stateColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, stateColor)
                        ) {
                            Text(
                                text = mech.ownershipState.labelVi,
                                style = MaterialTheme.typography.labelSmall,
                                color = stateColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = mech.loreSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    // Key identity stats row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatBadge("Tốc độ", "${mech.mechClass.baseSpeed.toInt()}")
                        StatBadge("Giáp", "${(mech.mechClass.baseArmor * 100).toInt()}%")
                        StatBadge("Năng lượng", "${mech.mechClass.baseEnergy.toInt()}")
                        StatBadge("Giới hạn sửa", "${(mech.permanentArmorCap * 100).toInt()}%")
                    }

                    // Special Ability
                    Surface(
                        color = SteelSurfaceHigh,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Kỹ năng: ${mech.mechClass.specialName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent
                            )
                            Text(
                                text = mech.mechClass.specialDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }

                    // Integrity bar
                    val hpPct = (mech.totalIntegrityRatio * 100).toInt()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Độ toàn vẹn 9 bộ phận", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("$hpPct%", style = MaterialTheme.typography.labelSmall, color = stateColor)
                        }
                        LinearProgressIndicator(
                            progress = { mech.totalIntegrityRatio },
                            color = stateColor,
                            trackColor = SteelSurfaceHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (mech.ownershipState) {
                            MechOwnershipState.ACTIVE -> {
                                OutlinedButton(
                                    onClick = { onInspectAndCustomize(mech.id) },
                                    border = BorderStroke(1.dp, CyanSecondary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("customize_${mech.id}")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = HealthyGreen)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Đang trực chiến • Tùy biến 3D")
                                }
                            }
                            MechOwnershipState.STORED -> {
                                Button(
                                    onClick = { onSetActiveMech(mech.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianBg),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("deploy_${mech.id}")
                                ) {
                                    Icon(Icons.Default.RocketLaunch, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Triển khai")
                                }
                                OutlinedButton(
                                    onClick = { onInspectAndCustomize(mech.id) },
                                    border = BorderStroke(1.dp, SteelBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("customize_${mech.id}")
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tùy biến")
                                }
                            }
                            MechOwnershipState.DAMAGED, MechOwnershipState.LOCKED -> {
                                Button(
                                    onClick = { onRestoreMech(mech.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanSecondary, contentColor = ObsidianBg),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("restore_${mech.id}")
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Khôi phục (60 Scrap, 6 Energy)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}
