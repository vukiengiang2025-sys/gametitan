package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.GodotBlueprintCatalog
import com.example.domain.model.MissionAndNovaCatalog
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.SteelSurfaceHigh
import com.example.ui.theme.TextSecondary

@Composable
fun NovaDocsScreen(
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = SteelSurface,
            contentColor = CyanSecondary
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("NOVA Codex") },
                modifier = Modifier.testTag("tab_nova_codex")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Godot 4 Blueprints & CC0") },
                modifier = Modifier.testTag("tab_godot_blueprints")
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(
                        text = "CƠ SỞ DỮ LIỆU CHIẾN THUẬT NOVA",
                        style = MaterialTheme.typography.headlineSmall,
                        color = CyanSecondary
                    )
                }
                items(MissionAndNovaCatalog.novaKnowledgeBase, key = { it.id }) { topic ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SteelSurface),
                        border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = topic.category.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberPrimary
                            )
                            Text(
                                text = topic.titleVi,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = topic.responseVi,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "KIẾN TRÚC GODOT 4 & TÀI NGUYÊN CC0",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AmberPrimary
                        )
                        Text(
                            text = "Các script GDScript đầy đủ cũng được xuất ra thư mục godot4_blueprint/ và bộ tài liệu Markdown ở thư mục gốc.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
                items(GodotBlueprintCatalog.documents, key = { it.id }) { doc ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SteelSurface),
                        border = BorderStroke(1.dp, SteelBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = AmberPrimary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = doc.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(doc.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            }
                            Text(doc.summaryVi, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Surface(
                                color = SteelSurfaceHigh,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = doc.codeOrSpec,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSecondary,
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
