package com.example.domain.model

object MechCatalog {

    val allModules: List<ModuleItem> = listOf(
        // Human military defaults & upgrades
        ModuleItem(
            id = "mod_visor_mk1",
            name = "MK-I Tactical Optics",
            slotType = ModuleSlotType.HEAD_SENSOR,
            origin = ModuleTechOrigin.HUMAN_MILITARY,
            descriptionVi = "Cảm biến quang học tiêu chuẩn giúp khóa mục tiêu ổn định.",
            compatibleClasses = MechClass.entries.toSet(),
            visualStyleId = 1
        ),
        ModuleItem(
            id = "mod_visor_thermal",
            name = "Apex Neural Targeting",
            slotType = ModuleSlotType.HEAD_SENSOR,
            origin = ModuleTechOrigin.PROTOTYPE,
            descriptionVi = "Tăng +18% độ chính xác và đánh dấu điểm yếu của Boss.",
            damageBonus = 0.12f,
            compatibleClasses = setOf(MechClass.VANGUARD, MechClass.ARTILLERY, MechClass.PHANTOM),
            visualStyleId = 2,
            craftScrapCost = 45
        ),
        ModuleItem(
            id = "mod_armor_reactive",
            name = "Composite Reactive Plating",
            slotType = ModuleSlotType.TORSO_ARMOR,
            origin = ModuleTechOrigin.HUMAN_MILITARY,
            descriptionVi = "Giáp nhiều lớp tăng +20% độ bền thân máy.",
            armorBonus = 0.20f,
            compatibleClasses = setOf(MechClass.VANGUARD, MechClass.BERSERKER, MechClass.GUARDIAN),
            visualStyleId = 1,
            craftScrapCost = 50
        ),
        ModuleItem(
            id = "mod_armor_stealth",
            name = "Carbon-Weave Stealth Shell",
            slotType = ModuleSlotType.TORSO_ARMOR,
            origin = ModuleTechOrigin.PROTOTYPE,
            descriptionVi = "Giảm trọng lượng giáp, tăng +15% tốc độ cơ động.",
            armorBonus = 0.08f,
            speedBonus = 0.15f,
            compatibleClasses = setOf(MechClass.PHANTOM, MechClass.VANGUARD),
            visualStyleId = 2,
            craftScrapCost = 55
        ),
        ModuleItem(
            id = "mod_core_standard",
            name = "Fusion Reactor R-4",
            slotType = ModuleSlotType.ENERGY_CORE,
            origin = ModuleTechOrigin.HUMAN_MILITARY,
            descriptionVi = "Lò phản ứng quân sự ổn định cho hoạt động chiến đấu dài hạn.",
            energyBonus = 15f,
            compatibleClasses = MechClass.entries.toSet(),
            visualStyleId = 1
        ),
        ModuleItem(
            id = "mod_core_xenon",
            name = "Xenon Singularity Core",
            slotType = ModuleSlotType.ENERGY_CORE,
            origin = ModuleTechOrigin.ALIEN_HYBRID,
            descriptionVi = "Lõi năng lượng ngoại lai dung hợp: +45 Năng lượng & +18% Sát thương kỹ năng.",
            damageBonus = 0.18f,
            energyBonus = 45f,
            compatibleClasses = setOf(MechClass.VANGUARD, MechClass.ARTILLERY, MechClass.BERSERKER, MechClass.GUARDIAN),
            requiresAdapter = true,
            visualStyleId = 3,
            craftScrapCost = 80,
            craftAlienTechCost = 2
        ),
        ModuleItem(
            id = "mod_wpn_autocannon",
            name = "30mm Rotary Autocannon",
            slotType = ModuleSlotType.RIGHT_WEAPON,
            origin = ModuleTechOrigin.HUMAN_MILITARY,
            descriptionVi = "Súng nòng xoay tốc độ cao xuyên giáp tầm trung.",
            damageBonus = 0.15f,
            compatibleClasses = setOf(MechClass.VANGUARD, MechClass.ARTILLERY, MechClass.GUARDIAN),
            visualStyleId = 1
        ),
        ModuleItem(
            id = "mod_wpn_plasma_lance",
            name = "Alien Plasma Lance",
            slotType = ModuleSlotType.RIGHT_WEAPON,
            origin = ModuleTechOrigin.ALIEN_HYBRID,
            descriptionVi = "Vũ khí plasma thu giữ từ Alien Commander, bắn tia năng lượng xuyên phá.",
            damageBonus = 0.35f,
            compatibleClasses = setOf(MechClass.VANGUARD, MechClass.ARTILLERY, MechClass.PHANTOM),
            requiresAdapter = true,
            visualStyleId = 3,
            craftScrapCost = 70,
            craftAlienTechCost = 2
        ),
        ModuleItem(
            id = "mod_wpn_twin_blade",
            name = "Thermal Vibro-Blade",
            slotType = ModuleSlotType.LEFT_WEAPON,
            origin = ModuleTechOrigin.HUMAN_MILITARY,
            descriptionVi = "Kiếm nhiệt áp cận chiến chém đứt khớp máy đối phương.",
            damageBonus = 0.22f,
            speedBonus = 0.08f,
            compatibleClasses = setOf(MechClass.PHANTOM, MechClass.BERSERKER, MechClass.VANGUARD),
            visualStyleId = 2
        ),
        ModuleItem(
            id = "mod_wpn_siege_fist",
            name = "Hydraulic Siege Gauntlet",
            slotType = ModuleSlotType.LEFT_WEAPON,
            origin = ModuleTechOrigin.HUMAN_MILITARY,
            descriptionVi = "Găng tay thủy lực hạng nặng tạo sóng xung kích khi đấm.",
            damageBonus = 0.30f,
            armorBonus = 0.10f,
            compatibleClasses = setOf(MechClass.VANGUARD, MechClass.BERSERKER, MechClass.GUARDIAN),
            visualStyleId = 2,
            craftScrapCost = 60
        ),
        ModuleItem(
            id = "mod_back_thruster",
            name = "Vector Jump Thrusters",
            slotType = ModuleSlotType.BACK_SYSTEM,
            origin = ModuleTechOrigin.HUMAN_MILITARY,
            descriptionVi = "Động cơ phản lực lưng tăng độ cao nhảy và khoảng cách lướt.",
            speedBonus = 0.18f,
            compatibleClasses = setOf(MechClass.VANGUARD, MechClass.PHANTOM, MechClass.BERSERKER),
            visualStyleId = 1
        ),
        ModuleItem(
            id = "mod_back_missile",
            name = "Salvo Micro-Missile Pod",
            slotType = ModuleSlotType.BACK_SYSTEM,
            origin = ModuleTechOrigin.ALIEN_HYBRID,
            descriptionVi = "Khoang tên lửa gắn vai dung hợp công nghệ ngoại lai.",
            damageBonus = 0.25f,
            compatibleClasses = setOf(MechClass.VANGUARD, MechClass.ARTILLERY, MechClass.GUARDIAN),
            requiresAdapter = true,
            visualStyleId = 3,
            craftScrapCost = 75,
            craftAlienTechCost = 2
        )
    )

