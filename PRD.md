# PRD — Sapa Bapak

Launcher pintasan Android untuk orang tua pensiunan PNS. Hanya pintasan,
bukan mengganti paksa launcher bawaan; bisa dibuka sebagai aplikasi biasa
dan bisa dijadikan layar utama lewat pengaturan Android bila keluarga mau.

Aturan: UI UX dipikirkan, bahasa awam, tanpa emoji (ikon vektor), simetris
layar kecil 320dp, krem hangat + hijau teal + emas, terang/gelap terbaca.
Tanpa kontrol dokter, pengingat obat, dan tombol darurat (pengguna sehat).

## v0.1.0
- [x] Beranda: sapaan mengikuti waktu, jam dan tanggal sangat besar,
      baterai, foto/inisial profil, kartu Jadwal hari ini (sholat berikutnya
      hitungan sederhana, pensiun Taspen cair tanggal 1).
- [x] Tombol depan: Telepon, WhatsApp, Qiblatku, Taspen, Kamera, Foto.
- [x] Folder besar: Sosmed, Bank dan Keuangan, Keluarga; keluarga dapat
      menambah aplikasi terpasang ke folder.
- [x] Telepon keluarga: foto/inisial besar, sekali ketuk menelepon.
- [x] Semua aplikasi buatan sendiri: pencarian besar, daftar per abjad,
      folder di atas, tombol Kembali besar.
- [x] Tombol Launcher bawaan untuk pindah keluar; panduan menjadikan
      Sapa Bapak layar utama lewat pengaturan Android.
- [x] Pengaturan keluarga dikunci PIN: nama sapaan, kontak keluarga,
      tambah/hapus aplikasi folder, ganti PIN.
- [x] Aplikasi belum terpasang ditandai bahasa awam, tidak error.

## Menunggu keputusan/uji pemilik
- Uji di HP bapak: aplikasi Taspen/bank/sosmed yang benar-benar terpasang,
  nomor kontak keluarga, nama sapaan, PIN keluarga.
- Jadwal sholat hitungan sederhana memakai acuan Yogyakarta; jadwal tepat
  di Qiblatku. Bila kota bapak berbeda, tambahkan pilihan kota.

## v0.1.1
- [x] Tema bawaan dipaksa krem terang seperti gambar yang disukai, tidak
      mengikuti tema gelap sistem; gelap hanya pilihan di Pengaturan keluarga.
- [x] Full layar edge-to-edge: latar krem menimpa status bar dan navigation
      bar (transparan, ikon terbaca), isi diberi inset aman dari tombol
      navigasi Samsung.
- [x] Beranda disamakan gambar: nama hijau teal, kartu Jadwal putih, tombol
      putih ikon lingkaran pastel.
- [x] Semua aplikasi dan folder: folder tombol besar label utuh satu baris
      (tidak patah), kartu aplikasi putih, pencarian terang, full layar.

## v0.1.2
- [x] Perbaikan force close saat membuka aplikasi (sebelum Beranda tampil)
      di v0.1.1: `window.insetsController` tidak lagi diakses sebelum
      `setContentView`/decor ada (di sebagian HP, mis. MIUI POCO M3, getter
      platform itu melempar NPE dan aplikasi tertutup). Langkah full layar
      dibagi: persiapan aman sebelum isi, ikon bar sistem sesudah isi.
- [x] Penjaga startup: tiap langkah edge-to-edge, inset, cek aplikasi
      terpasang, dan baterai dijaga sendiri; pembuatan Beranda yang gagal
      menampilkan Beranda darurat sederhana, bukan force close.
- [x] Label tombol panjang dikecilkan manual, tidak memakai autosize
      platform. UI krem terang full layar tidak mundur.

## v0.2.0
- [x] UI disamakan gambar dua layar yang dikirim pengguna: Beranda
      Assalamu'alaikum + sapaan + foto/inisial profil, jam besar + zona waktu,
      tanggal, ilustrasi masjid garis emas, kartu Jadwal Sholat Qiblatku
      (berikutnya, hitung mundur, Subuh/Dzuhur/Ashar/Isya) dan kartu hijau
      Pensiun Taspen, tombol Telepon/WhatsApp/Qiblatku/Taspen dua kolom
      keterangan kecil, kartu folder Sosmed dan Bank dan Keuangan berisi
      aplikasi di depan, kartu Keluarga kontak + Tambah, tombol hijau
      Semua aplikasi, Launcher bawaan Telepon/Pesan/Kamera/Galeri.
- [x] Semua aplikasi seperti gambar kanan: judul, Cari aplikasi, kartu
      folder Sosmed/Bank dan Keuangan/Keluarga, daftar baris huruf + ikon
      asli + nama besar per abjad, tombol hijau Kembali.
- [x] Ikon aplikasi asli terpasang; belum terpasang tampil redup dan
      ketukan memberi tahu bahasa awam. Data nyata jam/tanggal/jadwal/
      kontak/folder; tanpa angka contoh pensiun, tanpa cuaca karangan,
      tanpa status baterai.
- [x] Full screen immersive menutup status bar dan tombol navbar sampai
      atas dan bawah; geser dari tepi memunculkan bar sementara. Jalur
      isi-dulu-baru-bar sistem v0.1.2 dipertahankan anti force close.

## v0.2.1
- [x] Indikator status bar sistem (baterai, sinyal, jam) tampil lagi di atas
      menyatu latar krem dengan ikon gelap; full screen hanya menutup tombol
      navbar di bawah (geser tepi bawah memunculkannya sementara). Maksud
      "tanpa status baterai" adalah tanpa baterai buatan aplikasi di UI,
      indikator sistem tetap harus ada.
- [x] Font dan layout disesuaikan tangkapan layar pengguna: tidak ada teks
      patah per huruf. Jadwal sholat empat waktu jadi 2 baris x 2 kolom tanpa
      margin grid, chip hitung mundur utuh di bawah jam berikutnya, judul
      Jadwal Sholat satu baris, kontak Keluarga avatar di atas nama dan
      keterangan utuh di bawah, label folder satu baris utuh, judul Sosmed
      terlihat, Bank dan Keuangan tidak dobel (elevation kartu dihapus,
      diganti garis tepi lembut, menghindari artefak gambar ScrollView).
- [x] Zona waktu tampil WIB/WITA/WIT, bukan GMT+07:00.

## v0.2.2
- [x] Paket Taspen diperbaiki ke Andal by Taspen resmi.

## v0.3.0 — profil, avatar, folder pintar
- [x] Pengaturan mudah ditemukan: ikon roda gigi di kepala Beranda, ketuk
      avatar, dan tombol Pengaturan besar di bawah (tetap dikunci PIN).
- [x] Tombol Tambah aplikasi di atas saat mengakses folder, bukan hanya bawah.
- [x] 10 avatar bawaan hasil generate (bapak berpeci, ibu berhijab, bapak
      berkacamata, ibu bersanggul, petani, pedagang, guru, mahasiswi, anak
      sekolah, pekerja kantoran), dipilih di Pengaturan, avatar Beranda
      bergerak halus naik-turun dan bisa dimatikan.
- [x] Ruang kosong diisi kartu Kata hari ini: ayat pendek bersumber
      (QS. Al-Insyirah 6 dan kawan-kawan) berganti tiap hari. Tanpa cuaca
      atau angka karangan.
