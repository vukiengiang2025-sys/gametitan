# ASSET HARVESTER V1

**Ngày:** 2026-11-28
**Mã nguồn:** `game_assets/scripts/harvest.py` + package `game_assets/scripts/harvester/`
**Trạng thái:** hoạt động, đã chạy thật với API chính thức.

## 1. Kiến trúc

```
harvest.py                  CLI: providers / search / fetch / verify / report
harvester/
  model.py                  Candidate, DownloadedAsset, LicenseVerdict
  license.py                License gate GREEN/YELLOW/RED + provider policy
  classify.py               category, format, rig, engine compatibility, mobile fit
  download.py               tải có giới hạn, resume, SHA-256, kiểm tra zip an toàn
  store.py                  state, chống trùng theo SHA/identity, báo cáo
  adapters/
    polyhaven.py            API chính thức api.polyhaven.com
    ambientcg.py            API chính thức ambientcg.com/api/v3
    opengameart.py          trang search/content chính thức, 1 request/giây
    __init__.py             registry + trạng thái provider
```

Luồng: `search` → `resolve` → **license gate** → kiểm tra dung lượng → tải vào `game_assets/inbox/` → kiểm tra archive → phân loại → ghi state + SHA-256.

## 2. Ma trận provider

| Provider | Trạng thái | Cơ chế | License |
|---|---|---|---|
| Poly Haven | ENABLED | API `/assets`, `/info`, `/files` | CC0 1.0 |
| ambientCG | ENABLED | API v3 `/assets?q=...&include=...` | CC0 1.0 |
| OpenGameArt | ENABLED | Trang search + content, 1 req/s, lọc CC0 | CC0 1.0 (per asset) |
| Kenney | DISABLED | Site trả 403/timeout từ môi trường này | — |
| Quaternius | DISABLED | Không có API chính thức; license theo pack | — |
| Sketchfab | DISABLED | Cần tài khoản/API token | — |
| Poly Pizza | DISABLED | API trả 401, cần API key | — |
| Sonniss | DISABLED | EULA cấm dùng cho AI/ML | RED |

Không có CAPTCHA, đăng nhập, scraping hàng loạt hoặc vượt giới hạn.

## 3. Lệnh

```bash
python3 game_assets/scripts/harvest.py providers
python3 game_assets/scripts/harvest.py search polyhaven barrel --limit 5
python3 game_assets/scripts/harvest.py search ambientcg concrete --limit 3
python3 game_assets/scripts/harvest.py search opengameart explosion --art-type sound --limit 3
python3 game_assets/scripts/harvest.py fetch polyhaven barrel_03 --max-mb 10 --dry-run
python3 game_assets/scripts/harvest.py fetch polyhaven barrel_03 --max-mb 10
python3 game_assets/scripts/harvest.py verify
python3 game_assets/scripts/harvest.py report
```

`fetch` từ chối: license RED; license YELLOW nếu không có `--allow-yellow`; file vượt `--max-mb`;
asset đã có cùng identity (trả `ALREADY_HARVESTED`); zip có path traversal/symlink.

## 4. An toàn

- Tải vào `game_assets/inbox/` (đã gitignore), không ghi đè asset hiện có.
- Giới hạn dung lượng mỗi file (mặc định 25 MB), có resume qua `.part` + `Range`.
- ZIP: liệt kê entry, chặn absolute path, `..`, backslash, symlink; **không tự giải nén**.
- Không chạy file/script tải về. Không thực thi executable.
- Chống trùng theo SHA-256 và theo `provider:asset_id`.
- Không commit inbox hoặc asset bị loại.

## 5. Kết quả chạy thật (2026-11-28)

| Bước | Kết quả |
|---|---|
| `providers` | 3 adapter ENABLED, 5 DISABLED |
| `search polyhaven barrel` | 5 kết quả, license GREEN |
| `search ambientcg concrete` | 3 kết quả, license GREEN, size 3,6–10,4 MB |
| `search opengameart explosion` | 3 kết quả CC0 |
| `fetch polyhaven barrel_03` | `STORED`, 5 file (gltf/bin/3 texture), 588 KB tổng, GREEN, FITS_PROP_BUDGET |
| `fetch` lần 2 | `ALREADY_HARVESTED` (dedupe theo identity) |

`barrel_03` sau đó được review, pack GLB (1 node, 1.473 tris), convert `TMSH` và tích hợp gameplay
(xem `ASSET_IMPORT_REPORT.md` mục 7).

## 6. Test

`game_assets/scripts/test_harvester.py` — 16 test offline:
license gate (GREEN/YELLOW/RED/blocked provider), phân loại category/engine/mobile, zip traversal/absolute/symlink, giới hạn dung lượng, scheme không hợp lệ, dedupe theo identity, phát hiện file thiếu.

Toàn bộ suite asset: 28 test, không cần mạng.

## 6b. Lệnh V2

```bash
python3 game_assets/scripts/harvest.py probe        # kiểm tra reachability provider
python3 game_assets/scripts/harvest.py list --status INBOX
python3 game_assets/scripts/harvest.py show polyhaven:barrel_03
python3 game_assets/scripts/harvest.py review polyhaven:barrel_03 --note "visual check"
python3 game_assets/scripts/harvest.py approve polyhaven:barrel_03 --note "fits art direction"
python3 game_assets/scripts/harvest.py reject <id> --reason "..."
python3 game_assets/scripts/harvest.py score --compare props
python3 game_assets/scripts/harvest.py catalog --out docs/asset_catalog
python3 game_assets/scripts/harvest.py library
```

Chi tiết: `docs/ASSET_INTELLIGENCE_V2.md`.

## 7. Giới hạn đã biết

- OpenGameArt không có API JSON: adapter đọc HTML trang công khai, giới hạn 1 request/giây và chỉ lấy metadata/link; cần review license từng asset trước khi promote.
- Chưa có bước `promote` tự động: asset dừng ở `INBOX`; việc pack/convert/tích hợp vẫn là thao tác có review.
- Chưa hỗ trợ Sketchfab/Poly Pizza do cần credential; không đăng ký tài khoản.
- Chưa có thumbnail/contact sheet (sẽ dùng khi cần đánh giá hình ảnh hàng loạt).
- State và inbox nằm ngoài Git; manifest chính chỉ nhận asset đã promote.
