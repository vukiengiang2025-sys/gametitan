# GAME DESIGN DOCUMENT (GDD) — TITAN: LAST PILOT

## 1. Tầm Nhìn Cốt Lõi
Nhân loại gần như sụp đổ sau cuộc xâm lược của nền văn minh ngoài hành tinh Xenon. Người chơi vào vai phi công sống sót cuối cùng trong một thành phố tương lai đổ nát, phải sống sót ở hình hài con người nhỏ bé trước những cỗ máy khổng lồ, thu thập linh kiện, khôi phục **Titan** và từng bước xây dựng cả một bộ sưu tập robot chiến đấu để bảo vệ Trái Đất.

## 2. Hai Chế Độ Gameplay Liên Kết Trong Một Thế Giới 3D

### Human Mode
- Di chuyển, chạy nhanh (Sprint), nhảy, cúi/bò ẩn nấp (Crouch/Stealth).
- Đi qua các khe thông gió hẹp (`vent_arch`) mà Titan không thể lọt qua.
- Thu thập Scrap Metal, Energy Cells, Alien Tech, Repair Kits.
- Tiếp cận Titan và thực hiện chuyển cảnh camera tiến vào buồng lái (Cockpit Transition).

### Titan Mode
- Quán tính cơ học nặng nề, xoay thân, nhảy/lướt phản lực (Jump/Dash), đánh cận chiến, bắn tầm xa, kỹ năng đặc biệt.
- Hư hại 9 bộ phận độc lập với hậu quả thực tế:
  - `HEAD`: Giảm độ chính xác ngắm bắn.
  - `LEFT_ARM`: Mất khả năng đánh cận chiến / vũ khí trái.
  - `RIGHT_ARM` / `WEAPONS`: Vô hiệu hóa vũ khí tầm xa.
  - `LEFT_LEG` / `RIGHT_LEG`: Giảm tốc độ di chuyển (62% nếu hỏng 1 chân, 35% nếu hỏng 2 chân), khóa Nhảy & Lướt.
  - `TORSO`: Tăng +55% sát thương nhận vào nếu vỡ giáp thân; vỡ hoàn toàn sẽ thất bại nhiệm vụ.
  - `ENERGY_CORE`: Khóa kỹ năng đặc biệt khi quá tải.

## 3. Bộ Sưu Tập Titan (Mech Collection)

| Lớp Mech | Vai Trò | Tốc độ | Giáp | Năng lượng | Kỹ năng đặc biệt |
| :--- | :--- | :---: | :---: | :---: | :--- |
| **TITAN VANGUARD** | Đột kích cân bằng | 8.2 | 125% | 100 | Aegis Bastion (-65% sát thương 5s) |
| **PHANTOM STRIDER** | Ám sát cơ động cao | 12.6 | 85% | 120 | Phase Overdrive (Lướt tầm xa siêu tốc) |
| **SIEGE ARTILLERY** | Pháo kích tầm xa | 6.4 | 115% | 130 | Orbital Barrage (Loạt 5 tên lửa plasma) |
| **IRON BERSERKER** | Cận chiến cuồng nộ | 10.4 | 110% | 95 | Core Fury (Sóng xung kích & hút giáp) |
| **AEGIS GUARDIAN** | Phòng thủ pháo đài | 7.0 | 145% | 140 | Sanctuary Pulse (Khiên từ trường) |

## 4. Kẻ Địch & Boss Đa Pha
- **Scout Drone:** Bay tuần tra, tầm quét giảm 50% khi Human cúi thấp, rút lui khi máu thấp.
- **Hunter Bot:** Truy đuổi gắt gao phi công Human Mode.
- **Alien Assault Mech & Siege Walker:** Tác chiến tầm trung/xa chống lại Titan.
- **XENON COLOSSUS (Boss):** Có 3 điểm yếu (Vai Plasma, Lõi Ngực, Khớp Chân), báo đòn bằng vòng đỏ trên mặt đất trước khi dậm hủy diệt, chuyển Pha 2 tăng tốc bắn dưới 50% HP.

## 5. Cấu Trúc Chiến Dịch 5 Chương (8 Nhiệm Vụ)
Từ **Sector-01 (Residential Ruins)** qua **Sector-02 (Industrial Yard)**, **Sector-03 (Military Bunker)**, **Sector-04 (Research Lab)** đến trận quyết chiến **Sector-05 (Alien Fortress)**.
