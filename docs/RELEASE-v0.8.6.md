# NestHome v0.8.6

Bangun ulang bersih sesudah laporan "problem parsing the package"
saat memasang v0.8.5 di POCO M3.

- Berkas v0.8.5 di server diperiksa utuh: manifest terbaca,
  minSdk 26, tanda tangan valid, zipalign lolos. Kemungkinan besar
  berkas di HP rusak/tidak terunduh utuh.
- v0.8.6 dibangun ulang bersih, isi sama dengan v0.8.5, kunci
  rilis sama. Pasang menimpa, data dan PIN tetap.
- Bila masih gagal: hapus berkas APK lama di HP, unduh ulang
  sampai selesai, pastikan ruang penyimpanan cukup, lalu pasang.

Siap diuji di POCO M3 dan Samsung A16, belum terbukti di HP asli.
