package com.sampahkita.app.ui.petugas.scan

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.sampahkita.app.ui.theme.DarkColorScheme
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

// Label Logcat untuk file ini.
private const val TAG = "PemindaiQr"

/** Sisi bingkai pindai di tengah pratinjau. */
private val SISI_BINGKAI = 200.dp

// Benar jika izin kamera sudah diberikan.
private fun izinKameraDiberikan(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/**
 * Kamera pemindai QR tiket (CameraX + ML Kit, khusus QR). Izin kamera diminta saat pertama tampil,
 * didahului penjelasan singkat. Ditolak: pesan + "Buka Pengaturan"; input kode manual tetap bisa.
 *
 * @param aktif false = analisis frame berhenti (pratinjau tetap jalan), mis. setelah QR terbaca.
 * @param keterangan teks di bawah bingkai.
 * @param onQrTerbaca teks QR pertama yang terbaca selama [aktif]; dipanggil di main thread.
 * @param onKetikManual pindah ke input kode manual.
 */
@Composable
fun PemindaiQr(
    aktif: Boolean,
    keterangan: String,
    onQrTerbaca: (String) -> Unit,
    onKetikManual: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var izin by remember { mutableStateOf(izinKameraDiberikan(context)) }
    // Disimpan agar penjelasan tidak muncul lagi setiap kali pindah tab.
    var sudahDiminta by rememberSaveable { mutableStateOf(false) }
    var tampilPenjelasan by rememberSaveable { mutableStateOf(false) }

    val mintaIzin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { diberikan ->
        izin = diberikan
        sudahDiminta = true
    }
    // Kembali dari Pengaturan: izin mungkin sudah diaktifkan.
    LifecycleResumeEffect(Unit) {
        izin = izinKameraDiberikan(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        if (!izin && !sudahDiminta) tampilPenjelasan = true
    }

    if (izin) {
        AreaKamera(aktif, keterangan, onQrTerbaca, onKetikManual, modifier)
    } else {
        IzinKameraDitolak(
            sudahDiminta = sudahDiminta,
            onIzinkan = { tampilPenjelasan = true },
            onBukaPengaturan = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
            modifier = modifier,
        )
    }

    if (tampilPenjelasan) {
        AlertDialog(
            onDismissRequest = {
                tampilPenjelasan = false
                sudahDiminta = true
            },
            icon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
            title = { Text("Izin kamera") },
            text = { Text("Kamera dipakai untuk memindai QR tiket nasabah.") },
            confirmButton = {
                TextButton(onClick = {
                    tampilPenjelasan = false
                    mintaIzin.launch(Manifest.permission.CAMERA)
                }) { Text("Lanjutkan") }
            },
            dismissButton = {
                TextButton(onClick = {
                    tampilPenjelasan = false
                    sudahDiminta = true
                }) { Text("Nanti") }
            },
        )
    }
}

/** Izin kamera belum ada: jelaskan, beri jalan ke Pengaturan; input manual di bawahnya tetap bisa dipakai. */
@Composable
private fun IzinKameraDitolak(
    sudahDiminta: Boolean,
    onIzinkan: () -> Unit,
    onBukaPengaturan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(20.dp),
    ) {
        Icon(
            Icons.Outlined.NoPhotography,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (sudahDiminta) "Izin kamera ditolak" else "Kamera belum diizinkan",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Kamera dipakai untuk memindai QR tiket nasabah. Tanpa kamera, ketik kode tiket di bawah.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!sudahDiminta) {
                FilledTonalButton(onClick = onIzinkan) { Text("Izinkan Kamera") }
            } else {
                FilledTonalButton(onClick = onBukaPengaturan) { Text("Buka Pengaturan") }
            }
        }
    }
}

