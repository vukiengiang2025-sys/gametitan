# ASSET CATALOG & LICENSE LEDGER (ASSET-FIRST POLICY)

## 1. Tài Nguyên Hiện Có Trong Bản Dựng Android (100% An Toàn Bản Quyền)
- **Procedural Articulated 3D Meshes (`ProceduralMeshBuilder.kt`):** Toàn bộ mô hình Human, 5 lớp Titan, vũ khí nhân loại/ngoại lai, kẻ địch và thành phố đổ nát được dựng bằng thuật toán hình học nội bộ.
- **Procedural PCM Audio Bank (`ProceduralAudioEngine.kt`):** Âm thanh tổng hợp thời gian thực không phụ thuộc file bản quyền ngoài.
- **Bundled Google Fonts (`res/font/`):** `Orbitron`, `Space Grotesk`, `JetBrains Mono` (SIL Open Font License 1.1).
- **Custom Studio Artwork (`res/drawable/`):** `img_titan_icon`, `img_hangar_hero` tạo cho giao diện Hangar và Icon ứng dụng.

## 2. Nguồn Tài Nguyên CC0 Đề Xuất Khi Mở Rộng Trên Godot 4

> [!NOTE]
> Môi trường sandbox hiện tại không truy cập internet để tải tự động các gói `.glb` / `.wav` từ kho ngoài. Bảng dưới đây ghi nhận chính xác nguồn CC0 hợp pháp để nhập vào dự án Godot 4 theo quy tắc Asset-First.

| Tài Nguyên | Nguồn Tham Chiếu | Tác Giả | Giấy Phép | Thương Mại | Ghi Chú Nhập Khẩu Godot 4 |
| :--- | :--- | :--- | :--- | :---: | :--- |
| Sci-Fi Modular Buildings & Props | https://kenney.nl/assets/space-kit | Kenney | CC0 1.0 | Có | Nhập `.glb`, tạo MeshLibrary cho GridMap |
| Ultimate Modular Mechs & Bots | https://quaternius.com/ | Quaternius | CC0 1.0 | Có | Chuẩn hóa trục +Z forward trong Blender |
| Industrial Concrete & Metal PBR | https://ambientcg.com/ | ambientCG | CC0 1.0 | Có | Xuất texture KTX2/ETC2 512px–1024px cho Android |
| Ruined Skyboxes & HDRI | https://polyhaven.com/hdris | Poly Haven | CC0 1.0 | Có | Giảm độ phân giải xuống 1K cho WorldEnvironment |
| Mechanical Servos & Plasma SFX | https://freesound.org/ | Cộng đồng Freesound (lọc CC0) | CC0 1.0 | Có | Chỉ chọn tệp gắn nhãn CC0 Public Domain |
