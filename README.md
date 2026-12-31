# NestHome

**A home screen that feels like home.**

[Unduh APK terbaru](https://github.com/patriotkusuma/nesthome/releases/latest) ·
[Landing page](https://patriotkusuma.github.io/nesthome/)

NestHome adalah launcher pintasan Android untuk keluarga: tombol besar,
bahasa awam, tanpa iklan, tanpa akun. Dibuat pertama untuk orang tua
pensiunan PNS (Taspen, Mobile JKN, WhatsApp keluarga, Qiblatku di depan),
lalu diperluas untuk ibu rumah tangga, petani, pedagang, guru, mahasiswa,
anak sekolah, anak ceria, pekerja kantoran, lansia umum, muslim harian,
dan profil sederhana.

NestHome tidak memaksa mengganti launcher bawaan. Buka sebagai aplikasi
biasa, atau jadikan layar utama lewat pengaturan Android/Samsung bila
keluarga mau. Ada tombol kembali ke launcher bawaan. Android 8 ke atas,
disesuaikan untuk Samsung A16 (One UI) dan layar kecil.

## Fitur

- Beranda menyapa: jam besar sinkron, tanggal, jadwal sholat dan pensiun
  Taspen, kontak keluarga sekali ketuk, folder Sosmed dan Bank dan
  Keuangan, dock bawah bisa diganti. Profil general, anak, mahasiswa,
  dan pekerja punya 2 sampai 3 screen Beranda geser samping seperti
  launcher umum (bawaan 3, bisa 2), tiap screen pas satu layar tanpa
  gulir ke bawah; profil orang tua pensiunan dan lansia hanya 1 screen
  yang digulir ke bawah. Anak Ceria tiap screen
  animasi karakter beda: matahari dan kelinci, roket dan bintang,
  ikan dan laut, dengan folder Belajar, Bermain, Cerita.
- 12 gaya UI beda tata letak (Bento, Grid, Daftar Besar, Majalah, Neon
  Malam, Anak Ceria Animasi, Lansia Kontras, Kertas Hangat, dan lainnya),
  24 wallpaper terang + 24 gelap, 50 avatar multi gender, 50 ilustrasi
  kepala Beranda, ikon adaptif mengikuti wallpaper.
- 23 widget interaktif yang bisa di-resize: cuaca asli BMKG, kalender,
  kata hari ini, senter, kalkulator besar, timer masak, penghitung,
  foto dan pesan suara keluarga, acara keluarga, jadwal sekolah,
  pengingat obat opsional (mati bawaan).
- Semua aplikasi buatan sendiri yang langsung tampil dari cache, pencarian
  satu tempat dan pencarian suara, angka notifikasi di ikon, panel geser
  bawah, gestur screen/cubit edit/ketuk tiga jari senter, mode satu tangan.
- Aman untuk keluarga: PIN keluarga, mode anak terkunci dengan batas waktu
  dan jam istirahat, kunci aplikasi bank, peringatan penipuan, blokir iklan
  peramban dan VPN lokal opsional, perlindungan volume dering, auto close
  aplikasi recent dengan jeda dan pengecualian.
- Drag and drop di mana-mana: blok Beranda, folder, kontak, widget, dengan
  ikon pegangan, hapus, dan tambah. Pengaturan berkelompok berikon dengan
  pencarian, semua alert dan input desain sendiri senada tema.
- 5 bahasa: Bahasa Indonesia, English, 日本語, Español, العربية.
- Cadangan pengaturan ke berkas atau Google Drive keluarga secara opsional,
  tanpa login di NestHome. PIN tidak ikut dicadangkan.

## Privasi

Tanpa akun, tanpa iklan, tanpa analitik pihak ketiga. Kontak, catatan,
foto, pesan suara, dan pengaturan tersimpan di HP. Izin sensitif (akses
notifikasi, VPN lokal blokir iklan, data penggunaan, mikrofon) mati
bawaan, dijelaskan bahasa awam, dan hanya menyala bila keluarga memilihnya.
Prakiraan cuaca memakai data BMKG dengan atribusi di aplikasi.

APK dipasang dari luar Play Store, jadi Play Protect bisa memberi
peringatan. Itu bukan bukti aplikasi berbahaya, tetapi keluarga berhak
memeriksa izin sebelum menyalakannya. Jangan matikan Play Protect hanya
karena diminta orang lain.

## English

NestHome is a family-friendly Android shortcut launcher: big buttons,
plain language, no ads, no account. It started for a retired Indonesian
civil servant (pension, health insurance, family WhatsApp, prayer times
up front) and grew into profiles for homemakers, farmers, traders,
teachers, students, kids, office workers, seniors, and daily Muslim life.

It never forces itself as the default launcher: open it as a regular app,
or set it as the home screen in Android/Samsung settings, with an easy way
back to the stock launcher. Android 8+, tuned for the Samsung A16 and
small screens.

Highlights: 12 distinct UI styles, 48 wallpapers, 50 avatars, 23 resizable
interactive widgets (including real BMKG weather), 2 to 3 swipeable
home screens for general, kids, student, and worker profiles (2 by
default) while retired-parent and senior profiles keep one vertical
scrolling screen, a different animated character scene per kids screen,
gestures, voice search, notification badges, a family PIN, a locked kids
mode with screen-time limits, sensitive-app locking, scam warnings, ad
blocking, drag-and-drop everywhere, and five languages (Indonesian,
English, Japanese, Spanish, Arabic). Data stays on the phone; sensitive
permissions are off by default and explained in plain language.

## Struktur repo / Repository structure

Kode Kotlin di `app/src/main/java/id/sapabapak/app/`, satu berkas per
tanggung jawab. `MainActivity.kt` hanya memegang keadaan layar, siklus
hidup, navigasi, dan gestur; isi fitur adalah extension function
`MainActivity` di paket masing-masing.

```text
app/src/main/java/id/sapabapak/app/
  MainActivity.kt      keadaan layar, siklus hidup, navigasi, gestur
  Logic.kt             katalog data murni (profil, gaya, widget, bahasa)
  Services.kt          layanan latar (notifikasi, VPN ad block, pengingat)
  home/                Beranda, screen, animasi ganti screen, grid drag-drop
  widgets/             widget Beranda, cuaca BMKG, foto & pesan suara
  folder/              folder Beranda dan tambah aplikasi
  apps/                Semua aplikasi, terakhir dipakai, membuka aplikasi
  settings/            Pengaturan berkelompok; groups/ isi tiap kelompok
  profile/             profil aktif, nama sapaan, avatar
  theme/               gaya tampilan, warna tema, wallpaper
  kids/                mode anak terkunci dan animasi karakter anak
  search/              pencarian satu tempat dan pencarian suara
  browser/             peramban Internet bawaan
  security/            PIN keluarga, kunci aplikasi, layar kunci sederhana
  notifications/       angka notifikasi dan panel geser bawah
  backup/              cadangan pengaturan keluarga
  phone/               telepon, pesan, kontak, SOS
  i18n/                bahasa antarmuka (5 bahasa)
  ui/                  komponen UI, dialog desain sendiri, panduan pertama
  logic/               logika murni teruji: waktu, Beranda, keamanan,
                       pencarian, keluarga (uji di app/src/test)
landing/               landing page GitHub Pages (Signature, parallax)
docs/                  catatan rilis per versi
tools/build-manual.sh  build release (kotlinc + aapt2 + d8 + apksigner)
```

## Membangun / Building

`tools/build-manual.sh` (kotlinc + aapt2 + d8 + apksigner). Kunci rilis
berada di luar repo dan tidak pernah diunggah. Catatan rilis per versi ada
di `docs/RELEASE-v*.md`, PRD di `PRD.md`, landing page di `landing/`.

## Lisensi / License

Lisensi kode sumber belum dipilih pemilik. Belum ada izin penggunaan ulang
yang dinyatakan di repo ini sampai pemilik memilih lisensinya.
The source-code license has not been chosen by the owner yet; no reuse
permission is granted by this repository until then.
