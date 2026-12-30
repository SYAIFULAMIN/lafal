package com.syaifulamin.cerminbicara

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException

@Composable
fun SesiRoute(tutup: () -> Unit, keHasil: () -> Unit, vm: SesiViewModel = viewModel()) {
    BilahTerang()
    val ctx = LocalContext.current
    fun diizinkan() = ctx.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var izin by remember { mutableStateOf(diizinkan()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { izin = diizinkan() }
    if (!izin) return TemaCermin(true) { IzinKamera(tutup) { izin = it } }

    val ui by vm.ui.collectAsStateWithLifecycle()
    val wajah = vm.wajah.collectAsStateWithLifecycle()
    val pesan = remember { SnackbarHostState() }
    val getar = LocalHapticFeedback.current
    LaunchedEffect(ui.vokal, if (vm.senam?.satuan == "kali") ui.hitung.toInt() else 0) {
        if (ui.vokal != Vokal.A || ui.hitung >= 1) getar.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    LaunchedEffect(ui.tahap) { if (ui.tahap == Tahap.Selesai && vm.senam == null) keHasil() }
    LaunchedEffect(ui.pesan) { ui.pesan?.let { pesan.showSnackbar(it); vm.pesanTerbaca() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.ditinggal() }
    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    TemaCermin(true) {
        SesiScreen(vm.senam, vm.teks, vm.tempo, ui, wajah, tutup, vm::lanjutVokal, vm::tekanRekam, vm::ulangi) {
            val layar = remember { PreviewView(ctx).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
            val pemilik = LocalLifecycleOwner.current
            LaunchedEffect(pemilik) { vm.kamera.pasang(pemilik, layar) }
            AndroidView({ layar }, Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().navigationBarsPadding(), Alignment.BottomCenter) { SnackbarHost(pesan) }
    }
}

/** [kamera] mengisi kotak yang disediakan; di tes diganti kotak kosong. */
@Composable
fun SesiScreen(
    senam: Senam?, teks: String?, tempo: Int, ui: SesiUi, wajah: State<Wajah?>,
    tutup: () -> Unit, lewati: () -> Unit, rekam: () -> Unit, ulangi: () -> Unit, kamera: @Composable () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(4.dp, 4.dp, 16.dp, 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                IconButton(tutup) { Icon(painterResource(R.drawable.ic_tutup), "Tutup latihan") }
                if (teks != null) {
                    Text(if (ui.tahap == Tahap.Merekam) "Merekam" else "Baca naskah", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (ui.tahap == Tahap.Merekam) Text("%d:%02d".format(ui.detik.toInt() / 60, ui.detik.toInt() % 60), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
                } else {
                    val maju by animateFloatAsState(((if (senam != null) ui.hitung / senam.target else (ui.vokal.ordinal + ui.hitung) / 5)).toFloat().coerceIn(0f, 1f), label = "maju")
                    LinearProgressIndicator({ maju }, Modifier.weight(1f).height(12.dp), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surfaceContainerHighest, StrokeCap.Round, 0.dp) {}
                }
            }
            // Naskah di atas, sedekat mungkin dengan lensa, supaya mata tidak turun saat membaca.
            if (teks != null) Prompter(teks, tempo, ui, Modifier.weight(1.1f).padding(bottom = 12.dp))
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).clip(MaterialTheme.shapes.large).background(Color.Black)) {
                kamera()
                GarisWajah(wajah)
                if (ui.mundur > 0) Text("${ui.mundur}", Modifier.align(Alignment.Center), Color.White, fontSize = 110.sp, fontFamily = Unbounded, lineHeight = 120.sp)
                if (ui.tahap == Tahap.Menyiapkan || ui.tahap == Tahap.Menghitung) CircularProgressIndicator(Modifier.align(Alignment.Center), Koral)
                if (ui.petunjuk.isNotEmpty() && ui.mundur == 0) Surface(
                    Modifier.align(if (teks != null) Alignment.TopCenter else Alignment.BottomCenter).padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    CircleShape, if (ui.pas) Color(0xFF1B7F3B) else Color(0xE61D0509), Color.White,
                ) { Text(ui.petunjuk, Modifier.padding(18.dp, 10.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium) }
            }
            Box(Modifier.fillMaxWidth().padding(20.dp, 16.dp).heightIn(min = 84.dp), Alignment.Center) {
                if (teks != null) TombolRekam(ui, rekam) else if (senam != null) PanelSenam(senam, ui, ulangi, tutup) else PanelVokal(ui, lewati)
            }
        }
    }
}

@Composable
private fun PanelVokal(ui: SesiUi, lewati: () -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Mulut(ui.vokal.bentuk, Modifier.width(150.dp))
        Column {
            Text(ui.vokal.name, style = MaterialTheme.typography.displayLarge)
            Text("${ui.vokal.ordinal + 1} dari 5", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Text(ui.vokal.tip, minLines = 2, style = MaterialTheme.typography.bodyLarge)
    LinearProgressIndicator({ ui.hitung.toFloat() }, Modifier.fillMaxWidth().height(12.dp).semantics { contentDescription = "Lama menahan bentuk" }, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceContainerHighest, StrokeCap.Round, 0.dp) {}
    TextButton(lewati, Modifier.align(Alignment.CenterHorizontally), enabled = ui.tahap == Tahap.Jalan) { Text("Lewati huruf ini") }
}

@Composable
private fun PanelSenam(s: Senam, ui: SesiUi, ulangi: () -> Unit, tutup: () -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
    if (ui.tahap == Tahap.Selesai) {
        Text("Selesai", style = MaterialTheme.typography.displaySmall)
        Text("${s.nama}, ${s.target} ${s.satuan}.", style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp)) {
            OutlinedButton(ulangi, Modifier.weight(1f).height(56.dp)) { Text("Ulangi") }
            Button(tutup, Modifier.weight(1f).height(56.dp)) { Text("Tutup") }
        }
    } else {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${ui.hitung.toInt()}", style = MaterialTheme.typography.displayLarge)
            Text("dari ${s.target} ${s.satuan}", Modifier.padding(bottom = 12.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
        Text(s.nama, style = MaterialTheme.typography.titleMedium)
        Text(s.tip, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TombolRekam(ui: SesiUi, tekan: () -> Unit) {
    val merekam = ui.tahap == Tahap.Merekam; val bisa = merekam || ui.tahap == Tahap.Jalan && ui.mundur == 0
    val sudut by animateFloatAsState(if (merekam) 8f else 32f, label = "sudut"); val sisi by animateFloatAsState(if (merekam) 32f else 62f, label = "sisi")
    Box(
        Modifier.size(80.dp).border(4.dp, Color.White.copy(alpha = if (bisa) 1f else .3f), CircleShape).clip(CircleShape)
            .clickable(bisa, if (merekam) "Selesai membaca" else "Mulai rekam", Role.Button, onClick = tekan)
            .semantics { contentDescription = if (merekam) "Selesai membaca" else "Mulai rekam" },
        Alignment.Center,
    ) { Box(Modifier.size(sisi.dp).background(Color(0xFFE8213D).copy(alpha = if (bisa) 1f else .4f), RoundedCornerShape(sudut.dp))) }
}

@Composable
private fun Prompter(teks: String, tempo: Int, ui: SesiUi, modifier: Modifier) {
    val gulir = rememberScrollState(); val kata = remember(teks) { jumlahKata(teks) }
    LaunchedEffect(ui.mundur > 0) { if (ui.mundur > 0) gulir.animateScrollTo(0) }
    if (tempo > 0 && ui.tahap == Tahap.Merekam) LaunchedEffect(ui.detik) {
        // Baris yang sedang dibaca dijaga di sekitar 40% dari atas; geseran tangan ke depan tidak ditarik balik.
        val tinggi = gulir.maxValue + gulir.viewportSize
        val ke = (ui.detik / (kata * 60.0 / tempo) * tinggi - gulir.viewportSize * .4).toInt()
        if (ke > gulir.value) gulir.scrollTo(ke)
    }
    Text(teks, modifier.fillMaxWidth().verticalScroll(gulir).padding(20.dp, 8.dp, 20.dp, 24.dp), fontSize = 24.sp, lineHeight = 36.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
}

/** Garis bibir dan mata di atas pratinjau, dicerminkan dan dipotong sama seperti FILL_CENTER. */
@Composable
private fun GarisWajah(wajah: State<Wajah?>) = Canvas(Modifier.fillMaxSize()) {
    val w = wajah.value ?: return@Canvas
    val tinggi = maxOf(size.height, size.width / w.rasio); val lebar = tinggi * w.rasio
    fun titik(x: Float, y: Float) = Offset(size.width / 2 - (x - .5f) * lebar, size.height / 2 + (y - .5f) * tinggi)
    val bibir = Path().apply {
        fillType = PathFillType.EvenOdd
        for (a in listOf(w.luar, w.dalam)) { a.forEachIndexed { i, (x, y) -> titik(x, y).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }; close() }
    }
    drawPath(bibir, Color(0x66FF5A6E)); drawPath(bibir, Color.White, style = Stroke(2.dp.toPx()))
    for ((x, y, r) in w.mata) drawCircle(Color.White, r * lebar, titik(x, y), style = Stroke(2.dp.toPx()))
}

@Composable
private fun IzinKamera(tutup: () -> Unit, hasil: (Boolean) -> Unit) {
    val ctx = LocalContext.current; val act = LocalActivity.current
    var ditolak by remember { mutableStateOf(false) }
    val minta = rememberLauncherForActivityResult(RequestPermission()) { ditolak = !it && act?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false; hasil(it) }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
            IconButton(tutup, Modifier.padding(4.dp)) { Icon(painterResource(R.drawable.ic_tutup), "Tutup") }
            Column(Modifier.weight(1f).fillMaxWidth().padding(32.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Mulut(Vokal.E.bentuk, Modifier.width(180.dp))
                Text("Kamera jadi cerminmu", textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
                Text(if (ditolak) "Izin kamera ditolak. Nyalakan lewat pengaturan aplikasi, bagian Izin." else "Aplikasi perlu kamera depan untuk melihat gerak bibir dan matamu. Semuanya diproses di HP ini, tidak ada yang dikirim.", Modifier.widthIn(max = 360.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            }
            Button(
                { if (ditolak) ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) else minta.launch(Manifest.permission.CAMERA) },
                Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
            ) { Text(if (ditolak) "Buka pengaturan" else "Izinkan kamera", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** Menilai video dari galeri. Keluar dari layar ini membatalkan. */
@Composable
fun VideoScreen(uri: Uri, cermin: Cermin, tutup: () -> Unit, keHasil: () -> Unit) {
    var maju by remember { mutableStateOf(0f) }
    var gagal by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(uri) {
        try {
            val b = lacakVideo(cermin, uri) { maju = it }
            // Wajah di video bisa orang lain: ukur mulut rileksnya dari video itu sendiri.
            val rapat = b.filter { it.o < .03 }.map { it.w }.sorted()
            val k = Kalibrasi().let { if (rapat.size > 8) it.copy(rileks = rapat[rapat.size / 2]) else it }.bidik(b)
            cermin.hasil.value = hasilBaca("video", b, null, k, uri.toString()) { cermin.riwayat.catat("Naskah", it) }
            if (cermin.hasil.value == null) gagal = "Bicaranya terlalu singkat atau bibir tidak terlihat jelas. Butuh minimal empat detik dengan wajah terang." else keHasil()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("Video", "gagal", e)
            gagal = "Video ini tidak bisa dibaca. Coba video lain berformat MP4."
        }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding().padding(32.dp), Arrangement.spacedBy(20.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Text(if (gagal == null) "Menilai videomu" else "Belum berhasil", style = MaterialTheme.typography.headlineMedium)
            if (gagal == null) LinearProgressIndicator({ maju }, Modifier.fillMaxWidth().height(12.dp), strokeCap = StrokeCap.Round)
            Text(gagal ?: "${(maju * 100).toInt()}%. Biarkan layar ini terbuka.", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(tutup) { Text(if (gagal == null) "Batalkan" else "Kembali") }
        }
    }
}
