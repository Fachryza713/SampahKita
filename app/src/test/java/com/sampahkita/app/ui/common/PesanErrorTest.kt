package com.sampahkita.app.ui.common

import com.sampahkita.app.data.auth.AuthException
import com.sampahkita.app.data.repository.OperasiGagalException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Exception Firebase (FirebaseFirestoreException, FirebaseNetworkException) tidak bisa dibuat di
 * unit test JVM. PERMISSION_DENIED/UNAVAILABLE/NOT_FOUND diuji di emulator (lihat laporan fitur 21).
 */
class PesanErrorTest {

    @Test
    fun pesanUntukPenggunaDipakaiApaAdanya() {
        assertEquals("Tiket sudah dipakai", OperasiGagalException("Tiket sudah dipakai").toPesanIndonesia())
        assertEquals("Password lama salah", AuthException("Password lama salah").toPesanIndonesia())
        // Terbungkus exception lain tetap ditemukan lewat rantai cause.
        val terbungkus = RuntimeException("transaksi gagal", OperasiGagalException("Saldo nasabah tidak mencukupi"))
        assertEquals("Saldo nasabah tidak mencukupi", terbungkus.toPesanIndonesia())
    }

    @Test
    fun errorJaringanJadiPesanTanpaKoneksi() {
        assertEquals(PESAN_TANPA_KONEKSI, UnknownHostException("firestore.googleapis.com").toPesanIndonesia())
        assertEquals(PESAN_TANPA_KONEKSI, SocketTimeoutException().toPesanIndonesia())
        assertEquals(PESAN_TANPA_KONEKSI, IllegalStateException("x", UnknownHostException()).toPesanIndonesia())
    }

    @Test
    fun errorLainJadiPesanUmumTanpaDetailTeknis() {
        assertEquals(PESAN_UMUM, IllegalStateException("NullPointer di baris 42").toPesanIndonesia())
        assertEquals(PESAN_UMUM, RuntimeException().toPesanIndonesia())
    }
}