// Tampilan kamera dengan bingkai, tombol senter, dan tombol ketik kode manual.
@Composable
private fun AreaKamera(
    aktif: Boolean,
    keterangan: String,
    onQrTerbaca: (String) -> Unit,
    onKetikManual: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var kamera by remember { mutableStateOf<Camera?>(null) }
    var gagal by remember { mutableStateOf(false) }
    var senter by remember(kamera) { mutableStateOf(false) }
    val adaSenter = kamera?.cameraInfo?.hasFlashUnit() == true

    // Area kamera selalu gelap: pakai skema warna gelap di bagian ini saja.
    MaterialTheme(colorScheme = DarkColorScheme) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        ) {
            if (gagal) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                ) {
                    Icon(Icons.Outlined.NoPhotography, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Kamera tidak bisa dibuka. Ketik kode tiket secara manual.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                PratinjauKamera(
                    aktif = aktif,
                    senter = senter,
                    onKameraSiap = { kamera = it },
                    onGagal = { gagal = true },
                    onQrTerbaca = onQrTerbaca,
                )
                OverlayBingkai()
                Text(
                    text = keterangan,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(8.dp),
            ) {
                if (adaSenter && !gagal) {
                    FilledTonalIconToggleButton(checked = senter, onCheckedChange = { senter = it }) {
                        Icon(
                            imageVector = if (senter) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
                            contentDescription = if (senter) "Matikan senter" else "Nyalakan senter",
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onKetikManual) {
                    Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ketik kode manual")
                }
            }
        }
    }
}

/**
 * PreviewView CameraX + ImageAnalysis (KEEP_ONLY_LATEST) + ML Kit khusus QR. Kamera diikat ke
 * lifecycle layar ini dan dilepas begitu layar ditinggalkan.
 */
@Composable
private fun PratinjauKamera(
    aktif: Boolean,
    senter: Boolean,
    onKameraSiap: (Camera?) -> Unit,
    onGagal: () -> Unit,
    onQrTerbaca: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onQrTerbacaTerbaru by rememberUpdatedState(onQrTerbaca)
    val onKameraSiapTerbaru by rememberUpdatedState(onKameraSiap)
    val onGagalTerbaru by rememberUpdatedState(onGagal)

    val previewView = remember {
        PreviewView(context).apply {
            // TextureView: ikut terpotong sudut membulat Compose (SurfaceView tidak).
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val analisis = remember {
        ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
    }
    val pemindai = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
        )
    }
    val eksekutor = remember { Executors.newSingleThreadExecutor() }
    var kamera by remember { mutableStateOf<Camera?>(null) }

    DisposableEffect(lifecycleOwner) {
        var dibuang = false
        var penyedia: ProcessCameraProvider? = null
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (dibuang) return@addListener
            try {
                val p = future.get()
                penyedia = p
                val pilihan = listOf(CameraSelector.DEFAULT_BACK_CAMERA, CameraSelector.DEFAULT_FRONT_CAMERA)
                    .firstOrNull { runCatching { p.hasCamera(it) }.getOrDefault(false) }
                if (pilihan == null) {
                    onGagalTerbaru()
                    return@addListener
                }
                val k = p.bindToLifecycle(lifecycleOwner, pilihan, preview, analisis)
                kamera = k
                onKameraSiapTerbaru(k)
            } catch (e: Exception) {
                Log.w(TAG, "Kamera gagal dibuka", e)
                onGagalTerbaru()
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            dibuang = true
            penyedia?.unbind(preview, analisis)
            kamera = null
            onKameraSiapTerbaru(null)
        }
    }

    // Analisis hanya berjalan selama aktif; QR pertama yang terbaca menghentikannya.
    DisposableEffect(aktif) {
        if (aktif) {
            val sudahTerbaca = AtomicBoolean(false)
            analisis.setAnalyzer(eksekutor) { frame ->
                analisisFrame(frame, pemindai, sudahTerbaca) { teks -> onQrTerbacaTerbaru(teks) }
            }
        }
        onDispose { analisis.clearAnalyzer() }
    }

    LaunchedEffect(kamera, senter) {
        val k = kamera ?: return@LaunchedEffect
        if (k.cameraInfo.hasFlashUnit()) k.cameraControl.enableTorch(senter)
    }

    DisposableEffect(Unit) {
        onDispose {
            analisis.clearAnalyzer()
            pemindai.close()
            eksekutor.shutdown()
        }
    }

    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
}

/** Satu frame → ML Kit. [onTerbaca] dipanggil sekali (di main thread) untuk QR pertama. */
@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun analisisFrame(
    frame: ImageProxy,
    pemindai: BarcodeScanner,
    sudahTerbaca: AtomicBoolean,
    onTerbaca: (String) -> Unit,
) {
    val gambar = frame.image
    if (gambar == null || sudahTerbaca.get()) {
        frame.close()
        return
    }
    try {
        pemindai.process(InputImage.fromMediaImage(gambar, frame.imageInfo.rotationDegrees))
            .addOnSuccessListener { hasil ->
                val teks = hasil.firstNotNullOfOrNull { it.rawValue }
                if (teks != null && sudahTerbaca.compareAndSet(false, true)) onTerbaca(teks)
            }
            .addOnCompleteListener { frame.close() }
    } catch (e: Exception) {
        // Mis. pemindai sudah ditutup karena layar ditinggalkan.
        Log.w(TAG, "Frame tidak bisa dianalisis", e)
        frame.close()
    }
}

/** Area di luar bingkai digelapkan, bingkai persegi berupa 4 sudut di tengah. */
@Composable
private fun OverlayBingkai() {
    val warnaBingkai = MaterialTheme.colorScheme.primary
    val warnaLuar = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)
    Canvas(Modifier.fillMaxSize()) {
        val sisi = SISI_BINGKAI.toPx()
        val kiri = (size.width - sisi) / 2
        val atas = (size.height - sisi) / 2
        val sudutBulat = 16.dp.toPx()
        val luar = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addRoundRect(RoundRect(kiri, atas, kiri + sisi, atas + sisi, CornerRadius(sudutBulat)))
        }
        drawPath(luar, warnaLuar)

        val l = sisi * 0.22f
        val w = 6.dp.toPx()
        val kanan = kiri + sisi
        val bawah = atas + sisi
        listOf(
            Offset(kiri, atas) to listOf(Offset(kiri + l, atas), Offset(kiri, atas + l)),
            Offset(kanan, atas) to listOf(Offset(kanan - l, atas), Offset(kanan, atas + l)),
            Offset(kiri, bawah) to listOf(Offset(kiri + l, bawah), Offset(kiri, bawah - l)),
            Offset(kanan, bawah) to listOf(Offset(kanan - l, bawah), Offset(kanan, bawah - l)),
        ).forEach { (sudut, ujung) ->
            ujung.forEach { drawLine(warnaBingkai, sudut, it, strokeWidth = w, cap = StrokeCap.Round) }
        }
    }
}