    fun findModule(id: String?): ModuleItem? = allModules.find { it.id == id }

    fun validateCompatibility(
        mech: MechRosterItem,
        module: ModuleItem,
        hasAlienAdapter: Boolean
    ): CompatibilityResult {
        if (module.slotType == ModuleSlotType.RIGHT_WEAPON &&
            mech.parts[MechPartType.RIGHT_ARM]?.isDestroyed == true
        ) {
            return CompatibilityResult(
                isCompatible = false,
                reasonVi = "Tay phải đang bị phá hủy — hãy sửa Tay phải trước khi gắn vũ khí."
            )
        }
        if (module.slotType == ModuleSlotType.LEFT_WEAPON &&
            mech.parts[MechPartType.LEFT_ARM]?.isDestroyed == true
        ) {
            return CompatibilityResult(
                isCompatible = false,
                reasonVi = "Tay trái đang bị phá hủy — hãy sửa Tay trái trước khi gắn vũ khí."
            )
        }
        if (!module.compatibleClasses.contains(mech.mechClass)) {
            return CompatibilityResult(
                isCompatible = false,
                reasonVi = "Khung ${mech.mechClass.displayName} không hỗ trợ chuẩn khớp của ${module.name}."
            )
        }
        if (module.requiresAdapter && !hasAlienAdapter) {
            return CompatibilityResult(
                isCompatible = false,
                reasonVi = "Công nghệ Ngoại lai cần ít nhất 1 Alien Tech trong kho để đồng bộ bộ chuyển đổi."
            )
        }
        return CompatibilityResult(true, "Tương thích hoàn toàn với khung ${mech.mechClass.displayName}.")
    }

