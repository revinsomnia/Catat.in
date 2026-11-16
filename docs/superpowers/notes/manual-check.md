# Uji manual (emulator/perangkat)

Status: **belum dijalankan**. Jalankan berurutan, centang yang lolos, dan catat yang gagal.

## Catatan dasar
- [ ] Buat catatan baru dari tombol +, ketik judul dan isi, tekan back, buka lagi → isi utuh.
- [ ] Ketik lalu langsung tekan back (< 400 ms) → karakter terakhir tidak hilang.
- [ ] Putar layar saat mengetik → isi tidak kembali ke versi lama.
- [ ] Catatan tanpa judul menampilkan baris pertama isi di daftar.
- [ ] Duplikat catatan → judul bersalinan, isi sama.
- [ ] Setel, arsipkan, pindah ke sampah, pulihkan, hapus permanen.

## Pencarian/urutan/filter
- [ ] Cari kata di isi dan di tag.
- [ ] Ganti urutan lewat menu lalu buka Pengaturan → urutan tetap sama.
- [ ] Filter chip Semua/Arsip/Sampah; di Sampah muncul menu "Kosongkan sampah".
- [ ] Klik chip tag → daftar terfilter; klik "Semua tag" → kembali.

## Format markdown
- [ ] B/I/S/U/H membungkus seleksi; tanpa seleksi kursor berada di tengah penanda.
- [ ] H1/H2/H3, daftar, checklist, kutipan, kode menambah awalan hanya di baris kursor.
- [ ] Tautan: seleksi + URL → `[teks](url)`; tanpa seleksi → `[url](url)`.
- [ ] Sisip gambar dari galeri → tersimpan di `filesDir/images/` dan tampil di pratinjau.
- [ ] Perataan Kiri/Tengah/Kanan tampil di pratinjau.
- [ ] Pratinjau render heading, tabel, checklist, dan `<u>/<mark>`.

## AI Groq
- [ ] Tanpa API key: menu AI menampilkan ajakan "Isi API key" → membuka Pengaturan.
- [ ] Uji key dengan key salah → pesan "API key Groq ditolak".
- [ ] Uji key valid → toast "API key Groq valid".
- [ ] Parafrase/Ringkas: teks mengalir bertahap, tombol berubah jadi "Berhenti" dan bisa membatalkan.
- [ ] Sisipkan hasil saat ada seleksi → menimpa seleksi; tanpa seleksi → ditambahkan di akhir.
- [ ] Mode pesawat saat streaming → pesan koneksi gagal, tidak crash.

## PDF
- [ ] Ekspor PDF catatan panjang (> 2 halaman) → semua baris ada, header + nomor halaman wajar.
- [ ] Nama file dari judul, spasi/karakter khusus tidak merusak nama.

## Backup
- [ ] Ekspor ZIP → file berisi `notes.json` dan `images/`.
- [ ] Impor ZIP yang sama dua kali → "0 dipulihkan, N dilewati".
- [ ] Hapus semua data, impor ZIP → catatan dan gambar kembali tampil di pratinjau.
- [ ] Impor file ZIP sembarang → pesan "Berkas bukan backup Nota", data lama utuh.

## Tema/ukuran
- [ ] Ganti tema ke Gelap → semua layar gelap; restart aplikasi → tetap gelap.
- [ ] Ukuran teks Kecil/Sedang/Besar → berlaku di editor setelah dibuka ulang.
