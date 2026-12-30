package com.syaifulamin.cerminbicara

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Tahap { Menyiapkan, Kalibrasi, Jalan, Merekam, Menghitung, Selesai, Gagal }

data class SesiUi(
    val tahap: Tahap = Tahap.Menyiapkan,
    val petunjuk: String = "",
    val pas: Boolean = false,
    val vokal: Vokal = Vokal.A,
    /** Vokal: lama menahan 0..1. Senam: hitungan. */
    val hitung: Double = 0.0,
    val mundur: Int = 0,
    val detik: Double = 0.0,
    /** Pesan rekaman gagal, ditampilkan sekali. */
    val pesan: String? = null,
)

/** Satu sesi latihan kamera. [latihan]: "vokal", nama [Senam], atau "baca0".."baca4". */
class SesiViewModel(app: Application, simpanan: SavedStateHandle) : AndroidViewModel(app) {
    private val cermin = app as Cermin
    private val riwayat = cermin.riwayat
    val latihan: String = simpanan["latihan"]!!
    val senam = Senam.entries.find { it.name == latihan }
    val teks = latihan.removePrefix("baca").toIntOrNull()?.let { NASKAH[it].teks.ifEmpty { riwayat.naskahSendiri } }
    val tempo = riwayat.tempo

    private val _ui = MutableStateFlow(SesiUi())
    val ui = _ui.asStateFlow()
    private val _wajah = MutableStateFlow<Wajah?>(null)
    val wajah = _wajah.asStateFlow()

    val kamera = Kamera(app, { r -> _wajah.value = r?.second; terima(r?.first, SystemClock.uptimeMillis()) }, { e ->
        Log.e("Sesi", "kamera", e)
        _ui.update { it.copy(tahap = Tahap.Gagal, petunjuk = "Kamera tidak bisa dibuka. Tutup aplikasi lain yang memakai kamera, lalu coba lagi.") }
    })

    private var k = riwayat.kalibrasi
    private var lalu = 0L
    private var hilang = 0

    /** Dipanggil untuk setiap bingkai kamera, null bila tidak ada wajah. [kini] dalam milidetik. */
    fun terima(f: Bingkai?, kini: Long) {
        val dt = min(.12, (kini - lalu) / 1000.0); lalu = kini
        val tahap = _ui.value.tahap
        if (tahap == Tahap.Menyiapkan) _ui.update { it.copy(tahap = Tahap.Kalibrasi) }
        if (f == null) { if (++hilang > 12) kata("Wajah tidak terlihat. Posisikan wajah di tengah"); return }
        hilang = 0
        when (tahap) {
            Tahap.Menyiapkan, Tahap.Kalibrasi -> kalibrasi(f, kini)
            Tahap.Jalan -> if (senam != null) senam(senam, f, dt) else if (teks == null) vokal(f, dt) else kata("Siap. Tekan tombol rekam")
            Tahap.Merekam -> baca(f, kini)
            else -> {}
        }
    }

    private fun kata(p: String, pas: Boolean = false) = _ui.update { it.copy(petunjuk = p, pas = pas) }

    // ---------- Ukuran mulut rileks ----------
    private val rileks = mutableListOf<Bingkai>()
    private var rileksMulai = 0L
    private fun kalibrasi(f: Bingkai, kini: Long) {
        if (rileks.isEmpty()) rileksMulai = kini
        kata("Rilekskan mulut, tatap lensa kamera")
        rileks += f
        // Selesai setelah 24 bingkai bibir rapat, atau 3 detik bila bibir memang tak pernah rapat.
        val rapat = rileks.filter { it.o < .06 }
        if (rapat.size < 24 && (rileks.size <= 4 || kini - rileksMulai <= 3000)) return
        val pakai = if (rapat.size > 4) rapat else rileks.sortedBy { it.o }.take((rileks.size + 1) / 2)
        k = k.copy(rileks = pakai.map { it.w }.sorted()[pakai.size / 2]).bidik(rileks)
        riwayat.kalibrasi = k
        _ui.update { it.copy(tahap = Tahap.Jalan) }
    }

    // ---------- Vokal ----------
    private val terbaik = mutableMapOf<Vokal, Double>()
    private var buka = 0.0; private var lebar = 0.0; private var bulat = 9.0
    private fun vokal(f: Bingkai, dt: Double) {
        val v = _ui.value.vokal; val (nilai, petunjuk) = cocok(v, f, k.rileks); val r = f.w / k.rileks
        terbaik[v] = max(terbaik[v] ?: 0.0, nilai)
        if (nilai > .7) when (v) {
            Vokal.A -> buka = max(buka, f.o)
            Vokal.I -> lebar = max(lebar, r)
            Vokal.U -> bulat = min(bulat, r)
            else -> {}
        }
        val tahan = (_ui.value.hitung + if (nilai >= .75) dt / 1.2 else -dt / 2.5).coerceIn(0.0, 1.0)
        _ui.update { it.copy(hitung = tahan, petunjuk = petunjuk, pas = nilai >= .75) }
        if (tahan >= 1) lanjutVokal()
    }

