package com.syaifulamin.cerminbicara

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

// Perhitungan murni, sama dengan analysis.js di situs. AnalisisTest menjaga hasil keduanya tetap sama.
// Semua jarak dibagi jarak antar sudut luar mata, jadi jauh-dekat kamera tidak berpengaruh.

val BIBIR_LUAR = intArrayOf(61, 146, 91, 181, 84, 17, 314, 405, 321, 375, 291, 409, 270, 269, 267, 0, 37, 39, 40, 185)
val BIBIR_DALAM = intArrayOf(78, 95, 88, 178, 87, 14, 317, 402, 318, 324, 308, 415, 310, 311, 312, 13, 82, 81, 80, 191)

/** Satu bingkai: t detik, o bukaan, w lebar, s senyum, f cemberut, y arah wajah, gx/gy arah bola mata, bl kedip. */
data class Bingkai(
    val t: Double = 0.0, val o: Double, val w: Double, val s: Double = 0.0, val f: Double = 0.0,
    val y: Double = .5, val gx: Double = 0.0, val gy: Double = -.1, val bl: Double = 0.0,
)

data class Kalibrasi(
    val rileks: Double = .55, val buka: Double = .28, val lebar: Double = 1.15, val bulat: Double = .8,
    val gx: Double = 0.0, val gy: Double = -.1, val y0: Double = .5,
)

fun bingkai(titik: (Int) -> DoubleArray, ekspresi: Map<String, Float>, vw: Int, vh: Int): Bingkai {
    fun d(a: Int, b: Int): Double {
        val p = titik(a); val q = titik(b)
        return hypot(hypot((p[0] - q[0]) * vw, (p[1] - q[1]) * vh), (p[2] - q[2]) * vw)
    }
    fun g(n: String) = (ekspresi[n] ?: 0f).toDouble()
    val mata = d(33, 263).takeIf { it > 0 } ?: 1.0
    val rentang = titik(263)[0] - titik(33)[0]
    return Bingkai(
        o = d(13, 14) / mata, w = d(61, 291) / mata,
        s = (g("mouthSmileLeft") + g("mouthSmileRight")) / 2,
        f = (g("mouthFrownLeft") + g("mouthFrownRight")) / 2,
        y = if (rentang != 0.0) (titik(1)[0] - titik(33)[0]) / rentang else .5,
        // Positif = ke kiri subjek / ke atas.
        gx = (g("eyeLookOutLeft") - g("eyeLookInLeft") + g("eyeLookInRight") - g("eyeLookOutRight")) / 2,
        gy = (g("eyeLookUpLeft") + g("eyeLookUpRight") - g("eyeLookDownLeft") - g("eyeLookDownRight")) / 2,
        bl = (g("eyeBlinkLeft") + g("eyeBlinkRight")) / 2,
    )
}

/** Arah pandang terhadap lensa, atau null saat berkedip. */
fun arahMata(f: Bingkai, c: Kalibrasi): String? {
    if (f.bl > .5) return null
    // Kepala menoleh sambil mata tetap ke lensa saling meniadakan, jadi keduanya dijumlah.
    val x = f.gx - c.gx + (f.y - c.y0) * 1.5
    val y = f.gy - c.gy
    if (abs(x) > .25 && abs(x) >= abs(y) * .8) return if (x > 0) "kiri" else "kanan"
    // Toleransi ke bawah lebih longgar karena naskah berada sedikit di bawah lensa.
    return if (y < -.3) "bawah" else if (y > .22) "atas" else "lensa"
}

/** Titik tengah pandangan dari bingkai saat menatap lensa. */
fun Kalibrasi.bidik(semua: List<Bingkai>): Kalibrasi {
    val e = semua.filter { it.bl < .5 }
    if (e.size < 5) return this
    fun tengah(k: (Bingkai) -> Double) = e.map(k).sorted()[e.size / 2]
    return copy(gx = tengah { it.gx }, gy = tengah { it.gy }, y0 = tengah { it.y }.coerceIn(.38, .62))
}

