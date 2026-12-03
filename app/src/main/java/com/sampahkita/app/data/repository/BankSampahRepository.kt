package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.BankSampah
import kotlinx.coroutines.flow.Flow

interface BankSampahRepository {
    /**
     * Semua Bank Sampah (real-time). Urut dari yang terdekat jika lokasi HP tersedia;
     * jika tidak, urut nama A–Z dan [BankSampah.jarakKm] = null.
     */
    fun bankSampah(): Flow<List<BankSampah>>
}
