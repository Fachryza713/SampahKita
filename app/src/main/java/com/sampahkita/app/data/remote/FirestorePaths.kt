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
    // Nama koleksi; ditulis sekali di sini supaya tidak salah ketik di file lain.
    const val USERS = "users"
    const val NOTIFIKASI = "notifikasi"
    const val USERNAMES = "usernames"
    const val KATEGORI = "kategori"
    const val BANK_SAMPAH = "bankSampah"
    const val HARGA = "harga"
    const val TIKET = "tiket"
    const val TRANSAKSI = "transaksi"
    const val FOTO_PROFIL = "fotoProfil"

    // Alamat kotak masuk notifikasi satu pengguna.
    fun notifikasi(uid: String) = "$USERS/$uid/$NOTIFIKASI"

    // Alamat dokumen penanda bahwa sebuah username sudah dipakai.
    fun username(username: String) = "$USERNAMES/${username.lowercase()}"

    // Alamat daftar harga milik satu Bank Sampah.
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
    const val NO_HP = "noHp"
    const val SALDO = "saldo"
    const val TOTAL_KG = "totalKg"
    const val TOTAL_LITER = "totalLiter"
    const val FCM_TOKEN = "fcmToken"
    const val FOTO_VERSI = "fotoVersi"

    // fotoProfil
    const val FOTO = "foto"

    // users/{uid}/notifikasi
    const val DIBACA = "dibaca"

    // usernames
    const val UID = "uid"

    // kategori
    const val URUTAN = "urutan"

    // bankSampah (+ harga)
    const val TUTUP_HARI_INI = "tutupHariIni"
    const val TUTUP_TANGGAL = "tutupTanggal"

    // tiket
    const val NASABAH_ID = "nasabahId"
    const val ITEMS = "items"
    const val TOTAL = "total"
    const val SELESAI_AT = "selesaiAt"

    // transaksi
    const val USER_ID = "userId"
    const val PETUGAS_NAMA = "petugasNama"
    const val JENIS = "jenis"
    const val TIKET_ID = "tiketId"
    const val ALASAN_TOLAK = "alasanTolak"
}
