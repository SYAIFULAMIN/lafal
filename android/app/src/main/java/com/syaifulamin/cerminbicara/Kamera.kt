package com.syaifulamin.cerminbicara

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.hypot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Titik untuk digambar di atas kamera, 0..1 terhadap gambar. [mata] berisi x, y, jari-jari. [rasio] lebar / tinggi. */
class Wajah(val luar: List<Pair<Float, Float>>, val dalam: List<Pair<Float, Float>>, val mata: List<Triple<Float, Float, Float>>, val rasio: Float)

class Pelacak(ctx: Context) : AutoCloseable {
    private val alat = FaceLandmarker.createFromOptions(
        ctx,
        FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").build())
            .setRunningMode(RunningMode.VIDEO).setNumFaces(1).setOutputFaceBlendshapes(true).build(),
    )

    /** [ms] harus selalu naik. */
    fun lacak(gambar: Bitmap, ms: Long): Pair<Bingkai, Wajah>? {
        val r = alat.detectForVideo(BitmapImageBuilder(gambar).build(), ms)
        val l = r.faceLandmarks().firstOrNull() ?: return null
        val e = r.faceBlendshapes().orElse(emptyList()).firstOrNull().orEmpty().associate { it.categoryName() to it.score() }
        val f = bingkai({ i -> doubleArrayOf(l[i].x().toDouble(), l[i].y().toDouble(), l[i].z().toDouble()) }, e, gambar.width, gambar.height)
        fun titik(a: IntArray) = a.map { l[it].x() to l[it].y() }
        val rasio = gambar.width.toFloat() / gambar.height
        val mata = listOf(468 to 469, 473 to 474).filter { it.second < l.size }.map { (c, t) ->
            Triple(l[c].x(), l[c].y(), hypot(l[t].x() - l[c].x(), (l[t].y() - l[c].y()) / rasio))
        }
        return f to Wajah(titik(BIBIR_LUAR), titik(BIBIR_DALAM), mata, rasio)
    }

    override fun close() = alat.close()
}

/** Kamera depan: pratinjau, pelacakan tiap bingkai, dan rekaman tanpa suara. */
class Kamera(private val ctx: Context, private val terima: (Pair<Bingkai, Wajah>?) -> Unit, private val gagal: (Throwable) -> Unit) {
    private val kerja = Executors.newSingleThreadExecutor()
    private val utama = ContextCompat.getMainExecutor(ctx)
    private var pelacak: Pelacak? = null
    private var video: VideoCapture<Recorder>? = null
    private var rekaman: Recording? = null
    private var tersimpan = CompletableDeferred<Boolean>()

    suspend fun pasang(pemilik: LifecycleOwner, layar: PreviewView) = try {
        val rasio = AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)
        val pratinjau = Preview.Builder().setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(rasio).build()).build()
        pratinjau.surfaceProvider = layar.surfaceProvider
        val lihat = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder().setAspectRatioStrategy(rasio)
                    .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build(),
            )
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).setOutputImageRotationEnabled(true).build()
        lihat.setAnalyzer(kerja) { px ->
            try {
                val alat = pelacak ?: Pelacak(ctx).also { pelacak = it }
                val r = alat.lacak(px.use { it.toBitmap() }, SystemClock.uptimeMillis())
                utama.execute { terima(r) }
            } catch (e: Throwable) {
                lihat.clearAnalyzer()
                utama.execute { gagal(e) }
            }
        }
        val rekam = VideoCapture.withOutput(
            Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.SD, FallbackStrategy.higherQualityOrLowerThan(Quality.SD))).build(),
        )
        val kamera = ProcessCameraProvider.awaitInstance(ctx)
        kamera.unbindAll()
        try {
            kamera.bindToLifecycle(pemilik, CameraSelector.DEFAULT_FRONT_CAMERA, pratinjau, lihat, rekam)
            video = rekam
        } catch (e: IllegalArgumentException) {
            // Sebagian HP tidak sanggup tiga aliran sekaligus: latihan tetap jalan, hanya tanpa putar ulang.
            Log.w("Kamera", "tanpa rekaman", e)
            kamera.bindToLifecycle(pemilik, CameraSelector.DEFAULT_FRONT_CAMERA, pratinjau, lihat)
        }
        Unit
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        gagal(e)
    }

    fun rekam(ke: File) {
        val selesai = CompletableDeferred<Boolean>().also { tersimpan = it }
        rekaman = video?.output?.prepareRecording(ctx, FileOutputOptions.Builder(ke).build())?.start(utama) {
            if (it is VideoRecordEvent.Finalize) selesai.complete(!it.hasError() && ke.length() > 0)
        }
    }

    /** True bila rekaman bisa diputar. */
    suspend fun berhenti(): Boolean {
        val r = rekaman ?: return false
        rekaman = null
        r.stop()
        return withTimeoutOrNull(3000) { tersimpan.await() } ?: false
    }

    fun tutup() {
        rekaman?.stop()
        kerja.execute { pelacak?.close(); pelacak = null }
        kerja.shutdown()
    }
}

