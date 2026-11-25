package com.example.domain.model

object MissionAndNovaCatalog {

    val campaignMissions: List<MissionDefinition> = listOf(
        MissionDefinition(
            id = "m01_survivor",
            chapter = 1,
            orderIndex = 1,
            titleVi = "Chương 1: Người Sống Sót Cuối Cùng",
            district = DistrictZone.RESIDENTIAL_RUINS,
            objectiveVi = "Di chuyển ở chế độ Human, ẩn nấp qua Scout Drone, thu thập 2 hộp tiếp tế và chạm tới Titan Vanguard.",
            briefingVi = "Tín hiệu vệ tinh đã tắt. Hãy dùng lối đi hẹp và cúi thấp người để tránh tầm quét của Drone ngoại lai.",
            enemyCount = 2,
            hasBoss = false,
            rewardScrap = 50,
            rewardEnergyCells = 6,
            rewardAlienTech = 1
        ),
        MissionDefinition(
            id = "m02_awakening",
            chapter = 2,
            orderIndex = 2,
            titleVi = "Chương 2: Đánh Thức Người Khổng Lồ",
            district = DistrictZone.RESIDENTIAL_RUINS,
            objectiveVi = "Leo lên và nhập buồng lái Titan Vanguard, tiêu diệt đội hình Hunter Bot.",
            briefingVi = "Lò phản ứng của Vanguard đã nạp lại. Hãy bước vào khoang lái và kiểm tra hệ thống vũ khí.",
            enemyCount = 3,
            hasBoss = false,
            rewardScrap = 75,
            rewardEnergyCells = 8,
            rewardAlienTech = 1
        ),
        MissionDefinition(
            id = "m03_industrial_echo",
            chapter = 3,
            orderIndex = 3,
            titleVi = "Chương 3: Dư Âm Nhà Máy Điện",
            district = DistrictZone.INDUSTRIAL_YARD,
            objectiveVi = "Quét khu công nghiệp, thu hồi linh kiện để khôi phục Iron Berserker.",
            briefingVi = "NOVA phát hiện tín hiệu của khung Berserker tại trạm biến áp phía Đông.",
            enemyCount = 4,
            hasBoss = false,
            unlockMechReward = MechClass.BERSERKER,
            rewardScrap = 95,
            rewardEnergyCells = 10,
            rewardAlienTech = 2
        ),
        MissionDefinition(
            id = "m04_silent_shadow",
            chapter = 3,
            orderIndex = 4,
            titleVi = "Chương 3: Bóng Ma Đường Ngầm",
            district = DistrictZone.MILITARY_BUNKER,
            objectiveVi = "Xâm nhập hầm quân sự bằng lối thông gió Human Mode và mở khóa Aegis Guardian.",
            briefingVi = "Cổng chính đã khóa. Chỉ phi công rời khỏi buồng lái mới chui qua được khe thông gió.",
            enemyCount = 4,
            hasBoss = false,
            unlockMechReward = MechClass.GUARDIAN,
            rewardScrap = 110,
            rewardEnergyCells = 12,
            rewardAlienTech = 2
        ),
        MissionDefinition(
            id = "m05_siege_line",
            chapter = 4,
            orderIndex = 5,
            titleVi = "Chương 4: Tuyến Phòng Thủ Vỡ",
            district = DistrictZone.INDUSTRIAL_YARD,
            objectiveVi = "Đẩy lùi đợt tấn công của Alien Assault Mech và Siege Walker.",
            briefingVi = "Cảnh báo: Khẩu pháo tầm xa Siege Walker có thể bắn vỡ giáp tay nếu bạn đứng yên.",
            enemyCount = 5,
            hasBoss = false,
            rewardScrap = 120,
            rewardEnergyCells = 14,
            rewardAlienTech = 2
        ),
        MissionDefinition(
            id = "m06_xenon_lab",
            chapter = 4,
            orderIndex = 6,
            titleVi = "Chương 4: Bí Mật Phòng Thí Nghiệm",
            district = DistrictZone.RESEARCH_LAB,
            objectiveVi = "Thu thập công nghệ lõi Xenon để chế tạo vũ khí dung hợp ngoại lai.",
            briefingVi = "Các nhà khoa học trước khi mất tích đã ghi lại phương thức ghép nối plasma ngoại lai lên khung Titan.",
            enemyCount = 5,
            hasBoss = false,
            rewardScrap = 140,
            rewardEnergyCells = 16,
            rewardAlienTech = 4
        ),
        MissionDefinition(
            id = "m07_gatebreaker",
            chapter = 4,
            orderIndex = 7,
            titleVi = "Chương 4: Phá Vỡ Vành Đai Ngoài",
            district = DistrictZone.ALIEN_FORTRESS,
            objectiveVi = "Hạ gục 6 cỗ máy phòng vệ trước cổng Pháo đài Ngoại lai.",
            briefingVi = "Hãy kiểm tra kỹ HP 9 bộ phận trong Hangar trước khi tiến quân.",
            enemyCount = 6,
            hasBoss = false,
            rewardScrap = 160,
            rewardEnergyCells = 18,
            rewardAlienTech = 4
        ),
        MissionDefinition(
            id = "m08_colossus_fall",
            chapter = 5,
            orderIndex = 8,
            titleVi = "Chương 5: Trận Chiến Cuối — Colossus",
            district = DistrictZone.ALIEN_FORTRESS,
            objectiveVi = "Đánh bại Boss XENON COLOSSUS đa pha bằng cách phá hủy 3 điểm yếu.",
            briefingVi = "Đây là cỗ máy chỉ huy tối cao của hạm đội xâm lược. Né vòng báo đòn đỏ và nhắm vào lõi ngực khi nó quá nhiệt!",
            enemyCount = 3,
            hasBoss = true,
            rewardScrap = 300,
            rewardEnergyCells = 30,
            rewardAlienTech = 8
        )
    )

