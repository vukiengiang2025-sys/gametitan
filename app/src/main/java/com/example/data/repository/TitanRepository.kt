package com.example.data.repository

import com.example.data.local.GameSettingsEntity
import com.example.data.local.MechInstanceEntity
import com.example.data.local.MissionProgressEntity
import com.example.data.local.OwnedModuleEntity
import com.example.data.local.PilotProfileEntity
import com.example.data.local.TitanDao
import com.example.domain.model.CameraMode
import com.example.domain.model.GameSettings
import com.example.domain.model.GraphicsPreset
import com.example.domain.model.MechCatalog
import com.example.domain.model.MechClass
import com.example.domain.model.MechOwnershipState
import com.example.domain.model.MechPartHealth
import com.example.domain.model.MechPartType
import com.example.domain.model.MechRosterItem
import com.example.domain.model.MissionAndNovaCatalog
import com.example.domain.model.MissionProgress
import com.example.domain.model.ModuleSlotType
import com.example.domain.model.ResourceInventory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TitanRepository(private val dao: TitanDao) {

    val pilotProfile: Flow<PilotProfileEntity> = dao.observePilotProfile().map {
        it ?: PilotProfileEntity()
    }

    val mechs: Flow<List<MechRosterItem>> = dao.observeMechs().map { list ->
        list.map { it.toDomain() }
    }

    val ownedModuleIds: Flow<Map<String, OwnedModuleEntity>> = dao.observeOwnedModules().map { list ->
        list.associateBy { it.moduleId }
    }

    val missionProgress: Flow<List<MissionProgress>> = dao.observeMissionProgress().map { list ->
        list.map {
            MissionProgress(
                missionId = it.missionId,
                isUnlocked = it.isUnlocked,
                isCompleted = it.isCompleted,
                bestScore = it.bestScore,
                stars = it.stars
            )
        }
    }

    val settings: Flow<GameSettings> = dao.observeSettings().map { entity ->
        if (entity == null) GameSettings() else GameSettings(
            cameraMode = runCatching { CameraMode.valueOf(entity.cameraModeName) }.getOrDefault(CameraMode.THIRD_PERSON),
            graphicsPreset = runCatching { GraphicsPreset.valueOf(entity.graphicsPresetName) }.getOrDefault(GraphicsPreset.MEDIUM),
            touchSensitivity = entity.touchSensitivity,
            masterVolume = entity.masterVolume,
            sfxVolume = entity.sfxVolume,
            musicVolume = entity.musicVolume,
            novaVolume = entity.novaVolume,
            showPerformanceOverlay = entity.showPerformanceOverlay,
            hapticsEnabled = entity.hapticsEnabled
        )
    }

    suspend fun ensureSeeded() {
        val existingPilot = dao.getPilotProfileOnce()
        if (existingPilot == null) {
            dao.upsertPilotProfile(PilotProfileEntity())
        } else {
            // Corrupted save recovery: clamp invalid negative/corrupted values without wiping progress
            val repairedPilot = existingPilot.copy(
                level = existingPilot.level.coerceAtLeast(1),
                xp = existingPilot.xp.coerceAtLeast(0),
                scrapMetal = existingPilot.scrapMetal.coerceAtLeast(0),
                energyCells = existingPilot.energyCells.coerceAtLeast(0),
                neuralChips = existingPilot.neuralChips.coerceAtLeast(0),
                alloyPlates = existingPilot.alloyPlates.coerceAtLeast(0),
                servoMotors = existingPilot.servoMotors.coerceAtLeast(0),
                weaponCores = existingPilot.weaponCores.coerceAtLeast(0),
                alienTech = existingPilot.alienTech.coerceAtLeast(0),
                repairKits = existingPilot.repairKits.coerceAtLeast(0)
            )
            if (repairedPilot != existingPilot) {
                dao.upsertPilotProfile(repairedPilot)
            }
        }

        if (dao.getSettingsOnce() == null) {
            dao.upsertSettings(GameSettingsEntity())
        }

        val existingMechs = dao.getMechsOnce()
        if (existingMechs.isEmpty()) {
            dao.upsertMechs(defaultSeedMechs())
        } else {
            // Sanitize corrupted Mech HP/NaN values and ensure active mech pointer is valid
            var changed = false
            val sanitized = existingMechs.map { m ->
                val safeHeadMax = if (m.headMaxHp.isFinite() && m.headMaxHp > 0f) m.headMaxHp else 100f
                val safeTorsoMax = if (m.torsoMaxHp.isFinite() && m.torsoMaxHp > 0f) m.torsoMaxHp else 200f
                val fixed = m.copy(
                    headMaxHp = safeHeadMax,
                    headHp = if (m.headHp.isFinite()) m.headHp.coerceIn(0f, safeHeadMax) else safeHeadMax,
                    torsoMaxHp = safeTorsoMax,
                    torsoHp = if (m.torsoHp.isFinite()) m.torsoHp.coerceIn(0f, safeTorsoMax) else safeTorsoMax,
                    permanentArmorCap = if (m.permanentArmorCap.isFinite()) m.permanentArmorCap.coerceIn(0.5f, 1.0f) else 1.0f
                )
                if (fixed != m) changed = true
                fixed
            }
            if (changed) dao.upsertMechs(sanitized)
            if (sanitized.none { it.ownershipStateName == MechOwnershipState.ACTIVE.name }) {
                val fallback = sanitized.firstOrNull { it.ownershipStateName == MechOwnershipState.STORED.name }
                    ?: sanitized.first()
                dao.upsertMech(fallback.copy(ownershipStateName = MechOwnershipState.ACTIVE.name))
                val p = dao.getPilotProfileOnce() ?: PilotProfileEntity()
                dao.upsertPilotProfile(p.copy(activeMechId = fallback.id))
            }
        }

        if (dao.getOwnedModulesOnce().isEmpty()) {
            val starterModules = listOf(
                "mod_visor_mk1",
                "mod_visor_thermal",
                "mod_armor_reactive",
                "mod_armor_stealth",
                "mod_core_standard",
                "mod_wpn_autocannon",
                "mod_wpn_twin_blade",
                "mod_wpn_siege_fist",
                "mod_back_thruster",
                "mod_back_missile"
            ).map { OwnedModuleEntity(moduleId = it, quantity = 1, upgradeLevel = 1) }
            dao.upsertOwnedModules(starterModules)
        }
        if (dao.getMissionProgressOnce().isEmpty()) {
            val progressList = MissionAndNovaCatalog.campaignMissions.mapIndexed { idx, m ->
                MissionProgressEntity(
                    missionId = m.id,
                    orderIndex = m.orderIndex,
                    isUnlocked = idx == 0,
                    isCompleted = false,
                    bestScore = 0,
                    stars = 0,
                    completedCount = 0
                )
            }
            dao.upsertMissionProgressList(progressList)
        }
    }

    suspend fun resetAllSaveData() {
        dao.upsertPilotProfile(PilotProfileEntity())
        dao.upsertMechs(defaultSeedMechs())
        val progressList = MissionAndNovaCatalog.campaignMissions.mapIndexed { idx, m ->
            MissionProgressEntity(
                missionId = m.id,
                orderIndex = m.orderIndex,
                isUnlocked = idx == 0,
                isCompleted = false,
                bestScore = 0,
                stars = 0,
                completedCount = 0
            )
        }
        dao.upsertMissionProgressList(progressList)
    }

    suspend fun updateSettings(settings: GameSettings) {
        dao.upsertSettings(
            GameSettingsEntity(
                id = 1,
                cameraModeName = settings.cameraMode.name,
                graphicsPresetName = settings.graphicsPreset.name,
                touchSensitivity = settings.touchSensitivity,
                masterVolume = settings.masterVolume,
                sfxVolume = settings.sfxVolume,
                musicVolume = settings.musicVolume,
                novaVolume = settings.novaVolume,
                showPerformanceOverlay = settings.showPerformanceOverlay,
                hapticsEnabled = settings.hapticsEnabled
            )
        )
    }

    suspend fun setActiveMech(mechId: String): Boolean {
        val all = dao.getMechsOnce()
        val target = all.find { it.id == mechId } ?: return false
        if (target.ownershipStateName == MechOwnershipState.LOCKED.name ||
            target.ownershipStateName == MechOwnershipState.DAMAGED.name
        ) {
            return false
        }
        val updated = all.map { entity ->
            when {
                entity.id == mechId -> entity.copy(ownershipStateName = MechOwnershipState.ACTIVE.name)
                entity.ownershipStateName == MechOwnershipState.ACTIVE.name ->
                    entity.copy(ownershipStateName = MechOwnershipState.STORED.name)
                else -> entity
            }
        }
        dao.upsertMechs(updated)
        val pilot = dao.getPilotProfileOnce() ?: PilotProfileEntity()
        dao.upsertPilotProfile(
            pilot.copy(
                activeMechId = mechId,
                lastSavedEpochMs = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun restoreOrUnlockMech(mechId: String): String {
        val pilot = dao.getPilotProfileOnce() ?: PilotProfileEntity()
        val mech = dao.getMechById(mechId) ?: return "Không tìm thấy khung Mech."
        val scrapCost = 60
        val cellCost = 6
        if (pilot.scrapMetal < scrapCost || pilot.energyCells < cellCost) {
            return "Cần $scrapCost Scrap và $cellCost Energy Cells để khôi phục."
        }
        val mClass = MechClass.valueOf(mech.mechClassName)
        val fullParts = MechCatalog.defaultPartsFor(mClass, mech.permanentArmorCap)
        dao.upsertMech(
            mech.withParts(fullParts).copy(ownershipStateName = MechOwnershipState.STORED.name)
        )
        dao.upsertPilotProfile(
            pilot.copy(
                scrapMetal = pilot.scrapMetal - scrapCost,
                energyCells = pilot.energyCells - cellCost,
                lastSavedEpochMs = System.currentTimeMillis()
            )
        )
        return "Đã khôi phục thành công ${mClass.displayName}!"
    }

    suspend fun repairMechPart(mechId: String, partType: MechPartType): String {
        val pilot = dao.getPilotProfileOnce() ?: PilotProfileEntity()
        val mechEntity = dao.getMechById(mechId) ?: return "Không tìm thấy Mech."
        val mech = mechEntity.toDomain()
        val part = mech.parts[partType] ?: return "Không xác định bộ phận."
        if (part.ratio >= 0.99f * mech.permanentArmorCap) return "${partType.labelVi} đã đạt giới hạn tối đa."

        val scrapCost = 20
        if (pilot.scrapMetal < scrapCost) {
            return "Không đủ Scrap Metal (cần $scrapCost)."
        }

        val restoredHp = part.maxHp * mech.permanentArmorCap
        val updatedParts = mech.parts.toMutableMap().apply {
            this[partType] = part.copy(currentHp = restoredHp)
        }
        val newOwnership = if (mech.ownershipState == MechOwnershipState.DAMAGED &&
            updatedParts.values.none { it.isDestroyed }
        ) {
            MechOwnershipState.STORED
        } else {
            mech.ownershipState
        }

        dao.upsertMech(mechEntity.withParts(updatedParts).copy(ownershipStateName = newOwnership.name))
        dao.upsertPilotProfile(
            pilot.copy(
                scrapMetal = pilot.scrapMetal - scrapCost,
                lastSavedEpochMs = System.currentTimeMillis()
            )
        )
        return "Đã sửa ${partType.labelVi} lên ${(restoredHp / part.maxHp * 100).toInt()}%."
    }

    suspend fun repairAllPartsWithKit(mechId: String): String {
        val pilot = dao.getPilotProfileOnce() ?: PilotProfileEntity()
        if (pilot.repairKits <= 0) return "Hết Bộ sửa chữa dã chiến (Repair Kit)."
        val mechEntity = dao.getMechById(mechId) ?: return "Không tìm thấy Mech."
        val mech = mechEntity.toDomain()
        val repaired = mech.parts.mapValues { (_, p) ->
            p.copy(currentHp = p.maxHp * mech.permanentArmorCap)
        }
        val newState = if (mech.ownershipState == MechOwnershipState.DAMAGED) {
            MechOwnershipState.STORED.name
        } else {
            mechEntity.ownershipStateName
        }
        dao.upsertMech(mechEntity.withParts(repaired).copy(ownershipStateName = newState))
        dao.upsertPilotProfile(
            pilot.copy(
                repairKits = pilot.repairKits - 1,
                lastSavedEpochMs = System.currentTimeMillis()
            )
        )
        return "Đã sửa toàn bộ 9 bộ phận bằng Repair Kit!"
    }

    suspend fun equipModule(mechId: String, moduleId: String): String {
        val pilot = dao.getPilotProfileOnce() ?: PilotProfileEntity()
        val mechEntity = dao.getMechById(mechId) ?: return "Không tìm thấy Mech."
        val mech = mechEntity.toDomain()
        val module = MechCatalog.findModule(moduleId) ?: return "Không tìm thấy mô-đun."
        val owned = dao.getOwnedModulesOnce().find { it.moduleId == moduleId }
        if (owned == null) {
            if (pilot.scrapMetal < module.craftScrapCost || pilot.alienTech < module.craftAlienTechCost) {
                return "Chưa sở hữu mô-đun. Cần ${module.craftScrapCost} Scrap và ${module.craftAlienTechCost} Alien Tech để chế tạo."
            }
        }
        val compat = MechCatalog.validateCompatibility(mech, module, pilot.alienTech > 0)
        if (!compat.isCompatible) return compat.reasonVi

        if (owned == null) {
            dao.upsertOwnedModule(OwnedModuleEntity(moduleId = moduleId, quantity = 1, upgradeLevel = 1))
            dao.upsertPilotProfile(
                pilot.copy(
                    scrapMetal = pilot.scrapMetal - module.craftScrapCost,
                    alienTech = (pilot.alienTech - module.craftAlienTechCost).coerceAtLeast(0),
                    lastSavedEpochMs = System.currentTimeMillis()
                )
            )
        }

        val updatedEntity = when (module.slotType) {
            ModuleSlotType.HEAD_SENSOR -> mechEntity.copy(headModuleId = module.id)
            ModuleSlotType.TORSO_ARMOR -> mechEntity.copy(torsoModuleId = module.id)
            ModuleSlotType.ENERGY_CORE -> mechEntity.copy(coreModuleId = module.id)
            ModuleSlotType.LEFT_WEAPON -> mechEntity.copy(leftWeaponModuleId = module.id)
            ModuleSlotType.RIGHT_WEAPON -> mechEntity.copy(rightWeaponModuleId = module.id)
            ModuleSlotType.BACK_SYSTEM -> mechEntity.copy(backModuleId = module.id)
        }
        dao.upsertMech(updatedEntity)
        return "Đã trang bị ${module.name} lên ${mech.mechClass.displayName}!"
    }

    suspend fun saveCombatOutcome(
        mechId: String,
        updatedParts: Map<MechPartType, MechPartHealth>,
        scavengedLoot: ResourceInventory,
        missionId: String,
        missionSucceeded: Boolean,
        score: Int,
        runId: String = "${missionId}_${System.currentTimeMillis()}"
    ): Boolean {
        val pilot = dao.getPilotProfileOnce() ?: PilotProfileEntity()
        // Idempotency guard: prevent duplicate rewards if saveCombatOutcome fires twice for the same runId
        if (runId.isNotBlank() && pilot.lastProcessedRunId == runId) {
            return false
        }

        val mechEntity = dao.getMechById(mechId)
        if (mechEntity != null) {
            val allCriticalDown = updatedParts[MechPartType.TORSO]?.isDestroyed == true
            val newOwnership = if (allCriticalDown) {
                MechOwnershipState.DAMAGED.name
            } else {
                mechEntity.ownershipStateName
            }
            val xpGain = if (missionSucceeded) 120 else 35
            val totalXp = mechEntity.masteryXp + xpGain
            val newLevel = 1 + (totalXp / 200)
            dao.upsertMech(
                mechEntity.withParts(updatedParts).copy(
                    ownershipStateName = newOwnership,
                    masteryXp = totalXp,
                    level = newLevel
                )
            )
        }

        val missionDef = MissionAndNovaCatalog.campaignMissions.find { it.id == missionId }
        val currentList = dao.getMissionProgressOnce()
        val cur = currentList.find { it.missionId == missionId }
        val isFirstClear = missionSucceeded && (cur?.isCompleted != true)

        // Prevent infinite replay farming of full campaign first-clear rewards: replays grant 30% bonus
        val rewardMultiplier = when {
            !missionSucceeded -> 0f
            isFirstClear -> 1.0f
            else -> 0.30f
        }
        val bonusScrap = ((missionDef?.rewardScrap ?: 0) * rewardMultiplier).toInt()
        val bonusCells = ((missionDef?.rewardEnergyCells ?: 0) * rewardMultiplier).toInt()
        val bonusAlien = if (isFirstClear) (missionDef?.rewardAlienTech ?: 0) else 0
        val newPilotXp = pilot.xp + (if (isFirstClear) 150 else if (missionSucceeded) 50 else 25)

        dao.upsertPilotProfile(
            pilot.copy(
                xp = newPilotXp,
                level = 1 + (newPilotXp / 250),
                scrapMetal = pilot.scrapMetal + scavengedLoot.scrapMetal + bonusScrap,
                energyCells = pilot.energyCells + scavengedLoot.energyCells + bonusCells,
                neuralChips = pilot.neuralChips + scavengedLoot.neuralChips,
                alloyPlates = pilot.alloyPlates + scavengedLoot.alloyPlates,
                servoMotors = pilot.servoMotors + scavengedLoot.servoMotors,
                weaponCores = pilot.weaponCores + scavengedLoot.weaponCores,
                alienTech = pilot.alienTech + scavengedLoot.alienTech + bonusAlien,
                repairKits = pilot.repairKits + scavengedLoot.repairKits,
                lastSavedEpochMs = System.currentTimeMillis(),
                lastProcessedRunId = runId
            )
        )

        if (missionSucceeded && missionDef != null) {
            val avgPartIntegrity = updatedParts.values.map { it.ratio }.average().toFloat()
            val stars = when {
                avgPartIntegrity > 0.75f -> 3
                avgPartIntegrity > 0.45f -> 2
                else -> 1
            }
            if (cur != null) {
                dao.upsertMissionProgress(
                    cur.copy(
                        isCompleted = true,
                        bestScore = maxOf(cur.bestScore, score),
                        stars = maxOf(cur.stars, stars),
                        completedCount = cur.completedCount + 1
                    )
                )
            }
            val nextMission = MissionAndNovaCatalog.campaignMissions.find { it.orderIndex == missionDef.orderIndex + 1 }
            if (nextMission != null) {
                val nextProg = currentList.find { it.missionId == nextMission.id }
                if (nextProg != null && !nextProg.isUnlocked) {
                    dao.upsertMissionProgress(nextProg.copy(isUnlocked = true))
                }
            }
            if (isFirstClear) {
                val unlockClass = missionDef.unlockMechReward
                if (unlockClass != null) {
                    val mechs = dao.getMechsOnce()
                    val targetMech = mechs.find { it.mechClassName == unlockClass.name }
                    if (targetMech != null && targetMech.ownershipStateName == MechOwnershipState.LOCKED.name) {
                        dao.upsertMech(targetMech.copy(ownershipStateName = MechOwnershipState.STORED.name))
                    }
                }
            }
        }
        return true
    }

    private fun defaultSeedMechs(): List<MechInstanceEntity> {
        return listOf(
            createSeedMech(
                id = "mech_vanguard",
                mechClass = MechClass.VANGUARD,
                callsign = "VG-01 ATLAS",
                ownership = MechOwnershipState.ACTIVE,
                integrity = 1.0f,
                cap = 1.0f,
                lore = "Titan Vanguard đầu tiên được tìm thấy tại Kho quân sự Sector-01. Giáp dày, cân bằng mọi tình huống."
            ),
            createSeedMech(
                id = "mech_phantom",
                mechClass = MechClass.PHANTOM,
                callsign = "PH-07 SPECTER",
                ownership = MechOwnershipState.STORED,
                integrity = 1.0f,
                cap = 1.0f,
                lore = "Khung cơ động trinh sát tốc độ cao trang bị dao nhiệt và bộ tạo tàng hình pha."
            ),
            createSeedMech(
                id = "mech_artillery",
                mechClass = MechClass.ARTILLERY,
                callsign = "AR-12 LONGBOW",
                ownership = MechOwnershipState.STORED,
                integrity = 1.0f,
                cap = 1.0f,
                lore = "Pháo đài di động tầm xa với giàn tên lửa plasma và cảm biến ngắm xa."
            ),
            createSeedMech(
                id = "mech_berserker",
                mechClass = MechClass.BERSERKER,
                callsign = "BK-09 HAVOC",
                ownership = MechOwnershipState.DAMAGED,
                integrity = 0.42f,
                cap = 0.92f,
                lore = "Cỗ máy cận chiến hạng nặng bị bỏ lại trong nhà máy điện. Giáp chân bị biến dạng nhẹ vĩnh viễn (Cap 92%) nhưng sức đấm cực lớn."
            ),
            createSeedMech(
                id = "mech_guardian",
                mechClass = MechClass.GUARDIAN,
                callsign = "GD-04 BASTION",
                ownership = MechOwnershipState.LOCKED,
                integrity = 0.30f,
                cap = 1.0f,
                lore = "Titan phòng thủ bí mật bị niêm phong dưới Hầm Quân Sự Sector-03."
            )
        )
    }

    private fun createSeedMech(
        id: String,
        mechClass: MechClass,
        callsign: String,
        ownership: MechOwnershipState,
        integrity: Float,
        cap: Float,
        lore: String
    ): MechInstanceEntity {
        val parts = MechCatalog.defaultPartsFor(mechClass, integrity)
        val loadout = MechCatalog.defaultLoadoutFor(mechClass)
        return MechInstanceEntity(
            id = id,
            mechClassName = mechClass.name,
            callsign = callsign,
            ownershipStateName = ownership.name,
            level = 1,
            masteryXp = 0,
            permanentArmorCap = cap,
            headHp = parts[MechPartType.HEAD]!!.currentHp,
            headMaxHp = parts[MechPartType.HEAD]!!.maxHp,
            torsoHp = parts[MechPartType.TORSO]!!.currentHp,
            torsoMaxHp = parts[MechPartType.TORSO]!!.maxHp,
            leftArmHp = parts[MechPartType.LEFT_ARM]!!.currentHp,
            leftArmMaxHp = parts[MechPartType.LEFT_ARM]!!.maxHp,
            rightArmHp = parts[MechPartType.RIGHT_ARM]!!.currentHp,
            rightArmMaxHp = parts[MechPartType.RIGHT_ARM]!!.maxHp,
            leftLegHp = parts[MechPartType.LEFT_LEG]!!.currentHp,
            leftLegMaxHp = parts[MechPartType.LEFT_LEG]!!.maxHp,
            rightLegHp = parts[MechPartType.RIGHT_LEG]!!.currentHp,
            rightLegMaxHp = parts[MechPartType.RIGHT_LEG]!!.maxHp,
            backHp = parts[MechPartType.BACK_EQUIPMENT]!!.currentHp,
            backMaxHp = parts[MechPartType.BACK_EQUIPMENT]!!.maxHp,
            weaponSysHp = parts[MechPartType.WEAPONS]!!.currentHp,
            weaponSysMaxHp = parts[MechPartType.WEAPONS]!!.maxHp,
            energyCoreHp = parts[MechPartType.ENERGY_CORE]!!.currentHp,
            energyCoreMaxHp = parts[MechPartType.ENERGY_CORE]!!.maxHp,
            headModuleId = loadout[ModuleSlotType.HEAD_SENSOR]!!,
            torsoModuleId = loadout[ModuleSlotType.TORSO_ARMOR]!!,
            coreModuleId = loadout[ModuleSlotType.ENERGY_CORE]!!,
            leftWeaponModuleId = loadout[ModuleSlotType.LEFT_WEAPON]!!,
            rightWeaponModuleId = loadout[ModuleSlotType.RIGHT_WEAPON]!!,
            backModuleId = loadout[ModuleSlotType.BACK_SYSTEM]!!,
            loreSummary = lore
        )
    }

    private fun MechInstanceEntity.toDomain(): MechRosterItem {
        val mClass = runCatching { MechClass.valueOf(mechClassName) }.getOrDefault(MechClass.VANGUARD)
        val state = runCatching { MechOwnershipState.valueOf(ownershipStateName) }.getOrDefault(MechOwnershipState.STORED)
        val parts = mapOf(
            MechPartType.HEAD to MechPartHealth(MechPartType.HEAD, headHp, headMaxHp),
            MechPartType.TORSO to MechPartHealth(MechPartType.TORSO, torsoHp, torsoMaxHp),
            MechPartType.LEFT_ARM to MechPartHealth(MechPartType.LEFT_ARM, leftArmHp, leftArmMaxHp),
            MechPartType.RIGHT_ARM to MechPartHealth(MechPartType.RIGHT_ARM, rightArmHp, rightArmMaxHp),
            MechPartType.LEFT_LEG to MechPartHealth(MechPartType.LEFT_LEG, leftLegHp, leftLegMaxHp),
            MechPartType.RIGHT_LEG to MechPartHealth(MechPartType.RIGHT_LEG, rightLegHp, rightLegMaxHp),
            MechPartType.BACK_EQUIPMENT to MechPartHealth(MechPartType.BACK_EQUIPMENT, backHp, backMaxHp),
            MechPartType.WEAPONS to MechPartHealth(MechPartType.WEAPONS, weaponSysHp, weaponSysMaxHp),
            MechPartType.ENERGY_CORE to MechPartHealth(MechPartType.ENERGY_CORE, energyCoreHp, energyCoreMaxHp)
        )
        val equipped = mapOf(
            ModuleSlotType.HEAD_SENSOR to headModuleId,
            ModuleSlotType.TORSO_ARMOR to torsoModuleId,
            ModuleSlotType.ENERGY_CORE to coreModuleId,
            ModuleSlotType.LEFT_WEAPON to leftWeaponModuleId,
            ModuleSlotType.RIGHT_WEAPON to rightWeaponModuleId,
            ModuleSlotType.BACK_SYSTEM to backModuleId
        )
        return MechRosterItem(
            id = id,
            mechClass = mClass,
            callsign = callsign,
            ownershipState = state,
            level = level,
            masteryXp = masteryXp,
            permanentArmorCap = permanentArmorCap,
            parts = parts,
            equippedModules = equipped,
            loreSummary = loreSummary
        )
    }

    private fun MechInstanceEntity.withParts(parts: Map<MechPartType, MechPartHealth>): MechInstanceEntity {
        return copy(
            headHp = parts[MechPartType.HEAD]?.currentHp ?: headHp,
            torsoHp = parts[MechPartType.TORSO]?.currentHp ?: torsoHp,
            leftArmHp = parts[MechPartType.LEFT_ARM]?.currentHp ?: leftArmHp,
            rightArmHp = parts[MechPartType.RIGHT_ARM]?.currentHp ?: rightArmHp,
            leftLegHp = parts[MechPartType.LEFT_LEG]?.currentHp ?: leftLegHp,
            rightLegHp = parts[MechPartType.RIGHT_LEG]?.currentHp ?: rightLegHp,
            backHp = parts[MechPartType.BACK_EQUIPMENT]?.currentHp ?: backHp,
            weaponSysHp = parts[MechPartType.WEAPONS]?.currentHp ?: weaponSysHp,
            energyCoreHp = parts[MechPartType.ENERGY_CORE]?.currentHp ?: energyCoreHp
        )
    }
}
