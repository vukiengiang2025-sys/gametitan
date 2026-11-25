package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pilot_profile")
data class PilotProfileEntity(
    @PrimaryKey val id: Int = 1,
    val callsign: String = "KAI-01",
    val level: Int = 1,
    val xp: Int = 0,
    val activeMechId: String = "mech_vanguard",
    val scrapMetal: Int = 140,
    val energyCells: Int = 20,
    val neuralChips: Int = 6,
    val alloyPlates: Int = 26,
    val servoMotors: Int = 12,
    val weaponCores: Int = 4,
    val alienTech: Int = 3,
    val repairKits: Int = 3,
    val lastSavedEpochMs: Long = 0L,
    val lastProcessedRunId: String = ""
)

@Entity(tableName = "mech_instances")
data class MechInstanceEntity(
    @PrimaryKey val id: String,
    val mechClassName: String,
    val callsign: String,
    val ownershipStateName: String,
    val level: Int = 1,
    val masteryXp: Int = 0,
    val permanentArmorCap: Float = 1.0f,
    val headHp: Float,
    val headMaxHp: Float,
    val torsoHp: Float,
    val torsoMaxHp: Float,
    val leftArmHp: Float,
    val leftArmMaxHp: Float,
    val rightArmHp: Float,
    val rightArmMaxHp: Float,
    val leftLegHp: Float,
    val leftLegMaxHp: Float,
    val rightLegHp: Float,
    val rightLegMaxHp: Float,
    val backHp: Float,
    val backMaxHp: Float,
    val weaponSysHp: Float,
    val weaponSysMaxHp: Float,
    val energyCoreHp: Float,
    val energyCoreMaxHp: Float,
    val headModuleId: String,
    val torsoModuleId: String,
    val coreModuleId: String,
    val leftWeaponModuleId: String,
    val rightWeaponModuleId: String,
    val backModuleId: String,
    val loreSummary: String
)

@Entity(tableName = "owned_modules")
data class OwnedModuleEntity(
    @PrimaryKey val moduleId: String,
    val quantity: Int = 1,
    val upgradeLevel: Int = 1
)

@Entity(tableName = "mission_progress")
data class MissionProgressEntity(
    @PrimaryKey val missionId: String,
    val orderIndex: Int,
    val isUnlocked: Boolean,
    val isCompleted: Boolean,
    val bestScore: Int,
    val stars: Int,
    val completedCount: Int = 0
)

@Entity(tableName = "game_settings")
data class GameSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val cameraModeName: String = "THIRD_PERSON",
    val graphicsPresetName: String = "MEDIUM",
    val touchSensitivity: Float = 1.0f,
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.90f,
    val musicVolume: Float = 0.65f,
    val novaVolume: Float = 0.90f,
    val showPerformanceOverlay: Boolean = true,
    val hapticsEnabled: Boolean = true
)
