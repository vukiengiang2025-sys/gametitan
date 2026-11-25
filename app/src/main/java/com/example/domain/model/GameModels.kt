package com.example.domain.model

enum class MechClass(
    val displayName: String,
    val roleTitle: String,
    val baseSpeed: Float,
    val baseJumpForce: Float,
    val baseArmor: Float,
    val baseEnergy: Float,
    val specialName: String,
    val specialDescription: String,
    val primaryColorHex: Long,
    val accentColorHex: Long
) {
    VANGUARD(
        displayName = "TITAN VANGUARD",
        roleTitle = "Đột kích hạng nặng",
        baseSpeed = 8.2f,
        baseJumpForce = 10.5f,
        baseArmor = 1.25f,
        baseEnergy = 100f,
        specialName = "Aegis Bastion",
        specialDescription = "Kích hoạt khiên năng lượng giảm 65% sát thương trong 5 giây và đẩy lùi kẻ địch.",
        primaryColorHex = 0xFF3E5166,
        accentColorHex = 0xFFFF7A1A
    ),
    PHANTOM(
        displayName = "PHANTOM STRIDER",
        roleTitle = "Ám sát cơ động cao",
        baseSpeed = 12.6f,
        baseJumpForce = 13.5f,
        baseArmor = 0.85f,
        baseEnergy = 120f,
        specialName = "Phase Overdrive",
        specialDescription = "Tàng hình chớp nhoáng 4 giây, tăng 80% tốc độ lướt và sát thương cận chiến.",
        primaryColorHex = 0xFF1F2B3A,
        accentColorHex = 0xFF00E5FF
    ),
    ARTILLERY(
        displayName = "SIEGE ARTILLERY",
        roleTitle = "Pháo kích tầm xa",
        baseSpeed = 6.4f,
        baseJumpForce = 7.5f,
        baseArmor = 1.15f,
        baseEnergy = 130f,
        specialName = "Orbital Barrage",
        specialDescription = "Phóng loạt 6 tên lửa plasma dẫn đường gây sát thương diện rộng.",
        primaryColorHex = 0xFF474138,
        accentColorHex = 0xFFFFB800
    ),
    BERSERKER(
        displayName = "IRON BERSERKER",
        roleTitle = "Cận chiến cuồng nộ",
        baseSpeed = 10.4f,
        baseJumpForce = 11.8f,
        baseArmor = 1.10f,
        baseEnergy = 95f,
        specialName = "Core Fury",
        specialDescription = "Quá tải lò phản ứng có kiểm soát: +75% sát thương đấm và hồi giáp khi hạ địch.",
        primaryColorHex = 0xFF4D2329,
        accentColorHex = 0xFFFF3B4E
    ),
    GUARDIAN(
        displayName = "AEGIS GUARDIAN",
        roleTitle = "Phòng thủ pháo đài",
        baseSpeed = 7.0f,
        baseJumpForce = 8.5f,
        baseArmor = 1.45f,
        baseEnergy = 140f,
        specialName = "Sanctuary Pulse",
        specialDescription = "Tạo xung từ trường vô hiệu hóa đạn ngoại lai và hồi phục khiên phụ.",
        primaryColorHex = 0xFF284145,
        accentColorHex = 0xFF2EE68A
    )
}

enum class MechPartType(val labelVi: String, val labelEn: String) {
    HEAD("Đầu & Cảm biến", "Head / Sensors"),
    TORSO("Thân giáp chính", "Torso Chassis"),
    LEFT_ARM("Tay trái", "Left Arm"),
    RIGHT_ARM("Tay phải", "Right Arm"),
    LEFT_LEG("Chân trái", "Left Leg"),
    RIGHT_LEG("Chân phải", "Right Leg"),
    BACK_EQUIPMENT("Trang bị lưng", "Back Pack"),
    WEAPONS("Hệ thống vũ khí", "Weapon Mounts"),
    ENERGY_CORE("Lõi năng lượng", "Energy Core")
}

enum class MechOwnershipState(val labelVi: String) {
    ACTIVE("Đang triển khai"),
    STORED("Trong Hangar"),
    DAMAGED("Hư hại nặng"),
    LOCKED("Chưa khôi phục")
}

enum class CameraMode(val labelVi: String, val descriptionVi: String) {
    THIRD_PERSON("Người thứ 3", "Camera theo sau nhân vật và Titan"),
    COCKPIT("Buồng lái (Cockpit)", "Góc nhìn thứ nhất qua kính chiến thuật"),
    TOP_DOWN_TACTICAL("Chiến thuật trên cao", "Góc nhìn cao bao quát đội hình địch")
}

enum class GraphicsPreset(
    val labelVi: String,
    val maxParticles: Int,
    val drawDetailLevel: Int,
    val resolutionScale: Float
) {
    LOW("Thấp (Tiết kiệm pin / 72% Res)", 24, 1, 0.72f),
    MEDIUM("Trung bình (Cân bằng / 85% Res)", 60, 2, 0.85f),
    HIGH("Cao (Chi tiết tối đa / 100% Res)", 120, 3, 1.00f)
}

enum class ControlMode { HUMAN, TITAN }

