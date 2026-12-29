# RSJETTT SPACE – Control CSS

Dashboard pendamping bermain untuk Android 12+ (Kotlin, Jetpack Compose, Material 3, MVVM, DataStore).

## Membangun APK

**Android Studio** (versi terbaru yang mendukung Android Gradle Plugin 9.3):
1. File ▸ Open ▸ pilih folder `RSJETTT-SPACE`, tunggu Gradle Sync (perlu internet saat pertama kali).
2. Pastikan SDK Platform 37 terpasang (SDK Manager).
3. Build ▸ Build APK(s). Hasil: `app/build/outputs/apk/debug/`.

**Terminal:** `./gradlew assembleDebug` (JDK 17+, `ANDROID_HOME` terisi).

**Tanpa komputer kencang:** unggah isi folder ini ke repository GitHub, lalu buka tab Actions ▸ Build APK
dan unduh artifact-nya.

APK rilis (`assembleRelease`) perlu ditandatangani dengan keystore milikmu sendiri.

## Struktur

```
app/src/main/java/space/rsjettt/control/
├── MainActivity.kt
├── data/            Model, DataStore, pembacaan perangkat, notifikasi
└── ui/
    ├── App.kt       Navigasi + tata letak portrait/landscape
    ├── MainViewModel.kt
    ├── theme/
    ├── components/  Glass (Cloudy), ikon, logo, grafik
    └── screens/     Dashboard, Control, Graphics, Performance, Settings
```

## Library pihak ketiga (Apache 2.0)
- [Cloudy](https://github.com/skydoves/Cloudy) 1.0.0-alpha01 — blur kaca
- [FormaUI](https://github.com/devsnackio/forma-ui) 0.2.0 — tema, tombol, switch, slider

Keduanya diambil dari Maven Central (source tidak disalin). Cloudy masih alpha dan API FormaUI masih experimental.

## Batasan yang disengaja
- Tidak mengubah FPS, grafis, file, atau proses game.
- Suhu yang ditampilkan adalah suhu **baterai**; suhu CPU tidak tersedia untuk aplikasi biasa.
- Data jaringan adalah lalu lintas seluruh perangkat, bukan ping game.
- Durasi sesi dihitung dari jam perangkat (START sampai STOP); sesi tidak berhenti otomatis saat game ditutup.
- Izin: `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, serta untuk panel dalam game: overlay, ubah setelan sistem,
  akses Jangan Ganggu, dan foreground service.
- Izin `INTERNET` hanya untuk ping (sambungan TCP ke 1.1.1.1), bukan ping server game.
- FPS game, pemakaian CPU/GPU, dan bypass charging: Not Supported.
- Heat Alert dan Screen Cooling hanya bekerja selama panel dalam game aktif.
- Boost, akselerasi sentuh, dan kalibrasi gyro ditampilkan tidak tersedia. Screenshot dan rekam layar belum dibuat.
