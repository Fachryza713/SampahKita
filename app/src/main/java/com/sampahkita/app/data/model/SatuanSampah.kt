package com.sampahkita.app.data.model

/**
 * Satuan jumlah dan harga satu kategori. Kg dan liter tidak pernah dijumlahkan.
 * Di Firestore disimpan sebagai [name] ("KG" / "LITER").
 */
enum class SatuanSampah(val label: String) { KG("kg"), LITER("L") }

/** Minyak Jelantah: satu-satunya kategori yang diukur dalam liter. */
const val ID_MINYAK_JELANTAH = "k-06"

/** Satuan kategori yang dokumennya belum punya field `satuan`. */
fun satuanBawaan(kategoriId: String): SatuanSampah =
    if (kategoriId == ID_MINYAK_JELANTAH) SatuanSampah.LITER else SatuanSampah.KG