/** Baca video dari galeri dan lacak wajahnya. [maju] menerima 0..1. */
suspend fun lacakVideo(ctx: Context, uri: Uri, maju: (Float) -> Unit): List<Bingkai> = withContext(Dispatchers.Default) {
    val hasil = mutableListOf<Bingkai>()
    val sumber = MediaExtractor()
    var dekoder: MediaCodec? = null
    try {
        sumber.setDataSource(ctx, uri, null)
        val jalur = (0 until sumber.trackCount).first { sumber.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }
        sumber.selectTrack(jalur)
        val fmt = sumber.getTrackFormat(jalur)
        val putar = fmt.getInteger(MediaFormat.KEY_ROTATION, 0)
        val durasi = fmt.getLong(MediaFormat.KEY_DURATION, 1).coerceAtLeast(1)
        fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        val dek = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!).also { dekoder = it }
        dek.configure(fmt, null, null, 0)
        dek.start()
        Pelacak(ctx).use { pelacak ->
            val info = MediaCodec.BufferInfo()
            var habis = false; var berikut = 0L
            while (true) {
                ensureActive()
                if (!habis) {
                    val i = dek.dequeueInputBuffer(5_000)
                    if (i >= 0) {
                        val n = sumber.readSampleData(dek.getInputBuffer(i)!!, 0)
                        habis = n < 0
                        dek.queueInputBuffer(i, 0, maxOf(n, 0), if (habis) 0 else sumber.sampleTime, if (habis) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                        if (!habis) sumber.advance()
                    }
                }
                val o = dek.dequeueOutputBuffer(info, 5_000)
                if (o < 0) continue
                // 25 bingkai per detik sudah cukup untuk gerak bibir.
                if (info.size > 0 && info.presentationTimeUs >= berikut) {
                    berikut = info.presentationTimeUs + 38_000
                    dek.getOutputImage(o)?.use { gambar ->
                        pelacak.lacak(gambar.keBitmap(putar), info.presentationTimeUs / 1000)?.let { hasil += it.first.copy(t = info.presentationTimeUs / 1e6) }
                    }
                    maju((info.presentationTimeUs.toFloat() / durasi).coerceIn(0f, 1f))
                }
                dek.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
    } finally {
        dekoder?.release()
        sumber.release()
    }
    hasil
}

/** YUV ke RGB sambil diperkecil ke sisi pendek sekitar 480 piksel. */
private fun Image.keBitmap(putar: Int): Bitmap {
    val k = cropRect; val langkah = maxOf(1, minOf(k.width(), k.height()) / 480)
    val w = k.width() / langkah; val h = k.height() / langkah
    // Video 10 bit menyimpan byte yang berarti di posisi kedua.
    val geser = if (format == ImageFormat.YCBCR_P010) 1 else 0
    val (y, u, v) = planes
    val px = IntArray(w * h)
    for (b in 0 until h) for (a in 0 until w) {
        val sx = k.left + a * langkah; val sy = k.top + b * langkah
        val uv = sy / 2 * u.rowStride + sx / 2 * u.pixelStride + geser
        val c = (y.buffer[sy * y.rowStride + sx * y.pixelStride + geser].toInt() and 255) - 16
        val d = (u.buffer[uv].toInt() and 255) - 128
        val e = (v.buffer[uv].toInt() and 255) - 128
        val r = (298 * c + 409 * e + 128 shr 8).coerceIn(0, 255)
        val g = (298 * c - 100 * d - 208 * e + 128 shr 8).coerceIn(0, 255)
        val bl = (298 * c + 516 * d + 128 shr 8).coerceIn(0, 255)
        px[b * w + a] = (255 shl 24) or (r shl 16) or (g shl 8) or bl
    }
    val bmp = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    return if (putar == 0) bmp else Bitmap.createBitmap(bmp, 0, 0, w, h, Matrix().apply { postRotate(putar.toFloat()) }, true)
}
