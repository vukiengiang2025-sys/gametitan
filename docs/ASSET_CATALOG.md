# ASSET CATALOG — Stage 3 addendum

Danh mục đầy đủ nằm tại [`../ASSET_CATALOG.md`](../ASSET_CATALOG.md) và nguồn máy đọc tại
[`../game_assets/manifests/ASSET_MANIFEST.json`](../game_assets/manifests/ASSET_MANIFEST.json).
Tệp này chỉ ghi phần bổ sung của Stage 3 để tránh trùng lặp nội dung.

| Asset ID | Loại | Đường dẫn runtime | Hệ thống sử dụng | License | Trạng thái |
|---|---|---|---|---|---|
| `plastic_crate_02` | 3D prop tĩnh | `app/src/main/assets/scenery/plastic_crate_02.mesh` + `_mat0_base.jpg` | `TitanGLRenderer` scenery slot 0, 3 | CC0 1.0 | `INTEGRATED_GAMEPLAY_GLES_UNQA` |
| `BeVietnamPro` | Font | `app/src/main/res/font/be_vietnam_pro_{regular,medium,bold}.ttf` | `ui/theme/Type.kt` body/title | SIL OFL 1.1 | `INTEGRATED_UI_UNQA` |
| `oga_sci_fi_sfx_pack` | Audio SFX | `app/src/main/assets/sfx/*.ogg` (9 cue) | `ProceduralAudioEngine` weapon/impact/UI cues | CC0 1.0 | `INTEGRATED_GAMEPLAY_AUDIO_UNQA` |

Thông số kỹ thuật, SHA-256 và ngày tải: xem `docs/ASSET_IMPORT_REPORT.md` và
`game_assets/manifests/stage3_crate_imports.json`.