- [x] Sistem profil: profil Pensiunan PNS yang ini plus 10 profil general
      siap dipilih — Ibu Rumah Tangga, Petani, Pedagang, Guru, Mahasiswa,
      Anak Sekolah, Pekerja Kantoran, Lansia Umum, Muslim Harian, Sederhana.
      Tiap profil nuansa warna, sapaan, aplikasi depan, folder, dan tata
      letak (klasik dua kolom / grid besar / daftar baris) berbeda; diganti
      di Pengaturan, kontak dan isi folder pengguna tidak hilang.
- [x] Folder Sering dipakai di depan Beranda: otomatis dari hitungan ketuk
      lokal (maksimal 8) ditambah aplikasi yang disematkan keluarga.
- [x] Semua folder (Sering dipakai, Sosmed, Bank dan Keuangan, Belanja,
      Belajar, Kerja, Keluarga) bisa ditambah aplikasi dan diurutkan
      berdasarkan Nama, Sering dipakai, atau Atur sendiri dengan drag and
      drop (tekan lama, seret, lepaskan). Urutan tersimpan per folder.
- Rencana profil ke depan: profil tambahan mengikuti kebutuhan keluarga
  (mis. nelayan, sopir, ibu hamil) memakai sistem profil yang sama;
  avatar foto asli dari galeri bila keluarga meminta.

## v0.3.1 — ruang kosong kartu Taspen
- [x] Ruang kosong yang dicoret pengguna di bawah kartu hijau Pensiun
      Taspen (kartu Jadwal Sholat lebih tinggi) diperbaiki: baris grid
      meregangkan kedua kolom sama tinggi, dan isi bawah kartu Taspen
      diisi berguna senada kartu hijau — "Berikutnya Tanggal 1", chip
      hitung mundur (Cair hari ini/Besok cair/N hari lagi), garis pemisah,
      pengingat Autentikasi Andal (menurut PT Taspen diimbau rutin tiap
      awal bulan sebelum tanggal 15; taspen.co.id 7 Mei 2026), dan tombol
      putih Buka Andal menempel di dasar kartu. Tanpa jumlah uang karangan.
- [x] Tambahan v0.3.0 dipertahankan semua: Pengaturan mudah ditemukan,
      Tambah aplikasi di folder, 10 avatar animasi, Kata hari ini,
      11 profil, folder Sering dipakai, urutan Nama/Sering dipakai/
      Atur sendiri drag and drop.
- [x] Profil lain diperiksa ruang kosong serupa: hanya PNS yang punya
      pasangan Jadwal Sholat + Taspen; Lansia/Muslim kartu sholat selebar
      layar; pasangan aplikasi depan dan kartu profil di Pengaturan ikut
      sama tinggi lewat baris grid yang sama.
- [x] Semua aplikasi rapi simetris seperti gambar acuan dan loading instan:
      kartu folder Sering dipakai/Sosmed/Keluarga sama tinggi dengan ikon
      mini 2x2 rapi di tengah (sebelumnya ikon 34dp + margin grid meluber
      dari kartu sempit dan Keluarga hanya sebaris, jadi kacau), pencarian
      utuh, daftar baris huruf + ikon + nama per abjad. Daftar aplikasi
      dan ikon dimuat cache di latar sejak aplikasi dibuka; Semua aplikasi
      langsung tampil, baris ditambah bertahap per 30, ikon menyusul
      bertahap dengan penampung, pencarian menyaring cache tanpa memuat
      ulang label/ikon. Pemilih Tambah aplikasi memakai cache yang sama.
- [x] Pilihan widget Beranda 12 widget (minimal 10 tambahan): Kata hari
      ini, Jadwal Sholat, Pensiun Taspen, Kalender dan tanggal penting,
      Cuaca (jalan pintas aplikasi cuaca, tanpa suhu karangan), Kontak
      keluarga, Sering dipakai, Catatan, Pengingat umum, Foto keluarga,
      Jam dunia, Baterai dan penyimpanan. Di Pengaturan keluarga tiap
      widget bisa ditampilkan/disembunyikan, diurutkan Naik/Turun, dan
      ukurannya diatur Setengah (berpasangan simetris sama tinggi) atau
      Penuh; setengah yang sendirian direntangkan penuh tanpa ruang
      kosong. Bawaan per profil: hanya PNS/Muslim yang menampilkan Jadwal
      Sholat, profil non-Muslim tidak dipaksa; pilihan tampil disimpan
      per profil, urutan dan ukuran global.

## v0.3.2 — posisi folder drag and drop, navigasi melayang, UI sendiri
- [x] Posisi folder bisa diedit drag and drop biar enak: tekan lama kartu
      folder di Beranda (Sosmed, Bank dan Keuangan, dan folder profil lain)
      atau di Semua aplikasi (Sering dipakai, folder profil, Keluarga dalam
      grid 2 kolom simetris) masuk mode edit bahasa awam — kartu bergoyang
      halus, garis tepi menyala, bilah "Seret folder, lalu lepaskan" dengan
      tombol Selesai. Seret kartu ke tempat baru termasuk antar baris, kartu
      lain bergeser halus memberi ruang, kartu yang diseret terangkat,
      lepaskan untuk menyimpan. Urutan tersimpan per profil dan sama antara
      Beranda dan Semua aplikasi. Ketuk biasa tetap membuka folder, gulir
      layar tetap jalan (gerakan gulir membatalkan tekanan lama), selama
      menyeret gulir dikunci supaya tidak bentrok. Tombol kembali keluar
      mode edit lebih dulu.
- [x] Navigasi melayang senada tema di bawah layar, mudah dijangkau jempol,
      karena navigation bar sistem tersembunyi: Kembali, Beranda, Semua
      aplikasi, Pengaturan di sublayar dan Pengaturan (tombol Kembali besar
      tidak lagi susah dijangkau di Pengaturan); Beranda versi ringkas
      Semua aplikasi + Pengaturan supaya tetap bersih. Isi diberi ruang
      bawah supaya tidak tertutup navigasi melayang.
- [x] Semua alert, dialog, dan input didesain ulang wajib senada tema
      profil aktif, tanpa UI bawaan Android di alur aplikasi: dialog
      sendiri (pengganti AlertDialog), PIN keluarga dengan papan angka
      besar dan titik PIN sendiri tanpa keyboard, input teks Pengaturan
      dan catatan/pengingat serta pencarian Semua aplikasi berkartu
      membulat dengan garis tepi menyala saat disentuh, pemberitahuan
      sendiri pengganti Toast. Saklar, pemilih, dan daftar memang sudah
      chip/kartu sendiri sejak versi sebelumnya.
- [x] Batas jujur: layar izin dan pengaturan sistem HP (izin menelepon,
      pilih layar utama/launcher bawaan Samsung) tidak bisa diganti
      tampilannya; dijelaskan bahasa awam lewat dialog sendiri sebelum
      dibuka.

## v0.3.3 — jam sinkron, UI PIN rapi
- [x] Jam Beranda selalu sinkron waktu sistem. Akar masalah: jam hanya
      digambar sekali saat Beranda dibuat, jadi berhenti di waktu lama
      selama layar tetap terbuka. Sekarang jam, zona waktu, tanggal,
      sapaan, dan hitung mundur sholat berikutnya diperbarui di tempat
      tiap awal menit (tanpa membangun ulang layar, guliran dan mode edit
      folder tidak reset), saat aplikasi kembali ke depan, dan saat
      jam/zona/tanggal sistem berubah (ACTION_TIME_TICK/TIME_CHANGED/
      TIMEZONE_CHANGED/DATE_CHANGED selama di depan). Hari berganti:
      Beranda dibangun ulang supaya kata hari ini dan jadwal ikut berganti.
