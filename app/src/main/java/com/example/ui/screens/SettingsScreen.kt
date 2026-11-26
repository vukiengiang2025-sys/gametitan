package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.model.CameraMode
import com.example.domain.model.GameSettings
import com.example.domain.model.GraphicsPreset
import com.example.engine.GraphicsDiagnosticsSnapshot
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.HealthyGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: GameSettings,
    diagnostics: GraphicsDiagnosticsSnapshot = GraphicsDiagnosticsSnapshot(),
    onReadDiagnosticLogs: () -> String = { "" },
    onClearDiagnosticLogs: () -> Unit = {},
    onSelectCameraMode: (CameraMode) -> Unit,
    onSelectGraphicsPreset: (GraphicsPreset) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onResetProgress: () -> Unit,
    onOpenFilamentLab: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var logText by remember { mutableStateOf(onReadDiagnosticLogs()) }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "CÀI ĐẶT HỆ THỐNG & CAMERA",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
        }

        // Camera Perspective Selection (User-requested setting!)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = CyanSecondary)
                        Spacer(Modifier.width(8.dp))
                        Text("GÓC NHÌN CAMERA 3D", style = MaterialTheme.typography.labelLarge, color = CyanSecondary)
                    }
                    CameraMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCameraMode(mode) }
                                .padding(vertical = 4.dp)
                                .testTag("camera_option_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.cameraMode == mode,
                                onClick = { onSelectCameraMode(mode) }
                            )
                            Column(modifier = Modifier.padding(start = 6.dp)) {
                                Text(mode.labelVi, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(mode.descriptionVi, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Graphics Preset Selection
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = AmberPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("CẤU HÌNH ĐỒ HỌA ANDROID", style = MaterialTheme.typography.labelLarge, color = AmberPrimary)
                    }
                    GraphicsPreset.entries.forEach { preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectGraphicsPreset(preset) }
                                .padding(vertical = 4.dp)
                                .testTag("graphics_option_${preset.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.graphicsPreset == preset,
                                onClick = { onSelectGraphicsPreset(preset) }
                            )
                            Column(modifier = Modifier.padding(start = 6.dp)) {
                                Text(preset.labelVi, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    text = "Giới hạn hạt VFX: ${preset.maxParticles} • Chi tiết dựng hình: Mức ${preset.drawDetailLevel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Touch Sensitivity & Audio Buses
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
                    Text("ĐIỀU KHIỂN & ÂM THANH ĐA KÊNH", style = MaterialTheme.typography.labelLarge, color = AmberPrimary)

                    SliderRow(
                        label = "Độ nhạy xoay Camera (${String.format(java.util.Locale.US, "%.1fx", settings.touchSensitivity)})",
                        value = settings.touchSensitivity,
                        range = 0.4f..2.2f,
                        testTag = "slider_sensitivity"
                    ) { v -> onUpdateSettings { it.copy(touchSensitivity = v) } }

                    SliderRow(
                        label = "Âm lượng tổng (Master: ${(settings.masterVolume * 100).toInt()}%)",
                        value = settings.masterVolume,
                        range = 0f..1f,
                        testTag = "slider_master_vol"
                    ) { v -> onUpdateSettings { it.copy(masterVolume = v) } }

                    SliderRow(
                        label = "Hiệu ứng chiến đấu (SFX: ${(settings.sfxVolume * 100).toInt()}%)",
                        value = settings.sfxVolume,
                        range = 0f..1f,
                        testTag = "slider_sfx_vol"
                    ) { v -> onUpdateSettings { it.copy(sfxVolume = v) } }

                    SliderRow(
                        label = "Tín hiệu NOVA (NOVA Bus: ${(settings.novaVolume * 100).toInt()}%)",
                        value = settings.novaVolume,
                        range = 0f..1f,
                        testTag = "slider_nova_vol"
                    ) { v -> onUpdateSettings { it.copy(novaVolume = v) } }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hiển thị thông số FPS / Draw Calls", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Switch(
                            checked = settings.showPerformanceOverlay,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(showPerformanceOverlay = checked) } },
                            modifier = Modifier.testTag("switch_fps_overlay")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rung phản hồi va chạm (Haptics)", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Switch(
                            checked = settings.hapticsEnabled,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(hapticsEnabled = checked) } },
                            modifier = Modifier.testTag("switch_haptics")
                        )
                    }
                }
            }
        }

        // Graphics & OpenGL Diagnostics Panel (Release Candidate QA)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SteelSurface),
                border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("graphics_diagnostics_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "CHẨN ĐOÁN ĐỒ HỌA & THIẾT BỊ (v${BuildConfig.VERSION_NAME} • Code ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanSecondary
                    )
                    Text(
                        text = "Preset: ${settings.graphicsPreset.name} (${(settings.graphicsPreset.resolutionScale * 100).toInt()}% Res) • Auto-Fallback: ${diagnostics.autoFallbackCount} • LowRAM: ${diagnostics.isLowRamDevice}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Phiên 3D gần nhất: ${diagnostics.fps} FPS (${String.format(java.util.Locale.US, "%.1f", diagnostics.frameTimeMs)} ms) • Draw Calls: ${diagnostics.drawCalls} • Triangles: ${diagnostics.triangleCount}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HealthyGreen
                    )
                    Text(
                        text = "Buffer GPU: ${diagnostics.gpuBufferKb} KB • Texture VRAM: ${diagnostics.textureMemoryKb} KB (Procedural) • Res: ${diagnostics.renderWidth}x${diagnostics.renderHeight}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = "GPU: ${diagnostics.glVendor} / ${diagnostics.glRenderer} (${diagnostics.glVersion}) • Shader OK: ${diagnostics.shaderHealthy} • GL Err: ${diagnostics.lastGlError}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("NHẬT KÝ SỰ CỐ CỤC BỘ (CRASH & GL LOG):", style = MaterialTheme.typography.labelSmall, color = AmberPrimary)
                    Text(
                        text = logText.ifBlank { "Chưa có log lỗi nào được ghi nhận." },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { logText = onReadDiagnosticLogs() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("refresh_logs_button")
                        ) {
                            Text("Làm mới Log")
                        }
                        OutlinedButton(
                            onClick = {
                                onClearDiagnosticLogs()
                                logText = ""
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("clear_logs_button")
                        ) {
                            Text("Xóa Log")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onOpenFilamentLab,
                        border = BorderStroke(1.dp, CyanSecondary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanSecondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_filament_lab_button")
                    ) {
                        Text("Mở Filament PBR / VANGUARD Lab (5 Model CC0)")
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onResetProgress,
                border = BorderStroke(1.dp, CriticalRed),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CriticalRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reset_save_button")
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Đặt lại dữ liệu lưu trữ (Reset Room Save)")
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.testTag(testTag)
        )
    }
}
