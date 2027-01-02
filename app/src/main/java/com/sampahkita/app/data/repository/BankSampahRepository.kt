package com.sampahkita.app.data.repository

import com.sampahkita.app.data.lokasi.Koordinat
import com.sampahkita.app.data.lokasi.jarakKm
import com.sampahkita.app.data.model.BankSampah
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

// Sumber data Bank Sampah. Layar hanya mengenal interface ini, jadi bisa memakai Firestore atau data palsu.
interface BankSampahRepository {
    /**
     * Semua Bank Sampah (real-time). Urut dari yang terdekat jika lokasi HP tersedia;
     * jika tidak, urut nama A–Z dan [BankSampah.jarakKm] = null.
     */
    fun bankSampah(): Flow<List<BankSampah>>

    /**
     * Saklar "Tutup hari ini" (petugas, L-17). Security Rules hanya mengizinkan petugas mengubah
     * bank miliknya. [tanggal] = hari ini menurut HP; esok harinya saklar otomatis tidak berlaku.
     */
    suspend fun aturTutupHariIni(bankSampahId: String, tutup: Boolean, tanggal: LocalDate)
}

/** Ada [posisi]: hitung jarak di HP lalu urut terdekat. Tidak ada: urut nama A–Z tanpa jarak. */
fun urutkanBankSampah(list: List<BankSampah>, posisi: Koordinat?): List<BankSampah> =
    if (posisi == null) {
        list.map { it.copy(jarakKm = null) }.sortedBy { it.nama.lowercase() }
    } else {
        list.map { it.copy(jarakKm = jarakKm(posisi, it.lat, it.lng)) }.sortedBy { it.jarakKm }
    }
