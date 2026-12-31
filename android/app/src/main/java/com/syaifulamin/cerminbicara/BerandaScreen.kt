package com.syaifulamin.cerminbicara

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private class Langkah(val latihan: String, val judul: String, val ket: String, val bentuk: Bentuk)

private val LANGKAH = listOf(
    Langkah("vokal", "Bentuk vokal", "Tirukan A, I, U, E, O. Sekitar 1 menit.", Vokal.A.bentuk),
    Langkah("senyum", "Senam bibir", "Senyum lalu monyong 10 kali.", Vokal.U.bentuk),
    Langkah("baca0", "Baca naskah", "Baca di depan kamera, lalu lihat skormu.", Vokal.E.bentuk),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BerandaScreen(riwayat: List<Catatan>, mulai: (String) -> Unit, video: () -> Unit, keKemajuan: () -> Unit, kini: LocalDate = LocalDate.now()) {
    var tentang by remember { mutableStateOf(false) }
    val hariIni = riwayat.filter { it.hari == kini }.map { it.jenis }.toSet()
    val selesai = listOf("Vokal" in hariIni, Senam.entries.any { it.nama in hariIni }, "Naskah" in hariIni)
    val berikut = selesai.indexOf(false)
    Scaffold(topBar = {
        TopAppBar({ Text("Cermin Bicara", style = MaterialTheme.typography.titleLarge) }, actions = {
            IconButton({ tentang = true }) { Icon(painterResource(R.drawable.ic_info), "Tentang aplikasi") }
        })
    }) { p ->
        Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 24.dp), Arrangement.spacedBy(16.dp)) {
            val l = LANGKAH[if (berikut < 0) 2 else berikut]
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(20.dp)) {
                    Text(if (berikut < 0) "Latihan hari ini selesai" else "Latihan hari ini, ${berikut + 1} dari 3", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(6.dp)) {
                        selesai.forEach { Box(Modifier.weight(1f).height(6.dp).background(Tinta.copy(alpha = if (it) 1f else .18f), CircleShape)) }
                    }
                    Mulut(l.bentuk, Modifier.width(190.dp).padding(top = 12.dp).align(Alignment.CenterHorizontally))
                    Text(if (berikut < 0) "Mau baca lagi?" else l.judul, style = MaterialTheme.typography.headlineMedium)
                    Text(l.ket, Modifier.padding(top = 4.dp, bottom = 16.dp), style = MaterialTheme.typography.bodyLarge)
                    Button({ mulai(l.latihan) }, Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(Tinta, Koral)) {
                        Text(if (berikut < 0) "Baca naskah" else "Mulai", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Pekan(riwayat.map { it.hari }.toSet(), kini)
            riwayat.lastOrNull { it.jenis == "Naskah" && it.skor != null }?.let { c ->
                Card(keKemajuan, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Row(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                        Cincin(c.skor!!, 64.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Skor baca terakhir", style = MaterialTheme.typography.titleMedium)
                            Text("Terbaik ${riwayat.filter { it.jenis == "Naskah" }.maxOf { it.skor ?: 0 }}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(painterResource(R.drawable.ic_lanjut), null)
                    }
                }
            }
            Kelompok { Baris(R.drawable.ic_video, "Nilai video dari galeri", "Rekaman yang sudah ada", video) }
        }
    }
    if (tentang) ModalBottomSheet({ tentang = false }) { Tentang() }
}

@Composable
private fun Pekan(hari: Set<LocalDate>, kini: LocalDate) {
    val n = beruntun(hari, kini); val senin = kini.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val pekan = (0L..6L).map { senin.plusDays(it) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Text(if (n > 0) "$n hari berturut-turut" else "Mulai kebiasaanmu hari ini", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Latihan ${pekan.count { it in hari }} hari pekan ini" }, Arrangement.SpaceBetween) {
                pekan.forEachIndexed { i, h ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val ada = h in hari
                        Box(Modifier.size(36.dp).background(if (ada) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape), Alignment.Center) {
                            if (ada) Icon(painterResource(R.drawable.ic_cek), null, Modifier.size(20.dp), MaterialTheme.colorScheme.onPrimary)
                        }
                        Text(listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")[i], style = MaterialTheme.typography.labelSmall,
                            color = if (h == kini) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tentang() {
    val buka = LocalUriHandler.current
    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp, 0.dp, 24.dp, 32.dp), Arrangement.spacedBy(10.dp)) {
        Text("Tentang Cermin Bicara", style = MaterialTheme.typography.headlineSmall)
        Text("Skor dihitung dari gerak bibir dan mata, bukan suara. Patokannya dibuat untuk latihan, bukan ukuran baku atau alat medis.")
        Text("Privasi", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        Text("Kamera diproses di HP ini. Gambar wajah dan video tidak dikirim ke mana pun, dan suara tidak direkam. Rekaman baca naskah disimpan sementara untuk diputar ulang, lalu dihapus saat layar hasil ditutup. Riwayat skor hanya ada di HP ini.")
        TextButton({ buka.openUri("https://syaifulamin.com/cermin-bicara/privasi/") }) { Text("Kebijakan privasi") }
        TextButton({ buka.openUri("https://www.instagram.com/syaiful.amin.id/") }) { Text("Dibuat oleh Syaiful Amin, @syaiful.amin.id") }
    }
}
