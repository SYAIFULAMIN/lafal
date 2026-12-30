package com.syaifulamin.cerminbicara

/** Isi latihan. Angka target sama dengan situs. [bukaan] dibanding jarak mata, [lebar] dibanding mulut rileks. */
enum class Vokal(val bukaan: ClosedFloatingPointRange<Double>, val lebar: ClosedFloatingPointRange<Double>, val bentuk: Bentuk, val tip: String) {
    A(.2..(.6), .8..1.25, Bentuk(96f, .92f, 0f), "Jatuhkan rahang, lidah rebah di dasar mulut. Dua jari harus bisa masuk."),
    I(.015..(.14), 1.09..1.5, Bentuk(16f, 1.12f, 0f), "Tarik kedua sudut bibir ke samping, gigi hampir bertemu."),
    U(0.0..(.13), .4..(.84), Bentuk(20f, .5f, 1f), "Majukan bibir membentuk lubang kecil, seperti meniup lilin."),
    E(.06..(.24), 1.02..1.4, Bentuk(44f, 1.04f, 0f), "Rahang turun sedikit, sudut bibir tetap melebar."),
    O(.09..(.34), .45..(.92), Bentuk(66f, .64f, .8f), "Bulatkan bibir, beri ruang seukuran telur puyuh."),
}

enum class Senam(val nama: String, val target: Int, val satuan: String, val ikon: Int, val tip: String) {
    senyum("Senyum lalu monyong", 10, "kali", R.drawable.ic_tukar, "Tarik bibir selebar mungkin, lalu majukan sampai bulat."),
    buka("Buka lalu tutup", 10, "kali", R.drawable.ic_buka, "Jatuhkan rahang selebar yang nyaman, lalu katupkan bibir. Berhenti bila rahang terasa sakit."),
    tahan("Tahan senyum", 10, "detik", R.drawable.ic_senyum, "Angkat kedua sudut bibir dan tahan. Hitungan berhenti saat senyum turun."),
    tatap("Tahan tatapan", 20, "detik", R.drawable.ic_mata, "Tatap lensa kamera, bukan gambarmu di layar. Boleh berkedip."),
}

/** Naskah terakhir (teks kosong) diisi sendiri oleh pengguna. */
class Naskah(val nama: String, val teks: String)

val NASKAH = listOf(
    Naskah("Pembuka video", "Halo semuanya, selamat datang kembali.\n\nHari ini saya mau berbagi satu kebiasaan kecil yang mengubah cara saya bekerja. Caranya sederhana, tidak butuh alat mahal, dan bisa kamu coba malam ini juga.\n\nSebelum mulai, coba ingat satu tugas yang terus kamu tunda. Sudah ketemu? Simpan dulu di kepala, karena sebentar lagi kita selesaikan bersama."),
    Naskah("Pengarahan kerja", "Selamat pagi, rekan-rekan.\n\nAda tiga hal untuk hari ini. Pertama, pastikan alat pelindung diri lengkap sebelum masuk area kerja. Kedua, periksa peralatan masing-masing dan laporkan bila ada yang tidak normal. Ketiga, jaga komunikasi dengan tim.\n\nKalau ragu, berhenti dan tanyakan. Tidak ada pekerjaan yang lebih penting dari pulang dengan selamat. Ada pertanyaan?"),
    Naskah("Presentasi", "Terima kasih atas waktunya.\n\nSaya ingin menunjukkan satu masalah, satu usulan, dan satu permintaan. Masalahnya, laporan kita masih disusun manual setiap minggu. Usulannya, data ditarik otomatis sehingga laporan siap setiap pagi.\n\nYang saya minta hari ini adalah persetujuan untuk uji coba selama satu bulan di satu bagian. Bila hasilnya baik, baru kita perluas."),
    Naskah("Pelafalan sulit", "Ular melingkar-lingkar di atas pagar.\n\nKuku kaki kakekku kaku-kaku.\n\nKelapa diparut, kepala digaruk.\n\nSatu ribu tujuh ratus tujuh puluh tujuh.\n\nDudung, ambilkan dulu dandang di dekat dinding dapur itu."),
    Naskah("Naskah sendiri", ""),
)

val TEMPO = listOf(0 to "Manual", 110 to "Santai", 130 to "Sedang", 150 to "Cepat")

private val KATA = Regex("""[\p{L}\p{N}]+(-[\p{L}\p{N}]+)*""")
fun jumlahKata(teks: String) = KATA.findAll(teks).count()
fun ketKata(teks: String) = jumlahKata(teks).let { "$it kata, sekitar ${maxOf(5, it * 60 / 130)} detik" }
