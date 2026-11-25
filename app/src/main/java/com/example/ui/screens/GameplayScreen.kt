package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.CameraMode
import com.example.domain.model.ControlMode
import com.example.domain.model.GameSettings
import com.example.domain.model.MechOwnershipState
import com.example.domain.model.MechPartType
import com.example.domain.model.MechRosterItem
import com.example.engine.GameSimulation
import com.example.engine.GameplayHudSnapshot
import com.example.engine.ProceduralAudioEngine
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
import kotlin.math.hypot

@Composable
fun GameplayScreen(
    simulation: GameSimulation,
    audioEngine: ProceduralAudioEngine,
    hud: GameplayHudSnapshot,
    settings: GameSettings,
    reserveMechs: List<MechRosterItem>,
    onChangeCameraMode: (CameraMode) -> Unit,
    onSwitchReserveMech: (String) -> Unit,
    onExitToHangar: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showPauseMenu by remember { mutableStateOf(false) }
    var glView by remember { mutableStateOf<TitanGLSurfaceView?>(null) }

    BackHandler {
        showPauseMenu = !showPauseMenu
        simulation.isPaused = showPauseMenu
        if (showPauseMenu) simulation.clearMovementInput()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    simulation.clearMovementInput()
                    glView?.onPause()
                    audioEngine.onLifecyclePause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    glView?.onResume()
                    audioEngine.onLifecycleResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            simulation.clearMovementInput()
            glView?.onPause()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        // Real-time 3D OpenGL ES 3.0 Viewport
        AndroidView(
            factory = { ctx ->
                TitanGLSurfaceView(ctx, simulation = simulation, previewOnly = false).apply {
                    glView = this
                    applyResolutionScale(settings.graphicsPreset.resolutionScale)
                }
            },
            update = { view ->
                view.applyResolutionScale(settings.graphicsPreset.resolutionScale)
            },
            modifier = Modifier.fillMaxSize()
        )

        // Dedicated Right-Side Multi-touch Camera Aiming Pad (never conflicts with left joystick!)
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.58f)
                .align(Alignment.CenterEnd)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val activePointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == activePointerId } ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                simulation.rotateCamera(delta.x, delta.y)
                                change.consume()
                            }
                        }
                    }
                }
                .testTag("camera_look_pad")
        )

        // Cockpit First-Person Visor Framing Overlay when CameraMode == COCKPIT
        if (settings.cameraMode == CameraMode.COCKPIT && !hud.isTransitioningCockpit) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 3.dp.toPx()
                val reticleCol = if (hud.mode == ControlMode.TITAN) AmberPrimary else CyanSecondary
                drawRect(
                    color = reticleCol.copy(alpha = 0.28f),
                    style = Stroke(width = stroke)
                )
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                drawCircle(
                    color = reticleCol.copy(alpha = 0.75f),
                    radius = 24.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
                drawLine(reticleCol, Offset(cx - 34.dp.toPx(), cy), Offset(cx - 12.dp.toPx(), cy), 2.dp.toPx())
                drawLine(reticleCol, Offset(cx + 12.dp.toPx(), cy), Offset(cx + 34.dp.toPx(), cy), 2.dp.toPx())
            }
        }

        // HUD Overlay Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Left Status Panel
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (hud.mode == ControlMode.TITAN) AmberPrimary else CyanSecondary
                        )
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = if (hud.mode == ControlMode.TITAN) hud.activeMechName else "HUMAN PILOT MODE",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hud.mode == ControlMode.TITAN) AmberPrimary else CyanSecondary
                            )
                            if (hud.mode == ControlMode.HUMAN) {
                                Text(
                                    text = "HP: ${hud.humanHp.toInt()}/${hud.humanMaxHp.toInt()} • Hộp: ${hud.cratesCollected}/2 • ${if (hud.isCrouching) "ẨN NẤP" else if (hud.isSprinting) "CHẠY" else "ĐI BỘ"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = "ENERGY: ${hud.titanEnergy.toInt()}/${hud.titanMaxEnergy.toInt()} • ĐỊCH: ${hud.enemiesRemaining}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (hud.mode == ControlMode.TITAN) {
                        Surface(
                            color = ObsidianBg.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SteelBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text("9 BỘ PHẬN", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                val rowParts = listOf(
                                    listOf(MechPartType.HEAD to "ĐẦU", MechPartType.TORSO to "THÂN", MechPartType.ENERGY_CORE to "LÕI"),
                                    listOf(MechPartType.LEFT_ARM to "TAY-T", MechPartType.RIGHT_ARM to "TAY-P", MechPartType.WEAPONS to "SÚNG"),
                                    listOf(MechPartType.LEFT_LEG to "CHÂN-T", MechPartType.RIGHT_LEG to "CHÂN-P", MechPartType.BACK_EQUIPMENT to "LƯNG")
                                )
                                rowParts.forEach { tripleRow ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        tripleRow.forEach { (pt, tag) ->
                                            val part = hud.parts[pt]
                                            val col = when {
                                                part?.isDestroyed == true -> CriticalRed
                                                part?.isDamaged == true -> WarningGold
                                                else -> HealthyGreen
                                            }
                                            Surface(
                                                color = col.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(3.dp),
                                                border = BorderStroke(1.dp, col)
                                            ) {
                                                Text(
                                                    text = tag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = col,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Center Boss / NOVA Banner
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (hud.bossName != null) {
                        Surface(
                            color = ObsidianBg.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, CriticalRed),
                            modifier = Modifier.fillMaxWidth(0.75f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${hud.bossName} (PHA ${hud.bossPhase})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CriticalRed
                                    )
                                    Text(
                                        text = "Điểm yếu: ${hud.bossWeakPointsAlive}/3",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlasmaPurple
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { hud.bossHpRatio },
                                    color = CriticalRed,
                                    trackColor = SteelSurfaceHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }

                    Surface(
                        color = ObsidianBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (hud.modifiers.activeWarnings.isNotEmpty()) CriticalRed else CyanSecondary.copy(alpha = 0.45f)
                        )
                    ) {
                        Text(
                            text = hud.novaMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.modifiers.activeWarnings.isNotEmpty()) CriticalRed else CyanSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (hud.nearPickupLabel != null) {
                        Surface(
                            color = AmberPrimary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, AmberPrimary)
                        ) {
                            Text(
                                text = hud.nearPickupLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Right Telemetry & Quick Controls
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = {
                                val next = when (settings.cameraMode) {
                                    CameraMode.THIRD_PERSON -> CameraMode.COCKPIT
                                    CameraMode.COCKPIT -> CameraMode.TOP_DOWN_TACTICAL
                                    CameraMode.TOP_DOWN_TACTICAL -> CameraMode.THIRD_PERSON
                                }
                                onChangeCameraMode(next)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBg.copy(alpha = 0.8f))
                                .border(1.dp, CyanSecondary, RoundedCornerShape(10.dp))
                                .testTag("quick_camera_switch_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Đổi góc nhìn Camera", tint = CyanSecondary)
                        }
                        IconButton(
                            onClick = {
                                showPauseMenu = true
                                simulation.isPaused = true
                                simulation.clearMovementInput()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBg.copy(alpha = 0.8f))
                                .border(1.dp, SteelBorder, RoundedCornerShape(10.dp))
                                .testTag("pause_gameplay_button")
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = "Tạm dừng", tint = Color.White)
                        }
                    }
                    if (settings.showPerformanceOverlay) {
                        val diag = simulation.latestDiagnostics
                        Surface(
                            color = ObsidianBg.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${hud.fps} FPS (${String.format(java.util.Locale.US, "%.1f", simulation.measuredFrameTimeMs)}ms) • DC:${hud.drawCalls} • Tri:${simulation.measuredTriangles} • ${diag.renderWidth}x${diag.renderHeight} • ${hud.ramMb}MB",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hud.fps >= 30) HealthyGreen else WarningGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Left: Multi-touch Safe Virtual Movement Joystick + Human Stealth Controls
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VirtualJoystickPad(
                    onMove = { ix, iy ->
                        simulation.moveInputX = ix
                        simulation.moveInputY = iy
                    }
                )
                if (hud.mode == ControlMode.HUMAN) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallActionButton(
                            label = if (hud.isCrouching) "ĐỨNG" else "CÚI/ẨN",
                            color = if (hud.isCrouching) HealthyGreen else CyanSecondary,
                            testTag = "human_crouch_button"
                        ) { simulation.toggleCrouch() }
                        SmallActionButton(
                            label = if (hud.isSprinting) "ĐI BỘ" else "CHẠY",
                            color = if (hud.isSprinting) AmberPrimary else Color.White,
                            testTag = "human_sprint_button"
                        ) { simulation.toggleSprint() }
                    }
                }
            }

            // Bottom Center: Contextual Cockpit Entry / Exit
            if (hud.nearCockpit || hud.mode == ControlMode.TITAN) {
                Button(
                    onClick = {
                        if (settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        simulation.triggerCockpitTransition()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hud.mode == ControlMode.HUMAN) AmberPrimary else SteelSurfaceHigh,
                        contentColor = if (hud.mode == ControlMode.HUMAN) ObsidianBg else CyanSecondary
                    ),
                    border = BorderStroke(1.dp, if (hud.mode == ControlMode.HUMAN) AmberPrimary else CyanSecondary),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .height(48.dp)
                        .testTag("cockpit_transition_button")
                ) {
                    Text(
                        text = if (hud.mode == ControlMode.HUMAN) "NHẬP BUỒNG LÁI TITAN" else "THOÁT BUỒNG LÁI (HUMAN)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Bottom Right: Combat & Movement Buttons
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 6.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallActionButton(
                        label = if (hud.mode == ControlMode.HUMAN) "NHẢY" else "NHẢY/LƯỚT",
                        color = if (hud.mode == ControlMode.TITAN && !hud.modifiers.canJump) CriticalRed else CyanSecondary,
                        testTag = "jump_dash_button"
                    ) { simulation.triggerJumpOrDash() }

                    if (hud.mode == ControlMode.TITAN) {
                        SmallActionButton(
                            label = if (hud.specialCooldown > 0f) "${hud.specialCooldown.toInt()}s" else "KỸ NĂNG",
                            color = if (hud.modifiers.specialAbilityOnline) PlasmaPurple else CriticalRed,
                            testTag = "special_skill_button"
                        ) { simulation.triggerSpecialAbility() }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (hud.mode == ControlMode.TITAN) {
                        SmallActionButton(
                            label = "ĐẤM",
                            color = if (hud.modifiers.leftWeaponOnline) WarningGold else CriticalRed,
                            testTag = "melee_attack_button"
                        ) {
                            if (settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            simulation.triggerMeleeAttack()
                        }
                    }
                    Button(
                        onClick = {
                            if (settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            simulation.triggerPrimaryFire()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hud.mode == ControlMode.TITAN && !hud.modifiers.rightWeaponOnline) CriticalRed else AmberPrimary,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("primary_fire_button")
                    ) {
                        Text(
                            text = if (hud.mode == ControlMode.HUMAN) "EMP" else "BẮN",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Pause Menu Overlay (Camera Mode + In-Mission Reserve Titan Switching)
        if (showPauseMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SteelSurface),
                    border = BorderStroke(1.dp, CyanSecondary),
                    modifier = Modifier.fillMaxWidth(0.62f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("TẠM DỪNG NHIỆM VỤ", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text(hud.missionObjective, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("Chế độ Camera: ${settings.cameraMode.labelVi}", style = MaterialTheme.typography.labelLarge, color = CyanSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CameraMode.entries.forEach { mode ->
                                OutlinedButton(
                                    onClick = { onChangeCameraMode(mode) },
                                    border = BorderStroke(
                                        1.dp,
                                        if (settings.cameraMode == mode) AmberPrimary else SteelBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("pause_cam_${mode.name.lowercase()}")
                                ) {
                                    Text(
                                        text = when (mode) {
                                            CameraMode.THIRD_PERSON -> "3rd"
                                            CameraMode.COCKPIT -> "Cockpit"
                                            CameraMode.TOP_DOWN_TACTICAL -> "Top"
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }

                        // Reserve Titan Tactical Switcher (25s cooldown)
                        val storedReady = reserveMechs.filter {
                            it.ownershipState == MechOwnershipState.STORED && it.mechClass != hud.activeMechClass
                        }
                        if (storedReady.isNotEmpty()) {
                            Text(
                                text = if (hud.reserveSwitchCooldown > 0f) {
                                    "Gọi Mech dự bị (Hồi: ${hud.reserveSwitchCooldown.toInt()}s)"
                                } else {
                                    "Gọi Mech dự bị triển khai tại chỗ:"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                storedReady.take(2).forEach { resMech ->
                                    OutlinedButton(
                                        onClick = {
                                            onSwitchReserveMech(resMech.id)
                                            showPauseMenu = false
                                            simulation.isPaused = false
                                        },
                                        enabled = hud.reserveSwitchCooldown <= 0f,
                                        border = BorderStroke(1.dp, AmberPrimary),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("call_reserve_${resMech.id}")
                                    ) {
                                        Icon(Icons.Default.SwapHoriz, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text(resMech.mechClass.name, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    showPauseMenu = false
                                    simulation.isPaused = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = ObsidianBg),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("resume_gameplay_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Tiếp tục")
                            }
                            OutlinedButton(
                                onClick = onExitToHangar,
                                border = BorderStroke(1.dp, CriticalRed),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("retreat_hangar_button")
                            ) {
                                Text("Về Hangar", color = CriticalRed)
                            }
                        }
                    }
                }
            }
        }

        // Mission Complete / Defeat Debrief Modal
        if (hud.missionComplete || hud.missionFailed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SteelSurface),
                    border = BorderStroke(2.dp, if (hud.missionComplete) HealthyGreen else CriticalRed),
                    modifier = Modifier.fillMaxWidth(0.55f)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (hud.missionComplete) "NHIỆM VỤ HOÀN THÀNH!" else "PHI CÔNG / TITAN GỤC NGÃ",
                            style = MaterialTheme.typography.headlineSmall,
                            color = if (hud.missionComplete) HealthyGreen else CriticalRed
                        )
                        Text(
                            text = "Điểm chiến đấu: ${hud.score} • Scrap thu hồi: +${hud.scavengedLoot.scrapMetal} • Alien Tech: +${hud.scavengedLoot.alienTech}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Button(
                            onClick = onExitToHangar,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (hud.missionComplete) HealthyGreen else AmberPrimary,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("debrief_return_hangar_button")
                        ) {
                            Text("Lưu Room & Trở về Hangar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualJoystickPad(
    onMove: (Float, Float) -> Unit
) {
    val density = LocalDensity.current
    val maxRadiusPx = remember(density) { with(density) { 44.dp.toPx() } }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(Unit) {
        onDispose {
            knobOffset = Offset.Zero
            onMove(0f, 0f)
        }
    }

    Box(
        modifier = Modifier
            .size(128.dp)
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.45f))
            .border(1.5.dp, CyanSecondary.copy(alpha = 0.6f), CircleShape)
            .pointerInput(maxRadiusPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id
                    val centerOffset = Offset(size.width * 0.5f, size.height * 0.5f)
                    fun updateFromPosition(pos: Offset) {
                        val rel = pos - centerOffset
                        val len = hypot(rel.x, rel.y)
                        val clamped = if (len > maxRadiusPx) {
                            Offset(rel.x / len * maxRadiusPx, rel.y / len * maxRadiusPx)
                        } else {
                            rel
                        }
                        knobOffset = clamped
                        onMove(clamped.x / maxRadiusPx, clamped.y / maxRadiusPx)
                    }
                    try {
                        updateFromPosition(down.position)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            updateFromPosition(change.position)
                            change.consume()
                        }
                    } finally {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    }
                }
            }
            .testTag("virtual_move_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = CyanSecondary.copy(alpha = 0.85f),
                radius = 24.dp.toPx(),
                center = center + knobOffset
            )
        }
    }
}

@Composable
private fun SmallActionButton(
    label: String,
    color: Color,
    testTag: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.2.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = ObsidianBg.copy(alpha = 0.72f),
            contentColor = color
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}
