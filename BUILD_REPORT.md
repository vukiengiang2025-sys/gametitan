# BUILD REPORT & RENDERER STATUS — TITAN: LAST PILOT

## 1. Thông Tin Phiên Bản & Tương Thích
- **Application ID:** `com.aistudio.titanlastpilot.kxmpzq`
- **Namespace:** `com.example`
- **App Name:** `Titan Last Pilot`
- **Version:** `versionName = "1.0"`, `versionCode = 1`
- **SDK:** `minSdk = 24` (Android 7.0), `targetSdk = 36`, `compileSdk = 36.1`
- **OpenGL Gameplay Renderer:** `TitanGLRenderer` (`GLES30`, `android:glEsVersion="0x00030000"`, `EGL 8-8-8-8 Depth 16`), bảo toàn 100% gameplay Human Mode, Titan Mode, hư hại 9 bộ phận và Boss XENON.
- **Google Filament PBR Prototype (`1.75.1`):** `filament-android`, `gltfio-android`, `filament-utils-android` (phiên bản cao nhất hỗ trợ `compileSdk = 36`) chạy trong `FilamentPrototypeView` / `FilamentLabScreen`, tải trực tiếp 4 model GLB CC0 từ `assets/models/`.
- **Backup & Crash Diagnostics:** Room `titan_last_pilot.db` v2 (`MIGRATION_1_2`) được đưa vào `backup_rules.xml` & `data_extraction_rules.xml`; `LocalDiagnosticLogger` lưu log crash & GL/Filament vào `filesDir/diagnostics/titan_diagnostics.log`.

## 2. Kết Quả Đóng Gói & R8
- **Debug APK (`:app:assembleDebug`):** **THÀNH CÔNG** — `app/build/outputs/apk/debug/app-debug.apk` (56 MB, gồm `libfilament-jni.so`, `libfilament-utils-jni.so`, 4 file `.glb`).
- **Release R8 (`:app:minifyReleaseWithR8`):** **THÀNH CÔNG** — đã bật `isMinifyEnabled = true`, `isShrinkResources = true` cùng `app/proguard-rules.pro` bảo toàn Room, Domain, GLES3 và `com.google.android.filament.**`.
- **Release Signing (`:app:packageRelease`):** Chưa ký trong sandbox vì không có keystore riêng (`my-upload-key.jks`, `STORE_PASSWORD`, `KEY_PASSWORD`); xem `RELEASE_SIGNING_GUIDE.md`.
