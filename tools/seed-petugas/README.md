# Seed Bank Sampah + akun petugas

Script sekali jalan (aman diulang) untuk menulis 4 Bank Sampah nyata dari `bank-sampah.json` ke
Firestore dan membuat satu akun petugas per Bank Sampah.

## Langkah

1. Firebase Console → Project settings → Service accounts → **Generate new private key**.
   Simpan sebagai `tools/seed-petugas/service-account.json`. File ini RAHASIA dan sudah di-.gitignore.
2. (Opsional) Password tetap per Bank Sampah: buat `tools/seed-petugas/password-petugas.json`,
   isinya `{ "bs-01": "<password>", "bs-02": "<password>" }` (minimal 6 karakter). File ini juga
   di-.gitignore; repo ini publik, jadi password JANGAN ditaruh di `bank-sampah.json`.
3. Jalankan (Node.js 22 atau lebih baru):

   ```
   cd tools/seed-petugas
   npm install
   set GOOGLE_APPLICATION_CREDENTIALS=service-account.json          (cmd)
   $env:GOOGLE_APPLICATION_CREDENTIALS="service-account.json"       (PowerShell)
   node seed.js
   ```
4. Buka `akun-petugas.csv` untuk melihat email dan password tiap petugas.
5. Deploy rules jika berubah:
   `npx firebase-tools deploy --only firestore:rules --project sampahkita-b72bc`

## Yang dilakukan

- `bankSampah/{id}`: field data ditulis ulang (jam lama `jamBuka`/`jamTutup` dihapus);
  `petugasIds`, `tutupHariIni`, dan subkoleksi `harga` tetap. Harga kosong → 6 harga default.
- Akun `petugas.bs01@sampahkita.id` dst. Bank yang ada di `password-petugas.json` memakai password
  itu, dan akun yang sudah ada disamakan ke password itu setiap script dijalankan. Bank lain: password
  acak 10 karakter; akun yang sudah ada dilewati, password-nya tidak diganti.
- `users/{uid}` (role PETUGAS, bankSampahId), `usernames/petugas.bs01`, dan uid masuk `petugasIds`.
- `akun-petugas.csv`: password untuk akun yang baru dibuat atau disamakan; akun lama lainnya
  tertulis `(tidak diubah)` kecuali password-nya sudah tercatat di CSV dari jalankan sebelumnya.

Domain `@sampahkita.id` fiktif: email reset password tidak akan sampai. Cukup untuk demo.
Akun uji lama (`uji.rebutan@example.com`, bs-01) tidak disentuh.

# Hitung ulang total kg dan liter

`hitung-ulang.js` dipakai sekali saat Minyak Jelantah (k-06) pindah dari kg ke liter, dan aman
dijalankan lagi kapan saja. Total dihitung dari awal, bukan ditambahkan ke angka lama.

## Langkah

1. Deploy rules dulu (perintah di atas, langkah 5).
2. Siapkan `service-account.json` dan `GOOGLE_APPLICATION_CREDENTIALS` seperti langkah 1 dan 3 di atas.
3. Lihat tabelnya. Perintah ini tidak menulis apa pun:

   ```
   node hitung-ulang.js
   ```
4. Cek kolom `totalKg` dan `totalLiter` (lama -> baru) tiap nasabah. Nasabah yang disebut di
   PERINGATAN punya setoran tanpa rincian items; setoran itu dihitung 0, jadi periksa dulu.
5. Simpan ke Firestore:

   ```
   node hitung-ulang.js --tulis
   ```
6. Baru pasang aplikasi versi baru, di semua HP petugas sekaligus. Aplikasi versi lama tidak mengenal
   `satuan` dan menghapusnya dari item saat mengonfirmasi setoran, sehingga minyak yang sudah dalam
   liter terbaca sebagai kg lama dan dikonversi lagi.

## Yang dilakukan

- `users/{uid}` ber-role NASABAH: `totalKg` dan `totalLiter` dihitung dari semua transaksi SETOR
  miliknya. Minyak tanpa field `satuan` adalah data lama dalam kg dan dikonversi 1 kg = 1,1 L; item
  yang sudah punya `satuan` dipakai apa adanya.
- `kategori/k-01` sampai `k-06`: field `satuan` diisi (`LITER` untuk k-06, lainnya `KG`).
- Saldo, nominal, harga, tiket, dan transaksi tidak pernah ditulis.

Tes perhitungannya, tanpa Firestore: `npm test`.
