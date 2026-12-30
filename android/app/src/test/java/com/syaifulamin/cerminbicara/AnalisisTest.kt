package com.syaifulamin.cerminbicara

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnalisisTest {
    /** Nilai acuan diambil dari analysis.js. Bila rumus di satu sisi berubah, ubah juga sisi lainnya. */
    @Test fun hasilSamaDenganSitus() {
        val r = analisis(contoh(), 82.0)!!
        assertEquals(84, r.skor)
        assertEquals(listOf(90, 57, 100, 96, 70, 100, 89), r.aspek.map { it.skor })
        assertEquals(listOf("50% dari bukaan terlebar", "Cukup bervariasi", "124 kata per menit", "12 jeda, terpanjang tanpa henti 10 detik", "Netral", "100% waktu menghadap depan", "82% menatap lensa, 6 lirikan"), r.aspek.map { it.ket })
        assertEquals(listOf(11.5 to 19.0), r.datar.map { it.a to it.b })
        assertEquals(List(6) { "bawah" }, r.lirikan.map { it.arah })
        assertEquals(listOf("Bedakan bentuk tiap vokal", "Angkat sudut bibir"), saran(r).map { it.judul })
    }

    @Test fun rekamanDiamTidakDinilai() = assertNull(analisis(List(300) { Bingkai(t = it / 30.0, o = .01, w = .55) }, 80.0))

    @Test fun hariBeruntun() {
        val h = LocalDate.of(2026, 12, 31)
        assertEquals(3, beruntun(setOf(h, h.minusDays(1), h.minusDays(2), h.minusDays(4)), h))
        assertEquals(1, beruntun(setOf(h.minusDays(1)), h))
        assertEquals(0, beruntun(setOf(h.minusDays(2)), h))
    }
}