enum class DistrictZone(val titleVi: String, val codeName: String) {
    RESIDENTIAL_RUINS("Khu Dân Cư Đổ Nát", "SECTOR-01"),
    INDUSTRIAL_YARD("Trạm Công Nghiệp", "SECTOR-02"),
    MILITARY_BUNKER("Căn Cứ Quân Sự Ngầm", "SECTOR-03"),
    RESEARCH_LAB("Phòng Thí Nghiệm", "SECTOR-04"),
    ALIEN_FORTRESS("Pháo Đài Ngoại Lai", "SECTOR-05")
}

enum class ModuleSlotType(val labelVi: String) {
    HEAD_SENSOR("Cảm biến đầu"),
    TORSO_ARMOR("Giáp thân"),
    ENERGY_CORE("Lõi năng lượng"),
    LEFT_WEAPON("Vũ khí tay trái"),
    RIGHT_WEAPON("Vũ khí tay phải"),
    BACK_SYSTEM("Hệ thống lưng")
}

enum class ModuleTechOrigin(val labelVi: String) {
    HUMAN_MILITARY("Quân sự Nhân loại"),
    ALIEN_HYBRID("Dung hợp Ngoại lai"),
    PROTOTYPE("Nguyên mẫu Thử nghiệm")
}

data class ModuleItem(
    val id: String,
    val name: String,
    val slotType: ModuleSlotType,
    val origin: ModuleTechOrigin,
    val descriptionVi: String,
    val damageBonus: Float = 0f,
    val armorBonus: Float = 0f,
    val speedBonus: Float = 0f,
    val energyBonus: Float = 0f,
    val compatibleClasses: Set<MechClass>,
    val requiresAdapter: Boolean = false,
    val visualStyleId: Int = 1,
    val craftScrapCost: Int = 30,
    val craftAlienTechCost: Int = 0
)

data class CompatibilityResult(
    val isCompatible: Boolean,
    val reasonVi: String
)

data class MechPartHealth(
    val partType: MechPartType,
    val currentHp: Float,
    val maxHp: Float
) {
    val ratio: Float get() = if (maxHp > 0f) (currentHp / maxHp).coerceIn(0f, 1f) else 0f
    val isDestroyed: Boolean get() = currentHp <= 0.5f
    val isDamaged: Boolean get() = ratio < 0.6f && !isDestroyed
}

data class MechOperationalModifiers(
    val moveSpeedMultiplier: Float,
    val canJump: Boolean,
    val canDash: Boolean,
    val leftWeaponOnline: Boolean,
    val rightWeaponOnline: Boolean,
    val specialAbilityOnline: Boolean,
    val sensorAccuracy: Float,
    val incomingDamageMultiplier: Float,
    val activeWarnings: List<String>
)

data class MechRosterItem(
    val id: String,
    val mechClass: MechClass,
    val callsign: String,
    val ownershipState: MechOwnershipState,
    val level: Int,
    val masteryXp: Int,
    val permanentArmorCap: Float,
    val parts: Map<MechPartType, MechPartHealth>,
    val equippedModules: Map<ModuleSlotType, String>,
    val loreSummary: String
) {
    val totalIntegrityRatio: Float
        get() {
            if (parts.isEmpty()) return 0f
            val sum = parts.values.sumOf { it.ratio.toDouble() }
            return (sum / parts.size).toFloat()
        }
}

data class ResourceInventory(
    val scrapMetal: Int = 120,
    val energyCells: Int = 18,
    val neuralChips: Int = 6,
    val alloyPlates: Int = 24,
    val servoMotors: Int = 10,
    val weaponCores: Int = 4,
    val alienTech: Int = 3,
    val repairKits: Int = 3
)

enum class EnemyType(
    val displayName: String,
    val maxHp: Float,
    val moveSpeed: Float,
    val attackRange: Float,
    val damage: Float,
    val isBoss: Boolean = false
) {
    SCOUT_DRONE("Scout Drone", 90f, 8.5f, 12f, 8f),
    HUNTER_BOT("Hunter Bot", 150f, 7.8f, 5.5f, 15f),
    ASSAULT_MECH("Alien Assault Mech", 320f, 5.2f, 16f, 22f),
    SIEGE_WALKER("Siege Walker", 480f, 3.4f, 24f, 34f),
    COLOSSUS_BOSS("XENON COLOSSUS", 1600f, 3.0f, 22f, 42f, isBoss = true)
}

data class MissionDefinition(
    val id: String,
    val chapter: Int,
    val orderIndex: Int,
    val titleVi: String,
    val district: DistrictZone,
    val objectiveVi: String,
    val briefingVi: String,
    val enemyCount: Int,
    val hasBoss: Boolean,
    val unlockMechReward: MechClass? = null,
    val rewardScrap: Int,
    val rewardEnergyCells: Int,
    val rewardAlienTech: Int
)

data class MissionProgress(
    val missionId: String,
    val isUnlocked: Boolean,
    val isCompleted: Boolean,
    val bestScore: Int,
    val stars: Int
)

data class GameSettings(
    val cameraMode: CameraMode = CameraMode.THIRD_PERSON,
    val graphicsPreset: GraphicsPreset = GraphicsPreset.MEDIUM,
    val touchSensitivity: Float = 1.0f,
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.90f,
    val musicVolume: Float = 0.65f,
    val novaVolume: Float = 0.90f,
    val showPerformanceOverlay: Boolean = true,
    val hapticsEnabled: Boolean = true
)
