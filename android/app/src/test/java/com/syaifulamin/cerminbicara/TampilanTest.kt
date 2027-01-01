package com.syaifulamin.cerminbicara

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.foundation.layout.fillMaxSize
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Memotret tiap layar ke build/layar: gradle :app:recordRoborazziDebug */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class TampilanTest {
    private val kini = LocalDate.of(2026, 12, 31)
    private fun waktu(hari: Long, jam: Int = 7) = kini.minusDays(hari).atTime(jam, 10).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val riwayat = listOf(
        Catatan(waktu(6), "Naskah", 61), Catatan(waktu(4), "Naskah", 66), Catatan(waktu(2, 6), "Vokal", 78), Catatan(waktu(2), "Naskah", 72),
        Catatan(waktu(1), "Naskah", 84), Catatan(waktu(0, 6), "Vokal", 88),
    )
    private val hasil = hasilBaca("baca0", contoh(), 82, Kalibrasi(), null) { 1 }!!
    private val bibir = listOf(.38f to .62f, .45f to .59f, .5f to .6f, .55f to .59f, .62f to .62f, .55f to .69f, .5f to .7f, .45f to .69f)
    private val wajah = mutableStateOf<Wajah?>(Wajah(bibir, bibir.map { (x, y) -> .5f + (x - .5f) * .7f to .64f + (y - .64f) * .5f }, listOf(Triple(.4f, .4f, .02f), Triple(.6f, .4f, .02f)), .75f))

    private fun potret(nama: String, gelap: Boolean = false, isi: @Composable () -> Unit) = captureRoboImage("build/layar/$nama.png") { TemaCermin(gelap, isi) }
    @Composable private fun Sesi(senam: Senam?, teks: String?, ui: SesiUi) = SesiScreen(senam, teks, 0, ui, wajah, {}, {}, {}, {}) { Orang() }

    @Test fun beranda() = potret("beranda") { BerandaScreen(riwayat, {}, {}, {}, kini) }
    @Test fun berandaBaruGelap() = potret("beranda-gelap", true) { BerandaScreen(emptyList(), {}, {}, {}, kini) }
    @Test fun latihan() = potret("latihan") { LatihanScreen("", {}, {}) }
    @Test fun naskah() = potret("naskah") { NaskahScreen(0, Riwayat(RuntimeEnvironment.getApplication()), {}, {}) }
    @Test fun vokal() = potret("vokal", true) { Sesi(null, null, SesiUi(Tahap.Jalan, "Tarik sudut bibir ke samping", vokal = Vokal.I, hitung = .4)) }
    @Test fun senam() = potret("senam", true) { Sesi(Senam.senyum, null, SesiUi(Tahap.Jalan, "Sekarang monyong", true, hitung = 6.0)) }
    @Test fun baca() = potret("baca", true) { Sesi(null, NASKAH[0].teks, SesiUi(Tahap.Merekam, "Kembalikan mata ke lensa", detik = 14.0)) }
    @Test fun hasil() = potret("hasil") { HasilScreen(hasil, {}, {}, {}) }
    @Test @Config(qualifiers = "w360dp-h2100dp-xhdpi") fun hasilPenuh() = potret("hasil-penuh", true) { HasilScreen(hasil, {}, {}, {}) }
    @Test fun kemajuan() = potret("kemajuan") { KemajuanScreen(riwayat, {}, {}) }
    @Test fun kemajuanKosong() = potret("kemajuan-kosong") { KemajuanScreen(emptyList(), {}, {}) }
    @OptIn(ExperimentalRoborazziApi::class)
    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi", fontScale = 1.3f) fun vokalLayarKecil() = potret("vokal-kecil", true) { Sesi(null, null, SesiUi(Tahap.Jalan, "Buka mulut lebih lebar", vokal = Vokal.A)) }
    @Test fun kartu() {
        java.io.File("build/layar").mkdirs()
        java.io.File("build/layar/kartu.png").outputStream().use { kartuSkor(RuntimeEnvironment.getApplication(), hasil).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        check(BitmapFactory.decodeFile("build/layar/kartu.png").height == 1920)
    }
}

/** Orang gambar untuk contoh layar kamera di toko, sejajar dengan titik wajah contoh. */
@Composable
private fun Orang() = androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) {
    val t = maxOf(size.height, size.width / .75f); val l = t * .75f
    fun o(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(size.width / 2 + (x - .5f) * l, size.height / 2 + (y - .5f) * t)
    fun c(w: Long) = androidx.compose.ui.graphics.Color(w)
    fun bulat(x: Float, y: Float, rx: Float, ry: Float, w: Long) = drawOval(c(w), o(x - rx, y - ry), androidx.compose.ui.geometry.Size(2 * rx * l, 2 * ry * t))
    drawRect(c(0xFFF6D9C9)); bulat(.88f, .12f, .3f, .2f, 0xFFFBE8DC)
    bulat(.5f, .36f, .29f, .27f, 0xFF2B1A17)
    bulat(.5f, 1.12f, .46f, .27f, 0xFF1B2BD1)
    drawRect(c(0xFFB97F5F), o(.41f, .7f), androidx.compose.ui.geometry.Size(.18f * l, .19f * t)); bulat(.5f, .885f, .09f, .03f, 0xFFB97F5F)
    bulat(.245f, .47f, .035f, .045f, 0xFFC68C6A); bulat(.755f, .47f, .035f, .045f, 0xFFC68C6A)
    bulat(.5f, .49f, .25f, .29f, 0xFFD39B78)
    drawArc(c(0xFF2B1A17), 180f, 180f, true, o(.25f, .19f), androidx.compose.ui.geometry.Size(.5f * l, .22f * t))
    for (x in listOf(.4f, .6f)) {
        bulat(x, .4f, .042f, .02f, 0xFFFFFFFF); bulat(x, .4f, .02f, .018f, 0xFF2B1A17)
        drawLine(c(0xFF2B1A17), o(x - .05f, .355f), o(x + .05f, .35f), .012f * t, androidx.compose.ui.graphics.StrokeCap.Round)
    }
    drawLine(c(0xFFB97F5F), o(.5f, .43f), o(.515f, .53f), .008f * t, androidx.compose.ui.graphics.StrokeCap.Round)
    bulat(.5f, .645f, .11f, .042f, 0xFFB5485A); bulat(.5f, .64f, .08f, .02f, 0xFF430510)
}