    fun computeOperationalModifiers(parts: Map<MechPartType, MechPartHealth>): MechOperationalModifiers {
        val head = parts[MechPartType.HEAD]
        val torso = parts[MechPartType.TORSO]
        val leftArm = parts[MechPartType.LEFT_ARM]
        val rightArm = parts[MechPartType.RIGHT_ARM]
        val leftLeg = parts[MechPartType.LEFT_LEG]
        val rightLeg = parts[MechPartType.RIGHT_LEG]
        val backEquipment = parts[MechPartType.BACK_EQUIPMENT]
        val core = parts[MechPartType.ENERGY_CORE]
        val weapons = parts[MechPartType.WEAPONS]

        val warnings = mutableListOf<String>()

        val legsDestroyed = (if (leftLeg?.isDestroyed == true) 1 else 0) +
            (if (rightLeg?.isDestroyed == true) 1 else 0)
        val legRatioAvg = (((leftLeg?.ratio ?: 1f) + (rightLeg?.ratio ?: 1f)) * 0.5f)
        val moveSpeedMultiplier = when (legsDestroyed) {
            2 -> 0.35f
            1 -> 0.62f
            else -> 0.72f + 0.28f * legRatioAvg
        }
        val canJump = legsDestroyed == 0 && (leftLeg?.ratio ?: 1f) > 0.2f && (rightLeg?.ratio ?: 1f) > 0.2f
        val canDash = legsDestroyed == 0 && backEquipment?.isDestroyed != true

        if (legsDestroyed > 0) {
            warnings.add("CHÂN HỎNG: Tốc độ giảm mạnh, khóa Nhảy & Lướt!")
        }
        if (backEquipment?.isDestroyed == true) {
            warnings.add("ĐỘNG CƠ LƯNG HỎNG: Khóa Lướt (Dash)!")
        }

        val leftOnline = leftArm?.isDestroyed != true
        val rightOnline = rightArm?.isDestroyed != true && weapons?.isDestroyed != true
        if (!leftOnline) warnings.add("TAY TRÁI HỎNG: Cận chiến / vũ khí trái vô hiệu!")
        if (!rightOnline) warnings.add("TAY PHẢI HỎNG: Vũ khí tầm xa vô hiệu!")

        val specialOnline = core?.isDestroyed != true && (core?.ratio ?: 1f) > 0.15f
        if (!specialOnline) warnings.add("LÕI QUÁ TẢI: Kỹ năng đặc biệt bị khóa!")

        val sensorAccuracy = if (head?.isDestroyed == true) 0.45f else (0.7f + 0.3f * (head?.ratio ?: 1f))
        if (head?.isDestroyed == true) warnings.add("CẢM BIẾN ĐẦU HỎNG: Độ chính xác giảm!")

        val torsoRatio = torso?.ratio ?: 1f
        val incomingDamageMultiplier = if (torso?.isDestroyed == true) 1.55f else (1.0f + (1f - torsoRatio) * 0.4f)
        if (torso?.isDestroyed == true) warnings.add("GIÁP THÂN VỠ: Sát thương nhận vào +55%!")

        return MechOperationalModifiers(
            moveSpeedMultiplier = moveSpeedMultiplier,
            canJump = canJump,
            canDash = canDash,
            leftWeaponOnline = leftOnline,
            rightWeaponOnline = rightOnline,
            specialAbilityOnline = specialOnline,
            sensorAccuracy = sensorAccuracy,
            incomingDamageMultiplier = incomingDamageMultiplier,
            activeWarnings = warnings
        )
    }

