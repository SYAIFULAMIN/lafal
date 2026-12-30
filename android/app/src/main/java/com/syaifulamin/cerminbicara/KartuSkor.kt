package com.syaifulamin.cerminbicara

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import java.io.File
import java.io.IOException

private const val SITUS = "https://lafal.syaifulamin.web.id/"
private const val PEMBUAT = "@syaiful.amin.id"

/** Kartu ukuran story 1080 x 1920, sama dengan di situs. */
fun kartuSkor(ctx: Context, h: Hasil): Bitmap {
    val bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888); val c = Canvas(bmp); val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val besar = ResourcesCompat.getFont(ctx, R.font.unbounded)!!; val sedang = ResourcesCompat.getFont(ctx, R.font.onest_medium)!!; val tebal = ResourcesCompat.getFont(ctx, R.font.onest_bold)!!
    val tinta = 0xFF2C0610.toInt(); val redup = 0xFF6D2A35.toInt(); val lembut = 0xFFFFE6E1.toInt()
    fun lebar(t: String, f: Typeface, n: Float): Float { p.typeface = f; p.textSize = n; return p.measureText(t) }
    fun tulis(t: String, x: Float, y: Float, f: Typeface, n: Float, w: Int = tinta, rata: Paint.Align = Paint.Align.CENTER) {
        p.typeface = f; p.textSize = n; p.color = w; p.textAlign = rata; c.drawText(t, x, y, p)
    }
    fun pil(x: Float, y: Float, l: Float, t: Float, w: Int) { p.color = w; c.drawRoundRect(x, y, x + l, y + t, t / 2, t / 2, p) }

    c.drawColor(0xFFFF8D8F.toInt()); p.color = lembut; c.drawRect(0f, 1090f, 1080f, 1920f, p)
    tulis("Skor latihan bicaraku", 540f, 230f, tebal, 46f)
    c.save(); c.translate(240f, 250f); c.scale(1.5f, 1.5f)
    gambarMulut(c, (if (h.skor >= 85) Vokal.A else if (h.skor >= 65) Vokal.E else Vokal.U).bentuk); c.restore()

    val ls = lebar("${h.skor}", besar, 280f); val x = 540 - (ls + 14 + lebar("/100", tebal, 56f)) / 2
    tulis("${h.skor}", x, 920f, besar, 280f, rata = Paint.Align.LEFT); tulis("/100", x + ls + 14, 920f, tebal, 56f, redup, Paint.Align.LEFT)
    // Semua judul muat satu baris; mengecil bila perlu.
    tulis(h.judul, 540f, 1012f, besar, 40f * minOf(1f, 940f / lebar(h.judul, besar, 40f)))

    h.aspek.filter { it.skor != null }.forEachIndexed { i, a ->
        val px = 90f + i % 2 * 470; val py = 1170f + i / 2 * 92
        tulis(a.nama, px, py, sedang, 29f, rata = Paint.Align.LEFT); tulis("${a.skor}", px + 430, py, tebal, 31f, rata = Paint.Align.RIGHT)
        pil(px, py + 14, 430f, 16f, 0x262C0610); if (a.skor!! > 0) pil(px, py + 14, maxOf(16f, 4.3f * a.skor), 16f, if (a.skor < 60) 0xFFD3122F.toInt() else tinta)
    }
    tulis("Coba Cermin Bicara gratis di", 540f, 1572f, sedang, 32f, redup)
    pil(140f, 1594f, 800f, 88f, tinta); tulis(SITUS.removePrefix("https://").trimEnd('/'), 540f, 1652f, tebal, 42f, lembut)
    tulis("Dibuat oleh $PEMBUAT", 540f, 1732f, sedang, 32f, redup)
    return bmp
}

fun teksBagikan(h: Hasil) = "Skor latihan bicaraku ${h.skor}/100 😂" + (h.saran.firstOrNull()?.let { "\nPR-ku berikutnya: ${it.judul.lowercase()}." } ?: "") +
    "\n\nSkor kamu berapa? Coba di Cermin Bicara, gratis:\n$SITUS\n\nDibuat oleh $PEMBUAT"

fun bagikanKartu(ctx: Context, h: Hasil) {
    val f = File(ctx.cacheDir, "bagikan/skor-cermin-bicara.png").apply { parentFile!!.mkdirs() }
    f.outputStream().use { kartuSkor(ctx, h).compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.berkas", f)
    val kirim = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, teksBagikan(h)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    kirim.clipData = android.content.ClipData.newRawUri(null, uri)
    ctx.startActivity(Intent.createChooser(kirim, null))
}

fun simpanKartu(ctx: Context, h: Hasil): Boolean {
    val isi = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "skor-cermin-bicara-${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png"); put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Cermin Bicara")
    }
    val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, isi) ?: return false
    return try {
        ctx.contentResolver.openOutputStream(uri)!!.use { kartuSkor(ctx, h).compress(Bitmap.CompressFormat.PNG, 100, it) }
    } catch (e: IOException) {
        ctx.contentResolver.delete(uri, null, null); false
    }
}
