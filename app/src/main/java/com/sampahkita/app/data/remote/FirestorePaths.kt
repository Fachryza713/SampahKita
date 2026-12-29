package com.sampahkita.app.data.remote

/**
 * Nama koleksi Firestore. Struktur lengkap dan hak akses ada di `firestore.rules` (root proyek).
 *
 * ```
 * users/{uid}                    → UserDto
 *   └─ notifikasi/{notifId}      → NotifikasiDto
 * usernames/{username}           → UsernameDto (id = username huruf kecil)
 * fotoProfil/{uid}               → FotoProfilDto (bytes JPEG ≤ 200 KB)
 * kategori/{kategoriId}          → KategoriDto
 * bankSampah/{bankId}            → BankSampahDto
 *   └─ harga/{kategoriId}        → HargaDto
 * tiket/{tiketId}                → TiketDto
 * transaksi/{transaksiId}        → TransaksiDto
 * ```
 */
object FirestorePaths {
    const val USERS = "users"
    const val NOTIFIKASI = "notifikasi"
    const val USERNAMES = "usernames"
    const val KATEGORI = "kategori"
    const val BANK_SAMPAH = "bankSampah"
    const val HARGA = "harga"
    const val TIKET = "tiket"
    const val TRANSAKSI = "transaksi"
    const val FOTO_PROFIL = "fotoProfil"

    fun user(uid: String) = "$USERS/$uid"
    fun notifikasi(uid: String) = "$USERS/$uid/$NOTIFIKASI"
    fun username(username: String) = "$USERNAMES/${username.lowercase()}"
    fun harga(bankId: String) = "$BANK_SAMPAH/$bankId/$HARGA"
}

/**
 * Nama field untuk query dan update parsial. Harus sama persis dengan nama properti di DTO.
 *
 * Ingat Security Rules: query daftar milik nasabah WAJIB memakai
 * `whereEqualTo(Field.NASABAH_ID / Field.USER_ID, uid)`, kalau tidak ditolak PERMISSION_DENIED.
 */
object Field {
    // Umum
    const val NAMA = "nama"
    const val CREATED_AT = "createdAt"
    const val UPDATED_AT = "updatedAt"
    const val STATUS = "status"
    const val BANK_SAMPAH_ID = "bankSampahId"
    const val PETUGAS_ID = "petugasId"

    // users
    const val USERNAME = "username"
    const val EMAIL = "email"
    const val NO_HP = "noHp"
    const val ROLE = "role"
    const val SALDO = "saldo"
    const val TOTAL_KG = "totalKg"
    const val TOTAL_LITER = "totalLiter"
    const val FCM_TOKEN = "fcmToken"
    const val FOTO_VERSI = "fotoVersi"

    // fotoProfil
    const val FOTO = "foto"

    // users/{uid}/notifikasi
    const val JUDUL = "judul"
    const val ISI = "isi"
    const val TIPE = "tipe"
    const val REF_ID = "refId"
    const val DIBACA = "dibaca"

    // usernames
    const val UID = "uid"

    // kategori
    const val IKON = "ikon"
    const val URUTAN = "urutan"

    // bankSampah (+ harga)
    const val ALAMAT = "alamat"
    const val LAT = "lat"
    const val LNG = "lng"
    const val JAM_OPERASIONAL = "jamOperasional"
    const val JAM_PERKIRAAN = "jamPerkiraan"
    const val TUTUP_HARI_INI = "tutupHariIni"
    const val TUTUP_TANGGAL = "tutupTanggal"
    const val KONTAK = "kontak"
    const val PETUGAS_IDS = "petugasIds"
    const val HARGA_PER_KG = "hargaPerKg"
    const val UPDATED_BY = "updatedBy"

    // tiket
    const val KODE = "kode"
    const val NASABAH_ID = "nasabahId"
    const val NASABAH_NAMA = "nasabahNama"
    const val ITEMS = "items"
    const val ESTIMASI_TOTAL = "estimasiTotal"
    const val TOTAL = "total"
    const val EXPIRES_AT = "expiresAt"
    const val SELESAI_AT = "selesaiAt"

    // transaksi
    const val USER_ID = "userId"
    const val USER_NAMA = "userNama"
    const val PETUGAS_NAMA = "petugasNama"
    const val JENIS = "jenis"
    const val NOMINAL = "nominal"
    const val KETERANGAN = "keterangan"
    const val TIKET_ID = "tiketId"
    const val ALASAN_TOLAK = "alasanTolak"
}