- [x] UI PIN dirapikan: papan angka tiga kolom sama lebar, tinggi tombol
      tetap 58dp, baris terakhir Batal | 0 | Hapus (tidak ada sel kosong
      dan tidak ada tombol Batal dobel), titik PIN di tengah, pesan salah
      tingginya tetap supaya papan tidak melompat, kompak untuk layar
      kecil supaya dialog tidak terpotong. Tekan lama Hapus mengosongkan
      semua angka. Tetap tanpa keyboard standar, senada tema profil.

## v0.4.0 — perlindungan kompetitor, ad block, drag Beranda, pengaturan berkelompok
- [x] Perlindungan volume dering: dikembalikan otomatis ke tingkat
      keluarga (60/80/100%) bila tidak sengaja dikecilkan; diperiksa saat
      kembali ke depan, saat volume berubah, dan berkala di depan.
- [x] Perlindungan sentuh tidak sengaja: pilihan tahan sebentar untuk
      membuka aplikasi (mati bawaan), dan kunci tata letak di luar mode edit.
- [x] Telepon dan pesan besar di dalam aplikasi: kontak foto besar sekali
      ketuk telepon/WhatsApp/SMS, papan nomor besar; tombol Telepon dan
      dock Pesan membuka layar ini, bukan aplikasi bawaan kecil.
- [x] Notifikasi besar sederhana: izin akses notifikasi dijelaskan bahasa
      awam, panggilan/pesan masuk tampil besar, disimpan lokal maksimal 30.
- [x] SOS opsional bisa dimatikan (mati bawaan profil bapak): tombol merah
      di Beranda, pesan dan lokasi disiapkan untuk keluarga, diperiksa
      sebelum terkirim.
- [x] Kontras tinggi, ukuran huruf Biasa/Besar/Sangat besar, nama tombol
      untuk pembaca layar TalkBack.
- [x] Cadangan pengaturan keluarga ekspor/impor berkas JSON; PIN tidak ikut.
- [x] Peringatan penipuan sederhana sebelum aplikasi keuangan dan tautan
      mencurigakan: jangan berikan PIN/kata sandi/kode OTP.
- [x] Ad block jujur batasnya: peramban bawaan memblokir domain iklan yang
      dikenal; iklan aplikasi lain hanya bisa lewat VPN lokal opsional
      (mati bawaan, hanya DNS di HP ini, isi tidak dibaca/dikirim).
      Tanpa VPN tidak pura-pura bisa memblokir semua.
- [x] Drag and drop UI layar home: widget, tombol depan, folder, kontak
      keluarga, SOS, Semua aplikasi, dock bisa tekan lama, seret, lepaskan;
      blok penuh/setengah simetris, urutan tersimpan per profil, tidak
      bentrok gulir.
- [x] Pengaturan digrouping bahasa awam dengan pencarian: Profil dan
      tampilan, Aplikasi dan folder, Keluarga dan kontak, Widget Beranda,
      Keamanan dan perlindungan, Cadangan dan tentang. Tiap kelompok
      halaman sendiri, navigasi melayang tetap.

## v0.4.1 — ikon Pengaturan, Profil/Nama pisah, tambah-hapus Beranda, Play Protect jujur
- [x] Pengaturan ditata ulang berikon: tiap kelompok dan tiap baris
      pengaturan (saklar, pilihan, isian, aksi, widget, folder, kontak)
      diberi ikon vektor satu gaya lingkaran pastel seperti Beranda;
      kepala halaman dan judul bagian berikon; hierarki jelas, simetris,
      pencarian dan navigasi melayang tetap, alert/input desain sendiri.
- [x] Pengaturan Profil dan Nama sapaan dipisah halaman sendiri, tidak
      dicampur satu halaman panjang: Profil (profil + avatar), Nama sapaan
      (isian, contoh sapaan, pilihan cepat), Tampilan (tema + keterbacaan).
      Delapan kelompok: Profil, Nama sapaan, Tampilan, Aplikasi dan
      folder, Keluarga dan kontak, Widget Beranda, Keamanan dan
      perlindungan, Cadangan dan tentang.
- [x] Drag and drop Beranda ada hapus dan tambah: di mode edit tiap blok
      tombol/widget/folder/kontak/blok bawaan ada tombol hapus merah dari
      Beranda; tombol Tambah membuka pemilih aplikasi, widget, folder,
      kontak, dan blok lain yang pernah dihapus. Urutan drag tetap,
      tersimpan per profil, hapus dari Beranda tidak menghapus aplikasi
      dari HP. Kontak di kartu Keluarga juga bisa dihapus di mode edit.
- [x] Play Protect dijelaskan jujur (di aplikasi: Cadangan dan tentang →
      "Kenapa Play Protect memperingatkan?"): APK dari tautan luar Play
      Store yang menyatakan layanan akses notifikasi memang diblokir/
      diperingatkan Play Protect karena izin itu sering disalahgunakan
      penipu untuk mencuri OTP. Akses notifikasi dan VPN blokir iklan mati
      bawaan, data notifikasi lokal saja. Tidak menjanjikan lolos Play
      Protect; jalan bersih adalah Play Store/verifikasi pengembang.
      Izin dikurangi: QUERY_ALL_PACKAGES diganti `<queries>` aplikasi
      layar utama, lokasi tepat diganti lokasi kasar untuk SOS,
      allowBackup dimatikan. Izin tersisa: telepon langsung, ubah volume,
      internet (peramban/VPN DNS), lokasi kasar SOS.

## v0.4.2 — guliran Pengaturan, Terakhir dipakai, 20 widget, Anak Ceria
- [x] Bug guliran Pengaturan diperbaiki: pencet saklar Gerakan avatar
      (dan saklar lain) tidak lagi auto scroll ke atas. Akar masalah:
      setiap saklar/pilihan membangun ulang seluruh layar dengan
      ScrollView baru mulai dari atas. Sekarang saklar diubah di tempat;
      pilihan yang memang membangun ulang layar yang sama (profil,
      avatar, tema, ukuran huruf, urutan widget, urutan folder)
      mempertahankan posisi gulir, dan tombol kembali memulihkan guliran
      layar sebelumnya. Layar baru tetap mulai dari atas. Pilihan cepat
      nama sapaan juga tidak lagi hilang karena bangun ulang.
- [x] Tombol Terakhir dipakai di navigasi melayang (Beranda dan
      sublayar) membuka daftar aplikasi terakhir dipakai dengan UI
      Sapa Bapak sendiri: ikon asli, nama besar, keterangan Baru saja /
      menit / jam / Kemarin, ketuk membuka lagi. Tanpa izin, daftar
      berisi aplikasi yang dibuka lewat Sapa Bapak (catatan lokal).
      Dengan izin data penggunaan yang diberikan keluarga di pengaturan
      HP (dijelaskan bahasa awam dulu), daftar mencakup semua aplikasi.
      Batas jujur: layar recent bawaan Android tampilannya milik sistem
      HP dan tidak bisa diganti aplikasi lain; yang bisa dibuat sendiri
      adalah daftar ini di dalam Sapa Bapak.
