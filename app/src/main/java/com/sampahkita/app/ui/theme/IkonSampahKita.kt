package com.sampahkita.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Ikon khas SampahKita: garis setebal 1,8 dengan ujung membulat dan aksen daun yang bentuknya sama
 * dengan logo Daun Kardus. Kanvas 24 x 24, dipakai seperti ikon Material lewat Icon(...) sehingga
 * warnanya mengikuti tint.
 *
 * Tanpa akhiran = bergaris (tab biasa, tombol, kartu). Akhiran Isi = terisi (tab yang aktif).
 */
object IkonSampahKita {

    /** Rumah dengan daun. */
    val Beranda: ImageVector by lazy {
        ikon(
            nama = "SampahKita.Beranda",
            garis = listOf(
                "M4.2 10.9L10.7 5.1a2 2 0 0 1 2.6 0L19.8 10.9V17.8a2.2 2.2 0 0 1 -2.2 2.2H6.4a2.2 2.2 0 0 1 -2.2 -2.2Z",
            ),
            isi = listOf(
                "M9 16.6V14.8A4.2 4.2 0 0 1 13.2 10.6H15V12.4A4.2 4.2 0 0 1 10.8 16.6Z",
            ),
        )
    }

    val BerandaIsi: ImageVector by lazy {
        ikon(
            nama = "SampahKita.BerandaIsi",
            isi = listOf(
                "M3.3 10.5L10.1 4.4a2.9 2.9 0 0 1 3.8 0L20.7 10.5V17.8a3.1 3.1 0 0 1 -3.1 3.1H6.4a3.1 3.1 0 0 1 -3.1 -3.1ZM8.8 16.8V14.9A4.5 4.5 0 0 1 13.3 10.4H15.2V12.3A4.5 4.5 0 0 1 10.7 16.8Z",
            ),
        )
    }

    /** Pin lokasi dengan daun. */
    val Peta: ImageVector by lazy {
        ikon(
            nama = "SampahKita.Peta",
            garis = listOf(
                "M12 21C9.6 18 5 14.4 5 10a7 7 0 0 1 14 0C19 14.4 14.4 18 12 21Z",
            ),
            isi = listOf(
                "M9.3 12.7V11.1A3.8 3.8 0 0 1 13.1 7.3H14.7V8.9A3.8 3.8 0 0 1 10.9 12.7Z",
            ),
        )
    }

    val PetaIsi: ImageVector by lazy {
        ikon(
            nama = "SampahKita.PetaIsi",
            isi = listOf(
                "M12 22.3C9 18.8 4.1 15 4.1 10a7.9 7.9 0 0 1 15.8 0C19.9 15 15 18.8 12 22.3ZM9 13V11.2A4.2 4.2 0 0 1 13.2 7H15V8.8A4.2 4.2 0 0 1 10.8 13Z",
            ),
        )
    }

    /** Kode QR tiga kotak; sudut keempatnya daun. */
    val Setor: ImageVector by lazy {
        ikon(
            nama = "SampahKita.Setor",
            garis = listOf(
                "M5.8 4h2.8a1.8 1.8 0 0 1 1.8 1.8v2.8a1.8 1.8 0 0 1 -1.8 1.8h-2.8a1.8 1.8 0 0 1 -1.8 -1.8v-2.8a1.8 1.8 0 0 1 1.8 -1.8Z",
                "M15.4 4h2.8a1.8 1.8 0 0 1 1.8 1.8v2.8a1.8 1.8 0 0 1 -1.8 1.8h-2.8a1.8 1.8 0 0 1 -1.8 -1.8v-2.8a1.8 1.8 0 0 1 1.8 -1.8Z",
                "M5.8 13.6h2.8a1.8 1.8 0 0 1 1.8 1.8v2.8a1.8 1.8 0 0 1 -1.8 1.8h-2.8a1.8 1.8 0 0 1 -1.8 -1.8v-2.8a1.8 1.8 0 0 1 1.8 -1.8Z",
            ),
            isi = listOf(
                "M12.9 20.9V18.5A5.6 5.6 0 0 1 18.5 12.9H20.9V15.3A5.6 5.6 0 0 1 15.3 20.9Z",
            ),
        )
    }

