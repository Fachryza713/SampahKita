package com.sampahkita.app.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Warna dan bayangan yang membuat permukaan tampak berlapis. Di tema terang kartu putih terangkat
 * oleh bayangan; di tema gelap bayangan tidak terlihat, jadi kartu dibedakan oleh warna yang lebih
 * terang dan garis tepi.
 *
 * Kontrasnya sudah dihitung (teks 4,5:1; ikon 3:1), termasuk teks putih di atas hiasan daun
 * [com.sampahkita.app.ui.components.KartuUtama] dan teks primary di atas [latarKiri]. Hitung ulang
 * jika warna atau alpha-nya diubah.
 */
@Immutable
data class Kedalaman(
    val kartu: Color,
    val garisKartu: Color,
    val bayangan: Color,
    val elevasiKartu: Dp,
    /** Gradasi kartu utama (saldo, ringkasan), dari kiri atas ke kanan bawah. */
    val gradasiUtama: List<Color>,
    /** Teks dan ikon di atas [gradasiUtama]. Jangan dibuat transparan: kontrasnya jadi kurang. */
    val diAtasGradasi: Color,
    /** Semburat di bagian atas halaman, lihat [latarHalaman]. */
    val latarKiri: Color,
    val latarKanan: Color,
)

val KedalamanTerang = Kedalaman(
    kartu = LightSurfaceContainerLowest,
    garisKartu = LightOutlineVariant.copy(alpha = 0.45f),
    bayangan = Color(0xFF1B5E20).copy(alpha = 0.5f),
    elevasiKartu = 8.dp,
    gradasiUtama = listOf(Color(0xFF1B5E20), Color(0xFF2A7430), Color(0xFF00695C)),
    diAtasGradasi = Color(0xFFFFFFFF),
    latarKiri = LightPrimaryContainer.copy(alpha = 0.35f),
    latarKanan = LightSecondaryContainer.copy(alpha = 0.35f),
)

val KedalamanGelap = Kedalaman(
    kartu = DarkSurfaceContainer,
    garisKartu = DarkOutlineVariant.copy(alpha = 0.60f),
    bayangan = Color(0xFF000000),
    elevasiKartu = 2.dp,
    gradasiUtama = listOf(Color(0xFF124016), Color(0xFF1B5E20), Color(0xFF00504A)),
    diAtasGradasi = Color(0xFFFFFFFF),
    latarKiri = DarkPrimaryContainer.copy(alpha = 0.40f),
    latarKanan = DarkSecondaryContainer.copy(alpha = 0.40f),
)

/** Diisi [SampahKitaTheme] sesuai tema aplikasi, yang bisa berbeda dari tema sistem. */
val LocalKedalaman = compositionLocalOf { KedalamanTerang }

private val TINGGI_SEMBURAT = 300.dp

/**
 * Latar halaman: warna background dengan semburat hijau ke teal yang memudar dari atas. Pasangkan
 * dengan `containerColor = Color.Transparent` pada Scaffold dan [warnaBarAtas] pada TopAppBar.
 */
@Composable
fun Modifier.latarHalaman(): Modifier {
    val dasar = MaterialTheme.colorScheme.background
    val kedalaman = LocalKedalaman.current
    return drawWithCache {
        val mendatar = Brush.horizontalGradient(listOf(kedalaman.latarKiri, kedalaman.latarKanan))
        val tinggi = TINGGI_SEMBURAT.toPx().coerceAtMost(size.height)
        val memudar = Brush.verticalGradient(listOf(dasar.copy(alpha = 0f), dasar), endY = tinggi)
        val ukuran = size.copy(height = tinggi)
        onDrawBehind {
            drawRect(dasar)
            drawRect(mendatar, topLeft = Offset.Zero, size = ukuran)
            drawRect(memudar, topLeft = Offset.Zero, size = ukuran)
        }
    }
}

/** TopAppBar transparan supaya [latarHalaman] menyambung sampai ke status bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun warnaBarAtas(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = Color.Transparent,
)