- [x] Widget Beranda interaktif sampai total 20: 12 lama ditambah
      Terakhir dipakai, Lampu senter (nyala/mati langsung), Kalkulator
      besar (tambah kurang kali bagi, desimal), Penghitung tasbih/
      hitungan umum, Timer masak 5/10/15/30 menit bergetar saat selesai
      selama aplikasi terbuka, Musik putar/jeda dan buka aplikasi,
      Peta jalan pintas, Cerita anak berganti dengan tombol Cerita lain.
      Semua bisa dipilih, disembunyikan, diurutkan, ukuran Setengah/
      Penuh simetris, ketuk langsung berfungsi di widget, data benar
      tanpa karangan.
- [x] Profil Anak Ceria: karakter matahari vektor lucu digambar sendiri
      tanpa emoji, animasi halus naik-turun dan bergoyang mengikuti
      saklar Gerakan avatar (bisa dimatikan), warna cerah rapi simetris,
      tombol besar grid, folder Belajar, Bermain, Cerita, widget anak
      bawaan Cerita anak + Penghitung + Lampu senter + Terakhir dipakai
      + Kontak keluarga, avatar anak sekolah. Pengaturan tetap dikunci
      PIN keluarga.

## v0.5.0 — multiple style UI, animasi anak
- [x] Dua belas gaya UI yang benar-benar beda tata letak, bentuk kartu,
      dan rasa, bukan cuma warna profil: Bento Modern (kartu pastel
      berdampingan), Grid Klasik (ubin persegi bergaris), Daftar Besar
      (satu kolom baris lebar), Kartu Melayang (bayangan terangkat),
      Ubin Warna (tombol berwarna pekat), Minimal Tenang (datar lega
      tanpa garis), Majalah (judul serif besar, satu kolom, garis
      pemisah), Lingkaran Lembut (kartu membulat penuh, lencana besar),
      Neon Malam (latar gelap garis menyala), Anak Ceria Animasi,
      Lansia Kontras (huruf diperbesar, hitam putih tegas), Kertas
      Hangat (krem serif tenang).
- [x] Gaya dipilih terpisah dari profil dan nama di Pengaturan >
      Tampilan > Gaya tampilan, berikon dengan pratinjau mini tiap gaya,
      tersimpan per profil (style_<profil>), ikut cadangan pengaturan.
      Bawaan per profil mempertahankan rasa lama: PNS/Muslim Kertas
      Hangat, Anak Ceria gaya Anak, Lansia Daftar Besar, Sederhana
      Minimal Tenang, Ibu/Pedagang/Mahasiswa Bento, Kantoran Grid,
      Anak Sekolah Ubin Warna.
- [x] Gaya mengendalikan kolom Beranda (satu/dua), bentuk tombol depan
      (ubin besar/baris lebar), sudut membulat semua kartu, tombol,
      dialog, input, dan navigasi melayang, jarak antar blok, bayangan,
      garis tepi, warna latar/kartu/tulisan, huruf serif majalah/kertas,
      dan perbesaran huruf Lansia Kontras. Widget, folder, kontak,
      drag and drop, hapus, dan tambah blok tetap jalan di tiap gaya;
      urutan Beranda tidak berubah saat gaya diganti.
- [x] Gaya Anak Ceria Animasi: adegan karakter vektor digambar sendiri
      tanpa emoji selebar Beranda — matahari melompat dan melambai,
      awan bergerak, bintang berkelip, pelangi, burung terbang
      mengepak, kelinci melompat telinga bergoyang, kucing ekor
      bergoyang, bunga bergoyang. Ketuk adegan matahari melompat lebih
      tinggi. Tombol gaya Anak memantul saat diketuk. Semua gerakan
      mengikuti saklar Gerakan avatar dan karakter anak di Pengaturan
      Tampilan > Gerakan dan animasi (sejak v0.5.2); mati berarti adegan diam dan tombol tidak memantul.
      Animator berhenti saat layar diganti.

## v0.5.1 — jarak Beranda, kalender 2x2, wallpaper, grid folder
- [x] Bug jarak jauh di Beranda gaya Anak (adegan karakter di atas, ruang
      kosong sangat besar, blok Keluarga/Terakhir dipakai/Senter/
      Penghitung jatuh ke bawah) diperbaiki di semua gaya: isi layar
      tidak lagi direntangkan setinggi viewport (fillViewport mati),
      halaman mengalir rapat dari atas dengan jarak antar blok wajar
      simetris. Sisa layar di bawah diisi warna latar/wallpaper.
- [x] Bug widget Kalender ukuran Setengah 2x2 dipaksa di tengah
      sendirian diperbaiki: blok setengah dicarikan pasangan setengah
      lain kanan-kiri walaupun blok berikutnya penuh, pasangan sama
      tinggi; setengah yang benar-benar tidak punya pasangan
      direntangkan selebar layar, bukan di tengah. Urutan drag and drop
      tidak diubah, hanya pasangan tampilannya (Logic.homeRows).
