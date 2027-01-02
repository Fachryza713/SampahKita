package com.sampahkita.app.data.model

// Jenis notifikasi; menentukan ikon dan halaman yang dibuka saat diketuk.
enum class TipeNotifikasi { SETOR, PENCAIRAN, TIKET, INFO }

// Satu notifikasi di kotak masuk pengguna.
data class Notifikasi(
    val id: String,
    val judul: String,
    val isi: String,
    val tipe: TipeNotifikasi,
    /** Id tiket/transaksi terkait, jika ada. */
    val refId: String?,
    val dibaca: Boolean,
    /** Format "yyyy-MM-dd HH:mm". */
    val dibuat: String,
)
