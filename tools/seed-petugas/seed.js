#!/usr/bin/env node
'use strict';

/*
 * Seed Bank Sampah + akun petugas SampahKita (sekali jalan, aman diulang).
 *
 * Untuk setiap Bank Sampah di bank-sampah.json:
 *   1. Tulis/update bankSampah/{id}. Subkoleksi harga tidak disentuh; jika masih kosong diisi
 *      harga default 6 kategori.
 *   2. Buat akun Auth petugas.{idTanpaStrip}@sampahkita.id. Password diambil dari
 *      password-petugas.json (id bank → password) jika tercantum, dan akun yang sudah ada disamakan
 *      ke password itu. Bank yang tidak tercantum: password acak 10 karakter, dan akun yang sudah
 *      ada dilewati tanpa mengganti password-nya.
 *   3. Buat/update users/{uid} (role PETUGAS, bankSampahId) dan usernames/{username}.
 *   4. Tambahkan uid ke bankSampah/{id}.petugasIds.
 * Hasilnya ditulis ke akun-petugas.csv (berisi password: jangan di-commit / dibagikan).
 *
 * Kredensial: GOOGLE_APPLICATION_CREDENTIALS = path service account key JSON. Lihat README.md.
 */

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { initializeApp, applicationDefault } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');

const FILE_BANK = path.join(__dirname, 'bank-sampah.json');
const FILE_CSV = path.join(__dirname, 'akun-petugas.csv');
// Di-.gitignore (repo publik): password tidak boleh ditaruh di bank-sampah.json yang ikut ter-commit.
const FILE_PASSWORD = path.join(__dirname, 'password-petugas.json');
const DOMAIN_EMAIL = 'sampahkita.id';
const TIDAK_DIUBAH = '(tidak diubah)';

// Sama dengan DummyData.kategori dan DummyData.faktorHargaBank di aplikasi Android.
// hargaDasar = harga per satuan (per kg, atau per liter untuk Minyak Jelantah).
const KATEGORI = [
  { id: 'k-01', nama: 'Kardus', ikon: 'kardus', hargaDasar: 2500, satuan: 'KG' },
  { id: 'k-02', nama: 'Botol PET', ikon: 'botol', hargaDasar: 4000, satuan: 'KG' },
  { id: 'k-03', nama: 'Gelas Plastik', ikon: 'gelas', hargaDasar: 3500, satuan: 'KG' },
  { id: 'k-04', nama: 'Kertas HVS', ikon: 'kertas', hargaDasar: 2000, satuan: 'KG' },
  { id: 'k-05', nama: 'Kaleng Aluminium', ikon: 'kaleng', hargaDasar: 12000, satuan: 'KG' },
  { id: 'k-06', nama: 'Minyak Jelantah', ikon: 'minyak', hargaDasar: 5000, satuan: 'LITER' },
];
const FAKTOR_HARGA = { 'bs-01': 1.0, 'bs-02': 1.05, 'bs-03': 0.95, 'bs-04': 1.1 };

/** Harga dasar × faktor bank, dibulatkan ke kelipatan Rp50 (sama dengan DummyData.hargaDiBank). */
function hargaDiBank(hargaDasar, bankId) {
  const faktor = FAKTOR_HARGA[bankId] ?? 1.0;
  return Math.round((hargaDasar * faktor) / 50) * 50;
}

/** Password acak 10 karakter: huruf besar, huruf kecil, dan angka; tanpa karakter mirip (0/O, 1/l/I). */
function passwordAcak(panjang = 10) {
  const kecil = 'abcdefghijkmnpqrstuvwxyz';
  const besar = 'ABCDEFGHJKLMNPQRSTUVWXYZ';
  const angka = '23456789';
  const semua = kecil + besar + angka;
  for (;;) {
    let hasil = '';
    for (let i = 0; i < panjang; i++) hasil += semua[crypto.randomInt(semua.length)];
    if (/[a-z]/.test(hasil) && /[A-Z]/.test(hasil) && /[0-9]/.test(hasil)) return hasil;
  }
}

