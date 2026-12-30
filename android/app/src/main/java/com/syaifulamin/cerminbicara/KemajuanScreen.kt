package com.syaifulamin.cerminbicara

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WAKTU = DateTimeFormatter.ofPattern("EEE, d MMM, HH.mm", Locale.forLanguageTag("id-ID"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KemajuanScreen(riwayat: List<Catatan>, hapus: () -> Unit, mulai: () -> Unit) {
    var tanya by remember { mutableStateOf(false) }
    Scaffold(topBar = {
        TopAppBar({ Text("Kemajuan", style = MaterialTheme.typography.titleLarge) }, actions = {
            if (riwayat.isNotEmpty()) IconButton({ tanya = true }) { Icon(painterResource(R.drawable.ic_hapus), "Hapus riwayat") }
        })
    }) { p ->
        if (riwayat.isEmpty()) return@Scaffold Column(Modifier.padding(p).fillMaxSize().padding(32.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Mulut(Vokal.I.bentuk, Modifier.width(180.dp))
            Text("Belum ada latihan", style = MaterialTheme.typography.headlineSmall)
            Text("Baca satu naskah, dan skormu muncul di sini.", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            Button(mulai, Modifier.height(56.dp)) { Text("Baca naskah") }
        }
        val baca = riwayat.filter { it.jenis == "Naskah" }.mapNotNull { it.skor }.takeLast(20)
        LazyColumn(Modifier.padding(p).padding(horizontal = 16.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            item {
                Card(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp)) {
                        Text(when {
                            baca.size < 2 -> "Dua kali baca naskah untuk melihat grafik"
                            baca.last() > baca[0] -> "Naik ${baca.last() - baca[0]} poin"
                            baca.last() < baca[0] -> "Turun ${baca[0] - baca.last()} poin, saatnya pemanasan lagi"
                            else -> "Skormu stabil"
                        }, style = MaterialTheme.typography.headlineSmall)
                        if (baca.size > 1) Grafik(baca)
                        Row(Modifier.fillMaxWidth()) {
                            Angka("Terakhir", baca.lastOrNull(), Modifier.weight(1f)); Angka("Terbaik", baca.maxOrNull(), Modifier.weight(1f)); Angka("Latihan", riwayat.size, Modifier.weight(1f))
                        }
                    }
                }
            }
            item { Text("Riwayat", Modifier.padding(4.dp, 20.dp, 4.dp, 4.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall) }
            items(riwayat.asReversed(), { it.id }) { c ->
                Row(Modifier.fillMaxWidth().padding(4.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.jenis, style = MaterialTheme.typography.titleMedium)
                        Text(WAKTU.format(Instant.ofEpochMilli(c.id).atZone(ZoneId.systemDefault())), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    if (c.skor != null) Text("${c.skor}", style = MaterialTheme.typography.titleLarge) else Icon(painterResource(R.drawable.ic_cek), "Selesai", tint = MaterialTheme.colorScheme.primary)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
    if (tanya) AlertDialog({ tanya = false }, { TextButton({ hapus(); tanya = false }) { Text("Hapus", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ tanya = false }) { Text("Batal") } }, title = { Text("Hapus semua riwayat?") }, text = { Text("Skor dan hari latihanmu akan hilang dan tidak bisa dikembalikan.") })
}

@Composable
private fun Angka(nama: String, n: Int?, modifier: Modifier) = Column(modifier) {
    Text("${n ?: "–"}", style = MaterialTheme.typography.headlineSmall)
    Text(nama, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun Grafik(skor: List<Int>) {
    val garis = MaterialTheme.colorScheme.outlineVariant; val warna = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = "Grafik skor: ${skor.joinToString()}" }) {
        val tepi = 8.dp.toPx()
        fun titik(i: Int) = Offset(tepi + i * (size.width - 2 * tepi) / (skor.size - 1), tepi + (100 - skor[i]) / 100f * (size.height - 2 * tepi))
        for (y in listOf(0f, .5f, 1f)) (tepi + y * (size.height - 2 * tepi)).let { drawLine(garis, Offset(0f, it), Offset(size.width, it), 1.dp.toPx()) }
        drawPath(Path().apply { skor.indices.forEach { titik(it).let { t -> if (it == 0) moveTo(t.x, t.y) else lineTo(t.x, t.y) } } }, warna, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(warna, 7.dp.toPx(), titik(skor.size - 1))
    }
}
