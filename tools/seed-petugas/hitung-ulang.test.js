'use strict';

// Jalankan: npm test. Hanya menguji perhitungan, tidak menyentuh Firestore.

const test = require('node:test');
const assert = require('node:assert/strict');
const { KATEGORI } = require('./seed');
const { hitungTotal, itemDenganSatuan } = require('./hitung-ulang');

const setor = (...items) => ({ jenis: 'SETOR', items });

test('minyak lama tanpa satuan dikonversi 1 kg = 1,1 L', () => {
  assert.deepEqual(itemDenganSatuan({ kategoriId: 'k-06', beratAktualKg: 1.5 }), { satuan: 'LITER', jumlah: 1.65 });
  assert.deepEqual(itemDenganSatuan({ kategoriId: 'k-06', satuan: null, beratAktualKg: 2 }), { satuan: 'LITER', jumlah: 2.2 });
});

test('item yang sudah punya satuan tidak dikonversi lagi', () => {
  assert.deepEqual(itemDenganSatuan({ kategoriId: 'k-06', satuan: 'LITER', beratAktualKg: 1.5 }), { satuan: 'LITER', jumlah: 1.5 });
  assert.deepEqual(itemDenganSatuan({ kategoriId: 'k-01', satuan: 'KG', beratAktualKg: 1.5 }), { satuan: 'KG', jumlah: 1.5 });
});

test('kategori lain tanpa satuan tetap kg, perkiraan dipakai jika berat aktual kosong', () => {
  assert.deepEqual(itemDenganSatuan({ kategoriId: 'k-01', perkiraanKg: 1.2, beratAktualKg: null }), { satuan: 'KG', jumlah: 1.2 });
});

test('kg dan liter dijumlahkan terpisah, lama dan baru', () => {
  const total = hitungTotal([
    setor({ kategoriId: 'k-01', beratAktualKg: 1.5 }, { kategoriId: 'k-06', beratAktualKg: 1.5 }),
    setor({ kategoriId: 'k-02', satuan: 'KG', beratAktualKg: 2.3 }, { kategoriId: 'k-06', satuan: 'LITER', beratAktualKg: 2 }),
  ]);
  assert.deepEqual(total, { totalKg: 3.8, totalLiter: 3.65, tanpaItems: 0 });
});

test('setoran tanpa items dihitung 0 dan dilaporkan', () => {
  assert.deepEqual(hitungTotal([{ jenis: 'SETOR' }]), { totalKg: 0, totalLiter: 0, tanpaItems: 1 });
  assert.deepEqual(hitungTotal([]), { totalKg: 0, totalLiter: 0, tanpaItems: 0 });
});

test('hanya Minyak Jelantah yang bersatuan liter', () => {
  assert.deepEqual(KATEGORI.filter((k) => k.satuan === 'LITER').map((k) => k.id), ['k-06']);
  assert.ok(KATEGORI.every((k) => ['KG', 'LITER'].includes(k.satuan)));
});
