package com.sampahkita.app.util

import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.repository.POLA_KODE_TIKET

/*
 * Isi QR tiket setor: "sampahkita://tiket/{tiketId}?k={kode}".
 * Hanya id dokumen dan kode tiket; tanpa nama, nominal, atau saldo. Data tiket tetap dibaca petugas
 * dari Firestore (Security Rules: hanya pemilik tiket dan petugas yang boleh membaca).
 */

/** Isi QR yang sudah dibaca dan valid. */
data class TiketQr(val tiketId: String, val kode: String)

// Awalan khusus SampahKita, supaya QR lain bisa dikenali dan ditolak.
private const val AWALAN_QR = "sampahkita://tiket/"

/**
 * Skema & host tidak peka huruf besar/kecil (sebagian aplikasi QR menulisnya kapital).
 * tiketId: huruf, angka, "-" atau "_" (id dokumen Firestore; tidak boleh berisi "/").
 */
private val POLA_ISI_QR = Regex("""(?i:sampahkita://tiket/)([A-Za-z0-9_-]{1,64})\?k=([A-Za-z0-9-]{1,32})""")

// Isi QR untuk satu tiket.
fun buatIsiQr(tiket: TiketSetor): String = buatIsiQr(tiket.id, tiket.kodeQr)

// Susun teks QR dari id dokumen dan kode tiket.
fun buatIsiQr(tiketId: String, kode: String): String = "$AWALAN_QR$tiketId?k=$kode"

/** Teks hasil pindai → [TiketQr]; null jika bukan QR tiket SampahKita. */
fun bacaIsiQr(teks: String): TiketQr? {
    val cocok = POLA_ISI_QR.matchEntire(teks.trim()) ?: return null
    val (tiketId, kode) = cocok.destructured
    val kodeBesar = kode.uppercase()
    if (!POLA_KODE_TIKET.matches(kodeBesar)) return null
    return TiketQr(tiketId = tiketId, kode = kodeBesar)
}
