# RELEASE ENGINEERING & DEVICE QA GUIDE — TITAN: LAST PILOT

## 1. Cấu Hình Ký Số & Đóng Gói Release (Không Nhúng Keystore Vào Mã Nguồn)
`app/build.gradle.kts` đọc thông tin ký số hoàn toàn từ biến môi trường (hoặc qua menu Export APK/AAB của Google AI Studio):
- `KEYSTORE_PATH`: Đường dẫn tệp `.jks` / `.keystore` (mặc định tìm `${rootDir}/my-upload-key.jks` nếu không đặt biến).
- `STORE_PASSWORD`: Mật khẩu keystore.
- `KEY_PASSWORD`: Mật khẩu key alias `upload`.

**Quy trình tạo keystore cục bộ (khi build độc lập ngoài AI Studio):**
```bash
keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
export KEYSTORE_PATH=/path/to/my-upload-key.jks
export STORE_PASSWORD="***"
export KEY_PASSWORD="***"
gradle :app:assembleRelease
```
*Tuyệt đối không commit tệp `.jks` hay mật khẩu vào Git hoặc `gradle.properties`.*

## 2. ProGuard / R8 & Khôi Phục Stacktrace
- `release` buildType bật `isMinifyEnabled = true` và `isShrinkResources = true`.
- `app/proguard-rules.pro` bảo toàn: `com.example.data.local.**` (Room Entities/DAOs/Migrations), `com.example.domain.model.**` (Enums/Data), `TitanGLRenderer` / `TitanGLSurfaceView`, và giữ `-keepattributes SourceFile,LineNumberTable` để đọc được stacktrace trong `LocalDiagnosticLogger`.

## 3. Chiến Lược Sao Lưu & Nâng Cấp Cơ Sở Dữ Liệu (Room v2)
- Tên CSDL: `titan_last_pilot.db` (Room `version = 2`, có `MIGRATION_1_2` không mất dữ liệu cũ).
- `app/src/main/res/xml/backup_rules.xml` và `data_extraction_rules.xml` bao gồm `titan_last_pilot.db`, `-wal`, `-shm` và loại trừ thư mục `diagnostics/` khỏi Auto Backup / Device Transfer.
- Khi nâng cấp `versionCode` trong tương lai, giữ nguyên `MIGRATION_1_2` và nối thêm `MIGRATION_2_3` nếu đổi schema.

## 4. Nhật Ký Chẩn Đoán Cục Bộ (Crash & GL Log)
- `LocalDiagnosticLogger` gắn `UncaughtExceptionHandler` (chuỗi nối tiếp handler mặc định của Android) ghi lỗi fatal và thông tin OpenGL Vendor/Renderer/Shader/Memory Trim vào `filesDir/diagnostics/titan_diagnostics.log` (giới hạn vòng 64 KB).
- Xem trực tiếp ngay trong app tại **Hangar → Cài đặt (Biểu tượng bánh răng) → CHẨN ĐOÁN ĐỒ HỌA & THIẾT BỊ**.
