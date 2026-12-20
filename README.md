# DevMode Toggle

Aplikasi Android native dengan satu Activity dan dua tombol untuk mengelola saklar Developer Mode.

## Rencana

1. Siapkan proyek Android berbasis Java tanpa library aplikasi eksternal.
2. Buat layar kaca dengan toggle ON/OFF, tombol Developer Options, dan petunjuk ADB saat izin belum ada.
3. Hubungkan kedua tombol ke Android dan verifikasi hasil penulisan dengan membaca ulang setelan sistem.

## Build

Gunakan JDK 17, Android SDK Platform 35, SDK Build-Tools 34.0.0, dan Gradle 8.9. Gunakan SDK Manager di Android Studio atau jalankan `sdkmanager "platforms;android-35" "build-tools;34.0.0" "platform-tools"`. Atur `ANDROID_HOME` ke lokasi SDK atau isi `sdk.dir` dalam `local.properties`.

Wrapper tidak disertakan karena Gradle dan akses unduhan distribusinya tidak tersedia di lingkungan ini. Jalankan perintah berikut dari folder proyek dengan instalasi Gradle 8.9. Build pertama memerlukan akses ke repositori untuk Android Gradle Plugin dan dependensi build.

```sh
gradle :app:assembleDebug
```

APK debug tersedia di `app/build/outputs/apk/debug/app-debug.apk`. Aplikasi mendukung Android 6.0 (API 23) ke atas. Lihat [kompatibilitas Android Gradle Plugin 8.7](https://developer.android.com/build/releases/agp-8-7-0-release-notes).

## Instal dan beri izin satu kali

Aktifkan Developer Options dan USB debugging secara manual di Pengaturan Android untuk menyiapkan ADB. Sambungkan perangkat, lalu setujui permintaan otorisasi ADB di perangkat.

```sh
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Buka **DevMode Toggle**. Aplikasi menampilkan perintah di bawah selama izin belum tersedia. Jalankan dari komputer setelah instalasi, lalu kembali ke aplikasi.

```sh
adb shell pm grant com.devmode.toggle android.permission.WRITE_SECURE_SETTINGS
```

Android tidak menyediakan dialog izin biasa untuk `WRITE_SECURE_SETTINGS`. Grant biasanya cukup sekali per instalasi dan pengguna Android. Jika grant hilang setelah aplikasi dihapus atau izin dicabut, jalankan kembali perintah tersebut.

## Verifikasi di perangkat

1. Sebelum grant, buka aplikasi dan tekan toggle. Pastikan petunjuk ADB terlihat dan nilai sistem tidak berubah.
2. Setelah grant, tekan toggle hingga **OFF**. Pastikan tombol **Buka Developer Options** abu-abu dan tidak dapat ditekan.
3. Tekan toggle hingga **ON**. Pastikan tombol **Buka Developer Options** aktif dan membuka layar Developer Options Android.
4. Ubah saklar utama dari Pengaturan Android, lalu kembali ke aplikasi. Pastikan status dan tombol pengaturan mengikuti nilai sistem.
5. Selama koneksi ADB masih tersedia, bandingkan status aplikasi dengan nilai `0` atau `1` dari perintah berikut.

```sh
adb shell settings get global development_settings_enabled
```

## Batasan Android, OEM, dan m-banking

- Perangkat OEM atau perangkat yang dikelola organisasi bisa menolak grant, menolak perubahan, atau membatasi halaman Developer Options.
- Android mendokumentasikan bahwa pembacaan `DEVELOPMENT_SETTINGS_ENABLED` dapat mengembalikan `0` untuk aplikasi pihak ketiga. Apabila sistem menyamarkan nilainya, aplikasi tidak dapat membedakan OFF asli dari nilai yang disamarkan. Aplikasi hanya menampilkan ON jika pembacaan sistem menghasilkan `1` dan melaporkan perubahan ON yang gagal terverifikasi. [Dokumentasi Settings.Global](https://developer.android.com/reference/android/provider/Settings.Global#DEVELOPMENT_SETTINGS_ENABLED)
- Aplikasi hanya mengubah saklar `development_settings_enabled`. USB debugging, root, integritas perangkat, dan pemeriksaan lain tetap di luar kendali aplikasi. Mengubah saklar ini tidak menjamin aplikasi m-banking dapat digunakan.