/** Kecocokan bentuk 0..1 dan petunjuk untuk selisih terbesar. */
fun cocok(v: Vokal, f: Bingkai, rileks: Double): Pair<Double, String> {
    fun celah(x: Double, r: ClosedFloatingPointRange<Double>, tol: Double) =
        if (x < r.start) (x - r.start) / tol else if (x > r.endInclusive) (x - r.endInclusive) / tol else 0.0
    val go = celah(f.o, v.bukaan, .14)
    val gr = celah(f.w / rileks, v.lebar, .22)
    val nilai = (1 - hypot(go, gr)).coerceIn(0.0, 1.0)
    return nilai to when {
        nilai >= .999 -> "Pas, tahan bentuk ini"
        abs(go) >= abs(gr) -> if (go < 0) "Buka mulut lebih lebar" else "Rapatkan rahang sedikit"
        else -> if (gr < 0) "Tarik sudut bibir ke samping" else "Bulatkan, majukan bibir"
    }
}

private fun kurva(x: Double, vararg p: Pair<Double, Double>): Double {
    if (x <= p[0].first) return p[0].second
    for (i in 1 until p.size) if (x <= p[i].first) {
        val (a, b) = p[i - 1]; val (c, d) = p[i]
        return b + (d - b) * (x - a) / (c - a)
    }
    return p.last().second
}

private fun persentil(a: List<Double>, p: Double): Double =
    if (a.isEmpty()) 0.0 else a.sorted()[bulat(p * (a.size - 1)).coerceIn(0, a.size - 1)]

private fun bulat(x: Double) = floor(x + .5).toInt()

class Ruas(val a: Double, var b: Double, val arah: String = "")

class Aspek(val kunci: String, val nama: String, val skor: Int?, val ket: String)

class Analisis(
    val skor: Int, val aspek: List<Aspek>, val durasi: Double, val kpm: Double?, val diam: Double, val terpanjang: Double,
    val jeda: List<Ruas>, val datar: List<Ruas>, val lirikan: List<Ruas>, val t0: Double, val acuan: Double,
    val garis: List<Pair<Double, Double>>,
)

private val BOBOT = mapOf("bukaan" to 20, "bentuk" to 20, "tempo" to 15, "jeda" to 15, "ekspresi" to 10, "kamera" to 5, "mata" to 15)

