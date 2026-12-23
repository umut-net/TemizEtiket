# TemizEtiket Android – GitHub Actions build

## GitHub'a yükleme

Bu ZIP'in **içeriğini** (bu klasörün kendisini değil) deponun kök dizinine yükleyin.
Deponun kökünde doğrudan `settings.gradle.kts`, `build.gradle.kts`, `app/` ve `.github/` bulunmalıdır.

GitHub Actions iş akışı `assembleDebug` ve `testDebugUnitTest` çalıştırır. Başarılı derlemede `TemizEtiket-debug-apk` artifact'i oluşur.

## Derleme araçları

- JDK 17
- Gradle 8.14.4
- Android Gradle Plugin 8.8.2
- Kotlin 2.4.0
- LiteRT-LM 0.20.0
- R8 9.5.25 (AGP'nin gömülü sürümünü değiştirir)

Not: Bu paket kaynak ve yapılandırma düzeltmesidir; bu ortamda GitHub Actions üzerinde gerçek bir Android APK derlemesi çalıştırılamamıştır.
