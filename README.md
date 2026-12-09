# GCam by Rengga Candhy — Kotlin + Jetpack Compose + CameraX

Project Android starter yang menggabungkan kode model, sensor gyro, controller CameraX, dan UI Compose yang dikirim dalam percakapan.

## Build
- Buka folder ini melalui Android Studio (JDK 17).
- Sinkronkan Gradle.
- Jalankan di perangkat Android dengan kamera.
- Build APK: `./gradlew assembleDebug` (wrapper perlu dibuat oleh Android Studio jika belum tersedia).

## Isi
- `GcamUiState.kt`: state dan enum stabilizer/sharp detail.
- `GyroscopeManager.kt` + `GyroCompose.kt`: sensor gyro/accelerometer dan horizon indicator.
- `GcamCameraController.kt`: CameraX Preview, ImageCapture, Camera2 request untuk stabilisasi/noise reduction/edge mode, zoom, EV, simpan foto melalui MediaStore.
- `GcamScreen.kt`: UI OLED, top bar, HUD, horizon, exposure sliders, zoom, shutter.

## Batasan teknis penting
- OIS/EIS Camera2 request hanya bekerja bila didukung dan diizinkan perangkat kamera; tidak semua kombinasi request didukung semua ponsel.
- `LOCKED` pada scaffold ini menampilkan mode terkunci dan indikator horizon, tetapi belum melakukan rotasi/cropping EIS berbasis gyro pada frame video.
- `CAPTURE_MODE_MAXIMIZE_QUALITY`, `NOISE_REDUCTION_MODE_HIGH_QUALITY`, dan `EDGE_MODE_HIGH_QUALITY` bukan AI super-resolution atau jaminan multi-frame denoising.
- HDR+ pada UI masih berupa toggle state; pemrosesan HDR komputasional belum diimplementasikan.
- Tombol galeri dan kamera depan/belakang pada UI ini masih placeholder visual. Flash, timer, mode video, dan pemrosesan Ultra Sharp memerlukan integrasi lanjutan.
- UI tidak meminta runtime permission otomatis. Berikan izin Camera melalui Settings sebelum menguji; tambahkan permission flow sebelum rilis.
- Versi source ini disusun dari potongan yang tersedia. Perangkat dan versi Android perlu diuji; belum dikompilasi atau diverifikasi pada perangkat target.
