package com.sampahkita.app.data.model

// SETOR menambah saldo, PENCAIRAN mengurangi saldo.
enum class JenisTransaksi { SETOR, PENCAIRAN }

// Status transaksi beserta teks yang tampil di aplikasi.
enum class StatusTransaksi(val label: String) {
    BERHASIL("Berhasil"),
    MENUNGGU_VALIDASI("Menunggu Validasi"),
    DITOLAK("Ditolak"),
}

// Satu baris riwayat di Buku Tabungan: setoran atau pencairan.
data class Transaksi(
    val id: String,
    val jenis: JenisTransaksi,
    val nominal: Long,
    val keterangan: String,
    /** Format "yyyy-MM-dd HH:mm". */
    val tanggal: String,
    val status: StatusTransaksi,
    /** Rincian jumlah per kategori (hanya untuk SETOR; jumlah ada di [ItemSetor.beratAktualKg]). */
    val rincian: List<ItemSetor> = emptyList(),
    /** Nama petugas yang memproses, jika sudah diproses. */
    val petugas: String? = null,
    val bankSampahId: String? = null,
    /** Nasabah pemilik transaksi. */
    val nasabahId: String = "",
    val nasabahNama: String = "",
    /** Diisi petugas saat pencairan ditolak. */
    val alasanDitolak: String? = null,
    /** Khusus SETOR: tiket asal setoran. */
    val tiketId: String? = null,
)
