# Distribusi Gratis NestHome

Pemilik menyetujui penerbitan pada 2026-12-30 ("siapin github dan pagenya").
Repo: https://github.com/patriotkusuma/nesthome
Landing page: https://patriotkusuma.github.io/nesthome/
Rilis: https://github.com/patriotkusuma/nesthome/releases

## Yang sudah disiapkan

- `landing/index.html` — landing page statis NestHome (nama global,
  tagline "A home screen that feels like home"), ikon di
  `landing/nesthome-icon.png`. Tombol unduh menunjuk rilis Latest GitHub.
- APK release ditandatangani kunci rilis khusus di luar repo
  (`~/.toolchains/sapabapak-release.keystore`); pasang menimpa menjaga
  data dan PIN. **Keystore dan kata sandinya tidak pernah masuk repo.**
- Catatan rilis per versi di `docs/RELEASE-v*.md`, bahasa awam.

## Rencana distribusi gratis (menunggu persetujuan pemilik)

1. Repo GitHub publik nama `nesthome` di akun patriotkusuma, berisi
   kode sumber, PRD, README, landing page, dan catatan rilis.
2. GitHub Pages dari folder `landing/` untuk landing page.
3. GitHub Releases untuk APK release tiap versi, tautan unduh di
   landing page menunjuk rilis Latest.
4. Play Store tetap ditunda sampai pemilik memutuskan (biaya akun
   pengembang dan verifikasi pengembang Android).

## Checklist sebelum publikasi

- [x] Persetujuan eksplisit pemilik menerbitkan repo publik (2026-12-30).
- [ ] Lisensi kode sumber dipilih pemilik (belum dipilih).
- [ ] Audit berkas: tidak ada keystore, kata sandi, token, data pribadi,
      atau cadangan pengaturan di repo.
- [ ] Nama NestHome dicek merek dagang dan ketersediaan domain.
- [ ] Keterangan Play Protect di aplikasi dan landing page tetap jujur:
      APK dari luar Play Store bisa memicu peringatan; izin sensitif
      (akses notifikasi, VPN lokal) mati bawaan.
- [ ] Atribusi data cuaca BMKG tampil di aplikasi dekat datanya.
- [ ] Uji nyata di Samsung A16 dan POCO M3 lolos untuk versi yang
      diterbitkan.
- [ ] Cadangan terenkripsi keystore rilis dipegang pemilik di tempat
      aman; kehilangan kunci berarti aplikasi tidak bisa diperbarui lagi.
