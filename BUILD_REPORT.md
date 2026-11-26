# BUILD REPORT & RENDERER STATUS — TITAN: LAST PILOT

## 1. Thông Tin Phiên Bản & Tương Thích
- **Application ID:** `com.aistudio.titanlastpilot.kxmpzq`
- **Namespace:** `com.example`
- **App Name:** `Titan Last Pilot`
- **Version:** `versionName = "1.0"`, `versionCode = 1`
- **SDK:** `minSdk = 24` (Android 7.0), `targetSdk = 36`, `compileSdk = 36.1`
- **OpenGL Gameplay Renderer (Fallback chính):** `TitanGLRenderer` (`GLES30`, `android:glEsVersion="0x00030000"`, `EGL 8-8-8-8 Depth 16`), bảo toàn 100% gameplay Human Mode, Titan Mode, hư hại 9 bộ phận và Boss XENON.
- **Google Filament PBR (`1.75.1`):** `filament-android`, `gltfio-android`, `filament-utils-android` chạy trong `FilamentPrototypeView` / `FilamentLabScreen` (sandboxed, đồng bộ vòng đời `lifecycleLock`, đo thời gian tải GLB + frame time + Java/Native heap, hỗ trợ xoay màn hình cảm biến), tải mặc định `models/vanguard_modular_1k.glb` (10 animation + 9-part damage lab) cùng 4 model công nghiệp CC0 từ `assets/models/`.

## 2. Kết Quả Đóng Gói & R8
- **Debug APK (`:app:assembleDebug`):** **THÀNH CÔNG** — `app/build/outputs/apk/debug/app-debug.apk` (**67 MB**, gồm `libfilament-jni.so`, `libfilament-utils-jni.so`, `vanguard_modular_1k.glb` đã chuẩn hóa và 4 model prop CC0).
- **Release R8 (`:app:minifyReleaseWithR8`):** **THÀNH CÔNG** — `isMinifyEnabled = true`, `isShrinkResources = true`, ProGuard rules bảo toàn Room, Domain, GLES3 và `com.google.android.filament.**`.
- **Release Signing (`:app:packageRelease`):** Chưa ký trong sandbox vì không có keystore riêng (`my-upload-key.jks`, `STORE_PASSWORD`, `KEY_PASSWORD`); xem `RELEASE_SIGNING_GUIDE.md`.
- **Trạng thái nghiệm thu:** **`VANGUARD READY FOR DEVICE QA`** (chờ kiểm thử trên Redmi 15 5G theo `docs/qa/VANGUARD_DEVICE_TEST_CHECKLIST.md`).
