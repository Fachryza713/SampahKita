package com.sampahkita.app.data.fake

import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.repository.TiketRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Menyimpan tiket di memori (hilang saat aplikasi ditutup). */
class FakeTiketRepository(
    private val sekarang: () -> LocalDateTime = { LocalDateTime.now() },
) : TiketRepository {

    private val semuaTiket = MutableStateFlow<List<TiketSetor>>(emptyList())

    /** Nomor urut kode tiket; mulai 11 agar tiket pertama = ...-0012 seperti contoh. */
    private var nomorUrut = 11

    override val tiketAktif: Flow<TiketSetor?> = semuaTiket.map { list ->
        list.lastOrNull { it.status == StatusTiket.MENUNGGU }
    }

    override suspend fun buatTiket(nasabahId: String, bankSampahId: String, items: List<ItemSetor>): TiketSetor {
        val waktu = sekarang()
        nomorUrut += 1
        val kode = "SK-${waktu.format(FORMAT_KODE)}-${nomorUrut.toString().padStart(4, '0')}"
        val tiket = TiketSetor(
            id = "tk-$nomorUrut",
            kodeQr = kode,
            bankSampahId = bankSampahId,
            items = items,
            status = StatusTiket.MENUNGGU,
            dibuat = waktu.format(FORMAT_WAKTU),
            nasabahId = nasabahId,
        )
        semuaTiket.update { it + tiket }
        return tiket
    }

    override suspend fun batalkan(tiketId: String) = ubahStatus(tiketId) { it.copy(status = StatusTiket.BATAL) }

    override suspend fun cariByKode(kode: String): TiketSetor? =
        semuaTiket.value.lastOrNull { it.kodeQr.equals(kode.trim(), ignoreCase = true) }

    override suspend fun selesaikan(tiketId: String, beratAktual: Map<String, Double>): TiketSetor? {
        ubahStatus(tiketId) { t ->
            t.copy(
                status = StatusTiket.SELESAI,
                items = t.items.map { it.copy(beratAktualKg = beratAktual[it.kategoriId] ?: it.perkiraanKg) },
            )
        }
        return semuaTiket.value.firstOrNull { it.id == tiketId }
    }

    private fun ubahStatus(tiketId: String, ubah: (TiketSetor) -> TiketSetor) {
        semuaTiket.update { list -> list.map { if (it.id == tiketId) ubah(it) else it } }
    }

    private companion object {
        val FORMAT_KODE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
        val FORMAT_WAKTU: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