    data class NovaTopic(
        val id: String,
        val category: String,
        val titleVi: String,
        val responseVi: String
    )

    val novaKnowledgeBase: List<NovaTopic> = listOf(
        NovaTopic(
            id = "nova_intro",
            category = "Hồ sơ NOVA",
            titleVi = "NOVA là ai?",
            responseVi = "Tôi là NOVA — Trí tuệ Quân sự Phòng thủ Địa cầu phiên bản 7.4. Dù mạng vệ tinh đã sụp đổ sau Ngày Đổ Bộ, lõi bộ nhớ cục bộ của tôi vẫn đồng hành cùng Phi công cuối cùng để khôi phục hạm đội Titan."
        ),
        NovaTopic(
            id = "nova_human_stealth",
            category = "Chiến thuật Human Mode",
            titleVi = "Sinh tồn khi không có Titan",
            responseVi = "Ở chế độ Human, bạn chỉ có giáp sinh tồn hạng nhẹ. Luôn nhấn nút Cúi/Bò (Crouch) khi Scout Drone quét tia đỏ, tận dụng tường đổ làm vật che chắn và chui qua các khe thông gió hẹp mà máy móc lớn không vào được."
        ),
        NovaTopic(
            id = "nova_damage_9parts",
            category = "Kỹ thuật Titan",
            titleVi = "Cơ chế hư hại 9 bộ phận",
            responseVi = "Titan không dùng một thanh máu đơn giản. Nếu Tay phải vỡ, súng chính tắt. Nếu Chân hỏng, bạn mất khả năng nhảy/lướt và di chuyển chậm. Nếu Lõi quá tải, kỹ năng đặc biệt bị khóa. Hãy rút lui hoặc sửa từng bộ phận trong Hangar!"
        ),
        NovaTopic(
            id = "nova_alien_fusion",
            category = "Công nghệ Ngoại lai",
            titleVi = "Dung hợp mô-đun Alien",
            responseVi = "Vũ khí Plasma Lance và Lõi Xenon thu được từ kẻ địch có thể lắp lên khung Titan nhân loại nếu bạn có đủ Alien Tech làm bộ chuyển đổi tương thích."
        ),
        NovaTopic(
            id = "nova_boss_weakpoints",
            category = "Phân tích Địch",
            titleVi = "Điểm yếu của Xenon Colossus",
            responseVi = "Colossus có 3 điểm yếu phát sáng màu tím: Ụ súng vai phải, Lõi ngực và Khớp chân. Khi mặt đất xuất hiện vòng tròn đỏ cảnh báo (Telegraph), hãy lập tức dùng Dash hoặc Jump để né đòn dậm hủy diệt!"
        )
    )

    fun contextualAlert(
        mode: ControlMode,
        warnings: List<String>,
        nearCockpit: Boolean,
        bossActive: Boolean
    ): String {
        if (warnings.isNotEmpty()) {
            return "NOVA CẢNH BÁO: ${warnings.first()}"
        }
        if (mode == ControlMode.HUMAN && nearCockpit) {
            return "NOVA: Đã kết nối tín hiệu khoang lái! Nhấn NHẬP BUỒNG LÁI để kích hoạt Titan."
        }
        if (bossActive) {
            return "NOVA: Phát hiện XENON COLOSSUS! Tập trung hỏa lực vào điểm yếu phát sáng và né vòng báo đòn."
        }
        return if (mode == ControlMode.HUMAN) {
            "NOVA: Bạn đang ở Human Mode — giữ khoảng cách với máy móc địch và thu thập hộp vật liệu."
        } else {
            "NOVA: Toàn bộ hệ thống Titan trực tuyến. Theo dõi thanh trạng thái 9 bộ phận bên trái."
        }
    }
}
