package com.sampahkita.app.ui.common

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.sampahkita.app.data.auth.AuthException
import com.sampahkita.app.data.repository.OperasiGagalException
import java.io.IOException

const val PESAN_TANPA_KONEKSI = "Tidak ada koneksi internet. Periksa jaringanmu lalu coba lagi."
const val PESAN_UMUM = "Terjadi kesalahan, coba lagi"

/**
 * Satu-satunya pemetaan exception → pesan ramah berbahasa Indonesia; dipakai semua ViewModel.
 * Pesan yang memang ditulis untuk pengguna ([OperasiGagalException], [AuthException], termasuk
 * pemetaan kode Firebase Auth di repository) dipakai apa adanya.
 */
fun Throwable.toPesanIndonesia(): String {
    val rantai = generateSequence(this) { it.cause }.take(10).toList()
    // Pesan yang memang ditulis untuk pengguna, mis. "Tiket sudah dipakai".
    rantai.firstOrNull { it is OperasiGagalException || it is AuthException }?.message?.let { return it }
    if (rantai.any { it is FirebaseNetworkException || it is IOException }) return PESAN_TANPA_KONEKSI
    if (rantai.any { it is FirebaseTooManyRequestsException }) {
        return "Terlalu banyak percobaan, coba lagi beberapa menit lagi"
    }
    val firestore = rantai.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    return when (firestore?.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
        -> PESAN_TANPA_KONEKSI
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Akses ditolak. Coba keluar lalu masuk lagi."
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> "Sesi berakhir, silakan masuk lagi."
        FirebaseFirestoreException.Code.NOT_FOUND -> "Data tidak ditemukan"
        FirebaseFirestoreException.Code.ALREADY_EXISTS -> "Data sudah ada"
        // Transaksi bentrok dengan perubahan lain yang terjadi bersamaan.
        FirebaseFirestoreException.Code.ABORTED -> "Data sedang diubah di tempat lain, coba lagi"
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> "Server sedang sibuk, coba lagi nanti"
        // Paling sering: indeks komposit di firestore.indexes.json belum di-deploy.
        FirebaseFirestoreException.Code.FAILED_PRECONDITION -> "Data belum siap di server (indeks Firestore belum dibuat)"
        else -> PESAN_UMUM
    }
}
