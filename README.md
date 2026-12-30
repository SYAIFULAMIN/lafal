# Cermin Bicara

Pelatih bicara lewat kamera, dalam Bahasa Indonesia. Cermin Bicara (sebelumnya Lafal) melacak gerak bibir dan lirikan mata, lalu memberi skor dan saran latihan.

**Coba:** https://lafal.syaifulamin.web.id/

Dibuat oleh Syaiful Amin, Instagram [@syaiful.amin.id](https://www.instagram.com/syaiful.amin.id/).

## Latihan

- **Vokal**: menirukan bentuk A, I, U, E, O dengan panduan langsung.
- **Senam**: senyum lalu monyong, buka lalu tutup, tahan senyum, tahan tatapan ke lensa.
- **Naskah**: membaca teks di depan kamera, lalu mendapat skor bukaan mulut, variasi bentuk bibir, tempo, jeda, ekspresi, arah wajah, dan lirikan mata.
- **Analisis video**: menilai rekaman yang sudah ada.

## Privasi

Wajah diproses di browser. Tidak ada video yang dikirim ke server. Riwayat skor hanya tersimpan di browser masing-masing.

## Batasan

- Yang dinilai gerak bibir dan mata, bukan suara.
- Patokan skor dibuat untuk latihan, bukan standar baku atau alat medis.

## Menjalankan sendiri

Tidak perlu proses build. Kamera butuh HTTPS atau localhost:

```
python3 -m http.server 8000
```

Lalu buka http://localhost:8000.

## Isi

| Berkas | Fungsi |
| --- | --- |
| `index.html` | Tampilan |
| `app.js` | Kamera, latihan, hasil, riwayat |
| `analysis.js` | Perhitungan skor, arah mata, dan saran |
| `share.js` | Kartu skor dan tombol bagikan |
| `privasi.html` | Kebijakan privasi, wajib untuk Play Store |
| `vendor/` | MediaPipe Tasks Vision dan model Face Landmarker (Apache 2.0), huruf Onest dan Unbounded (OFL 1.1) |
| `android/` | Aplikasi Android asli (Kotlin, Jetpack Compose) |
| `.github/workflows/` | Pembuat APK dan AAB otomatis |

## Aplikasi Android

Aplikasi memakai rumus dan model pelacak yang sama dengan situs, dan tidak meminta izin internet. Perlu Android 10 ke atas.

Rumus skor ada di dua tempat: `analysis.js` dan `Analisis.kt`. `AnalisisTest` memastikan hasilnya sama; bila satu diubah, ubah juga yang lain.

- **Memotret semua layar:** `gradle :app:recordRoborazziDebug` di folder `android`, hasilnya di `app/build/layar`.

- **APK untuk dicoba:** tab Actions, buka "Build APK" terbaru, lalu unduh `CerminBicara.apk`.
- **AAB untuk Play Store:** isi secret `UPLOAD_KEYSTORE_BASE64` dan `UPLOAD_PASSWORD`, naikkan `versionCode` di `android/app/build.gradle.kts`, lalu jalankan "Build Play Store".
