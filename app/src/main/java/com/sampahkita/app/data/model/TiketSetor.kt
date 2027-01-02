package com.sampahkita.app.data.model

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// Perjalanan tiket: MENUNGGU dipindai, lalu SELESAI, BATAL, atau KEDALUWARSA.
enum class StatusTiket { MENUNGGU, SELESAI, BATAL, KEDALUWARSA }

// Satu jenis sampah di dalam tiket: perkiraan nasabah dan hasil timbangan petugas.
data class ItemSetor(
    val kategoriId: String,
    /** Perkiraan jumlah dalam satuan item ([satuan]: kg atau liter). */
    val perkiraanKg: Double,
    /** Jumlah hasil timbangan/takaran petugas dalam satuan item; null selama belum diisi. */
    val beratAktualKg: Double? = null,
    val satuan: SatuanSampah = satuanBawaan(kategoriId),
    /** Rupiah item ini saat setoran dikonfirmasi; null jika belum atau tidak tercatat. */
    val subtotal: Long? = null,
) {
    /** Jumlah aktual, atau perkiraan selama belum ditimbang. */
    val jumlah: Double get() = beratAktualKg ?: perkiraanKg
}

// Tiket setor nasabah yang ditampilkan sebagai QR dan dipindai petugas.
data class TiketSetor(
    val id: String,
    val kodeQr: String,
    val bankSampahId: String,
    val items: List<ItemSetor>,
    val status: StatusTiket,
    /** Format "yyyy-MM-dd HH:mm". */
    val dibuat: String,
    /** Nasabah pemilik tiket. */
    val nasabahId: String = "",
    val nasabahNama: String = "",
    /** Nilai setoran (Rp) setelah dikonfirmasi petugas; null selama belum SELESAI. */
    val total: Long? = null,
) {
    /** Total hasil timbangan petugas untuk item KG; 0 selama belum ditimbang. */
    val totalKgAktual: Double get() = totalAktual(SatuanSampah.KG)

    /** Total hasil takaran petugas untuk item LITER; 0 selama belum diukur. */
    val totalLiterAktual: Double get() = totalAktual(SatuanSampah.LITER)

    // Jumlahkan hasil timbangan untuk satu satuan saja, karena kg dan liter tidak boleh dicampur.
    private fun totalAktual(satuan: SatuanSampah): Double =
        items.filter { it.satuan == satuan }.sumOf { it.beratAktualKg ?: 0.0 }

    /** Tiket berlaku 24 jam sejak dibuat; format sama dengan [dibuat]. */
    val berlakuSampai: String
        get() = runCatching {
            LocalDateTime.parse(dibuat, FORMAT_WAKTU).plusHours(24).format(FORMAT_WAKTU)
        }.getOrDefault(dibuat)

    /** Status pada waktu [sekarang]: MENUNGGU yang sudah lewat [berlakuSampai] jadi KEDALUWARSA. */
    fun statusPada(sekarang: LocalDateTime): StatusTiket {
        if (status != StatusTiket.MENUNGGU) return status
        val batas = runCatching { LocalDateTime.parse(berlakuSampai, FORMAT_WAKTU) }.getOrNull() ?: return status
        return if (sekarang.isAfter(batas)) StatusTiket.KEDALUWARSA else status
    }

    // Format waktu yang dipakai semua data: "2026-11-18 10:15".
    private companion object {
        val FORMAT_WAKTU: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}

/** Hasil konfirmasi setoran oleh petugas. */
data class HasilSetoran(
    val kode: String,
    val namaNasabah: String,
    /** Hanya item KG. */
    val totalKg: Double,
    /** Nilai setoran (Rp). */
    val total: Long,
    /** Hanya item LITER. */
    val totalLiter: Double = 0.0,
)
