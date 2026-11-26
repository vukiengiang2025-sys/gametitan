# VANGUARD MK-IV — CHECKLIST NGHIỆM THU TRÊN THIẾT BỊ THẬT (REDMI 15 5G)

**Mục tiêu:** Xác nhận thực địa `app-debug.apk` trên điện thoại Android thật (Redmi 15 5G) trước khi kết luận `VANGUARD DEVICE VERIFIED` hoặc mở rộng sang 4 Titan còn lại.

**Đường dẫn vào Lab trên App:** `Hangar -> Settings (Cài đặt) -> "Mở Filament PBR / VANGUARD Lab (5 Model CC0)"`.

---

## 1. Khởi Động & Tải Asset `vanguard_modular_1k.glb`

| ID | Bước kiểm tra | Kết quả kỳ vọng | Đạt / Lỗi | Ghi chú thực địa |
| :---: | :--- | :--- | :---: | :--- |
| `TC-01` | Cài đặt `app-debug.apk`, mở app vào Hangar rồi mở Settings -> Filament Lab | App không crash, SurfaceView hiện nền tối xám xanh và tải ngay `VANGUARD MK-IV` | [ ] | |
| `TC-02` | Đọc HUD trên cùng góc trái màn hình Lab | Hiển thị `FPS`, `Ent: 22+`, `Load: ... ms`, `Frame: .../... ms`, `Heap J:...M N:...M`, `Anim: Idle` | [ ] | Ghi lại `Load ms`: ___ |
| `TC-03` | Quan sát tỷ lệ & chân đứng VANGUARD | Hai bàn chân chạm đáy cân đối (không lơ lửng hay lún sâu), có đầu visor phát sáng cyan, lõi ngực cyan phát sáng, khiên tay trái, súng xoay 2 nòng tay phải, pod tên lửa vai phải, ống xả công nghiệp trên lưng | [ ] | |
| `TC-04` | Vuốt ngón tay xoay 360° quanh mô hình và bấm nút `Xoay / Dừng` | Kéo tay xoay mượt theo 2 trục ngang/dọc, tự động tắt Auto-Rotate khi chạm vào viewport, bấm nút `Xoay` bật xoay lại bình thường | [ ] | |
| `TC-05` | Chạm đổi qua lại cả 5 model (`VANGUARD`, `Ammo Box`, `Barrel`, `Utility Box`, `Generator`) rồi quay lại `VANGUARD` | Không crash khi `assetLoader` hủy model cũ và tải model mới, bounds cập nhật đúng | [ ] | |

---

## 2. Kiểm Tra 10 Animation (Chuyển Đổi Bất Kỳ Thứ Tự)

| ID | Animation | Mô tả chuyển động cần quan sát bằng mắt | Đạt / Lỗi |
| :---: | :--- | :--- | :---: |
| `AN-01` | `Idle` | Thân nhún nhẹ, đầu đảo nhẹ quan sát, hai tay cân bằng tự nhiên | [ ] |
| `AN-02` | `Walk` | Bước chân luân phiên, đầu gối gập **ra sau** (không gập ngược ra trước), thân hơi chồm tới trước | [ ] |
| `AN-03` | `Run` | Thân nghiêng mạnh về trước, bước chân rộng và nhanh hơn `Walk`, đầu gối gập tự nhiên | [ ] |
| `AN-04` | `Turn` | Thân xoay dẫn hướng, đầu quay trước, hai chân nhấc bước theo | [ ] |
| `AN-05` | `Aim` | Tay phải giơ súng hướng thẳng ra trước (`-Z`), tay trái nâng khiên che phía trước | [ ] |
| `AN-06` | `Shoot` | Nòng súng giật lùi theo trục trước/sau kèm rung vai phải | [ ] |
| `AN-07` | `Melee` | Thân xoay vặn mạnh, tay trái vung khiên chém/húc về phía trước | [ ] |
| `AN-08` | `HeavyAttack` | Thân bật nhảy lên nhẹ rồi giơ cả hai tay đập mạnh xuống | [ ] |
| `AN-09` | `Stagger` | Giật ngửa người ra sau lệch vai như trúng đòn nặng | [ ] |
| `AN-10` | `Destroyed` | Đầu gối gập khuỵu xuống, thân sụp xuống thấp và dừng ở frame cuối (không lặp lại) | [ ] |
| `AN-11` | **Cross-clip Switch (`Destroyed` -> `Idle` / `Aim`)** | Sau khi để `Destroyed` chạy hết, bấm sang `Idle` hoặc `Aim`: **Mech đứng thẳng trở lại hoàn toàn**, KHÔNG bị kẹt dáng gục | [ ] |
| `AN-12` | Bấm nút `Tạm dừng / Phát` rồi bấm chọn clip khác | Animation dừng đúng frame và nhảy sang pose clip mới ngay lập tức | [ ] |

---

## 3. Kiểm Tra Hệ Thống Hư Hại 9 Bộ Phận (9-Part Damage Lab)