/** Null bila bicara yang terekam terlalu singkat. [kata] null bila naskahnya tidak diketahui. */
fun analisis(bingkai: List<Bingkai>, kata: Double?, k: Kalibrasi = Kalibrasi()): Analisis? {
    if (bingkai.size < 20) return null
    // Bicara = bukaan atau lebar berubah dalam jendela 0,3 detik.
    var lo = 0; var hi = 0
    val gerak = bingkai.map { f ->
        while (bingkai[lo].t < f.t - .15) lo++
        while (hi < bingkai.size - 1 && bingkai[hi + 1].t <= f.t + .15) hi++
        val j = bingkai.subList(lo, hi + 1)
        j.maxOf { it.o } - j.minOf { it.o } > .014 || j.maxOf { it.w } - j.minOf { it.w } > .03
    }
    val awal = gerak.indexOf(true); val akhir = gerak.lastIndexOf(true)
    if (awal < 0) return null
    val F = bingkai.subList(awal, akhir + 1); val A = gerak.subList(awal, akhir + 1)
    val t0 = F[0].t; val dur = F.last().t - t0
    if (dur < 4) return null

    // Jeda: diam sedikitnya kira-kira 0,4 detik (jendela gerak memakan 0,15 detik di tiap sisi).
    val jeda = mutableListOf<Ruas>(); val bicara = mutableListOf(0.0)
    var s = 0
    for (i in 1..F.size) if (i == F.size || A[i] != A[s]) {
        val r = Ruas(F[s].t - t0 - .15, F[min(i, F.size - 1)].t - t0 + .15)
        if (!A[s] && r.b - r.a >= .4) jeda += r
        s = i
    }
    var p = 0.0
    for (q in jeda + Ruas(dur, dur)) { if (q.a > p) bicara += q.a - p; p = q.b }
    val diam = jeda.sumOf { it.b - it.a } / dur
    val terpanjang = bicara.max()

    val T = F.filterIndexed { i, _ -> A[i] }
    val buka = persentil(T.map { it.o }, .9); val acuan = k.buka * .55
    val lebar = T.map { it.w / k.rileks }
    val variasi = (persentil(lebar, .95) - persentil(lebar, .05)) / max(.12, (k.lebar - k.bulat) * .7)
    val senyum = T.map { it.s }.average(); val cemberut = T.map { it.f }.average()
    val hadap = F.count { it.y > .33 && it.y < .67 }.toDouble() / F.size
    val kpm = kata?.let { it / dur * 60 }

    // Lirikan: mata lepas dari lensa sedikitnya 0,25 detik. Kedipan mengikuti arah sebelumnya.
    val lirikan = mutableListOf<Ruas>()
    var arah = "lensa"; var lepas = 0.0; var dari = 0.0
    F.forEachIndexed { i, f ->
        val g = arahMata(f, k) ?: arah; val t = f.t - t0
        if (i > 0 && arah != "lensa") lepas += min(.2, f.t - F[i - 1].t)
        if (g != arah || i == F.size - 1) {
            if (arah != "lensa" && t - dari >= .25) lirikan += Ruas(dari, t, arah)
            arah = g; dari = t
        }
    }
    val diLensa = 1 - lepas / dur; val perMenit = lirikan.size / dur * 60

    // Bagian datar: 3 detik bicara tanpa sekali pun membuka mulut cukup lebar.
    val datar = mutableListOf<Ruas>()
    var a = 0.0
    while (a + 3 <= dur) {
        val j = F.indices.filter { F[it].t - t0 >= a && F[it].t - t0 < a + 3 }
        if (j.isNotEmpty() && j.count { A[it] }.toDouble() / j.size > .6 && j.maxOf { F[it].o } < acuan * .6) {
            val l = datar.lastOrNull()
            if (l != null && a <= l.b) l.b = a + 3 else datar += Ruas(a, a + 3)
        }
        a += .5
    }

    fun n(x: Double) = bulat(100 * x.coerceIn(0.0, 1.0))
    val aspek = listOf(
        Aspek("bukaan", "Bukaan mulut", n(kurva(buka / acuan, .2 to .1, .6 to .55, 1.0 to 1.0)), "${bulat(100 * buka / k.buka)}% dari bukaan terlebar"),
        Aspek("bentuk", "Variasi bentuk bibir", n(kurva(variasi, .15 to .1, .6 to .6, 1.0 to 1.0)),
            if (variasi >= .9) "Bibir bergerak kaya" else if (variasi >= .55) "Cukup bervariasi" else "Bentuk hampir sama terus"),
        Aspek("tempo", "Tempo", kpm?.let { n(kurva(it, 50.0 to .15, 85.0 to .6, 110.0 to 1.0, 150.0 to 1.0, 180.0 to .6, 230.0 to .15)) },
            kpm?.let { "${bulat(it)} kata per menit" } ?: "Perlu naskah untuk dihitung"),
        Aspek("jeda", "Jeda", n(min(kurva(diam, 0.0 to .2, .08 to 1.0, .3 to 1.0, .55 to .3), kurva(terpanjang, 9.0 to 1.0, 20.0 to .3))),
            "${jeda.size} jeda, terpanjang tanpa henti ${bulat(terpanjang)} detik"),
        Aspek("ekspresi", "Ekspresi", n(kurva(senyum - cemberut * .6, 0.0 to .35, .06 to .6, .22 to 1.0)),
            if (senyum > .22) "Hangat dan ramah" else if (senyum > .06) "Netral" else "Cenderung datar"),
        Aspek("kamera", "Arah wajah", n(kurva(hadap, .3 to .1, .7 to .6, .92 to 1.0)), "${bulat(hadap * 100)}% waktu menghadap depan"),
        Aspek("mata", "Lirikan mata", n(min(kurva(diLensa, .3 to .1, .6 to .5, .88 to 1.0), kurva(perMenit, 8.0 to 1.0, 30.0 to .35))),
            "${bulat(diLensa * 100)}% menatap lensa, ${lirikan.size} lirikan"),
    )
    val dinilai = aspek.filter { it.skor != null }
    val total = dinilai.sumOf { BOBOT.getValue(it.kunci) }
    return Analisis(
        bulat(dinilai.sumOf { BOBOT.getValue(it.kunci) * it.skor!! }.toDouble() / total), aspek, dur, kpm, diam, terpanjang,
        jeda, datar, lirikan, t0, acuan, F.map { it.t - t0 to it.o },
    )
}

