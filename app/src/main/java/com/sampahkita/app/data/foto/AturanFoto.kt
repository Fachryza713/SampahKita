package com.sampahkita.app.data.foto

/*
 * Aturan foto profil yang tidak butuh Android (bisa diuji unit test JVM).
 * Pengolahan gambarnya sendiri ada di [PengolahFotoProfil].
 */

/** File asli dari galeri/kamera maksimal 15 MB. */
const val MAKS_UKURAN_ASLI_BYTE = 15L * 1024 * 1024

/** Hasil JPEG yang disimpan di Firestore maksimal 200 KB (Security Rules menolak > 300 KB). */
const val MAKS_UKURAN_HASIL_BYTE = 200 * 1024

/** Sisi persegi hasil, dicoba berurutan sampai ukuran JPEG ≤ [MAKS_UKURAN_HASIL_BYTE]. */
val SISI_HASIL = listOf(512, 384, 256)

/** Kualitas JPEG per sisi, diturunkan bertahap sampai 50. */
val KUALITAS_JPEG = listOf(80, 70, 60, 50)

/** ImageDecoder (dan decoding HEIC/HEIF) baru ada di Android 9 / API 28. */
const val API_IMAGE_DECODER = 28

const val PESAN_FORMAT_TIDAK_DIDUKUNG = "Format tidak didukung. Gunakan PNG, JPG, atau HEIC."
const val PESAN_FOTO_TERLALU_BESAR = "Ukuran foto maksimal 15 MB."
const val PESAN_HEIC_BUTUH_ANDROID_9 = "Foto HEIC butuh Android 9 atau lebih baru. Gunakan JPG atau PNG."
const val PESAN_FOTO_RUSAK = "Foto tidak bisa dibaca, coba foto lain."

/** Foto ditolak; [message] siap ditampilkan ke user. */
class FotoTidakValidException(pesan: String) : Exception(pesan)

// Format foto yang boleh dipilih sebagai foto profil.
enum class FormatFoto { PNG, JPEG, HEIF }

/** MIME dari `contentResolver.getType()` → format yang diterima; null untuk GIF, WebP, dll. */
fun formatDariMime(mime: String?): FormatFoto? = when (mime?.trim()?.lowercase()) {
    "image/png" -> FormatFoto.PNG
    // "image/jpg" bukan MIME resmi, tapi dipakai beberapa aplikasi galeri.
    "image/jpeg", "image/jpg" -> FormatFoto.JPEG
    "image/heic", "image/heif" -> FormatFoto.HEIF
    else -> null
}

/**
 * Cek foto asli sebelum di-decode.
 * @param ukuranByte null jika ukuran file tidak diketahui (tetap diproses dengan downsampling).
 * @throws FotoTidakValidException dengan pesan untuk user.
 */
fun periksaFotoAsli(mime: String?, ukuranByte: Long?, sdkInt: Int): FormatFoto {
    val format = formatDariMime(mime) ?: throw FotoTidakValidException(PESAN_FORMAT_TIDAK_DIDUKUNG)
    if (ukuranByte != null && ukuranByte > MAKS_UKURAN_ASLI_BYTE) throw FotoTidakValidException(PESAN_FOTO_TERLALU_BESAR)
    if (format == FormatFoto.HEIF && sdkInt < API_IMAGE_DECODER) throw FotoTidakValidException(PESAN_HEIC_BUTUH_ANDROID_9)
    return format
}

/**
 * inSampleSize (pangkat 2) terbesar yang sisi pendek hasil decode-nya masih ≥ [sisiTarget],
 * agar foto 12 MP tidak dimuat penuh ke memori. Rotasi tidak berpengaruh (sisi pendek tetap).
 */
fun hitungSampleSize(lebar: Int, tinggi: Int, sisiTarget: Int = SISI_HASIL.first()): Int {
    val pendek = minOf(lebar, tinggi)
    var sample = 1
    while (pendek / (sample * 2) >= sisiTarget) sample *= 2
    return sample
}

/**
 * Kompres sampai ≤ [MAKS_UKURAN_HASIL_BYTE]: 512 px kualitas 80 → 70 → 60 → 50, lalu 384 px
 * (mulai lagi dari 80), lalu 256 px sebagai jaring pengaman.
 * @param encode (sisi px, kualitas) → bytes JPEG.
 */
fun kompresBertahap(encode: (sisi: Int, kualitas: Int) -> ByteArray): ByteArray {
    for (sisi in SISI_HASIL) {
        for (kualitas in KUALITAS_JPEG) {
            val hasil = encode(sisi, kualitas)
            if (hasil.size <= MAKS_UKURAN_HASIL_BYTE) return hasil
        }
    }
    throw FotoTidakValidException(PESAN_FOTO_RUSAK)
}