Chạm lần lượt từng chip để kiểm tra đủ 3 trạng thái `Ổn định -> Hư hại (vết cháy cam) -> Phá hủy (đen sạm / tách rời)`:

| Bộ phận (`MechPartType`) | Hư hại (Cam) | Phá hủy (Đen / Tắt sáng / Biến mất) | Dòng Penalty hiển thị | Đạt / Lỗi |
| :--- | :--- | :--- | :--- | :---: |
| `HEAD` | Đổi màu sạm cam, visor cam đỏ | Thân đầu đen sạm, **tắt hoàn toàn ánh sáng visor** | Cảnh báo đỏ | [ ] |
| `TORSO` | Giáp ngực sạm cam | Giáp ngực đen cháy | Cảnh báo đỏ | [ ] |
| `LEFT_ARM` | Tay trái & khiên sạm cam | Tay trái & khiên đen sạm | Cảnh báo đỏ | [ ] |
| `RIGHT_ARM` | Tay phải sạm cam | Tay phải đen sạm | Cảnh báo đỏ | [ ] |
| `LEFT_LEG` | Đùi + cẳng + bàn chân trái sạm cam | Toàn bộ chân trái đen sạm | Tốc độ giảm (`62%` / `35%`), `Nhảy: KHÓA`, `Lướt: KHÓA` | [ ] |
| `RIGHT_LEG` | Đùi + cẳng + bàn chân phải sạm cam | Toàn bộ chân phải đen sạm | Tốc độ giảm, `Nhảy: KHÓA`, `Lướt: KHÓA` | [ ] |
| `BACK_EQUIPMENT` | Balo phản lực & ống dẫn sạm cam | **Balo lưng tách rời / ẩn khỏi model (`LayerMask = 0x00`)** | **`Lướt: KHÓA`** | [ ] |
| `WEAPONS` | Súng tay phải & pod vai sạm cam | **Cả súng tay phải & pod tên lửa vai tách rời / ẩn khỏi model** | Cảnh báo đỏ | [ ] |
| `ENERGY_CORE` | Lõi ngực cam rực | **Lõi ngực tắt hoàn toàn ánh sáng plasma xanh** | **`Core: KHÓA`** | [ ] |
| **Nút Sửa toàn bộ (Icon Cờ-lê)** | — | Tất cả 9 bộ phận hiện lại đầy đủ, Core & Visor sáng xanh cyan lại bình thường | `Tốc độ 100% • Nhảy: OK • Lướt: OK • Core: OK` | [ ] |

---

## 4. Vòng Đời Android, Xoay Màn Hình & Chuyển Đổi Giữa Filament <-> OpenGL ES 3.0

| ID | Thao tác Stress Test | Yêu cầu đạt | Đạt / Lỗi |
| :---: | :--- | :--- | :---: |
| `LC-01` | Đang ở Filament Lab, **xoay ngang/dọc điện thoại 5 lần liên tục** | Không crash, không đen màn hình, giữ nguyên `VANGUARD`, clip animation và các bộ phận đang phá hủy | [ ] |
| `LC-02` | Bấm phím Home đưa app ra nền -> chờ 5 giây -> mở lại app | Render tiếp tục bình thường, không treo surface | [ ] |
| `LC-03` | Bấm nút Back (`<-` trên top bar hoặc cử chỉ Back hệ thống) thoát khỏi Filament Lab | Quay lại Settings mượt, không crash `engine.destroy()` | [ ] |
| `LC-04` | Vào -> Thoát Filament Lab **5 lần liên tiếp**, kiểm tra RAM `Heap N:...M` không tăng phình | Native heap giải phóng sạch sau mỗi lần `onDispose` | [ ] |
| `LC-05` | Sau khi thoát Filament Lab, vào **Chiến dịch -> Mission 2** chơi OpenGL ES 3.0 | Game OpenGL ES 3.0 dựng hình bình thường, không lỗi EGLContext | [ ] |
| `LC-06` | Vào Hangar / Cài đặt -> kiểm tra Save Room Database | Trạng thái phá hủy test trong Lab **KHÔNG** làm hỏng hoặc ghi đè máu VANGUARD trong Hangar/Chiến dịch | [ ] |

---

## 5. Tiêu Chí Nghiệm Thu Kết Quả Trên Redmi 15 5G
- **ĐẠT (`VANGUARD DEVICE VERIFIED`):** Tất cả các mục `TC-01..05`, `AN-01..12`, bảng 9-Part Damage, `LC-01..06` đạt 100%, FPS ổn định `>= 50 FPS` trên Redmi 15 5G và không phát sinh crash/rò rỉ bộ nhớ.
- **KHÔNG ĐẠT:** Nếu có bất kỳ lỗi hiển thị, rách lưới, crash khi Back hoặc giật frame, ghi nhận mã lỗi + chụp ảnh màn hình + logcat (`Settings -> Đọc Log`) để sửa trước khi làm 4 Mech còn lại.
