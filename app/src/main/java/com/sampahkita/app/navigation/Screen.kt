package com.sampahkita.app.navigation

import android.net.Uri

// Daftar semua halaman beserta alamatnya (route), supaya tidak ada alamat yang ditulis manual di tempat lain.
sealed class Screen(val route: String, val judul: String) {
    // Sebelum masuk akun
    data object Login : Screen("login", "Masuk")
    data object Register : Screen("register", "Daftar")
    data object LupaPassword : Screen("lupa_password", "Lupa Password")
    /** Akun Google baru: isi profil sebelum masuk penuh. */
    data object LengkapiProfil : Screen("lengkapi_profil", "Lengkapi Profil")

    // Nasabah
    data object Home : Screen("home", "Beranda")
    // Peta Bank Sampah, rute, dan status buka.
    data object Peta : Screen("peta", "Peta Bank Sampah")
    // Harga sampah hari ini dan simulasi pendapatan.
    data object Katalog : Screen("katalog", "Katalog Harga")
    // Buat tiket setor lalu tampilkan QR-nya. Bisa dibuka dengan bank/kategori yang sudah terpilih.
    data object TiketSetor : Screen("tiket_setor", "Setor Sampah") {
        const val ARG_BANK_SAMPAH_ID = "bankSampahId"
        const val ARG_ITEMS = "items"
        /** Buka Drop-Off Pass tiket ini (dari Beranda / Buku Tabungan). */
        const val ARG_TIKET_ID = "tiketId"

        /** Pola route dengan argumen opsional; "tiket_setor" saja tetap cocok. */
        val routePattern =
            "$route?$ARG_BANK_SAMPAH_ID={$ARG_BANK_SAMPAH_ID}&$ARG_ITEMS={$ARG_ITEMS}&$ARG_TIKET_ID={$ARG_TIKET_ID}"

        /** @param items kategoriId → perkiraan jumlah dalam satuan kategori. */
        fun createRoute(
            bankSampahId: String? = null,
            items: Map<String, Double> = emptyMap(),
            tiketId: String? = null,
        ): String {
            val query = buildList {
                bankSampahId?.let { add("$ARG_BANK_SAMPAH_ID=${Uri.encode(it)}") }
                if (items.isNotEmpty()) add("$ARG_ITEMS=${Uri.encode(encodeItems(items))}")
                tiketId?.let { add("$ARG_TIKET_ID=${Uri.encode(it)}") }
            }
            return if (query.isEmpty()) route else route + "?" + query.joinToString("&")
        }

        /** {"k-01": 1.5, "k-02": 2.0} → "k-01:1.5,k-02:2.0". */
        fun encodeItems(items: Map<String, Double>): String =
            items.entries.joinToString(",") { "${it.key}:${it.value}" }

        // Kebalikan [encodeItems]; bagian yang formatnya salah dilewati.
        fun decodeItems(teks: String?): Map<String, Double> =
            teks.orEmpty().split(',').mapNotNull { bagian ->
                val (id, jumlah) = bagian.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                jumlah.toDoubleOrNull()?.let { id to it }
            }.toMap()
    }
    // Buku Tabungan: saldo dan riwayat transaksi.
    data object Tabungan : Screen("tabungan", "Buku Tabungan") {
        const val ARG_TRANSAKSI_ID = "transaksiId"
        const val ARG_TIKET_ID = "tiketId"

        /** Argumen opsional untuk langsung membuka detail transaksi (dari notifikasi). */
        val routePattern = "$route?$ARG_TRANSAKSI_ID={$ARG_TRANSAKSI_ID}&$ARG_TIKET_ID={$ARG_TIKET_ID}"

        // Alamat Buku Tabungan yang langsung membuka satu transaksi.
        fun createRoute(transaksiId: String? = null, tiketId: String? = null): String {
            val query = buildList {
                transaksiId?.let { add("$ARG_TRANSAKSI_ID=${Uri.encode(it)}") }
                tiketId?.let { add("$ARG_TIKET_ID=${Uri.encode(it)}") }
            }
            return if (query.isEmpty()) route else route + "?" + query.joinToString("&")
        }
    }
    data object Pencairan : Screen("pencairan", "Pencairan Saldo")
    data object Rekap : Screen("rekap", "Rekap Setoran")

    // Bersama
    data object Profil : Screen("profil", "Profil")
    data object EditProfil : Screen("edit_profil", "Edit Profil")
    data object UbahPassword : Screen("ubah_password", "Ubah Password")
    data object Notifikasi : Screen("notifikasi", "Notifikasi")

    // Petugas
    data object HomePetugas : Screen("home_petugas", "Beranda Petugas")
    data object Scan : Screen("scan", "Scan QR")
    data object KelolaKatalog : Screen("kelola_katalog", "Kelola Katalog")
    data object ValidasiPencairan : Screen("validasi_pencairan", "Validasi Pencairan")
    data object RekapPetugas : Screen("rekap_petugas", "Rekap Setoran Unit")
}
