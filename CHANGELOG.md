# Catatan Rilis SampahKita

Setiap rilis baru: naikkan `versionCode` (wajib, agar bisa menimpa versi lama) dan `versionName` di
`app/build.gradle.kts`, lalu tambahkan bagian baru di atas.

## 1.0 (15 Desember 2026)

Rilis pertama.

### Nasabah
- Masuk dan daftar dengan email + password atau akun Google; lupa password dan ubah password.
- Beranda: saldo tabungan, total kg daur ulang, harga hari ini, dan Bank Sampah terdekat.
- Peta Bank Sampah (OpenStreetMap): jarak, status buka/tutup sesuai jam operasional per hari,
  rute ke lokasi, filter Terdekat dan Buka Sekarang.
- Katalog harga per Bank Sampah dan simulasi pendapatan.
- Tiket setor dengan QR (berlaku 24 jam) untuk dipindai petugas.
- Buku tabungan, riwayat transaksi, dan pencairan saldo.
- Profil: edit profil, foto profil, tema terang/gelap, dan notifikasi.

### Petugas
- Beranda petugas dan pindai QR tiket setor dengan kamera.
- Kelola harga katalog dan saklar "Tutup hari ini" untuk Bank Sampah sendiri.
- Validasi pencairan saldo nasabah.

### Teknis
- Data di Firebase Authentication dan Cloud Firestore, indikator offline.
- Splash screen dan ikon adaptif.
- APK release diperkecil dengan R8 (minify + shrink resources).