    val SetorIsi: ImageVector by lazy {
        ikon(
            nama = "SampahKita.SetorIsi",
            isi = listOf(
                "M5.5 3.1h3.4a2.4 2.4 0 0 1 2.4 2.4v3.4a2.4 2.4 0 0 1 -2.4 2.4h-3.4a2.4 2.4 0 0 1 -2.4 -2.4v-3.4a2.4 2.4 0 0 1 2.4 -2.4ZM6.7 6h1a0.7 0.7 0 0 1 0.7 0.7v1a0.7 0.7 0 0 1 -0.7 0.7h-1a0.7 0.7 0 0 1 -0.7 -0.7v-1a0.7 0.7 0 0 1 0.7 -0.7Z",
                "M15.1 3.1h3.4a2.4 2.4 0 0 1 2.4 2.4v3.4a2.4 2.4 0 0 1 -2.4 2.4h-3.4a2.4 2.4 0 0 1 -2.4 -2.4v-3.4a2.4 2.4 0 0 1 2.4 -2.4ZM16.3 6h1a0.7 0.7 0 0 1 0.7 0.7v1a0.7 0.7 0 0 1 -0.7 0.7h-1a0.7 0.7 0 0 1 -0.7 -0.7v-1a0.7 0.7 0 0 1 0.7 -0.7Z",
                "M5.5 12.7h3.4a2.4 2.4 0 0 1 2.4 2.4v3.4a2.4 2.4 0 0 1 -2.4 2.4h-3.4a2.4 2.4 0 0 1 -2.4 -2.4v-3.4a2.4 2.4 0 0 1 2.4 -2.4ZM6.7 15.6h1a0.7 0.7 0 0 1 0.7 0.7v1a0.7 0.7 0 0 1 -0.7 0.7h-1a0.7 0.7 0 0 1 -0.7 -0.7v-1a0.7 0.7 0 0 1 0.7 -0.7Z",
                "M12.7 20.9V18.5A5.8 5.8 0 0 1 18.5 12.7H20.9V15.1A5.8 5.8 0 0 1 15.1 20.9Z",
            ),
        )
    }

    /** Dompet, kancingnya daun. */
    val Tabungan: ImageVector by lazy {
        ikon(
            nama = "SampahKita.Tabungan",
            garis = listOf(
                "M6.2 6H16.4a2.4 2.4 0 0 1 2.4 2.4V9.4M6.2 6a2.2 2.2 0 0 0 -2.2 2.2V17.4a2.6 2.6 0 0 0 2.6 2.6H17.4a2.6 2.6 0 0 0 2.6 -2.6V12a2.6 2.6 0 0 0 -2.6 -2.6H6.2",
            ),
            isi = listOf(
                "M12.6 17.2V15.6A3.6 3.6 0 0 1 16.2 12H17.8V13.6A3.6 3.6 0 0 1 14.2 17.2Z",
            ),
        )
    }

    val TabunganIsi: ImageVector by lazy {
        ikon(
            nama = "SampahKita.TabunganIsi",
            isi = listOf(
                "M6.4 4.9H16.3a3.2 3.2 0 0 1 3.2 3.2V8.5H7a0.9 0.9 0 0 0 0 1.8H17.6A3.3 3.3 0 0 1 20.9 13.6V17.6a3.3 3.3 0 0 1 -3.3 3.3H6.6a3.5 3.5 0 0 1 -3.5 -3.5V8.2a3.3 3.3 0 0 1 3.3 -3.3ZM12.6 18V16.3A3.7 3.7 0 0 1 16.3 12.6H18V14.3A3.7 3.7 0 0 1 14.3 18Z",
            ),
        )
    }

    /** Bingkai pindai dengan daun di tengah. */
    val Scan: ImageVector by lazy {
        ikon(
            nama = "SampahKita.Scan",
            garis = listOf(
                "M4 8.6V6.2A2.2 2.2 0 0 1 6.2 4H8.6M15.4 4H17.8A2.2 2.2 0 0 1 20 6.2V8.6M20 15.4V17.8A2.2 2.2 0 0 1 17.8 20H15.4M8.6 20H6.2A2.2 2.2 0 0 1 4 17.8V15.4",
            ),
            isi = listOf(
                "M8.4 15.6V13.4A5 5 0 0 1 13.4 8.4H15.6V10.6A5 5 0 0 1 10.6 15.6Z",
            ),
        )
    }

    val ScanIsi: ImageVector by lazy {
        ikon(
            nama = "SampahKita.ScanIsi",
            garis = listOf(
                "M4 8.6V6.2A2.2 2.2 0 0 1 6.2 4H8.6M15.4 4H17.8A2.2 2.2 0 0 1 20 6.2V8.6M20 15.4V17.8A2.2 2.2 0 0 1 17.8 20H15.4M8.6 20H6.2A2.2 2.2 0 0 1 4 17.8V15.4",
            ),
            isi = listOf(
                "M7.7 16.3V13.7A6 6 0 0 1 13.7 7.7H16.3V10.3A6 6 0 0 1 10.3 16.3Z",
            ),
        )
    }

