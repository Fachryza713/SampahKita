package com.sampahkita.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Ukuran huruf bawaan Material 3 sebagai dasar.
private val Bawaan = Typography()

/**
 * Judul lebih tebal dari bawaan Material supaya jenjang judul, isi, dan keterangan terlihat jelas.
 * headlineMedium sengaja tidak diubah: dipakai nama aplikasi di animasi pembuka.
 */
val Typography = Typography(
    displaySmall = Bawaan.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = Bawaan.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = Bawaan.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = Bawaan.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = Bawaan.titleSmall.copy(fontWeight = FontWeight.SemiBold),
)
