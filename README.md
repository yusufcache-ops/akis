# Akış

Telefon ekranını (oyunu) Eggarcade'e canlı yayınlayan kişisel Android uygulaması.

- Kotlin, Jetpack Compose, minSdk 29 (Android 10)
- Derleme: `./gradlew assembleRelease` (Android SDK, JDK 17)
- Her push'ta GitHub Actions imzalı APK'yı `build-<numara>` sürümü olarak yayınlar; uygulama oradan güncellenir.
- Güncelleme deposu `gradle.properties` içinde: `akis.updateRepo`

## Yol haritası
- [x] 1. İskelet, tema, Ayarlar, güncelleme
- [ ] 2. Ekran yayını + WHIP (Eggarcade)
- [ ] 3. Oyun sesi + mikrofon karışımı
- [ ] 4. Sahneler (Ara verdik, Kapanış)
- [ ] 5. Hızlı kontrol balonu
