package com.syaifulamin.cerminbicara

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TemaCermin { Aplikasi() } }
    }
}

private enum class Tab(val judul: String, val ikon: Int, val ikonIsi: Int) {
    beranda("Beranda", R.drawable.ic_home, R.drawable.ic_home_isi),
    latihan("Latihan", R.drawable.ic_latihan, R.drawable.ic_latihan_isi),
    kemajuan("Kemajuan", R.drawable.ic_grafik, R.drawable.ic_grafik_isi),
}

@Composable
fun Aplikasi() {
    val nav = rememberNavController()
    val rute = nav.currentBackStackEntryAsState().value?.destination?.route
    val cermin = LocalContext.current.applicationContext as Cermin
    val riwayat by cermin.riwayat.semua.collectAsStateWithLifecycle()

    fun kembali() { nav.popBackStack() }
    fun keTab(t: Tab) = nav.navigate(t.name) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true; restoreState = true
    }
    /** Baca naskah lewat layar persiapan dulu, latihan lain langsung ke kamera. */
    fun mulai(latihan: String) = nav.navigate(if (latihan.startsWith("baca")) "naskah/$latihan" else "sesi/$latihan") { launchSingleTop = true }
    val pilihVideo = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> if (uri != null) nav.navigate("video/${Uri.encode(uri.toString())}") }
    fun video() = pilihVideo.launch(PickVisualMediaRequest(PickVisualMedia.VideoOnly))
    fun hasil() = nav.navigate("hasil") { popUpTo(nav.graph.findStartDestination().id) }

    Scaffold(
        bottomBar = {
            if (Tab.entries.any { it.name == rute }) NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(rute == t.name, { keTab(t) }, { Icon(painterResource(if (rute == t.name) t.ikonIsi else t.ikon), null) }, label = { Text(t.judul) })
                }
            }
        },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
    ) { p ->
        NavHost(nav, Tab.beranda.name, Modifier.padding(p).consumeWindowInsets(p)) {
            composable(Tab.beranda.name) { BerandaScreen(riwayat, ::mulai, ::video, { keTab(Tab.kemajuan) }) }
            composable(Tab.latihan.name) { LatihanScreen(cermin.riwayat.naskahSendiri, ::mulai, ::video) }
            composable(Tab.kemajuan.name) { KemajuanScreen(riwayat, cermin.riwayat::hapus) { mulai("baca0") } }
            composable("naskah/{latihan}") { e ->
                val latihan = e.arguments!!.getString("latihan")!!
                NaskahScreen(latihan.removePrefix("baca").toInt(), cermin.riwayat, ::kembali) { nav.navigate("sesi/$latihan") { launchSingleTop = true } }
            }
            composable("sesi/{latihan}") { SesiRoute(::kembali, ::hasil) }
            composable("video/{uri}") { e -> VideoScreen(Uri.parse(e.arguments!!.getString("uri")), cermin, ::kembali, ::hasil) }
            composable("hasil") {
                HasilRoute(cermin, ::kembali) { latihan -> nav.popBackStack(); if (latihan == "video") video() else mulai(latihan) }
            }
        }
    }
}
