package com.sampahkita.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Lebar kilau shimmer yang menyapu skeleton. */
private val LEBAR_KILAU = 240.dp

/** Kotak pengganti konten saat loading, dengan kilau (shimmer) yang bergerak dari kiri ke kanan. */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
) {
    val warna = MaterialTheme.colorScheme
    val dasar = warna.surfaceContainerHighest
    // Kilau selalu lebih terang dari dasar, baik di tema terang maupun gelap.
    val kilau = if (dasar.luminance() > 0.5f) warna.surfaceBright else warna.onSurface.copy(alpha = 0.10f)
    val lebarKilau = with(LocalDensity.current) { LEBAR_KILAU.toPx() }
    val progres = rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1_200, easing = LinearEasing)),
        label = "shimmerProgres",
    )
    Box(
        modifier = modifier
            .clip(shape)
            // Nilai animasi dibaca saat menggambar saja: tidak memicu rekomposisi tiap frame.
            .drawBehind {
                drawRect(dasar)
                val x = -lebarKilau + progres.value * (size.width + lebarKilau * 2)
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(dasar.copy(alpha = 0f), kilau, dasar.copy(alpha = 0f)),
                        start = Offset(x - lebarKilau / 2, 0f),
                        end = Offset(x + lebarKilau / 2, size.height),
                    ),
                )
            },
    )
}

/** Garis teks palsu. */
@Composable
fun SkeletonTeks(modifier: Modifier = Modifier, tinggi: Dp = 14.dp) {
    SkeletonBox(modifier.height(tinggi), RoundedCornerShape(4.dp))
}

/** Satu baris daftar: ikon bulat + dua baris teks (riwayat, notifikasi, katalog). */
@Composable
fun SkeletonBaris(modifier: Modifier = Modifier, ukuranIkon: Dp = 40.dp) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        SkeletonBox(Modifier.size(ukuranIkon), CircleShape)
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            SkeletonTeks(Modifier.fillMaxWidth(0.6f))
            SkeletonTeks(Modifier.fillMaxWidth(0.4f), tinggi = 12.dp)
        }
    }
}

/** Kartu selebar layar (saldo, ringkasan, formulir). */
@Composable
fun SkeletonKartu(tinggi: Dp, modifier: Modifier = Modifier) {
    SkeletonBox(modifier.fillMaxWidth().height(tinggi))
}