/** [tujuan] adalah id latihan: "vokal", id senam, atau "baca" untuk mengulang naskah. */
class Saran(val judul: String, val isi: String, val tujuan: String, val tombol: String)

/** Tiga hal terpenting untuk diperbaiki, dari skor terendah. */
fun saran(r: Analisis): List<Saran> = r.aspek.filter { it.skor != null && it.skor < 85 }.sortedBy { it.skor }.take(3).map {
    val ulang = "Ulangi naskah"
    when (it.kunci) {
        "bukaan" -> Saran("Buka mulut lebih lebar", "Rahang yang tertahan membuat suara terdengar bergumam. Baca ulang naskah dengan bukaan dilebih-lebihkan dua kali, lalu baca normal.", "buka", "Latihan rahang")
        "bentuk" -> Saran("Bedakan bentuk tiap vokal", "Bibirmu kurang berpindah antara melebar dan membulat, jadi I, U, E, O terdengar mirip. Latih perpindahan ekstremnya dulu.", "senyum", "Senyum lalu monyong")
        "tempo" -> if (r.kpm!! < 110) Saran("Percepat sedikit", "Tempo di bawah 110 kata per menit mudah terasa berat. Ucapkan per frasa, bukan kata demi kata.", "baca", ulang)
        else Saran("Pelankan bicaramu", "Di atas 150 kata per menit, akhir kata sering tertelan. Pakai gulir otomatis Santai dan ikuti lajunya.", "baca", ulang)
        "jeda" -> if (r.terpanjang > 10 || r.diam < .08) Saran("Beri jeda di akhir kalimat", "Kamu bicara sampai ${bulat(r.terpanjang)} detik tanpa berhenti. Tutup bibir dan ambil napas di setiap titik; pendengar butuh waktu mencerna.", "baca", ulang)
        else Saran("Kurangi jeda panjang", "Banyak waktu kosong di antara kalimat. Baca naskah sekali dalam hati sebelum merekam supaya mengalir.", "baca", ulang)
        "ekspresi" -> Saran("Angkat sudut bibir", "Senyum tipis saat bicara mengubah raut sekaligus warna suara. Mulai dan tutup rekaman dengan senyum.", "tahan", "Tahan senyum")
        "mata" -> Saran("Kembalikan mata ke lensa", when (val ke = r.lirikan.groupBy { l -> l.arah }.maxByOrNull { (_, l) -> l.sumOf { q -> q.b - q.a } }?.key ?: "bawah") {
            "bawah" -> "Matamu paling sering turun, biasanya karena membaca. Baca satu frasa, lalu ucapkan sambil menatap lensa."
            "atas" -> "Matamu paling sering naik, biasanya saat mengingat kalimat. Ganti dengan jeda diam sambil tetap menatap lensa."
            else -> "Matamu paling sering melirik ke ${ke}mu. Singkirkan hal yang mengganggu di sisi itu dan tatap lensa sampai kalimat selesai."
        }, "tatap", "Tahan tatapan")
        else -> Saran("Tetap menghadap kamera", "Wajahmu sering menoleh. Sejajarkan kamera dengan mata dan hadapkan wajah lurus ke layar.", "baca", ulang)
    }
}
