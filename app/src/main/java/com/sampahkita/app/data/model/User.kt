package com.sampahkita.app.data.model

// Peran akun: menentukan beranda dan menu bawah yang tampil.
enum class Role { NASABAH, PETUGAS }

// Profil pengguna beserta saldo dan total sampah yang sudah disetor.
data class User(
    val id: String,
    val nama: String,
    val username: String,
    val email: String,
    val role: Role,
    val saldo: Long,
    /** Total setoran item KG; minyak jelantah ada di [totalLiter]. */
    val totalKg: Double,
    /** Unit Bank Sampah tempat petugas bertugas (null untuk nasabah). */
    val bankSampahId: String? = null,
    /** Mis. "081234567890"; kosong jika belum diisi (akun lama/dibuat lewat Console). */
    val noHp: String = "",
    /**
     * Penanda ada foto profil (epoch ms saat terakhir diganti), sekaligus kunci cache foto.
     * null = belum punya foto, tampilkan avatar inisial. Fotonya sendiri ada di `fotoProfil/{uid}`.
     */
    val fotoVersi: Long? = null,
    /** Total setoran item LITER; tidak pernah dijumlahkan dengan [totalKg]. */
    val totalLiter: Double = 0.0,
)
