package com.sampahkita.app.ui.tiket

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.sampahkita.app.ui.components.SkeletonBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

/*
 * QR selalu hitam di atas putih, juga di tema gelap: banyak pemindai gagal membaca QR terbalik
 * (terang di atas gelap). Karena itu warnanya sengaja tidak diambil dari MaterialTheme.
 */
private val QR_HITAM = Color.Black
private val QR_PUTIH = Color.White

/** Margin QR (quiet zone) dalam modul; kotak putih di sekelilingnya menambah ruang. */
private const val MARGIN_QR = 2

/**
 * QR berisi [isi] (lihat `util/QrTiket.kt`), sekitar [ukuran] di atas kotak putih.
 * Bitmap dibuat sekali per isi di Dispatchers.Default, tidak setiap recomposition.
 */
@Composable
fun QrTiket(
    isi: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    ukuran: Dp = 240.dp,
) {
    val gambar by produceState<ImageBitmap?>(null, isi) {
        value = withContext(Dispatchers.Default) { buatBitmapQr(isi) }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(ukuran)
            .clip(RoundedCornerShape(16.dp))
            .background(QR_PUTIH)
            .padding(8.dp),
    ) {
        val g = gambar
        if (g == null) {
            SkeletonBox(Modifier.size(ukuran - 32.dp), RoundedCornerShape(8.dp))
        } else {
            Image(
                bitmap = g,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                // Satu piksel = satu modul QR; diperbesar tanpa dihaluskan agar tepinya tetap tajam.
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(ukuran - 16.dp),
            )
        }
    }
}

/** BitMatrix ukuran minimum (1 piksel per modul), error correction M, margin [MARGIN_QR]. */
private fun buatBitmapQr(isi: String): ImageBitmap {
    val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to MARGIN_QR,
        EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    val matriks = QRCodeWriter().encode(isi, BarcodeFormat.QR_CODE, 0, 0, hints)
    val lebar = matriks.width
    val tinggi = matriks.height
    val hitam = android.graphics.Color.BLACK
    val putih = android.graphics.Color.WHITE
    val piksel = IntArray(lebar * tinggi) { i -> if (matriks[i % lebar, i / lebar]) hitam else putih }
    return Bitmap.createBitmap(piksel, lebar, tinggi, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * Selama composable ini tampil: kecerahan layar maksimal dan layar tidak mati, supaya QR mudah
 * dipindai. Dikembalikan seperti semula saat QR disembunyikan atau layar ditinggalkan.
 */
@Composable
fun LayarTerangSelamaTampil() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        val window = activity.window
        val kecerahanSemula = window.attributes.screenBrightness
        window.attributes = window.attributes.also {
            it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window.attributes = window.attributes.also { it.screenBrightness = kecerahanSemula }
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

/** Waktu sekarang yang diperbarui setiap detik (untuk hitung mundur masa berlaku tiket). */
@Composable
fun rememberJamDetik(): State<LocalDateTime> = produceState(LocalDateTime.now()) {
    while (true) {
        delay(1_000)
        value = LocalDateTime.now()
    }
}
