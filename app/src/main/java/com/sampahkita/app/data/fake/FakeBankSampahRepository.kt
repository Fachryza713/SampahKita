package com.sampahkita.app.data.fake

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.repository.BankSampahRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Jarak data palsu sudah tetap di [DummyData], jadi selalu urut terdekat. */
class FakeBankSampahRepository : BankSampahRepository {
    override fun bankSampah(): Flow<List<BankSampah>> =
        flowOf(DummyData.bankSampah.sortedBy { it.jarakKm })
}
