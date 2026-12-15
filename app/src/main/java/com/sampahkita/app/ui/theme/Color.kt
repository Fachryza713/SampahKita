package com.sampahkita.app.ui.theme

import androidx.compose.ui.graphics.Color

// Warna identitas SampahKita
val HijauDaun = Color(0xFF2E7D32)
val Teal = Color(0xFF00897B)
val KuningSaldo = Color(0xFFF9A825)

/**
 * Titik lokasi pengguna di peta. Satu-satunya warna di luar colorScheme: titik biru adalah konvensi
 * peta yang dikenali pengguna, sama di tema terang dan gelap.
 */
val BiruLokasiPeta = Color(0xFF1E88E5)

// ---------- Mode terang ----------
val LightPrimary = HijauDaun
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFB8F0B0)
val LightOnPrimaryContainer = Color(0xFF002204)
val LightInversePrimary = Color(0xFF88D982)

val LightSecondary = Teal
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFA6F2E6)
val LightOnSecondaryContainer = Color(0xFF00201C)

// Kuning terang kurang terbaca sebagai teks di latar putih:
// pakai sebagai latar (tertiary/tertiaryContainer) dengan teks on-nya yang gelap.
val LightTertiary = KuningSaldo
val LightOnTertiary = Color(0xFF3E2D00)
val LightTertiaryContainer = Color(0xFFFFDF9E)
val LightOnTertiaryContainer = Color(0xFF261A00)

val LightBackground = Color(0xFFF6FBF2)
val LightOnBackground = Color(0xFF181D17)
val LightSurface = Color(0xFFF6FBF2)
val LightOnSurface = Color(0xFF181D17)
val LightSurfaceVariant = Color(0xFFDEE5D9)
val LightOnSurfaceVariant = Color(0xFF424940)
val LightOutline = Color(0xFF72796F)
val LightOutlineVariant = Color(0xFFC2C9BD)
val LightInverseSurface = Color(0xFF2D322C)
val LightInverseOnSurface = Color(0xFFEEF2EA)
val LightSurfaceDim = Color(0xFFD7DBD3)
val LightSurfaceBright = Color(0xFFF6FBF2)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF0F5EC)
val LightSurfaceContainer = Color(0xFFEAEFE6)
val LightSurfaceContainerHigh = Color(0xFFE4EAE1)
val LightSurfaceContainerHighest = Color(0xFFDFE4DB)

// ---------- Mode gelap ----------
val DarkPrimary = Color(0xFF88D982)
val DarkOnPrimary = Color(0xFF00390A)
val DarkPrimaryContainer = Color(0xFF1B5E20)
val DarkOnPrimaryContainer = Color(0xFFA4F59C)
val DarkInversePrimary = HijauDaun

val DarkSecondary = Color(0xFF80D5CB)
val DarkOnSecondary = Color(0xFF003731)
val DarkSecondaryContainer = Color(0xFF00504A)
val DarkOnSecondaryContainer = Color(0xFF9CF2E7)

val DarkTertiary = KuningSaldo
val DarkOnTertiary = Color(0xFF3E2D00)
val DarkTertiaryContainer = Color(0xFF5B4300)
val DarkOnTertiaryContainer = Color(0xFFFFDF9E)

val DarkBackground = Color(0xFF101510)
val DarkOnBackground = Color(0xFFDFE4DB)
val DarkSurface = Color(0xFF101510)
val DarkOnSurface = Color(0xFFDFE4DB)
val DarkSurfaceVariant = Color(0xFF424940)
val DarkOnSurfaceVariant = Color(0xFFC2C9BD)
val DarkOutline = Color(0xFF8C9388)
val DarkOutlineVariant = Color(0xFF424940)
val DarkInverseSurface = Color(0xFFDFE4DB)
val DarkInverseOnSurface = Color(0xFF2D322C)
val DarkSurfaceDim = Color(0xFF101510)
val DarkSurfaceBright = Color(0xFF353A34)
val DarkSurfaceContainerLowest = Color(0xFF0B0F0A)
val DarkSurfaceContainerLow = Color(0xFF181D17)
val DarkSurfaceContainer = Color(0xFF1C211B)
val DarkSurfaceContainerHigh = Color(0xFF262B25)
val DarkSurfaceContainerHighest = Color(0xFF31362F)
