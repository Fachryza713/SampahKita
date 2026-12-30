package com.sampahkita.app.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

// Cokelat kardus untuk "Kita" pada tulisan "SampahKita", senada dengan logo Daun Kardus.
val CokelatKardusTerang = Color(0xFF9A5B1E)
val CokelatKardusGelap = Color(0xFFE3AE73)

/** Diisi [SampahKitaTheme] sesuai tema aplikasi, yang bisa berbeda dari tema sistem. */
val LocalCokelatKardus = compositionLocalOf { CokelatKardusTerang }