    /** Label harga dengan daun. */
    val Katalog: ImageVector by lazy {
        ikon(
            nama = "SampahKita.Katalog",
            garis = listOf(
                "M11.4 4H17.8A2.2 2.2 0 0 1 20 6.2V12.6A2.2 2.2 0 0 1 19.35 14.15L14.1 19.4A2.2 2.2 0 0 1 11 19.4L4.6 13A2.2 2.2 0 0 1 4.6 9.9L9.85 4.65A2.2 2.2 0 0 1 11.4 4Z",
            ),
            isi = listOf(
                "M8.9 15.2V13.6A3.8 3.8 0 0 1 12.7 9.8H14.3V11.4A3.8 3.8 0 0 1 10.5 15.2Z",
                "M15.05 7.8a1.15 1.15 0 1 0 2.3 0a1.15 1.15 0 1 0 -2.3 0Z",
            ),
        )
    }

    val KatalogIsi: ImageVector by lazy {
        ikon(
            nama = "SampahKita.KatalogIsi",
            isi = listOf(
                "M11.2 3.1H17.8A3.1 3.1 0 0 1 20.9 6.2V12.8A3.1 3.1 0 0 1 20 15L14.75 20.2A3.1 3.1 0 0 1 10.35 20.2L3.8 13.65A3.1 3.1 0 0 1 3.8 9.25L9 4A3.1 3.1 0 0 1 11.2 3.1ZM8.7 15.5V13.7A4 4 0 0 1 12.7 9.7H14.5V11.5A4 4 0 0 1 10.5 15.5ZM15 7.7a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0Z",
            ),
        )
    }

    /** Uang kertas dengan daun. */
    val Pencairan: ImageVector by lazy {
        ikon(
            nama = "SampahKita.Pencairan",
            garis = listOf(
                "M5.8 6.2H18.2A2.4 2.4 0 0 1 20.6 8.6V15.4A2.4 2.4 0 0 1 18.2 17.8H5.8A2.4 2.4 0 0 1 3.4 15.4V8.6A2.4 2.4 0 0 1 5.8 6.2Z",
            ),
            isi = listOf(
                "M9.2 14.8V13.1A3.9 3.9 0 0 1 13.1 9.2H14.8V10.9A3.9 3.9 0 0 1 10.9 14.8Z",
                "M5.75 12a0.95 0.95 0 1 0 1.9 0a0.95 0.95 0 1 0 -1.9 0Z",
                "M16.35 12a0.95 0.95 0 1 0 1.9 0a0.95 0.95 0 1 0 -1.9 0Z",
            ),
        )
    }

    val PencairanIsi: ImageVector by lazy {
        ikon(
            nama = "SampahKita.PencairanIsi",
            isi = listOf(
                "M5.8 5.3H18.2A3.3 3.3 0 0 1 21.5 8.6V15.4A3.3 3.3 0 0 1 18.2 18.7H5.8A3.3 3.3 0 0 1 2.5 15.4V8.6A3.3 3.3 0 0 1 5.8 5.3ZM8.9 15.1V13.2A4.3 4.3 0 0 1 13.2 8.9H15.1V10.8A4.3 4.3 0 0 1 10.8 15.1ZM5.2 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0ZM16.8 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0Z",
            ),
        )
    }

    /** Orang, sengaja tanpa daun. */
    val Profil: ImageVector by lazy {
        ikon(
            nama = "SampahKita.Profil",
            garis = listOf(
                "M8.3 7.9a3.7 3.7 0 1 0 7.4 0a3.7 3.7 0 1 0 -7.4 0Z",
                "M5 20C5 16.4 8 14.2 12 14.2S19 16.4 19 20",
            ),
        )
    }

    val ProfilIsi: ImageVector by lazy {
        ikon(
            nama = "SampahKita.ProfilIsi",
            isi = listOf(
                "M7.6 7.8a4.4 4.4 0 1 0 8.8 0a4.4 4.4 0 1 0 -8.8 0Z",
                "M4.2 20.2C4.2 15.9 7.6 13.4 12 13.4S19.8 15.9 19.8 20.2a0.8 0.8 0 0 1 -0.8 0.8H5a0.8 0.8 0 0 1 -0.8 -0.8Z",
            ),
        )
    }
}

/** [isi] memakai aturan genap-ganjil, jadi bentuk di dalam bentuk menjadi lubang. */
private fun ikon(
    nama: String,
    garis: List<String> = emptyList(),
    isi: List<String> = emptyList(),
): ImageVector = ImageVector.Builder(
    name = nama,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    garis.forEach { data ->
        addPath(
            pathData = addPathNodes(data),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    isi.forEach { data ->
        addPath(
            pathData = addPathNodes(data),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black),
        )
    }
}.build()