    fun defaultPartsFor(mechClass: MechClass, integrityFactor: Float = 1f): Map<MechPartType, MechPartHealth> {
        val armorScale = mechClass.baseArmor
        return mapOf(
            MechPartType.HEAD to MechPartHealth(MechPartType.HEAD, 110f * armorScale * integrityFactor, 110f * armorScale),
            MechPartType.TORSO to MechPartHealth(MechPartType.TORSO, 240f * armorScale * integrityFactor, 240f * armorScale),
            MechPartType.LEFT_ARM to MechPartHealth(MechPartType.LEFT_ARM, 130f * armorScale * integrityFactor, 130f * armorScale),
            MechPartType.RIGHT_ARM to MechPartHealth(MechPartType.RIGHT_ARM, 130f * armorScale * integrityFactor, 130f * armorScale),
            MechPartType.LEFT_LEG to MechPartHealth(MechPartType.LEFT_LEG, 150f * armorScale * integrityFactor, 150f * armorScale),
            MechPartType.RIGHT_LEG to MechPartHealth(MechPartType.RIGHT_LEG, 150f * armorScale * integrityFactor, 150f * armorScale),
            MechPartType.BACK_EQUIPMENT to MechPartHealth(MechPartType.BACK_EQUIPMENT, 120f * armorScale * integrityFactor, 120f * armorScale),
            MechPartType.WEAPONS to MechPartHealth(MechPartType.WEAPONS, 140f * armorScale * integrityFactor, 140f * armorScale),
            MechPartType.ENERGY_CORE to MechPartHealth(MechPartType.ENERGY_CORE, 160f * armorScale * integrityFactor, 160f * armorScale)
        )
    }

    fun defaultLoadoutFor(mechClass: MechClass): Map<ModuleSlotType, String> = when (mechClass) {
        MechClass.VANGUARD -> mapOf(
            ModuleSlotType.HEAD_SENSOR to "mod_visor_mk1",
            ModuleSlotType.TORSO_ARMOR to "mod_armor_reactive",
            ModuleSlotType.ENERGY_CORE to "mod_core_standard",
            ModuleSlotType.LEFT_WEAPON to "mod_wpn_siege_fist",
            ModuleSlotType.RIGHT_WEAPON to "mod_wpn_autocannon",
            ModuleSlotType.BACK_SYSTEM to "mod_back_thruster"
        )
        MechClass.PHANTOM -> mapOf(
            ModuleSlotType.HEAD_SENSOR to "mod_visor_thermal",
            ModuleSlotType.TORSO_ARMOR to "mod_armor_stealth",
            ModuleSlotType.ENERGY_CORE to "mod_core_standard",
            ModuleSlotType.LEFT_WEAPON to "mod_wpn_twin_blade",
            ModuleSlotType.RIGHT_WEAPON to "mod_wpn_plasma_lance",
            ModuleSlotType.BACK_SYSTEM to "mod_back_thruster"
        )
        MechClass.ARTILLERY -> mapOf(
            ModuleSlotType.HEAD_SENSOR to "mod_visor_thermal",
            ModuleSlotType.TORSO_ARMOR to "mod_armor_reactive",
            ModuleSlotType.ENERGY_CORE to "mod_core_standard",
            ModuleSlotType.LEFT_WEAPON to "mod_wpn_siege_fist",
            ModuleSlotType.RIGHT_WEAPON to "mod_wpn_autocannon",
            ModuleSlotType.BACK_SYSTEM to "mod_back_missile"
        )
        MechClass.BERSERKER -> mapOf(
            ModuleSlotType.HEAD_SENSOR to "mod_visor_mk1",
            ModuleSlotType.TORSO_ARMOR to "mod_armor_reactive",
            ModuleSlotType.ENERGY_CORE to "mod_core_standard",
            ModuleSlotType.LEFT_WEAPON to "mod_wpn_twin_blade",
            ModuleSlotType.RIGHT_WEAPON to "mod_wpn_siege_fist",
            ModuleSlotType.BACK_SYSTEM to "mod_back_thruster"
        )
        MechClass.GUARDIAN -> mapOf(
            ModuleSlotType.HEAD_SENSOR to "mod_visor_mk1",
            ModuleSlotType.TORSO_ARMOR to "mod_armor_reactive",
            ModuleSlotType.ENERGY_CORE to "mod_core_xenon",
            ModuleSlotType.LEFT_WEAPON to "mod_wpn_siege_fist",
            ModuleSlotType.RIGHT_WEAPON to "mod_wpn_autocannon",
            ModuleSlotType.BACK_SYSTEM to "mod_back_missile"
        )
    }
}
