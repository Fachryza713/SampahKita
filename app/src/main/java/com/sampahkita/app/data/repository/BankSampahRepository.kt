package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.BankSampah

interface BankSampahRepository {
    /** Semua Bank Sampah, urut dari yang terdekat. */
    suspend fun getBankSampah(): List<BankSampah>
}
