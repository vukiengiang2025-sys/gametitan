package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.OwnedModuleEntity
import com.example.data.local.PilotProfileEntity
import com.example.data.local.TitanDatabase
import com.example.data.repository.TitanRepository
import com.example.domain.model.CameraMode
import com.example.domain.model.GameSettings
import com.example.domain.model.GraphicsPreset
import com.example.domain.model.MechPartType
import com.example.domain.model.MechRosterItem
import com.example.domain.model.MissionAndNovaCatalog
import com.example.domain.model.MissionProgress
import com.example.engine.GameSimulation
import com.example.engine.GameplayHudSnapshot
import com.example.engine.GraphicsDiagnosticsSnapshot
import com.example.engine.LocalDiagnosticLogger
import com.example.engine.ProceduralAudioEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HangarUiState(
    val isLoaded: Boolean = false,
    val pilot: PilotProfileEntity = PilotProfileEntity(),
    val mechs: List<MechRosterItem> = emptyList(),
    val ownedModules: Map<String, OwnedModuleEntity> = emptyMap(),
    val missionProgress: List<MissionProgress> = emptyList(),
    val settings: GameSettings = GameSettings(),
    val selectedCustomizeMechId: String = "mech_vanguard",
    val feedbackToast: String? = null
) {
    val activeMech: MechRosterItem?
        get() = mechs.find { it.id == pilot.activeMechId } ?: mechs.firstOrNull()

    val selectedCustomizeMech: MechRosterItem?
        get() = mechs.find { it.id == selectedCustomizeMechId } ?: activeMech
}

class TitanViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TitanDatabase.getInstance(application)
    val repository = TitanRepository(database.titanDao())
    val audioEngine = ProceduralAudioEngine(application.cacheDir, application.assets).apply { init() }
    val simulation = GameSimulation(audioEngine)

    private val selectedCustomizeId = MutableStateFlow("mech_vanguard")
    private val feedbackToast = MutableStateFlow<String?>(null)

    private val _hudSnapshot = MutableStateFlow(GameplayHudSnapshot())
    val hudSnapshot: StateFlow<GameplayHudSnapshot> = _hudSnapshot.asStateFlow()

    private val _diagnosticsSnapshot = MutableStateFlow(GraphicsDiagnosticsSnapshot())
    val diagnosticsSnapshot: StateFlow<GraphicsDiagnosticsSnapshot> = _diagnosticsSnapshot.asStateFlow()

    private var hudSyncJob: Job? = null
    private var outcomeSavedForCurrentRun = false

    val hangarState: StateFlow<HangarUiState> = combine(
        repository.pilotProfile,
        repository.mechs,
        repository.ownedModuleIds,
        repository.missionProgress,
        repository.settings,
        selectedCustomizeId,
        feedbackToast
    ) { values ->
        val pilot = values[0] as PilotProfileEntity
        @Suppress("UNCHECKED_CAST")
        val mechs = values[1] as List<MechRosterItem>
        @Suppress("UNCHECKED_CAST")
        val modules = values[2] as Map<String, OwnedModuleEntity>
        @Suppress("UNCHECKED_CAST")
        val missions = values[3] as List<MissionProgress>
        val settings = values[4] as GameSettings
        val customizeId = values[5] as String
        val toast = values[6] as String?

        simulation.settings = settings
        audioEngine.updateSettings(settings)

        HangarUiState(
            isLoaded = mechs.isNotEmpty(),
            pilot = pilot,
            mechs = mechs,
            ownedModules = modules,
            missionProgress = missions,
            settings = settings,
            selectedCustomizeMechId = customizeId,
            feedbackToast = toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HangarUiState()
    )

    init {
        val isLowRam = LocalDiagnosticLogger.init(
            context = application,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE
        )
        _diagnosticsSnapshot.value = _diagnosticsSnapshot.value.copy(isLowRamDevice = isLowRam)
        simulation.onRequestQualityFallback = { autoStepDownGraphicsPreset() }
        viewModelScope.launch {
            repository.ensureSeeded()
            if (isLowRam && hangarState.value.settings.graphicsPreset == GraphicsPreset.HIGH) {
                updateGraphicsPreset(GraphicsPreset.LOW)
            }
        }
    }

    fun selectMechForCustomization(mechId: String) {
        selectedCustomizeId.value = mechId
    }

    fun clearFeedback() {
        feedbackToast.value = null
    }

    fun deployActiveMech(mechId: String) {
        viewModelScope.launch {
            val ok = repository.setActiveMech(mechId)
            feedbackToast.value = if (ok) {
                "Đã đặt làm Titan triển khai chính!"
            } else {
                "Titan này đang hư hại hoặc chưa mở khóa — cần sửa chữa trước."
            }
        }
    }

    fun restoreMech(mechId: String) {
        viewModelScope.launch {
            feedbackToast.value = repository.restoreOrUnlockMech(mechId)
        }
    }

    fun repairPart(mechId: String, partType: MechPartType) {
        viewModelScope.launch {
            feedbackToast.value = repository.repairMechPart(mechId, partType)
        }
    }

    fun repairAllWithKit(mechId: String) {
        viewModelScope.launch {
            feedbackToast.value = repository.repairAllPartsWithKit(mechId)
        }
    }

    fun equipModule(mechId: String, moduleId: String) {
        viewModelScope.launch {
            feedbackToast.value = repository.equipModule(mechId, moduleId)
        }
    }

    fun updateCameraMode(mode: CameraMode) {
        viewModelScope.launch {
            val updated = hangarState.value.settings.copy(cameraMode = mode)
            repository.updateSettings(updated)
        }
    }

    fun updateGraphicsPreset(preset: GraphicsPreset) {
        viewModelScope.launch {
            val updated = hangarState.value.settings.copy(graphicsPreset = preset)
            repository.updateSettings(updated)
            LocalDiagnosticLogger.logInfo("GRAPHICS", "Preset changed to ${preset.name} (resScale=${preset.resolutionScale})")
        }
    }

    fun autoStepDownGraphicsPreset() {
        val current = hangarState.value.settings.graphicsPreset
        val next = when (current) {
            GraphicsPreset.HIGH -> GraphicsPreset.MEDIUM
            GraphicsPreset.MEDIUM -> GraphicsPreset.LOW
            GraphicsPreset.LOW -> return
        }
        viewModelScope.launch {
            repository.updateSettings(hangarState.value.settings.copy(graphicsPreset = next))
            feedbackToast.value = "Tự động hạ đồ họa xuống ${next.name} để giữ FPS ổn định."
        }
    }

    fun readDiagnosticLog(): String = LocalDiagnosticLogger.readRecentLogs()

    fun clearDiagnosticLog() {
        LocalDiagnosticLogger.clearLogs()
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch {
            repository.updateSettings(transform(hangarState.value.settings))
        }
    }

    fun resetProgress() {
        viewModelScope.launch {
            repository.resetAllSaveData()
            feedbackToast.value = "Đã đặt lại dữ liệu chiến dịch về mặc định."
        }
    }

    fun switchReserveMechInMission(mechId: String) {
        val target = hangarState.value.mechs.find { it.id == mechId } ?: return
        if (simulation.switchReserveMech(target)) {
            viewModelScope.launch {
                repository.setActiveMech(mechId)
            }
        }
    }

    fun startMission(missionId: String) {
        val mission = MissionAndNovaCatalog.campaignMissions.find { it.id == missionId }
            ?: MissionAndNovaCatalog.campaignMissions.first()
        val mech = hangarState.value.activeMech ?: return
        outcomeSavedForCurrentRun = false
        simulation.loadMission(mission, mech)
        _hudSnapshot.value = simulation.buildHudSnapshot()
        startHudSyncLoop()
    }

    private fun startHudSyncLoop() {
        hudSyncJob?.cancel()
        hudSyncJob = viewModelScope.launch {
            while (isActive) {
                val snap = simulation.buildHudSnapshot()
                _hudSnapshot.value = snap
                _diagnosticsSnapshot.value = simulation.latestDiagnostics.copy(
                    activePresetName = hangarState.value.settings.graphicsPreset.name,
                    resolutionScale = hangarState.value.settings.graphicsPreset.resolutionScale
                )
                if ((snap.missionComplete || snap.missionFailed) && !outcomeSavedForCurrentRun) {
                    outcomeSavedForCurrentRun = true
                    persistCurrentCombatResult(snap.missionComplete)
                }
                delay(50L)
            }
        }
    }

    fun stopGameplaySessionAndSave() {
        hudSyncJob?.cancel()
        if (!outcomeSavedForCurrentRun) {
            outcomeSavedForCurrentRun = true
            persistCurrentCombatResult(simulation.missionComplete)
        }
    }

    private fun persistCurrentCombatResult(succeeded: Boolean) {
        val mechId = simulation.activeMech?.id ?: return
        val missionId = simulation.currentMission.id
        val runId = simulation.currentRunId
        val partsCopy = simulation.titanParts.toMap()
        val lootCopy = simulation.lootCollected
        val score = simulation.score
        viewModelScope.launch {
            repository.saveCombatOutcome(
                mechId = mechId,
                updatedParts = partsCopy,
                scavengedLoot = lootCopy,
                missionId = missionId,
                missionSucceeded = succeeded,
                score = score,
                runId = runId
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        hudSyncJob?.cancel()
        audioEngine.release()
    }
}