- [x] Bug grid folder Sering dipakai: kartu baris terakhir (mis.
      Al-Qur'an) memanjang tinggi kosong tidak sama dengan kartu baris
      pertama. Akar: tinggi anak grid MATCH_PARENT. Sekarang tinggi
      anak WRAP_CONTENT, sama tinggi dalam baris disamakan dari tinggi
      terukur, dan kartu folder bertinggi tetap minimum sama di semua
      folder dan gaya; baris terakhir tidak meregang.
- [x] Wallpaper Beranda hasil generate 24 pilihan (lebih dari 20):
      dewasa (Sawah Pagi, Pola Islami Lembut, Masjid Fajar, Gelombang
      Batik, Sungai di Bukit, Gunung Senja, Lingkaran Mint, Lavender
      Pagi, Bukit Pasir, Ombak Biru, Daun Sage, Matahari Senja, Desa
      Pantai, Kopi dan Buku, Bunga Matahari, Malam Tenang, Hutan
      Bambu, Pantai Perahu) dan anak (Pelangi Ceria, Kelinci Bunga,
      Kucing Bulan, Roket Bintang, Ikan Ceria, Gajah Balon), tanpa
      emoji/teks. Dipilih di Pengaturan > Tampilan > Wallpaper Beranda
      berikon dan pratinjau gambar asli, tersimpan per profil
      (wallpaper_<profil>), ikut cadangan pengaturan, ada pilihan
      Tanpa wallpaper. Bawaan per profil (PNS/Muslim Masjid Fajar,
      Anak Ceria Pelangi Ceria, Sederhana tanpa). Lapisan penenang di
      atas gambar menjaga sapaan/jam/petunjuk tetap terbaca kontras;
      wallpaper gelap lapisannya lebih pekat; kontras tinggi
      mematikan wallpaper. Gambar 360x640 WebP total sekitar 185 KB,
      APK tetap ringan sekitar 1,2 MB.

## v0.5.2 — resize widget, ikon drag, wallpaper gelap, Tampilan rapi
- [x] Widget Beranda bisa di-resize langsung di mode edit: pegangan
      resize jelas di pojok kanan bawah widget (ikon panah dua arah
      oranye), seret ke kanan jadi Penuh, ke kiri jadi Setengah, ke
      bawah lebih tinggi, ke atas lebih pendek (Pendek 104dp / Sedang
      150dp / Tinggi 204dp minimal, isi lebih tinggi tidak terpotong).
      Label ukuran tampil di kiri bawah widget selama mode edit
      (mis. "Setengah \u2022 Tinggi"), pratinjau ukuran berubah langsung
      saat diseret, tersimpan per profil saat dilepaskan
      (widget_full_<profil>_<id>, widget_height_<profil>_<id>; kunci
      lebar lama global jadi cadangan). Pasangan setengah tetap sama
      tinggi dan simetris grid; setengah sendirian tetap direntangkan.
      Tinggi juga bisa dipilih Pendek/Sedang/Tinggi di Pengaturan
      Widget Beranda. Ikut cadangan pengaturan.
- [x] Ikon pegangan drag and drop jelas di tiap blok Beranda mode edit
      (ikon titik enam teal di kiri atas, juga folder Semua aplikasi
      dan kontak Keluarga): seret dari ikon itu untuk memindah blok.
      Hapus tetap kanan atas, Tambah tetap di bilah mode edit, tidak
      bentrok. Ketuk biasa di luar mode edit tetap membuka; gulir
      layar tetap jalan, termasuk menyeret tegak dari badan blok di
      mode edit. Petunjuk bilah mode edit bahasa awam.
- [x] Wallpaper gelap hasil generate 24 pilihan, jumlahnya sama dengan
      wallpaper terang: dewasa (Masjid Malam, Pola Islami Malam, Sawah
      Bulan, Gunung Bintang, Sungai Malam, Batik Gelap, Ombak Malam,
      Hutan Pinus Malam, Desa Lampu Malam, Kopi Malam, Lavender
      Gelap, Daun Malam, Pantai Bulan, Bukit Senja, Lingkaran Neon,
      Bambu Kunang, Senja Ungu, Kota Tenang) dan anak (Pelangi Malam,
      Kelinci Bulan, Kucing Bintang, Roket Malam, Ikan Bercahaya,
      Gajah Bulan), tanpa emoji/teks, latar dalam gelap.
- [x] Pilihan wallpaper terang dan gelap terpisah jelas di Pengaturan
      Tampilan > Wallpaper Beranda (bagian Wallpaper terang dan
      Wallpaper gelap, masing-masing ada Tanpa wallpaper), tersimpan
      per profil (wallpaper_<profil> dan wallpaper_gelap_<profil>),
      ikut cadangan. Tema/gaya gelap otomatis memakai wallpaper
      gelap, tema terang memakai wallpaper terang; lapisan penenang
      gelap tipis menjaga tulisan putih terbaca dan gambar tetap
      terlihat; kontras tinggi tetap mematikan wallpaper. Bawaan
      gelap per profil (PNS/Muslim Masjid Malam, Anak Ceria Pelangi
      Malam, Sederhana tanpa). Gambar 360x640 WebP total sekitar
      273 KB, APK tetap ringan sekitar 1,5 MB.
- [x] Pengaturan Tampilan dirapikan digrouping subhalaman berikon,
      tidak menumpuk pusing dalam satu halaman panjang: menu Tampilan
      berisi Gaya tampilan, Wallpaper Beranda, Tema dan huruf
      (tema terang/gelap, kontras tinggi, ukuran huruf, pembaca
      layar), dan Gerakan dan animasi (saklar gerakan avatar dan
      karakter anak dipindah dari Profil ke sini; Profil memberi
      jalan pintas ke sana). Tiap subhalaman berikon dengan ringkasan
      pilihan sekarang di menu, tombol Kembali pulang ke menu
      Tampilan dulu, pencarian pengaturan tetap jalan (kata kunci
      gaya, wallpaper, gerakan, resize, ukuran).

## v0.6.0 — NestHome
- [x] Nama global **NestHome**, tagline "A home screen that feels like
      home", tanpa rasa Indonesia di nama. Ikon vektor rumah di atas
      sarang emas. Paket `id.sapabapak.app` dan kunci rilis sama, jadi
      pasang menimpa v0.5.2 dan data/PIN tetap. Profil Pensiunan PNS dan
      bahasa Indonesia tetap di dalam.
- [x] Panduan pertama kali 4 langkah bahasa awam: bahasa, profil, nama
      sapaan, PIN keluarga. Bisa diulang dari Cadangan dan tentang.
- [x] Mode anak terkunci: hanya aplikasi yang diizinkan keluarga,
      Semua aplikasi/Terakhir dipakai/Pengaturan minta PIN, navigasi
      melayang ringkas, tombol pinning layar Android. Batas jujur:
      tanpa Device Owner anak yang paham tombol sistem masih bisa
      keluar lewat pengaturan HP.
- [x] Kunci aplikasi sensitif PIN: bank/dompet digital otomatis
      (pilihan) plus daftar aplikasi pilihan keluarga; terbuka sekali
      pakai, terkunci lagi saat aplikasi ditinggalkan.
- [x] Batas waktu layar anak (tanpa batas/30/60/120 menit per hari)
      dan jam istirahat (mulai 19/20/21, selesai 5/6/7) dengan layar
      istirahat anak; orang tua membuka dengan PIN.
- [x] Cadangan otomatis berkas di HP tiap aplikasi ditutup, pulihkan
      dari Pengaturan; ekspor/impor berkas untuk pindah HP tetap ada,
      cadangan lama Sapa Bapak tetap bisa diimpor. PIN tidak ikut.
- [x] Widget foto keluarga berganti otomatis tiap jam dari foto
      pilihan keluarga (ketuk untuk berikutnya), dan widget pesan
      suara keluarga rekam/putar lokal dengan izin mikrofon dijelaskan
      bahasa awam; rekaman di HP ini saja.
- [x] Lima bahasa internasional: Indonesia, English, 日本語, Español,
      العربية untuk UI utama, navigasi, panduan, mode anak, dan
      kelompok Pengaturan; Arab kanan ke kiri. Sebagian keterangan
      pengaturan mendalam masih Bahasa Indonesia.
- Play Store ditunda atas keputusan pengguna, tidak dikerjakan.

## v0.7.0 — Badge, pencarian, panel cepat, avatar 50, ilustrasi 50
- [x] Angka badge notifikasi di ikon WhatsApp, email, pesan, telepon,
      dan aplikasi lain; hilang setelah dibaca; bisa dimatikan di
      Pengaturan Keamanan. Izin akses notifikasi dijelaskan bahasa
      awam dulu; hanya dihitung di HP ini, tidak dikirim ke mana pun.
- [x] Pencarian satu tempat: aplikasi (termasuk ganda/profil kerja),
      kontak keluarga, folder, widget, pengaturan, internet. Tombol
      Cari di Beranda dan navigasi melayang, hasil langsung saat
      mengetik, singkatan wa/ig/fb/yt dikenali.
- [x] Geser bawah di Beranda (atau ketuk pegangannya) membuka panel
      notifikasi dan pengaturan cepat besar buatan sendiri: senter,
      tema, hemat baterai/data, Wi-Fi, Bluetooth, kecerahan, volume,
      notifikasi besar.
- [x] Ketuk dua kali area kosong Beranda mengunci layar (izin admin
      perangkat hanya untuk force-lock, dijelaskan bahasa awam).
      Bangunkan layar sejauh Android mengizinkan; kunci sistem tetap
      di atas dan tidak diganti, dikatakan jujur.
- [x] Paket ikon Bawaan HP/NestHome pastel/Monokrom/Warna lembut,
      bentuk bulat/squircle/kotak, ukuran Kecil/Biasa/Besar, di
      Pengaturan Tampilan > Ikon aplikasi.
- [x] Sembunyikan aplikasi dari Semua aplikasi dan pencarian;
      daftarnya dibuka lagi dengan PIN keluarga di Pengaturan
      Aplikasi dan folder, bisa ditampilkan kembali.
- [x] Aplikasi ganda dan profil kerja tampil terpisah berlabel
      (Ganda)/(Kerja) bila HP mendukung, dibuka lewat LauncherApps,
      tetap melewati mode anak dan kunci aplikasi sensitif.
- [x] Layar kunci sederhana NestHome: jam besar, foto keluarga
      berganti tiap jam atau avatar, telepon keluarga, tombol Buka.
      Tidak mengganti keamanan sistem; tanpa navigasi melayang.
- [x] Pengingat ulang tahun dan tanggal penting keluarga: editor
      nama+tanggal+bulan di Pengaturan Keluarga, tampil di Beranda
      mulai 7 hari sebelumnya, notifikasi jam 09.00 hari H dan
      sehari sebelumnya, izin notifikasi dijelaskan bahasa awam.
- [x] Mode hemat baterai (gerakan dikurangi) dan hemat data (gambar
      peramban tidak dimuat otomatis), peringatan penyimpanan penuh
      bahasa awam di Beranda, panel cepat, dan Pengaturan.
- [x] Suara dan getar ketukan diatur, bunyi sapaan pagi opsional
      sekali sehari Bahasa Indonesia.
- [x] Avatar total 50 hasil generate multi gender dan umur:
      laki-laki, perempuan, anak, remaja, dewasa, lansia, beragam
      pekerjaan dan gaya. Halaman Pengaturan Avatar sendiri terpisah
      berikon, tidak dicampur Profil atau Nama, pilihan tersimpan
      per profil, gerakan avatar tetap.
- [x] Ilustrasi kepala Beranda di kanan jam bisa diganti: 50 item
      (40 hasil generate + 10 vektor: masjid, rumah, sawah, gunung,
      pantai, kota, anak, keluarga, hewan lucu, bunga, lain-lain).
      Halaman Pengaturan Ilustrasi Beranda sendiri terpisah berikon,
      saringan kelompok, pilihan tersimpan per profil, bisa tanpa
      ilustrasi atau garis emas bawaan, ukuran simetris 104x96dp
      tidak mengganggu jam.
- Catatan jujur: izin akses notifikasi dan admin perangkat dapat
  membuat Play Protect lebih curiga pada APK luar Play Store;
  dijelaskan di aplikasi, tidak dijanjikan lolos. Play Store tetap
  ditunda atas keputusan pengguna.

## v0.7.1 — Peramban Internet bisa digulir
- [x] Bug laporan pengguna: halaman web (Google resep nasi goreng)
      tidak bisa digulir. Akar masalah: WebView setinggi 520dp di
      dalam ScrollView halaman, sentuhan gulir direbut induknya.
      Peramban sekarang layar penuh tanpa ScrollView induk: kepala
      ringkas dan kotak alamat + tombol Buka tetap di atas, WebView
      mengisi sisa layar di atas navigasi melayang (isi bawah tidak
      tertutup), sentuhan tidak boleh direbut induk.
- [x] Zoom cubit dua jari tanpa tombol zoom bawaan, tautan http/https
      tetap di peramban, tautan telepon/email/aplikasi dibuka
      aplikasi aslinya, kotak alamat mengikuti halaman yang dibuka,
      ketik kata tanpa titik langsung dicari di Google, tombol
      kembali/gestur kembali mundur riwayat peramban dulu baru pulang.
- [x] Blokir iklan domain dikenal dan peringatan tautan mencurigakan
      tetap, hemat data tetap. WebView dibersihkan saat pindah layar.

## v0.7.2 — Engine auto close aplikasi recent
- [x] Engine auto close aplikasi recent dengan jeda pilihan keluarga:
      15 menit, 30 menit, 1 jam, 3 jam, atau manual saja. Jeda dihitung
      sejak aplikasi benar-benar ditinggalkan/masuk latar dari data
      penggunaan Android, bukan sejak dibuka, jadi baru pindah aplikasi
      tidak langsung ditutup. Saklar mati bawaan di Pengaturan Aplikasi
      dan folder berikon, dengan pencarian "auto close"/"jeda".
- [x] Variabel perlindungan: aplikasi dikecualikan keluarga (pemilih
      sendiri), aplikasi sedang aktif dari notifikasi berjalan/sesi
      media, musik, navigasi, telepon/panggilan, unduhan berjalan,
      aplikasi keuangan, WhatsApp dan komunikasi penting, serta
      aplikasi sistem/keyboard/launcher bawaan tidak ditutup otomatis.
      Panggilan atau unduhan berjalan menghentikan penutupan karena
      aplikasi pemiliknya tidak selalu bisa dipastikan Android.
- [x] Tombol Tutup semua di Terakhir dipakai dengan dialog desain
      sendiri: jumlah yang diminta ditutup dan yang dilindungi
      disebutkan, daftar recent NestHome dibersihkan sesudahnya.
      Aplikasi besar yang lama tidak dibuka ditandai di daftar, dan
      aplikasi dilindungi diberi keterangan alasannya.
- [x] Pemeriksaan berkala jarang lewat alarm tidak tepat (15/30/60
      menit mengikuti jeda), dipasang lagi sesudah HP menyala atau
      aplikasi diperbarui, dan pemeriksaan susulan saat NestHome
      kembali ke depan. Tanpa izin data penggunaan yang dijelaskan
      bahasa awam, auto close tidak menutup apa pun karena waktu
      aplikasi ditinggalkan tidak diketahui; manual tetap bisa.
- [x] Batas jujur Android dinyatakan di Pengaturan dan dialog:
      aplikasi biasa hanya bisa meminta proses latar ditutup sejauh
      Android mengizinkan, tidak bisa membunuh paksa aplikasi yang
      sedang dipakai/layanan penting, dan tidak bisa menghapus kartu
      recent sistem. Force stop NestHome menghentikan jadwal sampai
      aplikasi dibuka lagi.

## v0.8.0 — gestur, halaman banyak, dock, suara, cuaca BMKG (2026-12-30)

Pengguna menyetujui sebelas usulan dipasang berurutan otomatis
("Pasang semuanya berurutan", 2026-12-30). Uji nyata Samsung A16 tetap
menunggu pengguna dan tidak bisa digantikan agent.

- [x] Gestur Beranda: geser kiri/kanan pindah halaman, cubit dua jari
      masuk mode edit, ketuk tiga jari senter; saklar masing-masing di
      Pengaturan Tampilan → Gerakan dan animasi, menyala bawaan.
      Ambang logika murni teruji: geser ≥72dp mendatar dominan ≤600ms,
      cubit menyusut ≥48dp, tiga jari ≤600ms. Gestur hanya di Beranda,
      tidak saat mode edit/dialog; gulir tegak dan ketuk biasa diteruskan.
- [x] Halaman Beranda 1–5 per profil, tiap halaman blok/widget/folder
      sendiri (pref halaman per blok), titik dan tombol halaman
      simetris, halaman kosong berpenjelasan. Pindah blok antar halaman
      lewat lencana "Hal N" di mode edit (batas jujur: bukan seret
      menembus tepi); blok baru muncul di halaman yang sedang dibuka;
      menyeret blok satu halaman tidak membuang urutan halaman lain.
- [x] Dock bawah: jumlah 3–5 dan aplikasi bisa diganti keluarga per
      profil, kembalikan bawaan Telepon/Pesan/Kamera/Galeri; tautan
      Launcher bawaan tetap di kepala blok dock.
- [x] Ikon adaptif wallpaper: paket ikon kelima, latar gradasi pastel
      dipilih deterministik per aplikasi mengikuti gaya/wallpaper dan
      tema terang/gelap, ikon asli di tengah.
- [x] Pencarian suara: tombol mikrofon pencarian Beranda, panel cepat,
      dan halaman Cari. Izin mikrofon dijelaskan bahasa awam sebelum
      layar sistem; hasil suara dicocokkan nama aplikasi (awalan "buka"
      dibuang), cocok langsung terbuka, tidak cocok membuka pencarian
      ketik. NestHome tidak merekam/menyimpan suara sendiri; mode anak
      terkunci menolak. Bahasa pengenalan mengikuti bahasa aplikasi.
- [x] Mode satu tangan: isi Beranda turun 34% tinggi layar mendekati
      jempol, wallpaper tetap penuh, kartu ketuk di atas untuk kembali;
      saklar Pengaturan dan panel geser bawah.
- [x] Pengingat obat kesehatan opsional per profil, mati bawaan
      termasuk profil Pensiunan PNS (ayah pengguna sehat, tanpa sakit).
      Editor nama/jam/catatan di Keluarga dan kontak, notifikasi
      saluran kesehatan pada jamnya (alarm dijadwalkan ulang sesudah
      berbunyi, boot, dan aplikasi diperbarui), widget Pengingat obat
      dengan tombol Sudah minum per hari.
- [x] Cuaca asli BMKG: prakiraan terbuka per kelurahan/desa (kode adm4
      Kemendagri) dari bmkg.go.id, atribusi "Sumber: BMKG" dekat data,
      nama lokasi dari jawaban BMKG, cache 1 jam, 9 kota contoh
      berkode terverifikasi plus kode manual tervalidasi, nama daerah
      dari lokasi HP sebagai bantuan memilih. Gagal tampil jujur belum
      tersedia, tidak mengarang cuaca. BMKG tidak menyediakan pencarian
      kode adm4; kode tidak ditebak.
- [x] Kalender acara keluarga dan jadwal sekolah anak: editor di
      Keluarga dan kontak, widget Acara dan jadwal sekolah menampilkan
      acara mendatang terdekat dan pelajaran hari ini.
- [x] Cadangan Google Drive keluarga opsional tanpa akun paksa: simpan/
      ambil lewat pemilih berkas sistem HP (keluarga memilih Drive
      sendiri), bagikan cadangan ke aplikasi lain; NestHome tidak login
      dan tidak mengunggah sendiri. Ekspor/impor berkas tetap, PIN
      tidak ikut cadangan.
- [x] Landing page NestHome (`landing/index.html`) dan persiapan repo
      GitHub distribusi gratis (`docs/GITHUB-DISTRIBUSI-DRAF.md`)
      sebagai draf saja. Repo publik tidak diterbitkan tanpa
      persetujuan eksplisit pemilik; lisensi belum dipilih; keystore
      tidak pernah masuk repo.
- [x] Katalog widget 23 (Cuaca BMKG, Pengingat obat, Acara dan jadwal
      sekolah), kata kunci pencarian Pengaturan diperbarui, uji logika
      halaman/gestur/dock/ikon adaptif/suara/obat/acara/sekolah/BMKG.
- [x] Arah geser Beranda per profil (v0.8.1): Pengaturan > Tampilan >
      Gerakan dan animasi, pilihan Ke bawah, Ke samping, Keduanya
      berikon, tersimpan per profil, diubah keluarga di balik PIN.
      Bawaan Pensiunan PNS, Lansia, Muslim, Ibu, Petani, Pedagang,
      Guru hanya ke bawah (semua blok satu guliran panjang, tidak ada
      halaman tersembunyi); Anak, Anak Ceria, Mahasiswa, Pekerja
      Kantoran, Sederhana keduanya (geser samping antar halaman dan
      gulir bawah dalam halaman). Ke samping murni mengunci gulir
      tegak Beranda. Gestur samping tidak bentrok drag and drop
      (mode edit), gulir, panel geser bawah, dan mode anak terkunci.


## v0.8.2 — klarifikasi screen Beranda dan animasi anak per screen

Pengguna mengklarifikasi maksud geser samping (2026-12-30): bukan
pilihan arah Ke bawah/Ke samping/Keduanya seperti v0.8.1, melainkan
2 screen lebih dan maksimal 3 screen seperti launcher pada umumnya.
Orang tua hanya satu screen yang scroll ke bawah.

- [x] Profil general, anak, mahasiswa, dan pekerja: Beranda 2 sampai
      3 screen geser samping seperti launcher umum, bawaan 2 screen,
      tiap screen bloknya sendiri, titik screen dan tombol Screen
      simetris di bawah blok. Screen pertama widget utama dan aplikasi
      depan; screen berikutnya folder, widget tambahan, Semua aplikasi,
      dock, dan Pengaturan. Tiap screen tetap bisa digulir ke bawah
      bila isinya panjang.
- [x] Profil orang tua Pensiunan PNS dan Lansia Umum: hanya 1 screen
      scroll ke bawah, semua blok satu guliran, tidak ada screen
      samping dan tidak ada titik screen.
- [x] Pengaturan jumlah screen per profil berikon di balik PIN
      keluarga: Aplikasi dan folder > Jumlah screen Beranda. Profil
      general memilih 2 atau 3 screen; profil orang tua tampil
      1 screen dengan penjelasan bahasa awam. Pilihan arah geser
      v0.8.1 dihapus supaya tidak membingungkan; Gerakan dan animasi
      memberi jalan pintas ke pengaturan jumlah screen. Pilihan lama
      1/4/5 screen dijepit ke 2..3 pada profil general dan ke 1 pada
      profil orang tua, blok tidak hilang.
- [x] Drag and drop antar screen tetap: tekan lama blok masuk mode
      edit, lencana Screen memindahkan blok ke screen berikutnya,
      urutan tiap screen tersimpan dan tidak membuang urutan screen
      lain. Penempatan blok yang sudah dipilih keluarga dihormati;
      blok yang belum pernah dipindah memakai screen bawaan.
- [x] Profil Anak Ceria tiap screen animasi karakter beda hasil
      vektor bergerak digambar sendiri tanpa emoji: screen 1 matahari
      melompat dan kelinci, screen 2 roket meluncur dan bintang
      berkelip, screen 3 ikan berenang dan laut bergelembung. Ketuk
      adegan membuat karakternya melompat. Animasi mengikuti saklar
      Gerakan avatar dan karakter anak, bisa dimatikan; animator
      berhenti saat layar diganti.
- [x] Default screen Anak Ceria lucu-lucu: folder Belajar di screen
      matahari, Bermain di screen roket, Cerita di screen ikan laut
      (screen kedua bila hanya 2 screen), widget Cerita anak, Kontak
      keluarga, dan Pesan suara di screen pertama.


## v0.8.3 — multi screen dipisah bersih dari scroll

Pengguna menilai Beranda jadi jelek setelah screen samping dan
menduga multi screen kecampur scroll (2026-12-30). Dugaan itu benar:
screen samping v0.8.2 masih dibungkus ScrollView vertikal yang sama,
kepala besar dan pencarian diulang di tiap screen, indikator screen
berada sebelum blok, dan isi bawaan menumpuk di screen terakhir.

- [x] Profil general 2 sampai 3 screen geser samping dipisah bersih:
      tidak ada ScrollView vertikal, grid blok tepat setinggi sisa
      layar dan baris dibagi proporsional, jadi tiap screen pas satu
      layar, blok tidak jatuh, dan tidak ada ruang kosong besar.
      Bawaan general 3 screen supaya isi seimbang; pilihan 2 screen
      tetap ada dan tampil lebih padat.
- [x] Kepala besar, jam, pencarian, dan peringatan hanya di screen
      pertama. Screen berikutnya judul ringkas, bloknya sendiri, dan
      titik screen rapi di bawah blok di atas navigasi melayang.
      Isi bawaan dibagi: screen pertama widget utama dan aplikasi
      depan, screen kedua folder dan Sering dipakai, screen ketiga
      widget tambahan, kontak, Semua aplikasi, dock, Pengaturan.
      Penempatan eksplisit keluarga tetap dihormati.
- [x] Profil orang tua Pensiunan PNS dan Lansia Umum tetap hanya
      1 screen scroll ke bawah, semua blok satu guliran, tanpa titik
      screen.
- [x] Anak Ceria tiap screen animasi beda tetap: matahari dan
      kelinci, roket dan bintang, ikan dan laut, dengan default
      folder Belajar, Bermain, Cerita dan widget lucu dibagi per
      screen. Adegan diringkas di multi screen supaya blok pas.
      Widget bawaan Anak Ceria diringkas jadi Cerita, Penghitung,
      Senter, Kontak keluarga; Terakhir dipakai, Foto, dan Pesan
      suara tetap bisa ditambah keluarga.


## v0.8.4 — animasi ganti screen mengikuti jari

Pengguna menilai animasi pindah screen jelek dan meminta minimal 10
setting animasi ganti screen (2026-12-30). Akar masalahnya screen lama
hilang seketika saat ambang geser tercapai, tanpa mengikuti jari.

- [x] 12 animasi ganti screen di Pengaturan > Tampilan > Gerakan dan
      animasi, berikon dan tersimpan per profil: Geser halus, Memudar,
      Zoom masuk, Zoom keluar, Putar kubus, Lipat halaman, Melambung,
      Skala kartu, Parallax dalam, Putar miring, Gelombang, dan Tanpa
      animasi. Ketuk pilihan langsung memutar pratinjau dua screen mini
      memakai transform yang sama dengan Beranda asli.
- [x] Geseran samping mengikuti jari sejak arah mendatar jelas; di ujung
      screen geseran terasa berat seperti karet. Lepaskan jari: geseran
      cukup jauh atau lemparan cepat menyelesaikan pindah screen, geseran
      kecil kembali halus ke screen semula. Screen lama dan baru terlihat
      bersama selama transisi (gambar screen lama sekali, transform saja
      tiap frame) supaya tidak patah di HP kecil. Titik screen yang
      diketuk memakai animasi yang sama.
- [x] Profil orang tua Pensiunan PNS dan Lansia Umum tetap 1 screen
      scroll ke bawah dan tidak terpengaruh. Saklar Gerakan avatar dan
      karakter anak yang dimatikan juga mematikan animasi ganti screen.

## v0.8.5 — transisi smooth, label utuh, widget tidak kacau

Dari video pengguna (2026-12-30): transisi kurang smooth, tulisan
WhatsApp/Gmail/Zoom tidak pas dan terpotong, widget kacau, kartu kosong
besar di screen 3, dock dan Pengaturan bertumpuk rasa. Akar masalahnya
grid multi screen merentangkan baris proporsional mengisi layar: folder
dan widget jadi kosong besar, baris aplikasi menyusut sampai label
terpotong, ikon tombol depan tidak di tengah. Lapisan screen lama saat
transisi transparan sehingga screen baru terlihat menembus dan teks
bertumpuk.

- [x] Kartu tidak lagi direntangkan: tinggi alami dipertahankan, sisa
      ruang menjadi jarak antar baris yang rata. Bila isi melebihi
      ruang, baris menyusut proporsional tetapi tidak di bawah 84%
      tinggi alaminya supaya ikon dan label utuh.
- [x] Tombol depan multi screen ringkas (ikon 46dp, bantalan lebih
      kecil), ikon dan label tepat di tengah, label satu baris utuh.
      Sel folder ikonnya di tengah, sama tinggi dalam baris.
- [x] Transisi buram penuh: latar, wallpaper, dan lapisan penenang
      digambar ke lapisan screen lama sebelum isi, jadi teks lama dan
      baru tidak bertumpuk. Geser halus, melambung, gelombang, dan
      miring tidak lagi memudar. Lapisan perangkat keras selama
      transisi dan kurva gerak lebih halus supaya tidak patah.
- [x] Profil orang tua tetap 1 screen scroll ke bawah; Anak Ceria
      animasi per screen tetap.

## v0.8.6 — bangun ulang bersih sesudah problem parsing the package

Pengguna melaporkan "problem parsing the package" saat memasang
v0.8.5 di POCO M3 (2026-12-31). Pemeriksaan berkas v0.8.5 di server:
APK utuh, zip tidak rusak, zipalign lolos, manifest terbaca aapt2,
minSdk 26 target 34, tanda tangan v2/v3 valid sertifikat sama.
Penyebab paling mungkin berkas di HP tidak terunduh utuh/rusak saat
unduh, bukan isi APK-nya.

- [x] Bangun ulang bersih dari nol sebagai v0.8.6 versionCode 27,
      kunci rilis sama, pasang menimpa data dan PIN tetap.
- [x] Verifikasi aapt2, apksigner, zipalign, dan unzip sebelum kirim.

## v0.8.7 — rapikan repo, pecah MainActivity 9.313 baris

Pengguna menilai repo sangat ngawur karena MainActivity 9.313 baris
(2026-12-31). Perilaku aplikasi tidak diubah; ini murni penataan kode.

- [x] MainActivity dipecah per tanggung jawab menjadi 50 berkas Kotlin:
      home (Beranda, screen, animasi, grid), widgets, folder, apps,
      settings + settings/groups (Pengaturan), profile (profil, avatar),
      theme (gaya, wallpaper), kids (mode anak), search (pencarian),
      browser (peramban), security (keamanan), notifications
      (notifikasi), backup (cadangan), i18n (bahasa), phone, ui, logic.
- [x] showSettingsGroup (~2.000 baris) dipecah per kelompok pengaturan;
      showHome (~1.150 baris) dipecah jadi kepala, kartu, widget, grid.
- [x] Fungsi logika murni Logic.kt dipecah ke logic/ per bidang;
      katalog data tetap di Logic.kt. Uji logika tetap lolos.
- [x] Berkas terbesar sekarang MainActivity 771 baris; tidak ada lagi
      berkas ribuan baris. README memuat peta struktur repo.
- [x] Build release v0.8.7 versionCode 28, kunci rilis sama, pasang
      menimpa data dan PIN tetap.
