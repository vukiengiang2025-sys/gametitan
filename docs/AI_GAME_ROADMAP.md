# AI GAME ROADMAP — TITAN: LAST PILOT

| Phase | Nội dung | Trạng thái |
|---|---|---|
| 0–8 | Core gameplay, mech, AI, campaign, Godot blueprint, Android optimization | Xong |
| 9 | Asset pipeline v1 + font tiếng Việt | Xong (chờ device QA) |
| 10 | Audio CC0 qua SoundPool | Xong (chờ nghe thật) |
| 11 | VFX particle kinds | Một phần: chưa batch draw call |
| 12 | Static weapon attachment | Kế hoạch |
| 13 | Skeletal loader (CPU skinning) | Kế hoạch, gate FPS |
| 14 | Material/VFX nâng cao (normal/emissive, ETC2) | Kế hoạch |
| 15 | Asset Harvester V1 | Xong |
| 16 | Asset Intelligence V2 | Xong |
| 17 | Packaging V2.1 debug/release | Xong |
| **18** | **Asset Processing V3** | **Xong (code + chạy thật)** |
| 19 | Device QA Redmi 15 5G | **BLOCKED — không có thiết bị** |
| 20 | Gameplay polish: combat feel, camera, UI | Chưa bắt đầu |
| 21 | AI 3D generation (cloud, không chi phí) | Nghiên cứu, chưa triển khai |

## Nguyên tắc

- Không mở rộng tải asset khi chưa có số đo hiệu năng thiết bị.
- Không đưa asset rigged vào gameplay trước Stage 13.
- Mọi asset mới phải qua license gate GREEN + harvester review.
