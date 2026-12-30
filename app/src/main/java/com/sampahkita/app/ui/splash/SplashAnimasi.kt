package com.sampahkita.app.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/*
 * Animasi pembuka "logo menggambar dirinya sendiri": garis kotak, garis daun, tulang daun, lalu
 * terisi warna, nama muncul, logo naik, dan layar pertama masuk.
 *
 * Seluruh gerakan dihitung dari satu angka waktu (milidetik). Satuan gambar = kanvas ikon 108 x 108;
 * bagian yang terlihat adalah 18..90, sama dengan ikon launcher.
 */

/** Lama menggambar sampai logo dan nama utuh, termasuk jeda diam sebentar. */
private const val DURASI_GAMBAR = 1900f

/** Lama logo naik dan layar pertama masuk. */
private const val DURASI_KELUAR = 450

private val HijauLogo = Color(0xFF1F6B2A)
private val HijauGarisGelap = Color(0xFF8FDB88)
private val KardusTebal = Color(0xFF8F5A2A)
private val KardusMuka = Color(0xFFE3AE73)
private val KardusUrat = Color(0xFFC98B4C)
private val Lakban = Color(0xFFF7EBD9)

private class BentukLogo {
    val kotak = jalur("M35,18H73A17,17 0 0 1 90,35V73A17,17 0 0 1 73,90H35A17,17 0 0 1 18,73V35A17,17 0 0 1 35,18Z")
    val garisKotak = jalur("M35,19H73A16,16 0 0 1 89,35V73A16,16 0 0 1 73,89H35A16,16 0 0 1 19,73V35A16,16 0 0 1 35,19Z")
    val daun = jalur("M29,75V59A33,33 0 0 1 62,26H78V42A33,33 0 0 1 45,75Z")
    val tulang = jalur("M29,75L62,42")
    val urat = listOf(
        jalur("M36.35,57.74V48.74"),
        jalur("M46.26,67.65H55.26"),
        jalur("M45.55,48.55V35.55"),
        jalur("M55.45,58.45H68.45"),
    )
    val lakban = jalur(
        "M29,68.49L58.98,38.51L58.2,42.54L62.23,41.77L61.46,45.8L65.49,45.02L35.51,75H29Z",
    )

    private fun jalur(data: String): Path = PathParser().parsePathString(data).toPath()
}

/** Kemajuan 0..1 dari [waktu] di antara [mulai] dan [selesai], dengan awal dan akhir yang halus. */
private fun bagian(waktu: Float, mulai: Float, selesai: Float): Float {
    val x = ((waktu - mulai) / (selesai - mulai)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/**
 * Menampilkan animasi pembuka di atas [konten].
 *
 * @param putar false = tanpa animasi, langsung [konten] (mis. dibuka dari notifikasi).
 * @param siap true jika tujuan awal (Login / Beranda / dst.) sudah diketahui. Selama false, logo
 *   yang sudah jadi tetap diam di layar.
 * @param temaGelap tema aplikasi saat ini (bukan tema sistem), menentukan warna garis.
 * @param nama tulisan "SampahKita" di bawah logo.
 * @param konten layar aplikasi; hanya dipanggil setelah [siap].
 */
@Composable
fun SplashAnimasi(
    putar: Boolean,
    siap: Boolean,
    temaGelap: Boolean,
    nama: @Composable () -> Unit,
    konten: @Composable () -> Unit,
) {
    // Disimpan supaya rotasi atau pembuatan ulang Activity tidak memutar animasi lagi.
    var selesai by rememberSaveable { mutableStateOf(!putar) }
    var gambarSelesai by remember { mutableStateOf(!putar) }
    val waktu = remember { Animatable(0f) }
    val keluar = remember { Animatable(if (putar) 0f else 1f) }
    val siapTerkini by rememberUpdatedState(siap)

    LaunchedEffect(Unit) {
        if (selesai) {
            keluar.snapTo(1f)
        } else {
            waktu.animateTo(DURASI_GAMBAR, tween(DURASI_GAMBAR.toInt(), easing = LinearEasing))
            gambarSelesai = true
        }
    }
    LaunchedEffect(gambarSelesai, siap) {
        if (gambarSelesai && siap && !selesai) {
            keluar.animateTo(1f, tween(DURASI_KELUAR, easing = FastOutSlowInEasing))
            selesai = true
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (siap) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val masuk = if (selesai) 1f else bagian(keluar.value, 0.45f, 1f)
                        alpha = masuk
                        translationY = (1f - masuk) * 24.dp.toPx()
                    }
                    // Selama animasi, TalkBack tidak membaca layar yang belum terlihat.
                    .then(if (selesai) Modifier else Modifier.clearAndSetSemantics { }),
            ) { konten() }
        }

        if (!selesai) {
            val bentuk = remember { BentukLogo() }
            val pengukur = remember { PathMeasure() }
            val potongan = remember { Path() }
            val warnaGaris = if (temaGelap) HijauGarisGelap else HijauLogo
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // Ketuk di mana saja untuk melewati animasi; sentuhan tidak tembus ke layar di bawah.
                    .pointerInput(Unit) { detectTapGestures { if (siapTerkini) gambarSelesai = true } }
                    .graphicsLayer {
                        val naik = keluar.value
                        translationY = -size.height * 0.28f * naik * naik
                        alpha = 1f - bagian(naik, 0.2f, 0.7f)
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            ) {
                Canvas(Modifier.size(112.dp)) {
                    // Jika dilewati saat masih menggambar, langsung tampilkan logo yang sudah jadi.
                    val t = if (gambarSelesai) DURASI_GAMBAR else waktu.value
                    gambarLogo(bentuk, pengukur, potongan, t, warnaGaris)
                }
                Box(
                    Modifier.graphicsLayer {
                        val t = if (gambarSelesai) DURASI_GAMBAR else waktu.value
                        val muncul = bagian(t, 1250f, 1550f)
                        alpha = muncul
                        translationY = (1f - muncul) * 10.dp.toPx()
                    },
                ) { nama() }
            }
        }
    }
}

