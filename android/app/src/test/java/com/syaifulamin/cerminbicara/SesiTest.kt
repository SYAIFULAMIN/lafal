package com.syaifulamin.cerminbicara

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SesiTest {
    private lateinit var cermin: Cermin
    private var kini = 1000L
    @Before fun siap() { cermin = RuntimeEnvironment.getApplication() as Cermin }

    private fun sesi(latihan: String) = SesiViewModel(cermin, SavedStateHandle(mapOf("latihan" to latihan))).also { vm ->
        repeat(26) { vm.maju(Bingkai(o = .01, w = .55)) }
        assertEquals(Tahap.Jalan, vm.ui.value.tahap)
    }
    private fun SesiViewModel.maju(f: Bingkai?) { kini += 33; terima(f, kini) }

    @Test fun limaVokalMenghasilkanSkorDanKalibrasi() {
        val vm = sesi("vokal")
        val mulut = mapOf(Vokal.A to Bingkai(o = .35, w = .55), Vokal.I to Bingkai(o = .05, w = .66), Vokal.U to Bingkai(o = .05, w = .38), Vokal.E to Bingkai(o = .15, w = .61), Vokal.O to Bingkai(o = .2, w = .4))
        var n = 0
        while (vm.ui.value.tahap == Tahap.Jalan && n++ < 400) vm.maju(mulut.getValue(vm.ui.value.vokal))
        assertEquals(Tahap.Selesai, vm.ui.value.tahap)
        assertEquals(100, cermin.hasil.value!!.skor)
        assertEquals("Vokal", cermin.riwayat.semua.value.last().jenis)
        assertEquals(.35, Riwayat(cermin).kalibrasi.buka, 1e-9) // terbaca lagi setelah aplikasi dibuka ulang
        assertEquals(cermin.riwayat.semua.value, Riwayat(cermin).semua.value)
    }

    @Test fun senamDihitungPerPasang() {
        val vm = sesi("buka")
        repeat(3) { vm.maju(Bingkai(o = .3, w = .55)); vm.maju(Bingkai(o = .3, w = .55)); vm.maju(Bingkai(o = .02, w = .55)) }
        assertEquals(3.0, vm.ui.value.hitung, 0.0)
        repeat(7) { vm.maju(Bingkai(o = .3, w = .55)); vm.maju(Bingkai(o = .02, w = .55)) }
        assertEquals(Tahap.Selesai, vm.ui.value.tahap)
    }

    @Test fun wajahHilangDiberiTahu() {
        val vm = sesi("tatap")
        val awal = vm.ui.value.hitung
        repeat(13) { vm.maju(null) }
        assertTrue(vm.ui.value.petunjuk.startsWith("Wajah tidak terlihat"))
        assertEquals(awal, vm.ui.value.hitung, 0.0)
    }
}
