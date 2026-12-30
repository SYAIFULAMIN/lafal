package com.syaifulamin.cerminbicara

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** [id] waktu selesai (milidetik), [jenis] "Vokal", "Naskah", atau nama senam. Senam tidak punya skor. */
data class Catatan(val id: Long, val jenis: String, val skor: Int?) {
    val hari: LocalDate get() = Instant.ofEpochMilli(id).atZone(ZoneId.systemDefault()).toLocalDate()
}

/** Satu-satunya tempat menyimpan data, semuanya di perangkat. */
class Riwayat(ctx: Context) {
    private val pref = ctx.getSharedPreferences("latihan", Context.MODE_PRIVATE)
    private val isi = MutableStateFlow(
        pref.getString("riwayat", "")!!.lines().mapNotNull { b ->
            val (id, jenis, skor) = b.split('|').takeIf { it.size == 3 } ?: return@mapNotNull null
            Catatan(id.toLongOrNull() ?: return@mapNotNull null, jenis, skor.toIntOrNull())
        },
    )
    val semua: StateFlow<List<Catatan>> = isi.asStateFlow()

    private fun simpan(baru: List<Catatan>) {
        isi.value = baru.takeLast(200)
        pref.edit { putString("riwayat", isi.value.joinToString("\n") { "${it.id}|${it.jenis}|${it.skor ?: ""}" }) }
    }
    fun catat(jenis: String, skor: Int?): Long = System.currentTimeMillis().also { simpan(isi.value + Catatan(it, jenis, skor)) }
    fun ubah(id: Long, skor: Int) = simpan(isi.value.map { if (it.id == id) it.copy(skor = skor) else it })
    fun hapus() = simpan(emptyList())

    var naskahSendiri: String
        get() = pref.getString("naskah", "")!!
        set(v) = pref.edit { putString("naskah", v) }
    var tempo: Int
        get() = pref.getInt("tempo", 0)
        set(v) = pref.edit { putInt("tempo", v) }
    var kalibrasi: Kalibrasi
        get() = pref.getString("kalibrasi", null)?.split(' ')?.mapNotNull { it.toDoubleOrNull() }?.takeIf { it.size == 7 }
            ?.let { Kalibrasi(it[0], it[1], it[2], it[3], it[4], it[5], it[6]) } ?: Kalibrasi()
        set(v) = pref.edit { putString("kalibrasi", with(v) { "$rileks $buka $lebar $bulat $gx $gy $y0" }) }
}

/** Hari berturut-turut sampai hari ini, atau sampai kemarin bila hari ini belum latihan. */
fun beruntun(hari: Set<LocalDate>, kini: LocalDate): Int =
    generateSequence(if (kini in hari) kini else kini.minusDays(1)) { it.minusDays(1) }.takeWhile { it in hari }.count()

class Hasil(
    /** Id latihan untuk tombol ulangi: "vokal", "baca0".."baca4", atau "video". */
    val latihan: String, val skor: Int, val judul: String, val sub: String, val aspek: List<Aspek>, val saran: List<Saran>,
    val analisis: Analisis? = null, val video: String? = null, val catatan: Long = 0, val hitungUlang: ((Double) -> Hasil)? = null,
)

/** Hasil dari rekaman kamera atau video. Null bila bicaranya terlalu singkat. */
fun hasilBaca(latihan: String, bingkai: List<Bingkai>, kata: Int?, k: Kalibrasi, video: String?, catat: (Int) -> Long): Hasil? {
    val pertama = analisis(bingkai, kata?.toDouble(), k) ?: return null
    val id = catat(pertama.skor)
    fun susun(r: Analisis): Hasil = Hasil(
        latihan, r.skor,
        if (r.skor >= 85) "Bicaramu sudah jelas dan hidup" else if (r.skor >= 65) "Dasarnya kuat, tinggal dipertajam" else "Mulutmu masih banyak tertahan",
        "Terkuat di ${r.aspek.filter { it.skor != null }.maxBy { it.skor!! }.nama.lowercase()}. Durasi bicara ${r.durasi.toInt()} detik.",
        r.aspek, saran(r), r, video, id, kata?.let { n -> { bagian -> susun(analisis(bingkai, n * bagian, k)!!) } },
    )
    return susun(pertama)
}

class Cermin : Application() {
    val riwayat by lazy { Riwayat(this) }
    val hasil = MutableStateFlow<Hasil?>(null)
    /** Rekaman hanya untuk diputar di layar hasil, lalu dihapus. */
    val rekaman get() = File(cacheDir, "rekaman.mp4")

    override fun onCreate() {
        super.onCreate()
        rekaman.delete()
    }
}