private fun DrawScope.gambarLogo(
    bentuk: BentukLogo,
    pengukur: PathMeasure,
    potongan: Path,
    t: Float,
    warnaGaris: Color,
) {
    val isi = bagian(t, 1000f, 1350f)
    val garis = 1f - bagian(t, 1150f, 1400f)
    val pena = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun tarik(jalur: Path, kemajuan: Float, warna: Color, kuas: Stroke, alpha: Float) {
        if (kemajuan <= 0f || alpha <= 0f) return
        pengukur.setPath(jalur, false)
        potongan.reset()
        pengukur.getSegment(0f, pengukur.length * kemajuan, potongan, true)
        drawPath(potongan, warna, alpha = alpha, style = kuas)
    }

    val skala = size.width / 72f
    withTransform({
        scale(skala, skala, Offset.Zero)
        translate(-18f, -18f)
    }) {
        drawPath(bentuk.kotak, HijauLogo, alpha = isi)
        tarik(bentuk.garisKotak, bagian(t, 80f, 700f), warnaGaris, pena, garis)

        // Skala dan geser yang sama dengan ic_launcher_foreground.xml.
        withTransform({
            translate(6.385f, 6.385f)
            scale(0.89f, 0.89f, Offset.Zero)
        }) {
            // Tebal kardus turun dari balik daun saat warna masuk.
            withTransform({ translate(0f, 6f * bagian(t, 1150f, 1450f)) }) {
                drawPath(bentuk.daun, KardusTebal, alpha = isi)
            }
            drawPath(bentuk.daun, KardusMuka, alpha = isi)
            tarik(bentuk.daun, bagian(t, 420f, 980f), warnaGaris, pena, garis)

            // Lakban ditarik dari pangkal ke tengah daun, menggantikan garis tulang.
            tarik(bentuk.tulang, bagian(t, 800f, 1080f), warnaGaris, pena, garis)
            val pusat = Offset(29f, 75f)
            withTransform({
                rotate(-45f, pusat)
                clipRect(29f - 8f, 75f - 12f, 29f + 52f * bagian(t, 1080f, 1420f), 75f + 12f)
                rotate(45f, pusat)
            }) {
                drawPath(bentuk.lakban, Lakban, alpha = isi)
            }

            val penaUrat = Stroke(width = 3f, cap = StrokeCap.Round)
            bentuk.urat.forEachIndexed { i, jalur ->
                val mulai = 1200f + i / 2 * 90f
                tarik(jalur, bagian(t, mulai, mulai + 220f), KardusUrat, penaUrat, isi)
            }
        }
    }
}
