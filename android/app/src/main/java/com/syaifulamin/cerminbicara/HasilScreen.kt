package com.syaifulamin.cerminbicara

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun HasilRoute(cermin: Cermin, kembali: () -> Unit, mulai: (String) -> Unit) {
    val hasil by cermin.hasil.collectAsStateWithLifecycle()
    // Aplikasi sempat dimatikan sistem: hasilnya sudah tidak ada, tetapi skornya tetap di riwayat.
    val h = hasil ?: return LaunchedEffect(Unit) { kembali() }
    val tutup = { cermin.rekaman.delete(); kembali() }
    BackHandler(onBack = tutup)
    HasilScreen(h, tutup, { tujuan -> cermin.rekaman.delete(); mulai(if (tujuan == "baca") h.latihan.takeIf { it.startsWith("baca") } ?: "baca0" else tujuan) }) { bagian ->
        val baru = h.hitungUlang!!(bagian)
        cermin.riwayat.ubah(h.catatan, baru.skor)
        cermin.hasil.value = baru
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HasilScreen(h: Hasil, tutup: () -> Unit, mulai: (String) -> Unit, ubahBagian: (Double) -> Unit) {
    val ctx = LocalContext.current; val pesan = remember { SnackbarHostState() }; val kerja = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar({ Text("Hasil", style = MaterialTheme.typography.titleLarge) }, navigationIcon = { IconButton(tutup) { Icon(painterResource(R.drawable.ic_tutup), "Tutup hasil") } }, actions = {
                IconButton({ kerja.launch { pesan.showSnackbar(if (simpanKartu(ctx, h)) "Gambar skor tersimpan di galeri" else "Gambar gagal disimpan") } }) { Icon(painterResource(R.drawable.ic_simpan), "Simpan gambar skor") }
            })
        },
        snackbarHost = { SnackbarHost(pesan) },
        bottomBar = {
            Row(Modifier.navigationBarsPadding().padding(16.dp, 8.dp, 16.dp, 16.dp), Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ mulai(h.latihan) }, Modifier.weight(1f).height(56.dp)) { Text(if (h.latihan == "video") "Video lain" else "Coba lagi") }
                Button({ bagikanKartu(ctx, h) }, Modifier.weight(1f).height(56.dp)) {
                    Icon(painterResource(R.drawable.ic_bagikan), null, Modifier.padding(end = 8.dp).size(20.dp)); Text("Bagikan")
                }
            }
        },
    ) { p ->
        Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 16.dp), Arrangement.spacedBy(16.dp)) {
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                Cincin(h.skor, 160.dp, Modifier.padding(vertical = 8.dp))
                Text(h.judul, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall)
                Text(h.sub, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            val saran = h.saran.ifEmpty { listOf(Saran("Naikkan tantangannya", "Semua aspek sudah baik. Coba naskah pelafalan sulit, atau naskahmu sendiri yang lebih panjang.", "baca3", "Pelafalan sulit")) }
            Text("Perbaiki ini dulu", style = MaterialTheme.typography.titleMedium)
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp)) {
                    Text(saran[0].judul, style = MaterialTheme.typography.titleLarge)
                    Text(saran[0].isi)
                    Button({ mulai(saran[0].tujuan) }, colors = androidx.compose.material3.ButtonDefaults.buttonColors(Tinta, Koral)) { Text(saran[0].tombol) }
                }
            }
            saran.drop(1).forEach { s ->
                Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(6.dp)) {
                        Text(s.judul, style = MaterialTheme.typography.titleMedium)
                        Text(s.isi, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FilledTonalButton({ mulai(s.tujuan) }) { Text(s.tombol) }
                    }
                }
            }
            Text("Rincian", style = MaterialTheme.typography.titleMedium)
            Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp)) { h.aspek.forEach { AspekBaris(it) } }
            }
            if (h.hitungUlang != null) Bagian(ubahBagian)
            h.analisis?.let { r -> Text("Bukaan mulut", style = MaterialTheme.typography.titleMedium); PutarUlang(r, h.video) }
        }
    }
}

