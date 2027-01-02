package com.sampahkita.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sampahkita.app.ui.common.kategoriIcon
import com.sampahkita.app.ui.theme.LocalKedalaman
import com.sampahkita.app.ui.theme.warnaKategori

/** Bayangan lembut senada tema. Warna bayangan baru berlaku di Android 9+, di bawahnya abu-abu. */
@Composable
private fun Modifier.bayanganLembut(bentuk: Shape, elevasi: Dp): Modifier {
    val warna = LocalKedalaman.current.bayangan
    return shadow(elevasi, bentuk, clip = false, ambientColor = warna, spotColor = warna)
}

/**
 * Kartu dasar aplikasi: terangkat oleh bayangan dan garis tepi tipis. Jika [onClick] diisi, kartu
 * mengecil sedikit saat ditekan (tanpa menggeser tata letak).
 */
@Composable
fun Kartu(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    warna: Color = LocalKedalaman.current.kartu,
    warnaKonten: Color = contentColorFor(warna),
    content: @Composable ColumnScope.() -> Unit,
) {
    val kedalaman = LocalKedalaman.current
    val bentuk = MaterialTheme.shapes.medium
    val warnaKartu = CardDefaults.cardColors(containerColor = warna, contentColor = warnaKonten)
    val garis = BorderStroke(1.dp, kedalaman.garisKartu)
    if (onClick == null) {
        Card(
            modifier = modifier.bayanganLembut(bentuk, kedalaman.elevasiKartu),
            shape = bentuk,
            colors = warnaKartu,
            border = garis,
            content = content,
        )
    } else {
        val interaksi = remember { MutableInteractionSource() }
        val ditekan by interaksi.collectIsPressedAsState()
        val skala = animateFloatAsState(
            targetValue = if (ditekan) 0.97f else 1f,
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "skalaKartu",
        )
        Card(
            onClick = onClick,
            modifier = modifier
                .graphicsLayer {
                    scaleX = skala.value
                    scaleY = skala.value
                }
                .bayanganLembut(bentuk, kedalaman.elevasiKartu),
            shape = bentuk,
            colors = warnaKartu,
            border = garis,
            interactionSource = interaksi,
            content = content,
        )
    }
}

/**
 * Kartu utama sebuah layar (saldo, ringkasan): gradasi hijau ke teal dengan hiasan daun dari logo.
 * Paling banyak satu per layar supaya tetap menonjol.
 */
@Composable
fun KartuUtama(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val kedalaman = LocalKedalaman.current
    val bentuk = MaterialTheme.shapes.large
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .bayanganLembut(bentuk, 10.dp),
        shape = bentuk,
        color = kedalaman.gradasiUtama.first(),
        contentColor = kedalaman.diAtasGradasi,
    ) {
        Column(
            modifier = Modifier.drawWithCache {
                val gradasi = Brush.linearGradient(
                    colors = kedalaman.gradasiUtama,
                    end = Offset(size.width, size.height),
                )
                val daun = PathParser().parsePathString(DAUN_LOGO).toPath()
                onDrawBehind {
                    drawRect(gradasi)
                    // Kedua daun tidak boleh bertumpuk: alpha-nya menumpuk dan kontras teks turun.
                    hiasanDaun(daun, kedalaman.diAtasGradasi, lebar = 150.dp.toPx(), kiri = size.width - 104.dp.toPx(), atas = -34.dp.toPx())
                    hiasanDaun(daun, kedalaman.diAtasGradasi, lebar = 76.dp.toPx(), kiri = size.width - 190.dp.toPx(), atas = size.height - 40.dp.toPx())
                }
            },
            content = content,
        )
    }
}

/** Daun pada logo Daun Kardus; kotak batasnya (29, 26) sampai (78, 75) di kanvas 108 x 108. */
private const val DAUN_LOGO = "M29,75V59A33,33 0 0 1 62,26H78V42A33,33 0 0 1 45,75Z"

// Gambar satu daun tipis sebagai hiasan latar kartu utama.
private fun DrawScope.hiasanDaun(
    daun: Path,
    warna: Color,
    lebar: Float,
    kiri: Float,
    atas: Float,
) {
    val skala = lebar / 49f
    withTransform({
        translate(kiri, atas)
        scale(skala, skala, Offset.Zero)
        translate(-29f, -26f)
    }) { drawPath(daun, warna, alpha = 0.10f) }
}

/** Ikon dalam wadah persegi membulat; dipakai di baris daftar dan aksi cepat. */
@Composable
fun IkonWadah(
    ikon: ImageVector,
    latar: Color,
    warna: Color,
    modifier: Modifier = Modifier,
    ukuran: Dp = 40.dp,
    contentDescription: String? = null,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(ukuran)
            .clip(RoundedCornerShape(30))
            .background(latar),
    ) {
        Icon(ikon, contentDescription, tint = warna, modifier = Modifier.size(ukuran * 0.55f))
    }
}

/**
 * Ikon kategori sampah dengan warna yang sama seperti di grafik rekap. Latarnya tidak tembus
 * pandang supaya kontras ikon tetap sama di atas kartu berwarna.
 */
@Composable
fun IkonKategori(id: String, ikon: String, modifier: Modifier = Modifier, ukuran: Dp = 40.dp) {
    val warna = warnaKategori(id)
    IkonWadah(
        ikon = kategoriIcon(ikon),
        latar = warna.copy(alpha = 0.12f).compositeOver(LocalKedalaman.current.kartu),
        warna = warna,
        modifier = modifier,
        ukuran = ukuran,
    )
}

/** Kelompok isian formulir di atas satu kartu. */
@Composable
fun KartuFormulir(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Kartu(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

/** Pengganti daftar kosong di dalam layar yang masih berisi bagian lain (bukan satu layar penuh). */
@Composable
fun KartuKosong(ikon: ImageVector, teks: String, modifier: Modifier = Modifier) {
    Kartu(modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IkonWadah(
                ikon = ikon,
                latar = MaterialTheme.colorScheme.primaryContainer,
                warna = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = teks,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
