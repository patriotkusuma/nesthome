# NestHome v0.8.0

A home screen that feels like home. Pasang menimpa versi sebelumnya,
data dan PIN tetap, kunci penandatanganan sama.

## Yang baru

1. **Gestur layar Beranda** — geser kiri/kanan pindah halaman, cubit dua
   jari masuk mode edit, ketuk tiga jari menyalakan/mematikan senter.
   Ketiganya bisa dimatikan di Pengaturan → Tampilan → Gerakan dan
   animasi. Gulir tegak dan ketuk biasa tetap jalan.
2. **Halaman Beranda banyak** — sampai lima halaman, tiap halaman widget
   dan foldernya sendiri. Jumlah halaman diatur di Pengaturan →
   Aplikasi dan folder → Halaman Beranda. Geser atau ketuk titik halaman
   di bawah blok. Di mode edit, ketuk lencana "Hal N" pada blok untuk
   memindahkannya ke halaman berikutnya; blok yang ditambah muncul di
   halaman yang sedang dibuka.
3. **Dock bawah bisa diganti** — aplikasi dan jumlahnya (3–5 tombol) di
   Pengaturan → Aplikasi dan folder → Dock bawah, termasuk kembalikan
   dock bawaan Telepon/Pesan/Kamera/Galeri.
4. **Ikon adaptif wallpaper** — paket ikon baru di Pengaturan → Tampilan
   → Ikon aplikasi: latar pastel mengikuti gaya, wallpaper, dan tema
   terang/gelap, ikon asli aplikasi di tengah.
5. **Pencarian suara** — tombol mikrofon di pencarian Beranda dan panel
   geser bawah. Sebut nama aplikasi, langsung terbuka; tidak cocok,
   hasil pencarian ketik ditampilkan. Izin mikrofon dijelaskan bahasa
   awam dulu; NestHome tidak merekam atau menyimpan suara sendiri.
6. **Mode satu tangan** — isi Beranda turun separuh mendekati jempol,
   dari Pengaturan → Tampilan → Gerakan dan animasi atau panel geser
   bawah. Ketuk kartu di atas untuk kembali penuh.
7. **Pengingat obat opsional per profil** — mati bawaan, termasuk profil
   Pensiunan PNS. Keluarga menyalakan dan menulis jadwal di Pengaturan
   → Keluarga dan kontak → Pengingat obat dan kesehatan; notifikasi
   pada jamnya dan widget Pengingat obat dengan tombol Sudah minum.
8. **Cuaca asli BMKG** — widget Cuaca menampilkan prakiraan BMKG per
   kelurahan/desa dengan nama lokasi dari jawaban BMKG dan atribusi
   "Sumber: BMKG". Lokasi dipilih di Pengaturan → Widget Beranda →
   Cuaca BMKG (kota contoh atau kode kelurahan/desa sendiri), dibantu
   nama daerah dari lokasi HP. Gagal mengambil tampil jujur "belum
   tersedia", tidak mengarang cuaca. Cache diperbarui paling cepat
   tiap jam.
9. **Acara keluarga dan jadwal sekolah** — editor di Pengaturan →
   Keluarga dan kontak; widget Acara dan jadwal sekolah menampilkan
   acara terdekat dan jadwal pelajaran hari ini.
10. **Cadangan Google Drive opsional** — di Pengaturan → Cadangan dan
    tentang: simpan/ambil cadangan lewat pemilih berkas HP (keluarga
    memilih Google Drive sendiri), tanpa akun dan tanpa login di
    NestHome. Ekspor/impor berkas biasa tetap ada. PIN tidak ikut.
11. **Landing page dan persiapan repo** — draf di `landing/index.html`
    dan `docs/GITHUB-DISTRIBUSI-DRAF.md`. Belum diterbitkan; menunggu
    persetujuan pemilik.

## Batas jujur

- Gestur hanya di Beranda; geser halaman tidak bekerja saat mode edit
  atau dialog terbuka.
- Pindah blok antar halaman lewat lencana "Hal N" di mode edit, bukan
  seret langsung menembus tepi layar.
- Cuaca BMKG memakai kode kelurahan/desa (adm4); lokasi HP hanya
  membantu nama daerah, keluarga tetap memilih kota/kode terdekat.
  Prakiraan BMKG diperbarui dua kali sehari, bukan pengamatan langsung.
- Google Drive lewat pemilih berkas sistem HP; NestHome tidak login,
  tidak tahu kata sandi, dan tidak mengunggah sendiri.
- Pengingat obat bergantung izin notifikasi dan penghemat baterai HP;
  force stop NestHome menghentikan jadwal sampai aplikasi dibuka lagi.

## Langkah uji di HP

1. Pasang menimpa, buka NestHome: data, PIN, profil tetap.
2. Pengaturan → Aplikasi dan folder → Halaman Beranda: pilih 3 halaman.
   Di Beranda geser kiri/kanan, ketuk titik halaman; cubit masuk mode
   edit, ketuk lencana Hal pada satu widget, widget pindah halaman.
3. Ketuk tiga jari di Beranda: senter menyala/mati. Matikan saklarnya di
   Pengaturan → Tampilan → Gerakan dan animasi, ketuk lagi: tidak jalan.
4. Panel geser bawah → Satu tangan: Beranda turun separuh; ketuk kartu
   atas: kembali penuh.
5. Tombol mikrofon di pencarian: izinkan mikrofon, sebut "WhatsApp",
   aplikasi terbuka. Sebut kata acak: pencarian ketik tampil.
6. Pengaturan → Widget Beranda → Cuaca BMKG: pilih Yogyakarta, widget
   Cuaca di Beranda menampilkan lokasi dan prakiraan BMKG; matikan
   internet, perbarui: keterangan jujur, bukan cuaca karangan.
7. Pengaturan → Keluarga dan kontak: tambah acara besok dan jadwal
   sekolah hari ini, widget Acara menampilkannya. Nyalakan pengingat
   obat profil uji dengan jam dua menit lagi, notifikasi tampil;
   profil Pensiunan PNS tetap mati bawaan.
8. Pengaturan → Cadangan dan tentang → Simpan cadangan ke Google
   Drive: pemilih berkas HP terbuka dan Google Drive bisa dipilih.