@Composable
private fun AspekBaris(a: Aspek) = Column(Modifier.semantics(true) {}, Arrangement.spacedBy(4.dp)) {
    Row {
        Text(a.nama, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Text("${a.skor ?: "Tidak dinilai"}", style = MaterialTheme.typography.titleSmall)
    }
    if (a.skor != null) LinearProgressIndicator({ a.skor / 100f }, Modifier.fillMaxWidth().height(8.dp),
        if (a.skor < 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceContainerHigh, StrokeCap.Round, 0.dp) {}
    Text(a.ket, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

/** Tempo hanya benar bila jumlah kata yang terbaca benar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Bagian(ubah: (Double) -> Unit) {
    var pilih by remember { mutableStateOf(1.0) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Berapa banyak naskah yang terbaca?", style = MaterialTheme.typography.titleSmall)
        val opsi = listOf(.25 to "¼", .5 to "½", .75 to "¾", 1.0 to "Semua")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            opsi.forEachIndexed { i, (n, t) -> SegmentedButton(pilih == n, { pilih = n; ubah(n) }, SegmentedButtonDefaults.itemShape(i, opsi.size), icon = {}) { Text(t) } }
        }
    }
}

@Composable
private fun PutarUlang(r: Analisis, video: String?) {
    var pemutar by remember { mutableStateOf<VideoView?>(null) }
    var main by remember { mutableStateOf(false) }
    val warna = MaterialTheme.colorScheme
    if (video != null) Box(Modifier.fillMaxWidth().aspectRatio(4f / 3).clip(MaterialTheme.shapes.medium).clickable(onClickLabel = if (main) "Jeda" else "Putar rekaman") {
        pemutar?.let { if (it.isPlaying) it.pause() else it.start(); main = it.isPlaying }
    }, Alignment.Center) {
        AndroidView({ c ->
            VideoView(c).apply {
                setVideoURI(Uri.parse(video)); setOnPreparedListener { seekTo(1) }; setOnCompletionListener { main = false }
                setOnErrorListener { _, _, _ -> main = false; true }
                pemutar = this
            }
        }, onRelease = { it.stopPlayback() })
        if (!main) Surface(shape = CircleShape, color = Color(0xCC1D0509), contentColor = Color.White) { Icon(painterResource(R.drawable.ic_putar), "Putar rekaman", Modifier.padding(16.dp).size(32.dp)) }
    }
    Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = "Grafik bukaan mulut sepanjang ${r.durasi.toInt()} detik" }.pointerInput(video) {
        if (video != null) detectTapGestures { o -> pemutar?.let { it.seekTo(((r.t0 + o.x / size.width * r.durasi) * 1000).toInt()); it.start(); main = true } }
    }) {
        val dasar = size.height - 14.dp.toPx(); val n = (size.width / 6.dp.toPx()).toInt().coerceAtLeast(20)
        val balok = DoubleArray(n); for ((t, o) in r.garis) (t / r.durasi * n).toInt().coerceAtMost(n - 1).let { balok[it] = maxOf(balok[it], o) }
        val puncak = maxOf(r.acuan * 1.1, balok.max())
        fun dalam(a: List<Ruas>, t: Double) = a.any { t >= it.a && t <= it.b }
        balok.forEachIndexed { i, o ->
            val t = (i + .5) / n * r.durasi
            if (dalam(r.jeda, t)) return@forEachIndexed
            val y = (o / puncak * dasar).toFloat().coerceAtLeast(4f)
            drawRoundRect(if (dalam(r.datar, t)) warna.error else warna.onSurface, Offset(i * size.width / n, dasar - y), Size(4.dp.toPx(), y), CornerRadius(2.dp.toPx()))
        }
        for (l in r.lirikan) drawRoundRect(warna.primary, Offset((l.a / r.durasi).toFloat() * size.width, dasar + 6.dp.toPx()), Size(((l.b - l.a) / r.durasi).toFloat() * size.width, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
    }
    Text(
        (if (r.datar.isEmpty()) "" else "Merah: mulut nyaris tidak membuka. ") + "Celah kosong: jeda. " + (if (r.lirikan.isEmpty()) "" else "Garis di bawah: mata lepas dari lensa. ") + if (video != null) "Ketuk grafik untuk memutar detik itu." else "",
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
    )
}
