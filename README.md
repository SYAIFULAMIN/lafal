# Lafal

Pelatih bicara lewat kamera, dalam Bahasa Indonesia. Lafal melacak gerak bibir dan lirikan mata, lalu memberi skor dan saran latihan.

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
| `vendor/` | MediaPipe Tasks Vision dan model Face Landmarker, lisensi Apache 2.0 |
