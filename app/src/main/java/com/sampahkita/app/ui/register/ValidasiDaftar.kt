package com.sampahkita.app.ui.register

// Aturan validasi form Daftar. Semua fungsi mengembalikan null jika valid,
// atau pesan error yang siap tampil di bawah field.

// Karakter yang boleh dipakai di username dan bentuk email yang benar.
private val POLA_USERNAME = Regex("[a-z0-9._]+")
private val POLA_EMAIL = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
/** 08xxxxxxxxxx (10–14 digit) atau +628xxxxxxxxx (10–14 digit tanpa "+"). */
private val POLA_NO_HP = Regex("08\\d{8,12}|\\+628\\d{7,11}")

// Nama: wajib, 3-50 karakter.
fun validasiNama(nama: String): String? {
    val n = nama.trim()
    return when {
        n.isEmpty() -> "Nama lengkap wajib diisi"
        n.length !in 3..50 -> "Nama lengkap 3–50 karakter"
        else -> null
    }
}

/**
 * Username yang dipakai untuk cek & simpan: tanpa spasi di ujung, huruf kecil.
 * Huruf diubah satu per satu ([Char.lowercaseChar]) agar panjang teks tetap sama.
 */
fun normalisasiUsername(input: String): String = keHurufKecil(input.trim())

/** Huruf kecil per karakter; panjang teks tidak berubah (aman untuk VisualTransformation). */
fun keHurufKecil(teks: String): String = buildString(teks.length) { teks.forEach { append(it.lowercaseChar()) } }

// Username: wajib, 4-20 karakter, huruf kecil/angka/titik/underscore.
fun validasiUsername(username: String): String? = when {
    username.isEmpty() -> "Username wajib diisi"
    username.length !in 4..20 -> "Username 4–20 karakter"
    !POLA_USERNAME.matches(username) -> "Hanya huruf kecil, angka, titik, dan underscore"
    else -> null
}

// Email: wajib dan bentuknya harus benar.
fun validasiEmail(email: String): String? {
    val e = email.trim()
    return when {
        e.isEmpty() -> "Email wajib diisi"
        !POLA_EMAIL.matches(e) -> "Format email tidak valid"
        else -> null
    }
}

/** "0812-3456 7890" → "081234567890". */
fun normalisasiNoHp(noHp: String): String = noHp.filterNot { it.isWhitespace() || it == '-' }

// No. HP: wajib, diawali 08 atau +62.
fun validasiNoHp(noHp: String): String? {
    val n = normalisasiNoHp(noHp)
    return when {
        n.isEmpty() -> "No. HP wajib diisi"
        !POLA_NO_HP.matches(n) -> "Format 08xxxxxxxxxx atau +62..., 10–14 digit"
        else -> null
    }
}

// Password: minimal 8 karakter, berisi huruf dan angka.
fun validasiPassword(password: String): String? = when {
    password.isEmpty() -> "Password wajib diisi"
    password.length < 8 -> "Minimal 8 karakter"
    !password.any(Char::isLetter) || !password.any(Char::isDigit) -> "Harus berisi huruf dan angka"
    else -> null
}

// Konfirmasi harus sama dengan password.
fun validasiKonfirmasi(password: String, konfirmasi: String): String? = when {
    konfirmasi.isEmpty() -> "Ulangi password"
    konfirmasi != password -> "Password tidak sama"
    else -> null
}

// Tingkat kekuatan password dan teksnya.
enum class KekuatanPassword(val label: String) { LEMAH("Lemah"), SEDANG("Sedang"), KUAT("Kuat") }

/**
 * Lemah: belum memenuhi syarat minimal (8 karakter, huruf + angka).
 * Kuat: memenuhi syarat, ≥ 12 karakter, dan ada huruf besar+kecil atau simbol.
 * Sedang: di antaranya.
 */
fun kekuatanPassword(password: String): KekuatanPassword {
    if (validasiPassword(password) != null) return KekuatanPassword.LEMAH
    val campuranHuruf = password.any(Char::isUpperCase) && password.any(Char::isLowerCase)
    val adaSimbol = password.any { !it.isLetterOrDigit() }
    return if (password.length >= 12 && (campuranHuruf || adaSimbol)) KekuatanPassword.KUAT else KekuatanPassword.SEDANG
}
