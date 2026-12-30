package com.syaifulamin.cerminbicara

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.withSave
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val Koral = Color(0xFFFF8D8F)
val Tinta = Color(0xFF2C0610)
private val Bibir = Color(0xFFD3122F)

private val Terang = lightColorScheme(
    primary = Color(0xFF1B2BD1), onPrimary = Color.White,
    primaryContainer = Koral, onPrimaryContainer = Tinta,
    secondaryContainer = Color(0xFFFFD0CC), onSecondaryContainer = Tinta,
    background = Color(0xFFFFF5F3), onBackground = Tinta, surface = Color(0xFFFFF5F3), onSurface = Tinta,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFFFEAE6), surfaceContainerHigh = Color(0xFFFFE2DD),
    surfaceContainerHighest = Color(0xFFFAD9D4), onSurfaceVariant = Color(0xFF6D2A35), outline = Color(0xFF9C6169), outlineVariant = Color(0xFFF2CFCB), error = Bibir,
)
private val Gelap = darkColorScheme(
    primary = Color(0xFFB4BEFF), onPrimary = Color(0xFF12093A),
    primaryContainer = Koral, onPrimaryContainer = Tinta,
    secondaryContainer = Color(0xFF6B1E2D), onSecondaryContainer = Color(0xFFFFE9E5),
    background = Color(0xFF1D0509), onBackground = Color(0xFFFFE9E5), surface = Color(0xFF1D0509), onSurface = Color(0xFFFFE9E5),
    surfaceContainerLowest = Color(0xFF30090F), surfaceContainerLow = Color(0xFF30090F), surfaceContainer = Color(0xFF2B080E), surfaceContainerHigh = Color(0xFF3F0E17),
    surfaceContainerHighest = Color(0xFF52161F), onSurfaceVariant = Color(0xFFEEB0AE), outline = Color(0xFFB0777A), outlineVariant = Color(0xFF55202A), error = Color(0xFFFF6B7A),
)

val Onest = FontFamily(Font(R.font.onest_regular, FontWeight.Normal), Font(R.font.onest_medium, FontWeight.Medium), Font(R.font.onest_bold, FontWeight.Bold))
val Unbounded = FontFamily(Font(R.font.unbounded, FontWeight.SemiBold))

private fun judul(sp: Int) = TextStyle(fontFamily = Unbounded, fontWeight = FontWeight.SemiBold, fontSize = sp.sp, lineHeight = (sp * 1.25).sp)
private fun isi(sp: Int, tebal: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = Onest, fontWeight = tebal, fontSize = sp.sp, lineHeight = (sp * 1.45).sp)
private val Huruf = Typography(
    displayLarge = judul(56), displayMedium = judul(40), displaySmall = judul(32),
    headlineLarge = judul(28), headlineMedium = judul(24), headlineSmall = judul(20),
    titleLarge = judul(18), titleMedium = isi(17, FontWeight.Bold), titleSmall = isi(15, FontWeight.Bold),
    bodyLarge = isi(16), bodyMedium = isi(15), bodySmall = isi(13),
    labelLarge = isi(15, FontWeight.Bold), labelMedium = isi(13, FontWeight.Medium), labelSmall = isi(12, FontWeight.Medium),
)

/** Layar kamera selalu gelap, jadi ikon bilah status ikut terang selama layar itu terbuka. */
@Composable
fun BilahTerang() {
    val jendela = LocalActivity.current?.window ?: return; val gelap = isSystemInDarkTheme()
    DisposableEffect(gelap) {
        val c = WindowCompat.getInsetsController(jendela, jendela.decorView)
        c.isAppearanceLightStatusBars = false; c.isAppearanceLightNavigationBars = false
        onDispose { c.isAppearanceLightStatusBars = !gelap; c.isAppearanceLightNavigationBars = !gelap }
    }
}

@Composable
fun TemaCermin(gelap: Boolean = isSystemInDarkTheme(), isi: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (gelap) Gelap else Terang, typography = Huruf,
    shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)), content = isi,
)

