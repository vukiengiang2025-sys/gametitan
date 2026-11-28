package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.domain.model.MechCatalog
import com.example.domain.model.MechPartHealth
import com.example.domain.model.MechPartType
import com.example.engine.BundledCc0ModelCatalog
import com.example.engine.FilamentPrototypeStats
import com.example.engine.FilamentPrototypeView
import com.example.engine.PartDamageVisual
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.HealthyGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.TextSecondary
import java.util.Locale

private fun encodePartDamageMap(states: Map<MechPartType, PartDamageVisual>): String =
    MechPartType.entries.joinToString(",") { (states[it] ?: PartDamageVisual.HEALTHY).name }

private fun decodePartDamageMap(encoded: String): Map<MechPartType, PartDamageVisual> {
    val tokens = encoded.split(",")
    return MechPartType.entries.mapIndexed { idx, part ->
        val visual = tokens.getOrNull(idx)?.let { raw ->
            PartDamageVisual.entries.firstOrNull { it.name == raw }
        } ?: PartDamageVisual.HEALTHY
        part to visual
    }.toMap()
}

@Composable
fun FilamentLabScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    // Lab-only GLBs live in app/src/debug/assets/models and are absent from release builds.
    val models = remember { BundledCc0ModelCatalog.models.filter { !it.debugOnly || BuildConfig.DEBUG } }
    var selectedModelId by rememberSaveable { mutableStateOf(models.first().id) }
    val selectedModel = remember(selectedModelId) {
        models.firstOrNull { it.id == selectedModelId } ?: models.first()
    }
    var autoRotate by rememberSaveable { mutableStateOf(true) }
    var animPlaying by rememberSaveable { mutableStateOf(true) }
    var selectedAnimIndex by rememberSaveable { mutableIntStateOf(0) }
    var encodedPartStates by rememberSaveable {
        mutableStateOf(encodePartDamageMap(MechPartType.entries.associateWith { PartDamageVisual.HEALTHY }))
    }
    val partStates = remember(encodedPartStates) { decodePartDamageMap(encodedPartStates) }
    var lastAppliedDamageKey by remember { mutableStateOf("") }

    var stats by remember { mutableStateOf(FilamentPrototypeStats()) }
    var filamentViewRef by remember { mutableStateOf<FilamentPrototypeView?>(null) }

    val simulatedModifiers = remember(partStates) {
        val healthMap = partStates.mapValues { (part, vis) ->
            val maxHp = 100f
            val curHp = when (vis) {
                PartDamageVisual.HEALTHY -> 100f
                PartDamageVisual.DAMAGED -> 35f
                PartDamageVisual.DESTROYED -> 0f
            }
            MechPartHealth(part, curHp, maxHp)
        }
        MechCatalog.computeOperationalModifiers(healthMap)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, filamentViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> filamentViewRef?.resumeRendering()
                Lifecycle.Event.ON_PAUSE -> filamentViewRef?.pauseRendering()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            filamentViewRef?.destroyEngine()
            filamentViewRef = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("filament_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "FILAMENT PBR / VANGUARD LAB",
                    style = MaterialTheme.typography.titleLarge,
                    color = CyanSecondary
                )
                Text(
                    text = "Kéo xoay 360° • 9-Part Damage • 10 Animations (Sandboxed)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            OutlinedButton(
                onClick = {
                    autoRotate = !autoRotate
                    filamentViewRef?.setAutoRotate(autoRotate)
                },
                border = BorderStroke(1.dp, if (autoRotate) AmberPrimary else SteelBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (autoRotate) AmberPrimary else Color.White
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("filament_autorotate_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Tự xoay")
                Spacer(Modifier.width(4.dp))
                Text(if (autoRotate) "Xoay" else "Dừng")
            }
        }

        // Model selector chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(models, key = { it.id }) { item ->
                FilterChip(
                    selected = selectedModel.id == item.id,
                    onClick = {
                        selectedModelId = item.id
                        selectedAnimIndex = 0
                        filamentViewRef?.loadGlbAsset(item.assetPath)
                    },
                    label = { Text(item.title) },
                    modifier = Modifier.testTag("filament_model_${item.id}")
                )
            }
        }

        // Filament PBR 3D Viewport
        Card(
            colors = CardDefaults.cardColors(containerColor = SteelSurface),
            border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        FilamentPrototypeView(ctx) { updated ->
                            stats = updated
                        }.apply {
                            setAutoRotate(autoRotate)
                            setAnimationPlaying(animPlaying)
                            loadGlbAsset(selectedModel.assetPath)
                            if (selectedAnimIndex > 0) {
                                selectAnimation(selectedAnimIndex)
                            }
                            if (selectedModel.supportsNinePartDamage) {
                                applyNinePartDamage(partStates)
                                lastAppliedDamageKey = "${selectedModel.id}:$encodedPartStates"
                            }
                            resumeRendering()
                            filamentViewRef = this
                        }
                    },
                    update = { view ->
                        view.setAutoRotate(autoRotate)
                        view.setAnimationPlaying(animPlaying)
                        view.loadGlbAsset(selectedModel.assetPath)
                        if (view.getActiveAnimationIndex() != selectedAnimIndex) {
                            view.selectAnimation(selectedAnimIndex)
                        }
                        val desiredKey = "${selectedModel.id}:$encodedPartStates"
                        if (selectedModel.supportsNinePartDamage && lastAppliedDamageKey != desiredKey) {
                            view.applyNinePartDamage(partStates)
                            lastAppliedDamageKey = desiredKey
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("filament_surface_view")
                )

                val telemetryText = buildString {
                    append("${stats.fps} FPS • Ent: ${stats.entityCount}")
                    if (stats.glbLoadTimeMs > 0L) append(" • Load: ${stats.glbLoadTimeMs}ms")
                    if (stats.avgFrameTimeMs > 0f) {
                        append(
                            String.format(
                                Locale.US,
                                " • Frame: %.1f/%.1fms",
                                stats.avgFrameTimeMs,
                                stats.maxFrameTimeMs
                            )
                        )
                    }
                    if (stats.nativeHeapAllocatedMb > 0 || stats.javaHeapUsedMb > 0) {
                        append(" • Heap J:${stats.javaHeapUsedMb}M N:${stats.nativeHeapAllocatedMb}M")
                    }
                    if (stats.activeAnimationName.isNotEmpty()) {
                        append(" • Anim: ${stats.activeAnimationName}")
                    }
                }
                Text(
                    text = telemetryText,
                    style = MaterialTheme.typography.labelSmall,
                    color = HealthyGreen,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .background(ObsidianBg.copy(alpha = 0.76f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Animation selector when model contains glTF animations
        if (stats.animations.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        animPlaying = !animPlaying
                        filamentViewRef?.setAnimationPlaying(animPlaying)
                    },
                    modifier = Modifier.testTag("filament_anim_play_pause")
                ) {
                    Icon(
                        imageVector = if (animPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (animPlaying) "Tạm dừng Animation" else "Phát Animation",
                        tint = CyanSecondary
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(stats.animations) { idx, animName ->
                        FilterChip(
                            selected = selectedAnimIndex == idx,
                            onClick = {
                                selectedAnimIndex = idx
                                animPlaying = true
                                filamentViewRef?.setAnimationPlaying(true)
                                filamentViewRef?.selectAnimation(idx)
                            },
                            label = { Text(animName) },
                            modifier = Modifier.testTag("filament_anim_$animName")
                        )
                    }
                }
            }
        }

        // Interactive 9-Part Damage Inspector when inspecting VANGUARD (Sandbox: does not alter Room save)
        if (selectedModel.supportsNinePartDamage) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "9-PART DAMAGE LAB (Bấm để: Ổn định → Hư hại → Phá hủy)",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberPrimary
                        )
                        IconButton(
                            onClick = {
                                val reset = MechPartType.entries.associateWith { PartDamageVisual.HEALTHY }
                                encodedPartStates = encodePartDamageMap(reset)
                                filamentViewRef?.applyNinePartDamage(reset)
                            },
                            modifier = Modifier.testTag("filament_repair_all_button")
                        ) {
                            Icon(Icons.Default.Build, contentDescription = "Sửa toàn bộ", tint = HealthyGreen)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MechPartType.entries, key = { it.name }) { part ->
                            val state = partStates[part] ?: PartDamageVisual.HEALTHY
                            val chipColor = when (state) {
                                PartDamageVisual.HEALTHY -> HealthyGreen
                                PartDamageVisual.DAMAGED -> AmberPrimary
                                PartDamageVisual.DESTROYED -> CriticalRed
                            }
                            FilterChip(
                                selected = state != PartDamageVisual.HEALTHY,
                                onClick = {
                                    val next = when (state) {
                                        PartDamageVisual.HEALTHY -> PartDamageVisual.DAMAGED
                                        PartDamageVisual.DAMAGED -> PartDamageVisual.DESTROYED
                                        PartDamageVisual.DESTROYED -> PartDamageVisual.HEALTHY
                                    }
                                    val updated = partStates.toMutableMap().apply { put(part, next) }
                                    encodedPartStates = encodePartDamageMap(updated)
                                    filamentViewRef?.applyNinePartDamage(updated)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    labelColor = chipColor,
                                    selectedLabelColor = chipColor
                                ),
                                label = { Text("${part.name}: ${state.labelVi}") },
                                modifier = Modifier.testTag("filament_damage_${part.name.lowercase()}")
                            )
                        }
                    }

                    val penaltyLine = buildString {
                        append("Tốc độ ${(simulatedModifiers.moveSpeedMultiplier * 100).toInt()}%")
                        append(" • Nhảy: ${if (simulatedModifiers.canJump) "OK" else "KHÓA"}")
                        append(" • Lướt: ${if (simulatedModifiers.canDash) "OK" else "KHÓA"}")
                        append(" • Core: ${if (simulatedModifiers.specialAbilityOnline) "OK" else "KHÓA"}")
                    }
                    Text(
                        text = penaltyLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (simulatedModifiers.activeWarnings.isEmpty()) HealthyGreen else CriticalRed
                    )
                }
            }
        }

        // Provenance & Validation Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SteelSurface),
            border = BorderStroke(1.dp, SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "${selectedModel.title} (${selectedModel.assetPath})",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
                Text(
                    text = "Nguồn: ${selectedModel.author} • ${selectedModel.license}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberPrimary
                )
                Text(
                    text = "Triangles: ${selectedModel.triangles} • Bounds: ${stats.boundsText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                val err = stats.errorMessage
                if (err != null) {
                    Text(
                        text = "Lỗi Filament: $err",
                        style = MaterialTheme.typography.bodySmall,
                        color = CriticalRed
                    )
                }
            }
        }
    }
}
