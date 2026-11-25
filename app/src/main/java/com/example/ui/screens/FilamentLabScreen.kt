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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.engine.BundledCc0ModelCatalog
import com.example.engine.FilamentPrototypeStats
import com.example.engine.FilamentPrototypeView
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.HealthyGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.TextSecondary

@Composable
fun FilamentLabScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val models = remember { BundledCc0ModelCatalog.models }
    var selectedModel by remember { mutableStateOf(models.first()) }
    var autoRotate by remember { mutableStateOf(true) }
    var stats by remember { mutableStateOf(FilamentPrototypeStats()) }
    var filamentViewRef by remember { mutableStateOf<FilamentPrototypeView?>(null) }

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
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    text = "FILAMENT PBR / GLB LAB",
                    style = MaterialTheme.typography.titleLarge,
                    color = CyanSecondary
                )
                Text(
                    text = "Kéo ngón tay để xoay 360° • Nguồn 100% CC0 1.0 (Poly Haven)",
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
                Text(if (autoRotate) "Tự xoay" else "Dừng")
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
                        selectedModel = item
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
                            loadGlbAsset(selectedModel.assetPath)
                            resumeRendering()
                            filamentViewRef = this
                        }
                    },
                    update = { view ->
                        view.setAutoRotate(autoRotate)
                        view.loadGlbAsset(selectedModel.assetPath)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("filament_surface_view")
                )

                Text(
                    text = "${stats.fps} FPS • Entities: ${stats.entityCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = HealthyGreen,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .background(ObsidianBg.copy(alpha = 0.72f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Provenance & Validation Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SteelSurface),
            border = BorderStroke(1.dp, SteelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${selectedModel.title} (${selectedModel.assetPath})",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Tác giả: ${selectedModel.author} • Giấy phép: ${selectedModel.license}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberPrimary
                )
                Text(
                    text = "Triangles: ${selectedModel.triangles} • Kích thước thực: ${stats.boundsText} (${selectedModel.dimensionsText})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                val err = stats.errorMessage
                if (err != null) {
                    Text(
                        text = "Lỗi Filament: $err",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CriticalRed
                    )
                }
            }
        }
    }
}
