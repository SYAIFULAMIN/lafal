package com.syaifulamin.cerminbicara

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Kartu berisi beberapa [Baris]. */
@Composable
fun Kelompok(isi: @Composable ColumnScope.() -> Unit) =
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow), content = isi)

@Composable
fun Baris(ikon: Int, judul: String, ket: String, tekan: () -> Unit) = ListItem(
    headlineContent = { Text(judul, style = MaterialTheme.typography.titleMedium) },
    supportingContent = { Text(ket) },
    leadingContent = {
        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
            Box(Modifier.size(44.dp), Alignment.Center) { Icon(painterResource(ikon), null) }
        }
    },
    trailingContent = { Icon(painterResource(R.drawable.ic_lanjut), null) },
    colors = ListItemDefaults.colors(Color.Transparent),
    modifier = Modifier.clickable(onClick = tekan),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LatihanScreen(naskahSendiri: String, mulai: (String) -> Unit, video: () -> Unit) {
    Scaffold(topBar = { TopAppBar({ Text("Latihan", style = MaterialTheme.typography.titleLarge) }) }) { p ->
        Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 24.dp), Arrangement.spacedBy(8.dp)) {
            Bagian("Bentuk mulut")
            Kelompok { Baris(R.drawable.ic_latihan, "Bentuk vokal", "Tirukan A, I, U, E, O. 1 menit", { mulai("vokal") }) }
            Bagian("Senam")
            Kelompok {
                Senam.entries.forEachIndexed { i, s ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 76.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Baris(s.ikon, s.nama, "${s.target} ${s.satuan}") { mulai(s.name) }
                }
            }
            Bagian("Baca naskah")
            Kelompok {
                NASKAH.forEachIndexed { i, n ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 76.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    val teks = n.teks.ifEmpty { naskahSendiri }
                    Baris(if (n.teks.isEmpty()) R.drawable.ic_tulis else R.drawable.ic_naskah, n.nama, if (teks.isBlank()) "Tulis atau tempel teksmu" else ketKata(teks)) { mulai("baca$i") }
                }
            }
            Bagian("Rekaman yang sudah ada")
            Kelompok { Baris(R.drawable.ic_video, "Nilai video dari galeri", "Wajah harus terlihat jelas", video) }
        }
    }
}

@Composable
private fun Bagian(judul: String) = Text(judul, Modifier.padding(start = 4.dp, top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)

/** Lihat atau tulis naskah, pilih laju gulir, lalu mulai. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NaskahScreen(i: Int, riwayat: Riwayat, kembali: () -> Unit, lanjut: () -> Unit) {
    val sendiri = NASKAH[i].teks.isEmpty()
    var teks by remember { mutableStateOf(NASKAH[i].teks.ifEmpty { riwayat.naskahSendiri }) }
    var tempo by remember { mutableIntStateOf(riwayat.tempo) }
    Scaffold(
        topBar = {
            TopAppBar({ Text(NASKAH[i].nama, style = MaterialTheme.typography.titleLarge) }, navigationIcon = {
                IconButton(kembali) { Icon(painterResource(R.drawable.ic_kembali), "Kembali") }
            })
        },
        bottomBar = {
            Column(Modifier.navigationBarsPadding().imePadding().padding(16.dp, 8.dp, 16.dp, 16.dp), Arrangement.spacedBy(12.dp)) {
                Text("Gulir naskah otomatis", style = MaterialTheme.typography.titleSmall)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    TEMPO.forEachIndexed { n, (kpm, nama) ->
                        SegmentedButton(tempo == kpm, { tempo = kpm; riwayat.tempo = kpm }, SegmentedButtonDefaults.itemShape(n, TEMPO.size), icon = {}) { Text(nama) }
                    }
                }
                Button(lanjut, Modifier.fillMaxWidth().height(56.dp), enabled = jumlahKata(teks) >= 5) { Text("Buka kamera", style = MaterialTheme.typography.titleMedium) }
            }
        },
    ) { p ->
        Column(Modifier.padding(p).padding(16.dp, 0.dp).fillMaxSize(), Arrangement.spacedBy(12.dp)) {
            Text(if (jumlahKata(teks) < 5) "Tulis minimal lima kata." else ketKata(teks), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (sendiri) OutlinedTextField(
                teks, { teks = it.take(4000); riwayat.naskahSendiri = teks }, Modifier.fillMaxWidth().weight(1f),
                placeholder = { Text("Tulis atau tempel naskahmu di sini") }, shape = MaterialTheme.shapes.medium,
            )
            else Card(Modifier.fillMaxWidth().weight(1f, fill = false), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                Text(teks, Modifier.verticalScroll(rememberScrollState()).padding(20.dp), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 30.sp))
            }
        }
    }
}
