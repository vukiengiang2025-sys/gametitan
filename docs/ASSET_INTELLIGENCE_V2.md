# ASSET INTELLIGENCE V2

**Ngày:** 2026-11-28
**Nền tảng:** Harvester V1 (commit `2e03108`) — không thay đổi adapter, license gate, download manager, manifest hay test V1.

## 1. Visual Asset Catalog (Phase 1)

- `harvester/catalog.py` gộp nguồn từ `ASSET_MANIFEST.json` và `harvest_state.json`, chuẩn hóa category, tính điểm và preview.
- Thumbnail: dùng preview chính thức của provider (Poly Haven CDN, ambientCG `previewImage`); không tải lại asset gốc, không cài công cụ đồ họa.
- Đầu ra: `docs/asset_catalog/index.html`, `index.json`, `thumbs/`, `contact_sheets/<category>.png`.
- Thẻ hiển thị: tên, nguồn, license + mức, trạng thái, điểm, dung lượng, tam giác, node/material, rigged, engine compatibility, mobile suitability.
- Kết quả hiện tại: 21 asset, 15 thumbnail, contact sheet cho `props` và `hdri`; asset không có preview chính thức (ambientCG trong manifest, audio, font, mech composite) hiển thị "no preview".

## 2. Review System (Phase 2)

State machine trong `harvester/status.py`:

```
DISCOVERED → DOWNLOADED → INBOX → REVIEWED → APPROVED → PROCESSED → INTEGRATED → DEVICE_VERIFIED
```

Nhánh kết thúc: `REJECTED`, `LICENSE_BLOCKED`, `TECHNICAL_INCOMPATIBLE`, `QUARANTINED` (có thể quay lại `REVIEWED`).

Quy tắc:
- Chỉ chuyển trạng thái hợp lệ; lịch sử append-only (from, to, note, actor, thời điểm).
- `APPROVED` chỉ cho license GREEN và bắt buộc có note.
- `REJECTED`/`QUARANTINED`/`LICENSE_BLOCKED`/`TECHNICAL_INCOMPATIBLE` bắt buộc lý do.
- Không xóa asset bị từ chối; hồ sơ và lý do nằm trong state.

CLI: `list`, `show`, `review`, `approve`, `reject`, `quarantine`, `block-license`, `mark`.

## 3. Quality Intelligence (Phase 3)

`harvester/score.py` chấm 0–100, mỗi thành phần kèm evidence:

| Thành phần | Điểm | Bằng chứng |
|---|---:|---|
| License confidence | 15 | `license_level` |
| Technical compatibility | 20 | `engine_compatibility` |
| Mobile performance | 15 | số tam giác |
| Texture budget | 10 | độ phân giải texture |
| Art direction | 20 | từ khóa TITAN trong title/tags |
| Reusability | 10 | category |
| Visual quality | 10 | preview, material, embedded image |

File lớn hoặc nhiều polygon không được cộng điểm; vượt ngân sách bị trừ về 0.
`score --compare <category>` xếp hạng trong cùng nhóm.

## 4. Providers (Phase 4)

`harvest.py probe` (chạy thật 2026-11-28):

| Nguồn | HTTP | Trạng thái xử lý |
|---|---:|---|
| Poly Haven API | 200 | ENABLED |
| ambientCG API | 200 | ENABLED |
| OpenGameArt | 200 | ENABLED |
| Kenney | 200 | DISABLED — không có API; cần xác minh license từng asset thủ công |
| Quaternius | 200 | DISABLED — không có API; license theo pack |
| Poly Pizza API | 401 | DISABLED — cần API key |
| Sketchfab API | 200 | DISABLED — listing công khai nhưng tải model cần OAuth |
| Sonniss | 200 | DISABLED — EULA cấm dùng cho AI/ML |

Không bypass CAPTCHA/đăng nhập/rate limit; không đăng ký tài khoản; không phát sinh chi phí.

## 5. Library Management (Phase 5)

`harvester/library.py` tạo `game_assets/manifests/library_report.json`:
- Đếm asset theo category/status.
- Audit APK assets: tổng dung lượng, file > 2 MB, danh sách `models/`.

Kết quả hiện tại: APK assets **18,58 MB**; cảnh báo 2 GLB Lab-only: `vanguard_modular_1k.glb` 5,66 MB và `portable_generator_1k.glb` 4,19 MB. Chưa loại bỏ vì Filament Lab đang tham chiếu; cần quyết định sản phẩm trước khi bỏ (ghi trong roadmap).

Quy ước thư mục hiện có (giữ nguyên, không di chuyển asset đang dùng):

| Vai trò | Đường dẫn |
|---|---|
| Raw source | `game_assets/raw/` |
| Inbox (chưa duyệt) | `game_assets/inbox/` (gitignored) |
| Processed GLB/material | `game_assets/processed/` |
| Runtime (APK) | `app/src/main/assets/` |
| Rejected/không dùng | `game_assets/raw/crates/_rejected/` (gitignored) |
| License | `licenses/`, `game_assets/licenses/` |

## 6. Test

`test_harvester_v2.py` — 16 test offline: state machine (hợp lệ/không hợp lệ, approve YELLOW bị từ chối, bắt buộc note, terminal state), scoring (biên, evidence, asset nặng không được ưu), catalog (preview URL, normalize, build HTML/JSON), library (APK audit, index).

Toàn bộ suite: **44 test**, không cần mạng.

## 6b. V2.1 — Production packaging split

- 2 GLB Lab-only (`vanguard_modular_1k.glb`, `portable_generator_1k.glb`) chuyển sang `app/src/debug/assets/models/` bằng `git mv`; vẫn nằm trong Git.
- Debug APK merge `main` + `debug` assets → Lab đủ 5 model. Release APK/AAB chỉ còn 3 model gameplay.
- `FilamentLabScreen` lọc `debugOnly` theo `BuildConfig.DEBUG` để release không tham chiếu file không tồn tại.
- Manifest đánh dấu `apk_build_scope: debug` cho 2 record; CI job `release-packaging-check` build release có ký tạm và kiểm tra nội dung APK.
- Số liệu đo từ cây nguồn: `app/src/main/assets` 8.728.093 B; `app/src/debug/assets` 9.849.036 B. Dung lượng APK thực tế do CI in ra; chưa dùng con số này để tuyên bố giảm 9,85 MB.

## 7. Giới hạn

- Chưa có thumbnail cho asset không có preview chính thức; chưa render GLB cục bộ (tránh cài công cụ nặng).
- Chưa có UI web tương tác; catalog là HTML tĩnh.
- `promote` (INBOX → PROCESSED → INTEGRATED) vẫn là thao tác có review thủ công, đúng thiết kế.
- Chưa xử lý quyết định loại 2 GLB Lab-only khỏi APK.
