# Seed Bank Sampah + akun petugas

Script sekali jalan (aman diulang) untuk menulis 4 Bank Sampah nyata dari `bank-sampah.json` ke
Firestore dan membuat satu akun petugas per Bank Sampah.

## Langkah

1. Firebase Console → Project settings → Service accounts → **Generate new private key**.
   Simpan sebagai `tools/seed-petugas/service-account.json`. File ini RAHASIA dan sudah di-.gitignore.
2. Jalankan (Node.js 22 atau lebih baru):

   ```
   cd tools/seed-petugas
   npm install
   set GOOGLE_APPLICATION_CREDENTIALS=service-account.json          (cmd)
   $env:GOOGLE_APPLICATION_CREDENTIALS="service-account.json"       (PowerShell)
   node seed.js
   ```
3. Buka `akun-petugas.csv` untuk melihat email dan password tiap petugas.
4. Deploy rules jika berubah:
   `npx firebase-tools deploy --only firestore:rules --project sampahkita-b72bc`

## Yang dilakukan

- `bankSampah/{id}`: field data ditulis ulang (jam lama `jamBuka`/`jamTutup` dihapus);
  `petugasIds`, `tutupHariIni`, dan subkoleksi `harga` tetap. Harga kosong → 6 harga default.
- Akun `petugas.bs01@sampahkita.id` dst. dengan password acak 10 karakter. Akun yang sudah ada
  dilewati, password-nya tidak diganti.
- `users/{uid}` (role PETUGAS, bankSampahId), `usernames/petugas.bs01`, dan uid masuk `petugasIds`.
- `akun-petugas.csv`: password hanya untuk akun yang baru dibuat; akun lama tertulis
  `(tidak diubah)` kecuali password-nya sudah tercatat di CSV dari jalankan sebelumnya.

Domain `@sampahkita.id` fiktif: email reset password tidak akan sampai. Cukup untuk demo.
Akun uji lama (`uji.rebutan@example.com`, bs-01) tidak disentuh.
