# Sapa Bapak v0.1.2

Perbaikan force close saat membuka aplikasi di v0.1.1, sebelum layar
Beranda tampil.

Akar masalah: v0.1.1 mengatur full layar dengan mengakses
`window.insetsController` sebelum isi layar dipasang. Di sebagian HP
(termasuk MIUI di POCO M3) akses itu gagal di dalam sistem Android
sendiri karena layar belum terbentuk, sehingga aplikasi tertutup
seketika. Di v0.1.2 urutannya dibalik: isi layar dipasang dulu, baru
ikon status/navigation bar diatur, dan setiap langkah full layar
dijaga sendiri supaya kegagalan satu bagian tidak menutup aplikasi.
Bila pembuatan Beranda tetap gagal, tampil Beranda darurat sederhana
dengan tombol Coba lagi, Semua aplikasi, dan Launcher bawaan.

UI krem terang full layar, folder, Semua aplikasi, dan Pengaturan
keluarga sama seperti v0.1.1. Label tombol panjang sekarang dikecilkan
manual. Pasang menimpa v0.1.1, data dan PIN tetap, kunci rilis sama.

Siap diuji, belum terbukti di HP asli: pasang menimpa, buka aplikasi,
Beranda krem terang harus langsung tampil full layar; buka folder,
Semua aplikasi, dan Pengaturan keluarga; tombol Home/gestur kembali
dari folder pulang ke Beranda.