/** Pastikan GOOGLE_APPLICATION_CREDENTIALS menunjuk file yang ada; kembalikan project_id-nya. */
function bacaKredensial() {
  const nilai = process.env.GOOGLE_APPLICATION_CREDENTIALS;
  if (!nilai) {
    berhenti(
      'GOOGLE_APPLICATION_CREDENTIALS belum di-set.\n' +
        '  cmd        : set GOOGLE_APPLICATION_CREDENTIALS=service-account.json\n' +
        '  PowerShell : $env:GOOGLE_APPLICATION_CREDENTIALS="service-account.json"',
    );
  }
  // Path relatif dicari dari folder kerja dulu, lalu dari folder script ini.
  const kandidat = [path.resolve(nilai), path.resolve(__dirname, nilai)];
  const file = kandidat.find((p) => fs.existsSync(p));
  if (!file) berhenti(`File kredensial tidak ditemukan: ${nilai}`);
  process.env.GOOGLE_APPLICATION_CREDENTIALS = file;
  let kunci;
  try {
    kunci = JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch {
    berhenti(`File kredensial bukan JSON yang valid: ${file}`);
  }
  if (kunci.type !== 'service_account' || !kunci.project_id) {
    berhenti('File kredensial bukan service account key (Firebase Console → Project settings → Service accounts).');
  }
  return kunci.project_id;
}

function berhenti(pesan) {
  console.error(`\n✖ ${pesan}\n`);
  process.exit(1);
}

function bacaBank() {
  const daftar = JSON.parse(fs.readFileSync(FILE_BANK, 'utf8'));
  for (const b of daftar) {
    for (const f of ['id', 'nama', 'alamat', 'lat', 'lng', 'jamOperasional']) {
      if (b[f] === undefined) berhenti(`bank-sampah.json: field "${f}" kosong di ${b.id ?? '(tanpa id)'}`);
    }
  }
  return daftar;
}

/** Password tetap per Bank Sampah dari password-petugas.json, contoh { "bs-01": "<password>" }. */
function bacaPasswordTetap() {
  if (!fs.existsSync(FILE_PASSWORD)) return new Map();
  let isi;
  try {
    isi = JSON.parse(fs.readFileSync(FILE_PASSWORD, 'utf8'));
  } catch {
    berhenti(`${path.basename(FILE_PASSWORD)} bukan JSON yang valid.`);
  }
  for (const [id, password] of Object.entries(isi)) {
    // Firebase Auth menolak password di bawah 6 karakter.
    if (typeof password !== 'string' || password.length < 6) {
      berhenti(`${path.basename(FILE_PASSWORD)}: password ${id} harus teks minimal 6 karakter.`);
    }
  }
  return new Map(Object.entries(isi));
}

// ---------- CSV ----------

function csvSel(nilai) {
  const teks = String(nilai ?? '');
  return /[",\r\n]/.test(teks) ? `"${teks.replace(/"/g, '""')}"` : teks;
}

/** Baris CSV sederhana (mendukung sel ber-tanda kutip). */
function pisahCsv(baris) {
  const sel = [];
  let isi = '';
  let kutip = false;
  for (let i = 0; i < baris.length; i++) {
    const c = baris[i];
    if (kutip) {
      if (c === '"' && baris[i + 1] === '"') {
        isi += '"';
        i++;
      } else if (c === '"') {
        kutip = false;
      } else {
        isi += c;
      }
    } else if (c === '"') {
      kutip = true;
    } else if (c === ',') {
      sel.push(isi);
      isi = '';
    } else {
      isi += c;
    }
  }
  sel.push(isi);
  return sel;
}

/**
 * Password dari akun-petugas.csv lama (email → password), agar menjalankan ulang script tidak
 * menghilangkan password akun yang dibuat sebelumnya.
 */
function passwordTersimpan() {
  const hasil = new Map();
  if (!fs.existsSync(FILE_CSV)) return hasil;
  const baris = fs.readFileSync(FILE_CSV, 'utf8').split(/\r?\n/).filter(Boolean);
  for (const b of baris.slice(1)) {
    const [, email, , password] = pisahCsv(b);
    if (email && password && !password.startsWith('(')) hasil.set(email, password);
  }
  return hasil;
}

function tulisCsv(baris) {
  const isi = [
    ['bank', 'email', 'username', 'password'],
    ...baris.map((r) => [r.bank, r.email, r.username, r.password]),
  ]
    .map((kolom) => kolom.map(csvSel).join(','))
    .join('\n');
  fs.writeFileSync(FILE_CSV, isi + '\n', { encoding: 'utf8', mode: 0o600 });
}

// ---------- Firestore & Auth ----------

/** Isi koleksi kategori jika masih kosong (proyek Firebase baru). */
async function pastikanKategori(db) {
  const ada = await db.collection('kategori').limit(1).get();
  if (!ada.empty) return false;
  const batch = db.batch();
  KATEGORI.forEach((k, i) => {
    batch.set(db.collection('kategori').doc(k.id), { nama: k.nama, ikon: k.ikon, urutan: i + 1, satuan: k.satuan });
  });
  await batch.commit();
  return true;
}

/** Langkah 1: dokumen bank (tanpa menghapus subkoleksi harga) + harga default jika kosong. */
async function tulisBank(db, bank) {
  const ref = db.collection('bankSampah').doc(bank.id);
  const data = {
    nama: bank.nama,
    alamat: bank.alamat,
    lat: bank.lat,
    lng: bank.lng,
    kontak: bank.kontak ?? null,
    jamOperasional: bank.jamOperasional,
    jamPerkiraan: Boolean(bank.jamPerkiraan),
  };
  const snap = await ref.get();
  if (snap.exists) {
    // update() mengganti field yang disebut secara utuh (set+merge akan MENGGABUNGKAN map
    // jamOperasional lama, sehingga hari yang sudah dihapus tetap ada). Field lain (petugasIds,
    // tutupHariIni dari petugas) dan subkoleksi harga tetap. Field jam lama dibuang.
    await ref.update({ ...data, jamBuka: FieldValue.delete(), jamTutup: FieldValue.delete() });
  } else {
    await ref.set({ ...data, tutupHariIni: false, tutupTanggal: null, petugasIds: [] });
  }

  const harga = await ref.collection('harga').limit(1).get();
  if (!harga.empty) return { baru: !snap.exists, hargaDiisi: false };
  const batch = db.batch();
  for (const k of KATEGORI) {
    batch.set(ref.collection('harga').doc(k.id), {
      hargaPerKg: hargaDiBank(k.hargaDasar, bank.id),
      updatedAt: FieldValue.serverTimestamp(),
      updatedBy: null,
    });
  }
  await batch.commit();
  return { baru: !snap.exists, hargaDiisi: true };
}

/**
 * Langkah 2: akun Auth. Dengan password tetap, akun yang sudah ada disamakan ke password itu agar
 * akun-petugas.csv selalu benar. Tanpa password tetap, akun yang sudah ada tidak diubah sama sekali.
 */
async function pastikanAkun(auth, email, nama, passwordTetap) {
  let user = null;
  try {
    user = await auth.getUserByEmail(email);
  } catch (e) {
    if (e.code !== 'auth/user-not-found') throw e;
  }
  if (user) {
    if (!passwordTetap) return { user, password: null, baru: false };
    await auth.updateUser(user.uid, { password: passwordTetap });
    return { user, password: passwordTetap, baru: false };
  }
  const password = passwordTetap ?? passwordAcak();
  user = await auth.createUser({ email, password, displayName: nama });
  return { user, password, baru: true };
}

/** Langkah 3 & 4: profil petugas, username, dan petugasIds bank. */
async function tulisProfil(db, bank, uid, email, username, nama) {
  const userRef = db.collection('users').doc(uid);
  const userSnap = await userRef.get();
  const profil = {
    nama,
    username,
    email,
    role: 'PETUGAS',
    bankSampahId: bank.id,
    saldo: 0,
    totalKg: 0,
    updatedAt: FieldValue.serverTimestamp(),
  };
  if (!userSnap.exists) Object.assign(profil, { noHp: '', createdAt: FieldValue.serverTimestamp() });
  await userRef.set(profil, { merge: true });

  const unameRef = db.collection('usernames').doc(username);
  const unameSnap = await unameRef.get();
  let peringatan = null;
  if (unameSnap.exists && unameSnap.get('uid') !== uid) {
    peringatan = `username ${username} sudah dipakai uid lain, tidak diubah`;
  } else {
    await unameRef.set({ uid, email });
  }

  await db.collection('bankSampah').doc(bank.id).update({ petugasIds: FieldValue.arrayUnion(uid) });
  return peringatan;
}

// ---------- Utama ----------

async function main() {
  const projectId = bacaKredensial();
  const daftarBank = bacaBank();
  // Dibaca sebelum menulis apa pun: file rusak harus berhenti sebelum Firestore tersentuh.
  const passwordTetap = bacaPasswordTetap();
  initializeApp({ credential: applicationDefault(), projectId });
  const db = getFirestore();
  const auth = getAuth();

  console.log(`Proyek Firebase : ${projectId}`);
  console.log(`Bank Sampah     : ${daftarBank.length} (dari ${path.basename(FILE_BANK)})`);
  console.log(`Password tetap  : ${passwordTetap.size} bank (dari ${path.basename(FILE_PASSWORD)})\n`);

  if (await pastikanKategori(db)) console.log('Koleksi kategori kosong → 6 kategori default ditulis.\n');

  const passwordLama = passwordTersimpan();
  const csv = [];
  const ringkasan = [];
  let gagal = 0;

  try {
    for (const bank of daftarBank) {
      const username = `petugas.${bank.id.replace(/-/g, '')}`;
      const email = `${username}@${DOMAIN_EMAIL}`;
      const nama = `Petugas ${bank.nama}`;
      const baris = { bank: bank.nama, email, username, password: passwordLama.get(email) ?? TIDAK_DIUBAH };
      const info = { bank: bank.id, email, akun: '-', dokumenBank: '-', harga: '-', status: 'OK' };
      // Dicatat sejak awal: password akun baru tidak boleh hilang walau langkah berikutnya gagal.
      csv.push(baris);
      let akunSelesai = false;
      try {
        const hasilBank = await tulisBank(db, bank);
        info.dokumenBank = hasilBank.baru ? 'dibuat' : 'diperbarui';
        info.harga = hasilBank.hargaDiisi ? 'default diisi' : 'sudah ada';

        const { user, password, baru } = await pastikanAkun(auth, email, nama, passwordTetap.get(bank.id));
        akunSelesai = true;
        info.akun = baru ? 'BARU' : password ? 'sudah ada, password disamakan' : 'sudah ada';
        if (password) baris.password = password;

        const peringatan = await tulisProfil(db, bank, user.uid, email, username, nama);
        if (peringatan) info.status = `PERINGATAN: ${peringatan}`;
      } catch (e) {
        gagal++;
        info.status = `GAGAL: ${e.message}`;
        if (!akunSelesai && !passwordLama.has(email)) baris.password = '(gagal, jalankan ulang)';
      }
      ringkasan.push(info);
    }
  } finally {
    if (csv.length > 0) tulisCsv(csv);
  }

  console.table(ringkasan);
  console.log(`\nAkun petugas ditulis ke ${path.relative(process.cwd(), FILE_CSV) || FILE_CSV}`);
  console.log('File itu berisi password: jangan di-commit atau dibagikan.');
  console.log('Akun lama yang password-nya tidak tercatat ditulis "(tidak diubah)".');
  if (gagal > 0) {
    console.error(`\n${gagal} Bank Sampah gagal diproses. Perbaiki lalu jalankan ulang (aman diulang).`);
    process.exitCode = 1;
  }
}

// Dipakai juga oleh hitung-ulang.js; seed hanya berjalan jika file ini yang dijalankan.
module.exports = { KATEGORI, bacaKredensial, berhenti };

if (require.main === module) {
  main().catch((e) => {
    console.error('\n✖ Gagal:', e.message);
    process.exitCode = 1;
  });
}
