#!/usr/bin/env node
'use strict';

/*
 * Hitung ulang users.totalKg dan users.totalLiter dari transaksi SETOR, dan isi kategori.satuan.
 *
 *   node hitung-ulang.js           hanya menampilkan tabel, tidak menulis apa pun
 *   node hitung-ulang.js --tulis   simpan ke Firestore
 *
 * Yang ditulis hanya totalKg & totalLiter di users ber-role NASABAH dan satuan di kategori/k-01 s.d.
 * k-06. Saldo, nominal, tiket, dan transaksi tidak pernah ditulis. Aman dijalankan berkali-kali: total
 * selalu dihitung dari awal, bukan ditambahkan ke angka lama.
 *
 * Kredensial: GOOGLE_APPLICATION_CREDENTIALS, sama seperti seed.js. Lihat README.md.
 */

const { initializeApp, applicationDefault } = require('firebase-admin/app');
const { getFirestore } = require('firebase-admin/firestore');
const { KATEGORI, bacaKredensial, berhenti } = require('./seed');

// Sama dengan LITER_PER_KG_MINYAK di FirestoreMapper.kt: 1 kg minyak jelantah kira-kira 1,1 liter.
const LITER_PER_KG_MINYAK = 1.1;
const ID_MINYAK_JELANTAH = 'k-06';

// ---------- Perhitungan (sama dengan aplikasi Android) ----------

/** 2 desimal, sama dengan bulatkanJumlah di aplikasi. */
function bulatkan(jumlah) {
  return Math.round(jumlah * 100) / 100;
}

/** Satuan dan jumlah satu item. Minyak TANPA satuan = data lama dalam kg, dikonversi ke liter. */
function itemDenganSatuan(item) {
  const jumlah = item.beratAktualKg ?? item.perkiraanKg ?? 0;
  const minyak = item.kategoriId === ID_MINYAK_JELANTAH;
  if (item.satuan == null) {
    return minyak
      ? { satuan: 'LITER', jumlah: bulatkan(jumlah * LITER_PER_KG_MINYAK) }
      : { satuan: 'KG', jumlah };
  }
  // Nilai yang tidak dikenal (salah ketik di Console) jatuh ke satuan bawaan tanpa konversi.
  const dikenal = item.satuan === 'KG' || item.satuan === 'LITER';
  return { satuan: dikenal ? item.satuan : minyak ? 'LITER' : 'KG', jumlah };
}

/** Total kg dan liter dari daftar transaksi SETOR; dibulatkan per transaksi seperti saat konfirmasi. */
function hitungTotal(transaksi) {
  let totalKg = 0;
  let totalLiter = 0;
  let tanpaItems = 0;
  for (const t of transaksi) {
    const items = (t.items ?? []).map(itemDenganSatuan);
    if (items.length === 0) tanpaItems++;
    const jumlah = (satuan) => bulatkan(items.filter((i) => i.satuan === satuan).reduce((n, i) => n + i.jumlah, 0));
    totalKg = bulatkan(totalKg + jumlah('KG'));
    totalLiter = bulatkan(totalLiter + jumlah('LITER'));
  }
  return { totalKg, totalLiter, tanpaItems };
}

// ---------- Firestore ----------

/**
 * Satu nasabah dalam satu transaksi, agar setoran yang dikonfirmasi petugas pada saat yang sama tidak
 * hilang dari total. Tanpa --tulis transaksinya readOnly: Firestore menolak penulisan apa pun.
 */
function prosesNasabah(db, ref, tulis) {
  return db.runTransaction(
    async (tx) => {
      const user = await tx.get(ref);
      const setoran = await tx.get(
        db.collection('transaksi').where('userId', '==', ref.id).where('jenis', '==', 'SETOR'),
      );
      const lama = { totalKg: user.get('totalKg'), totalLiter: user.get('totalLiter') };
      const { tanpaItems, ...baru } = hitungTotal(setoran.docs.map((d) => d.data()));
      const berubah = lama.totalKg !== baru.totalKg || lama.totalLiter !== baru.totalLiter;
      if (tulis && berubah) tx.update(ref, baru);
      return { nama: user.get('nama') || ref.id, lama, baru, berubah, tanpaItems };
    },
    tulis ? undefined : { readOnly: true },
  );
}

/** Isi satuan di dokumen kategori yang ada; dokumen yang belum ada dibuat oleh seed.js. */
async function prosesKategori(db, tulis) {
  const baris = [];
  for (const k of KATEGORI) {
    const ref = db.collection('kategori').doc(k.id);
    const snap = await ref.get();
    const lama = snap.get('satuan');
    const berubah = snap.exists && lama !== k.satuan;
    if (tulis && berubah) await ref.update({ satuan: k.satuan });
    baris.push({
      kategori: `${k.id} ${k.nama}`,
      satuan: `${lama ?? '-'} -> ${k.satuan}`,
      status: snap.exists ? status(berubah, tulis) : 'dokumen tidak ada, jalankan seed.js',
    });
  }
  return baris;
}

function status(berubah, tulis) {
  if (!berubah) return 'sama';
  return tulis ? 'disimpan' : 'akan berubah';
}

// ---------- Utama ----------

async function main() {
  const argumen = process.argv.slice(2);
  const asing = argumen.filter((a) => a !== '--tulis');
  if (asing.length > 0) berhenti(`Argumen tidak dikenal: ${asing.join(' ')}. Pakai tanpa argumen atau --tulis.`);
  const tulis = argumen.includes('--tulis');

  const projectId = bacaKredensial();
  initializeApp({ credential: applicationDefault(), projectId });
  const db = getFirestore();

  console.log(`Proyek Firebase : ${projectId}`);
  console.log(`Mode            : ${tulis ? 'TULIS ke Firestore' : 'hanya tampil (tidak menulis apa pun)'}\n`);

  console.table(await prosesKategori(db, tulis));

  const nasabah = await db.collection('users').where('role', '==', 'NASABAH').get();
  const tabel = [];
  const tanpaItems = [];
  let gagal = 0;
  for (const { ref } of nasabah.docs) {
    try {
      const h = await prosesNasabah(db, ref, tulis);
      tabel.push({
        nama: h.nama,
        totalKg: `${h.lama.totalKg ?? '-'} -> ${h.baru.totalKg}`,
        totalLiter: `${h.lama.totalLiter ?? '-'} -> ${h.baru.totalLiter}`,
        status: status(h.berubah, tulis),
      });
      if (h.tanpaItems > 0) tanpaItems.push(`${h.nama} (${h.tanpaItems} transaksi)`);
    } catch (e) {
      gagal++;
      tabel.push({ nama: ref.id, totalKg: '-', totalLiter: '-', status: `GAGAL: ${e.message}` });
    }
  }
  console.table(tabel);

  if (tanpaItems.length > 0) {
    console.warn(`\nPERINGATAN: setoran tanpa rincian items dihitung 0, periksa dulu: ${tanpaItems.join(', ')}`);
  }
  if (gagal > 0) {
    console.error(`\n${gagal} nasabah gagal diproses. Jalankan ulang (aman diulang).`);
    process.exitCode = 1;
  } else if (!tulis) {
    console.log('\nBelum ada yang disimpan. Jika tabel sudah benar: node hitung-ulang.js --tulis');
  }
}

module.exports = { hitungTotal, itemDenganSatuan };

if (require.main === module) {
  main().catch((e) => {
    console.error('\n✖ Gagal:', e.message);
    process.exitCode = 1;
  });
}
