package com.example

import android.content.ComponentCallbacks2
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.HangarHomeScreen
import com.example.ui.screens.MechCollectionScreen
import com.example.ui.screens.MechCustomizationScreen
import com.example.ui.screens.MissionsScreen
import com.example.ui.screens.NovaDocsScreen
import com.example.engine.LocalDiagnosticLogger
import com.example.ui.screens.FilamentLabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.TitanLastPilotTheme
import com.example.ui.viewmodel.TitanViewModel

object TitanRoutes {
    const val ROUTE_HANGAR = "hangar"
    const val ROUTE_MECHS = "mechs"
    const val ROUTE_CUSTOMIZE = "customize"
    const val ROUTE_MISSIONS = "missions"
    const val ROUTE_NOVA_DOCS = "nova_docs"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_FILAMENT_LAB = "filament_lab"
    const val ROUTE_GAMEPLAY = "gameplay/{missionId}"
    fun gameplay(missionId: String) = "gameplay/$missionId"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TitanLastPilotTheme {
                TitanAppRoot(
                    onRequestOrientation = { mode ->
                        requestedOrientation = mode
                    }
                )
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            LocalDiagnosticLogger.logInfo("MEMORY", "onTrimMemory triggered level=$level")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onLowMemory() {
        super.onLowMemory()
        LocalDiagnosticLogger.logInfo("MEMORY", "onLowMemory triggered")
    }
}

@Composable
fun TitanAppRoot(
    onRequestOrientation: (Int) -> Unit,
    vm: TitanViewModel = viewModel()
) {
    val navController = rememberNavController()
    val uiState by vm.hangarState.collectAsStateWithLifecycle()
    val hudState by vm.hudSnapshot.collectAsStateWithLifecycle()
    val diagnosticsState by vm.diagnosticsSnapshot.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TitanRoutes.ROUTE_HANGAR
    val isGameplayRoute = currentRoute.startsWith("gameplay/")
    val isFilamentLabRoute = currentRoute == TitanRoutes.ROUTE_FILAMENT_LAB

    // Adaptive orientation: Landscape in 3D Combat, free Sensor rotation in Filament Lab, Portrait in Hangar/Menus
    LaunchedEffect(isGameplayRoute, isFilamentLabRoute) {
        val orientation = when {
            isGameplayRoute -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            isFilamentLabRoute -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        onRequestOrientation(orientation)
    }

    LaunchedEffect(uiState.feedbackToast) {
        val msg = uiState.feedbackToast
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearFeedback()
        }
    }

    val tabs = remember {
        listOf(
            BottomTab(TitanRoutes.ROUTE_HANGAR, "Hangar", Icons.Filled.Home, Icons.Outlined.Home),
            BottomTab(TitanRoutes.ROUTE_MECHS, "Mechs", Icons.Filled.SmartToy, Icons.Outlined.SmartToy),
            BottomTab(TitanRoutes.ROUTE_CUSTOMIZE, "Sửa/Ghép", Icons.Filled.Build, Icons.Outlined.Build),
            BottomTab(TitanRoutes.ROUTE_MISSIONS, "Chiến dịch", Icons.Filled.Map, Icons.Outlined.Map),
            BottomTab(TitanRoutes.ROUTE_NOVA_DOCS, "NOVA/Docs", Icons.Filled.Description, Icons.Outlined.Description)
        )
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = if (isGameplayRoute) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
        bottomBar = {
            if (!isGameplayRoute &&
                currentRoute != TitanRoutes.ROUTE_SETTINGS &&
                currentRoute != TitanRoutes.ROUTE_FILAMENT_LAB
            ) {
                NavigationBar(
                    containerColor = SteelSurface,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isGameplayRoute) androidx.compose.foundation.layout.PaddingValues() else innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = TitanRoutes.ROUTE_HANGAR
            ) {
                composable(TitanRoutes.ROUTE_HANGAR) {
                    HangarHomeScreen(
                        uiState = uiState,
                        onDeployMission = { mId ->
                            vm.startMission(mId)
                            navController.navigate(TitanRoutes.gameplay(mId))
                        },
                        onOpenCustomize = {
                            uiState.activeMech?.let { vm.selectMechForCustomization(it.id) }
                            navController.navigate(TitanRoutes.ROUTE_CUSTOMIZE)
                        },
                        onOpenCollection = { navController.navigate(TitanRoutes.ROUTE_MECHS) },
                        onOpenMissions = { navController.navigate(TitanRoutes.ROUTE_MISSIONS) },
                        onOpenSettings = { navController.navigate(TitanRoutes.ROUTE_SETTINGS) }
                    )
                }

                composable(TitanRoutes.ROUTE_MECHS) {
                    MechCollectionScreen(
                        uiState = uiState,
                        onSetActiveMech = { vm.deployActiveMech(it) },
                        onRestoreMech = { vm.restoreMech(it) },
                        onInspectAndCustomize = { mechId ->
                            vm.selectMechForCustomization(mechId)
                            navController.navigate(TitanRoutes.ROUTE_CUSTOMIZE)
                        }
                    )
                }

                composable(TitanRoutes.ROUTE_CUSTOMIZE) {
                    MechCustomizationScreen(
                        uiState = uiState,
                        onSelectMech = { vm.selectMechForCustomization(it) },
                        onRepairPart = { mId, part -> vm.repairPart(mId, part) },
                        onRepairAllWithKit = { vm.repairAllWithKit(it) },
                        onEquipModule = { mId, modId -> vm.equipModule(mId, modId) }
                    )
                }

                composable(TitanRoutes.ROUTE_MISSIONS) {
                    MissionsScreen(
                        uiState = uiState,
                        onDeployMission = { mId ->
                            vm.startMission(mId)
                            navController.navigate(TitanRoutes.gameplay(mId))
                        }
                    )
                }

                composable(TitanRoutes.ROUTE_NOVA_DOCS) {
                    NovaDocsScreen()
                }

                composable(TitanRoutes.ROUTE_SETTINGS) {
                    SettingsScreen(
                        settings = uiState.settings,
                        diagnostics = diagnosticsState,
                        onReadDiagnosticLogs = { vm.readDiagnosticLog() },
                        onClearDiagnosticLogs = { vm.clearDiagnosticLog() },
                        onSelectCameraMode = { vm.updateCameraMode(it) },
                        onSelectGraphicsPreset = { vm.updateGraphicsPreset(it) },
                        onUpdateSettings = { vm.updateSettings(it) },
                        onResetProgress = { vm.resetProgress() },
                        onOpenFilamentLab = { navController.navigate(TitanRoutes.ROUTE_FILAMENT_LAB) }
                    )
                }

                composable(TitanRoutes.ROUTE_FILAMENT_LAB) {
                    FilamentLabScreen(onBack = { navController.popBackStack() })
                }

                composable(
                    route = TitanRoutes.ROUTE_GAMEPLAY,
                    arguments = listOf(navArgument("missionId") { type = NavType.StringType })
                ) {
                    GameplayScreen(
                        simulation = vm.simulation,
                        audioEngine = vm.audioEngine,
                        hud = hudState,
                        settings = uiState.settings,
                        reserveMechs = uiState.mechs,
                        onChangeCameraMode = { vm.updateCameraMode(it) },
                        onSwitchReserveMech = { vm.switchReserveMechInMission(it) },
                        onExitToHangar = {
                            vm.stopGameplaySessionAndSave()
                            navController.popBackStack()
                        }
                    )
                }
            }
        }
    }
}
