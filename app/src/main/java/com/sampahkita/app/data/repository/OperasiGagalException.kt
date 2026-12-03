package com.sampahkita.app.data.repository

/** Operasi ditolak karena aturan bisnis; [message] siap ditampilkan ke pengguna. */
class OperasiGagalException(message: String) : Exception(message)