    fun lanjutVokal() {
        val v = _ui.value.vokal
        if (v != Vokal.O) return _ui.update { it.copy(vokal = Vokal.entries[v.ordinal + 1], hitung = 0.0) }
        if (terbaik.values.none { it > .05 }) return _ui.update { it.copy(vokal = Vokal.A, hitung = 0.0, pesan = "Belum ada bentuk yang terbaca. Coba dengan cahaya lebih terang.") }
        k = k.copy(
            buka = if (buka > 0) buka.coerceIn(.18, .6) else k.buka,
            lebar = if (lebar > 0) lebar.coerceIn(1.08, 1.4) else k.lebar,
            bulat = if (bulat < 9) bulat.coerceIn(.5, .9) else k.bulat,
        )
        riwayat.kalibrasi = k
        val aspek = Vokal.entries.map { Aspek(it.name, "Vokal ${it.name}", Math.round((terbaik[it] ?: 0.0) * 100).toInt(), it.tip) }
        val rata = Math.round(aspek.map { it.skor!! }.average()).toInt(); val lemah = Vokal.valueOf(aspek.minBy { it.skor!! }.kunci)
        cermin.hasil.value = Hasil(
            "vokal", rata, if (rata >= 85) "Kelima bentukmu sudah jelas" else "Huruf $lemah masih perlu dilatih",
            if (buka > 0 || lebar > 0 || bulat < 9) "Ukuran gerak mulutmu tersimpan, dan dipakai untuk menilai baca naskah."
            else "Belum ada bentuk yang cukup pas untuk mengukur gerakmu. Coba lagi dengan cahaya lebih terang.",
            aspek,
            listOf(
                if (rata >= 85) Saran("Pakai di kalimat", "Bentuknya sudah tepat. Sekarang bawa ke kalimat sungguhan sambil membaca naskah.", "baca", "Baca naskah")
                else Saran("Ulangi bentuk $lemah", lemah.tip, "vokal", "Ulangi vokal"),
            ),
            catatan = riwayat.catat("Vokal", rata),
        )
        _ui.update { it.copy(tahap = Tahap.Selesai) }
    }

    // ---------- Senam ----------
    private var separuh = false
    private fun senam(s: Senam, f: Bingkai, dt: Double) {
        val r = f.w / k.rileks; val n = _ui.value.hitung
        fun tambah(x: Double, p: String, pas: Boolean = true) = _ui.update { it.copy(hitung = n + x, petunjuk = p, pas = pas) }
        fun ulang(a: Boolean, b: Boolean, ta: String, tb: String) {
            val genap = separuh && b
            if (!separuh && a) separuh = true else if (genap) separuh = false
            tambah(if (genap) 1.0 else 0.0, if (separuh) tb else ta, separuh)
        }
        when (s) {
            Senam.senyum -> ulang(r > 1.08, r < .87, "Senyum lebar", "Sekarang monyong")
            Senam.buka -> ulang(f.o > .2, f.o < .06, "Buka lebar", "Sekarang tutup")
            Senam.tahan -> if (r > 1.07) tambah(dt, "Bagus, tahan") else kata("Angkat sudut bibir")
            Senam.tatap -> when (val g = arahMata(f, k)) {
                null, "lensa" -> tambah(dt, "Bagus, tetap di lensa")
                else -> kata("Mata ke $g. Kembali ke lensa")
            }
        }
        if (_ui.value.hitung >= s.target) {
            riwayat.catat(s.nama, null)
            _ui.update { it.copy(tahap = Tahap.Selesai, petunjuk = "") }
        }
    }

    // ---------- Baca naskah ----------
    private val rekam = mutableListOf<Bingkai>()
    private var mulai = 0L; private var bukaAkhir = 0.0; private var lensaAkhir = 0.0
    private var hitungMundur: Job? = null

    fun tekanRekam() {
        if (_ui.value.tahap == Tahap.Merekam) return selesaiRekam()
        if (_ui.value.tahap != Tahap.Jalan || hitungMundur?.isActive == true) return
        hitungMundur = viewModelScope.launch {
            for (n in 3 downTo 1) { _ui.update { it.copy(mundur = n) }; delay(800) }
            rekam.clear(); bukaAkhir = 0.0; lensaAkhir = 0.0
            kamera.rekam(cermin.rekaman)
            mulai = SystemClock.uptimeMillis()
            _ui.update { it.copy(tahap = Tahap.Merekam, mundur = 0, detik = 0.0, petunjuk = "") }
        }
    }

    private fun baca(f: Bingkai, kini: Long) {
        val t = (kini - mulai) / 1000.0
        rekam += f.copy(t = t)
        if (f.o > k.buka * .4) bukaAkhir = t
        val g = arahMata(f, k); if (g == null || g == "lensa") lensaAkhir = t
        val p = if (t - lensaAkhir > 1.5) "Kembalikan mata ke lensa" else if (t - bukaAkhir > 4) "Buka mulut lebih lebar"
        else if (f.y < .3 || f.y > .7) "Hadapkan wajah ke kamera" else ""
        _ui.update { it.copy(petunjuk = p, detik = t, pas = false) }
    }

    fun selesaiRekam() {
        if (_ui.value.tahap != Tahap.Merekam) return
        _ui.update { it.copy(tahap = Tahap.Menghitung, petunjuk = "") }
        viewModelScope.launch {
            val video = if (kamera.berhenti()) cermin.rekaman.path else null
            val h = hasilBaca(latihan, rekam.toList(), jumlahKata(teks!!), k, video) { riwayat.catat("Naskah", it) }
            cermin.hasil.value = h
            _ui.update {
                if (h != null) it.copy(tahap = Tahap.Selesai)
                else it.copy(tahap = Tahap.Jalan, pesan = "Rekaman terlalu singkat atau bibir tidak terlihat. Butuh minimal empat detik bicara dengan wajah terang.")
            }
        }
    }

    /** Aplikasi ditinggalkan di tengah jalan: simpan yang sudah terekam. */
    fun ditinggal() { hitungMundur?.cancel(); _ui.update { it.copy(mundur = 0) }; selesaiRekam() }
    fun pesanTerbaca() = _ui.update { it.copy(pesan = null) }
    fun ulangi() { separuh = false; _ui.update { it.copy(tahap = Tahap.Jalan, hitung = 0.0) } }
    override fun onCleared() = kamera.tutup()
}
