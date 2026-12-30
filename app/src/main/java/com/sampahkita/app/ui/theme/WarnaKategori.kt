package com.sampahkita.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * Warna grafik per jenis sampah, menurut ID kategori (bukan urutan atau peringkat). Kontras dan
 * keamanannya untuk buta warna sudah dicek pada surfaceContainerLow, dan kontrasnya juga pada
 * Kedalaman.kartu (minimal 3:1); jangan diubah satu per satu.
 */

val WarnaKategoriTerang: Map<String, Color> = mapOf(
    "k-01" to Color(0xFF803E00), // Kardus
    "k-02" to Color(0xFF0246BF), // Botol PET
    "k-03" to Color(0xFFAB0076), // Gelas Plastik
    "k-04" to Color(0xFF009797), // Kertas HVS
    "k-05" to Color(0xFF9065FC), // Kaleng Aluminium
    "k-06" to Color(0xFFB07F04), // Minyak Jelantah
)

val WarnaKategoriGelap: Map<String, Color> = mapOf(
    "k-01" to Color(0xFFCD4600),
    "k-02" to Color(0xFF1FA4FC),
    "k-03" to Color(0xFFE868B3),
    "k-04" to Color(0xFF1A8663),
    "k-05" to Color(0xFF8856E5),
    "k-06" to Color(0xFFB69D24),
)

/** Diisi [SampahKitaTheme] sesuai tema aplikasi, yang bisa berbeda dari tema sistem. */
val LocalWarnaKategori = compositionLocalOf { WarnaKategoriTerang }

/** Warna grafik kategori [id]; kategori yang tidak dikenal memakai outline. */
@Composable
@ReadOnlyComposable
fun warnaKategori(id: String): Color = LocalWarnaKategori.current[id] ?: MaterialTheme.colorScheme.outline
