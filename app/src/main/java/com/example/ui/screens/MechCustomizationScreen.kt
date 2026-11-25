package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.domain.model.MechCatalog
import com.example.domain.model.MechPartType
import com.example.domain.model.ModuleSlotType
import com.example.domain.model.ModuleTechOrigin
import com.example.engine.TitanGLSurfaceView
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
fun MechCustomizationScreen(
    uiState: HangarUiState,
    onSelectMech: (String) -> Unit,
    onRepairPart: (String, MechPartType) -> Unit,
    onRepairAllWithKit: (String) -> Unit,
    onEquipModule: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val mech = uiState.selectedCustomizeMech ?: return
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var selectedSlot by remember { mutableStateOf(ModuleSlotType.RIGHT_WEAPON) }
    var previewGlView by remember { mutableStateOf<TitanGLSurfaceView?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> previewGlView?.onPause()
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> previewGlView?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            previewGlView?.onPause()
        }
    }

    val mods = MechCatalog.computeOperationalModifiers(mech.parts)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mech switcher chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.mechs, key = { it.id }) { item ->
                    FilterChip(
                        selected = item.id == mech.id,
                        onClick = { onSelectMech(item.id) },
                        label = { Text(item.mechClass.displayName) },
                        modifier = Modifier.testTag("select_mech_chip_${item.id}")
                    )
                }
            }
        }

        // Real-time 3D OpenGL ES 3.0 Turntable Preview (visibly reflects modular attachments & broken limbs!)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, CyanSecondary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        TitanGLSurfaceView(ctx, simulation = null, previewOnly = true).apply {
                            updatePreviewMech(mech)
                            previewGlView = this
                        }
                    },
                    update = { view ->
                        view.updatePreviewMech(mech)
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = ObsidianBg.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "XEM TRƯỚC 3D THỜI GIAN THỰC • ${mech.callsign}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = ObsidianBg.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Scrap: ${uiState.pilot.scrapMetal} • Alien: ${uiState.pilot.alienTech} • Kits: ${uiState.pilot.repairKits}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // 9-Part Damage & Repair Section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CHẨN ĐOÁN & SỬA CHỮA 9 BỘ PHẬN",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberPrimary
                        )
                        OutlinedButton(
                            onClick = { onRepairAllWithKit(mech.id) },
                            border = BorderStroke(1.dp, HealthyGreen),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("repair_all_kit_button")
                        ) {
                            Icon(Icons.Default.Healing, contentDescription = null, tint = HealthyGreen)
                            Spacer(Modifier.width(4.dp))
                            Text("Dùng Kit (${uiState.pilot.repairKits})")
                        }
                    }

                    if (mods.activeWarnings.isNotEmpty()) {
                        mods.activeWarnings.forEach { warn ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = CriticalRed)
                                Text(warn, style = MaterialTheme.typography.labelSmall, color = CriticalRed)
                            }
                        }
                    }

                    MechPartType.entries.forEach { partType ->
                        val part = mech.parts[partType]
                        if (part != null) {
                            val color = when {
                                part.isDestroyed -> CriticalRed
                                part.isDamaged -> WarningGold
                                else -> HealthyGreen
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(partType.labelVi, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                        Text(
                                            text = "${part.currentHp.toInt()}/${part.maxHp.toInt()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = color
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    LinearProgressIndicator(
                                        progress = { part.ratio },
                                        color = color,
                                        trackColor = SteelSurfaceHigh,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                }
                                Button(
                                    onClick = { onRepairPart(mech.id, partType) },
                                    enabled = part.ratio < 0.99f * mech.permanentArmorCap,
                                    colors = ButtonDefaults.buttonColors(containerColor = SteelSurfaceHigh, contentColor = CyanSecondary),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("repair_part_${partType.name.lowercase()}")
                                ) {
                                    Text("Sửa 20S", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Modular Socket Selection & Alien Fusion
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "LẮP RÁP MÔ-ĐUN & DUNG HỢP NGOẠI LAI",
                    style = MaterialTheme.typography.labelLarge,
                    color = CyanSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ModuleSlotType.entries) { slot ->
                        FilterChip(
                            selected = selectedSlot == slot,
                            onClick = { selectedSlot = slot },
                            label = { Text(slot.labelVi) },
                            modifier = Modifier.testTag("slot_chip_${slot.name.lowercase()}")
                        )
                    }
                }
            }
        }

        val slotModules = MechCatalog.allModules.filter { it.slotType == selectedSlot }
        items(slotModules, key = { it.id }) { mod ->
            val isEquipped = mech.equippedModules[selectedSlot] == mod.id
            val isOwned = uiState.ownedModules.containsKey(mod.id)
            val compat = MechCatalog.validateCompatibility(mech, mod, uiState.pilot.alienTech > 0)
            val originColor = when (mod.origin) {
                ModuleTechOrigin.HUMAN_MILITARY -> CyanSecondary
                ModuleTechOrigin.ALIEN_HYBRID -> PlasmaPurple
                ModuleTechOrigin.PROTOTYPE -> AmberPrimary
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(
                    width = if (isEquipped) 1.5.dp else 1.dp,
                    color = if (isEquipped) HealthyGreen else SteelBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = compat.isCompatible && !isEquipped) {
                        onEquipModule(mech.id, mod.id)
                    }
                    .testTag("module_card_${mod.id}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(mod.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Surface(
                            color = originColor.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, originColor)
                        ) {
                            Text(
                                text = mod.origin.labelVi,
                                style = MaterialTheme.typography.labelSmall,
                                color = originColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(mod.descriptionVi, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text(
                        text = compat.reasonVi,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (compat.isCompatible) HealthyGreen else CriticalRed
                    )
                    Button(
                        onClick = { onEquipModule(mech.id, mod.id) },
                        enabled = compat.isCompatible && !isEquipped,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (mod.origin == ModuleTechOrigin.ALIEN_HYBRID) PlasmaPurple else AmberPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("equip_button_${mod.id}")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                isEquipped -> "Đang trang bị trên khung 3D"
                                isOwned -> "Lắp đặt lên khe ${selectedSlot.labelVi}"
                                else -> "Chế tạo & Dung hợp (${mod.craftScrapCost} Scrap, ${mod.craftAlienTechCost} Alien)"
                            }
                        )
                    }
                }
            }
        }
    }
}
