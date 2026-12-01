package com.sampahkita.app.data.fake

import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.repository.BankSampahRepository

class FakeBankSampahRepository : BankSampahRepository {
    override suspend fun getBankSampah(): List<BankSampah> =
        DummyData.bankSampah.sortedBy { it.jarakKm }
}