/** Skor dalam cincin. Di bawah 60 memakai warna merah. */
@Composable
fun Cincin(skor: Int, ukuran: Dp, modifier: Modifier = Modifier) {
    val warna = if (skor < 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Box(modifier.size(ukuran).clearAndSetSemantics { contentDescription = "Skor $skor dari 100" }, Alignment.Center) {
        CircularProgressIndicator({ skor / 100f }, Modifier.fillMaxSize(), warna, ukuran / 11, MaterialTheme.colorScheme.surfaceContainerHighest, StrokeCap.Round, 0.dp)
        Text("$skor", style = if (ukuran > 100.dp) MaterialTheme.typography.displayMedium else MaterialTheme.typography.titleLarge)
    }
}

/** [celah] bukaan, [lebar] 1 = rileks, [bulat] 0..1. */
class Bentuk(val celah: Float, val lebar: Float, val bulat: Float)

@Composable
fun Mulut(b: Bentuk, modifier: Modifier = Modifier) {
    val celah by animateFloatAsState(b.celah, label = "celah")
    val lebar by animateFloatAsState(b.lebar, label = "lebar")
    val bulat by animateFloatAsState(b.bulat, label = "bulat")
    Canvas(modifier.aspectRatio(400f / 270f)) {
        drawIntoCanvas { c ->
            c.withSave {
                val s = size.width / 400f
                c.scale(s, s); c.translate(0f, -20f)
                gambarMulut(c.nativeCanvas, Bentuk(celah, lebar, bulat))
            }
        }
    }
}

/** Mulut dalam bidang 400 x 290, sama dengan gambar di situs. Dipakai layar dan kartu skor. */
fun gambarMulut(kanvas: Canvas, b: Bentuk) {
    val g = b.celah; val r = b.bulat; val cx = 200f; val c = 145f
    val hw = 158 * b.lebar; val x0 = cx - hw; val x1 = cx + hw; val iw = hw * (.86f - .1f * r)
    val yT = c - g * .42f - (34 + 10 * r); val lt = 46 + 8 * r; val yB = c + g * .62f + lt; val it = c - g * .56f; val ib = c + g * .83f
    fun atas() = Path().apply {
        moveTo(x0, c); cubicTo(x0 + .35f * hw, yT + 16, cx - .4f * hw, yT - 4, cx - .17f * hw, yT)
        quadTo(cx - .06f * hw, yT, cx, yT + 11); quadTo(cx + .06f * hw, yT, cx + .17f * hw, yT)
        cubicTo(cx + .4f * hw, yT - 4, x1 - .35f * hw, yT + 16, x1, c)
    }
    val cat = Paint(Paint.ANTI_ALIAS_FLAG)
    fun isi(p: Path, w: Long) { cat.color = w.toInt(); kanvas.drawPath(p, cat) }
    isi(atas().apply { cubicTo(x1 - .18f * hw, yB - 8, cx + .5f * hw, yB, cx, yB); cubicTo(cx - .5f * hw, yB, x0 + .18f * hw, yB - 8, x0, c); close() }, 0xFFD3122F)
    isi(atas().apply { cubicTo(cx + .5f * iw, it, cx - .5f * iw, it, x0, c); close() }, 0x597A0418)
    val dalam = Path().apply { moveTo(cx - iw, c); cubicTo(cx - .5f * iw, it, cx + .5f * iw, it, cx + iw, c); cubicTo(cx + .5f * iw, ib, cx - .5f * iw, ib, cx - iw, c); close() }
    isi(dalam, 0xFF430510)
    kanvas.save(); kanvas.clipPath(dalam)
    val ly = c + g * .72f
    cat.color = 0xFFF0646F.toInt(); kanvas.drawOval(cx - iw * .55f, ly - g * .34f, cx + iw * .55f, ly + g * .34f, cat)
    val gy = c - g * .42f - 12; val gt = (g * .34f).coerceIn(6f, 27f) * (1 - .55f * r) + 12
    cat.color = 0xFFFFF8F2.toInt(); kanvas.drawRoundRect(cx - iw * .72f, gy, cx + iw * .72f, gy + gt, 13f, 13f, cat)
    kanvas.restore()
    val hy = yB - lt * .42f
    cat.style = Paint.Style.STROKE; cat.strokeWidth = 7f; cat.strokeCap = Paint.Cap.ROUND
    isi(Path().apply { moveTo(cx - hw * .3f, hy); quadTo(cx - hw * .12f, hy + 8, cx + hw * .04f, hy + 8) }, 0xBFFFB9B6)
}
