package id.sapabapak.app.settings.groups

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.provider.Settings
import java.io.File
import android.net.VpnService
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.AdBlockVpnService
import id.sapabapak.app.backup.*
import id.sapabapak.app.browser.*
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.kids.*
import id.sapabapak.app.notifications.*
import id.sapabapak.app.security.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

import id.sapabapak.app.settings.*

/** Pengaturan Keamanan, Bahasa, dan Cadangan. */
internal fun MainActivity.settingsKeamanan(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_shield, settingColor("#B91C1C"),
        "Perlindungan sehari-hari",
        "Volume, sentuhan, tata letak, notifikasi, dan penipuan."))
    p.addView(settingToggle("Lindungi volume dering",
        "Bila volume dering tidak sengaja dikecilkan, dikembalikan " +
        "ke tingkat yang diatur keluarga supaya panggilan terdengar.",
        "lindungi_volume", true, group,
        R.drawable.ic_volume, settingColor("#2563A8")))
    p.addView(row(iconBadge(R.drawable.ic_volume, settingColor("#2563A8"), 42),
        text("Tingkat volume dering", 17f, ink, true).apply {
            setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
        }).apply { setPadding(0, dp(16), 0, dp(2)) })
    p.addView(gridRow(listOf(60, 80, 100).map { pct ->
        settingChoice("$pct%", R.drawable.ic_volume,
            settingColor("#2563A8"), prefs.getInt("volume_persen", 80) == pct) {
            prefs.edit().putInt("volume_persen", pct).apply()
            protectRingVolume(); showSettingsGroup(group)
        }
    }).apply { setPadding(0, dp(8), 0, 0) })
    p.addView(settingToggle("Tahan untuk membuka aplikasi",
        "Membuka aplikasi harus menahan tombol sebentar, supaya tangan " +
        "gemetar tidak salah pencet.",
        "tahan_buka", false, group,
        R.drawable.ic_touch, settingColor("#D97706")))
    p.addView(settingToggle("Kunci tata letak",
        "Posisi Beranda dan folder tidak bisa diubah di luar Pengaturan.",
        "kunci_tata_letak", false, group,
        R.drawable.ic_lock, settingColor("#5B54C7")))
    p.addView(settingToggle("Notifikasi besar",
        "Panggilan dan pesan masuk ditampilkan besar di dalam NestHome. " +
        "Perlu izin akses notifikasi dari pengaturan sistem HP; isi " +
        "notifikasi disimpan di HP ini saja.",
        "notif_besar", false, group,
        R.drawable.ic_bell, settingColor("#C2487A"), refresh = true))
    if (prefs.getBoolean("notif_besar", false)) {
        p.addView(gridRow(listOf(
            settingChoice("Beri izin", R.drawable.ic_bell,
                settingColor("#C2487A"), false) {
                showDialog("Pengaturan HP",
                    "Layar berikutnya adalah pengaturan sistem HP, " +
                    "tampilannya tidak bisa kami ubah. Cari NestHome " +
                    "lalu nyalakan izin akses notifikasinya.",
                    null, "Lanjut", {
                        runCatching {
                            startActivity(Intent(
                                "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
                        }.onFailure {
                            startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                        true
                    })
            },
            settingChoice("Lihat notifikasi", R.drawable.ic_chat,
                settingColor("#C2487A"), false) { showNotifications() }
        )).apply { setPadding(0, dp(6), 0, 0) })
    }
    p.addView(settingToggle("Peringatan penipuan",
        "Sebelum membuka aplikasi keuangan atau tautan mencurigakan, " +
        "muncul pengingat: jangan berikan PIN dan kode OTP.",
        "peringatan_penipuan", true, group,
        R.drawable.ic_alert, settingColor("#B91C1C")))
    p.addView(sectionHeader(R.drawable.ic_bell, settingColor("#C2487A"),
        "Angka notifikasi di ikon",
        "Angka merah kecil di pojok ikon WhatsApp, email, " +
        "pesan, telepon, dan aplikasi lain menunjukkan " +
        "notifikasi yang belum dibaca, dan hilang setelah " +
        "dibaca. Perlu izin akses notifikasi dari pengaturan " +
        "sistem HP; NestHome hanya menghitungnya di HP ini, " +
        "tidak dikirim ke mana pun."))
    p.addView(settingToggle("Angka badge notifikasi",
        "Tampilkan angka belum dibaca di pojok ikon aplikasi.",
        "badge_notif", true, group,
        R.drawable.ic_bell, settingColor("#C2487A")))
    p.addView(settingAction("Beri izin akses notifikasi",
        "Penjelasan bahasa awam dulu, lalu pengaturan sistem HP.",
        R.drawable.ic_bell, settingColor("#C2487A")) {
        requestNotificationAccess()
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(sectionHeader(R.drawable.ic_lock, settingColor("#5B54C7"),
        "Kunci layar dan layar kunci sederhana",
        "Ketuk dua kali area kosong Beranda untuk mengunci. " +
        "Layar kunci sederhana NestHome berisi jam besar, foto " +
        "keluarga, dan telepon keluarga; ini tidak mengganti " +
        "keamanan sistem, kunci layar bawaan HP tetap yang " +
        "menjaga HP. Android tidak mengizinkan aplikasi lain " +
        "membangunkan layar sepenuhnya tanpa kunci sistem, " +
        "jadi layar sederhana tampil setelah kunci sistem dibuka."))
    p.addView(settingToggle("Ketuk dua kali untuk mengunci",
        "Ketuk dua kali area kosong Beranda, layar langsung terkunci.",
        "ketuk_dua_kunci", false, group,
        R.drawable.ic_touch, settingColor("#5B54C7")))
    p.addView(settingAction("Aktifkan izin kunci layar",
        "Izin admin perangkat hanya untuk mengunci layar.",
        R.drawable.ic_key, settingColor("#5B54C7")) { lockScreenNow() }
        .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(settingToggle("Layar kunci sederhana NestHome",
        "Jam besar, foto keluarga, dan telepon keluarga saat " +
        "layar menyala. Kunci bawaan HP tetap menjaga keamanan.",
        "layar_kunci_sederhana", false, group,
        R.drawable.ic_lock, settingColor("#5B54C7")))
    p.addView(settingAction("Lihat layar kunci sederhana",
        "Pratinjau jam, foto keluarga, dan telepon keluarga.",
        R.drawable.ic_eye, settingColor("#5B54C7")) { showSimpleLock() }
        .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(sectionHeader(R.drawable.ic_battery, settingColor("#2E7D32"),
        "Hemat baterai, hemat data, penyimpanan",
        "Hemat baterai mengurangi gerakan avatar dan animasi. " +
        "Hemat data membuat peramban NestHome tidak memuat " +
        "gambar situs otomatis."))
    p.addView(settingToggle("Hemat baterai",
        "Gerakan avatar dan animasi dikurangi supaya baterai awet.",
        "hemat_baterai", false, group,
        R.drawable.ic_battery, settingColor("#2E7D32")))
    p.addView(settingToggle("Hemat data",
        "Gambar di peramban NestHome tidak dimuat otomatis.",
        "hemat_data", false, group,
        R.drawable.ic_globe, settingColor("#2563A8")))
    val storageNow = storageWarningText()
    p.addView(cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(
            if (storageNow.isBlank()) R.drawable.ic_check
            else R.drawable.ic_alert,
            if (storageNow.isBlank()) teal else settingColor("#B91C1C"), 44),
            text(if (storageNow.isBlank())
                "Penyimpanan HP masih cukup. Bila hampir penuh, " +
                "NestHome memberi tahu di Beranda dengan bahasa " +
                "sederhana sebelum HP terasa lambat."
                else storageNow,
                14f, muted).apply {
                setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                setLineSpacing(0f, 1.25f)
            }))
    })
    p.addView(sectionHeader(R.drawable.ic_volume, settingColor("#2563A8"),
        "Suara dan getar ketukan",
        "Bunyi dan getar kecil saat tombol diketuk, dan sapaan " +
        "pagi bersuara bila keluarga mau."))
    p.addView(settingToggle("Suara ketukan",
        "Bunyi kecil saat tombol Beranda dan navigasi diketuk.",
        "suara_ketuk", false, group,
        R.drawable.ic_volume, settingColor("#2563A8")))
    p.addView(settingToggle("Getar ketukan",
        "Getar halus saat tombol Beranda dan navigasi diketuk.",
        "getar_ketuk", true, group,
        R.drawable.ic_touch, settingColor("#2563A8")))
    p.addView(settingToggle("Bunyi sapaan pagi",
        "Sekali sehari pagi hari, NestHome menyapa dengan suara " +
        "Bahasa Indonesia bila suara HP tersedia.",
        "sapaan_pagi_suara", false, group,
        R.drawable.ic_sun, settingColor("#D97706")))
    p.addView(sectionHeader(R.drawable.ic_ban, settingColor("#B91C1C"),
        "Blokir iklan",
        "Peramban bawaan dan pilihan VPN lokal, jujur batasnya."))
    p.addView(settingToggle("Blokir iklan di peramban NestHome",
        "Domain iklan yang dikenal diblokir di peramban bawaan aplikasi ini.",
        "adblock_browser", true, group,
        R.drawable.ic_ban, settingColor("#B91C1C")))
    p.addView(settingAction("Buka internet",
        "Peramban NestHome dengan blokir iklan.",
        R.drawable.ic_globe, settingColor("#2563A8")) { showBrowser() }
        .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    val vpnOn = prefs.getBoolean("adblock_vpn_running", false)
    p.addView(settingToggle("Blokir iklan aplikasi lain (VPN lokal)",
        "Android hanya mengizinkan ini lewat VPN lokal di HP ini sendiri. " +
        "Hanya alamat situs (DNS) yang diperiksa: domain iklan dijawab " +
        "tidak ada, isi aplikasi tidak dibaca dan tidak dikirim ke server " +
        "mana pun. VPN lain tidak bisa jalan bersamaan. Mati bawaan.",
        "adblock_vpn_mau", false, group,
        R.drawable.ic_shield, settingColor("#0F766E")))
    p.addView(settingAction(
        if (vpnOn) "Matikan VPN blokir iklan" else "Nyalakan VPN blokir iklan",
        if (vpnOn) "Iklan aplikasi lain tidak lagi diblokir."
        else "Hanya alamat iklan yang diblokir, di HP ini saja.",
        R.drawable.ic_shield, settingColor("#0F766E"),
        if (vpnOn) card else teal, if (vpnOn) ink else Color.WHITE) {
        if (vpnOn) {
            startService(Intent(this, AdBlockVpnService::class.java)
                .setAction(AdBlockVpnService.ACTION_STOP))
            prefs.edit().putBoolean("adblock_vpn_mau", false).apply()
            toast("VPN blokir iklan dimatikan.")
            mainHandler.postDelayed({ showSettingsGroup(group) }, 400)
        } else {
            prefs.edit().putBoolean("adblock_vpn_mau", true).apply()
            val prepare = VpnService.prepare(this)
            if (prepare != null) {
                showDialog("Izin VPN dari HP",
                    "HP akan meminta izin VPN. Layar izin itu dari sistem " +
                    "HP. VPN ini hanya di HP ini untuk memblokir alamat iklan.",
                    null, "Lanjut", {
                        startActivityForResult(prepare, 21); true
                    })
            } else {
                startService(Intent(this, AdBlockVpnService::class.java))
                toast("VPN blokir iklan dinyalakan.")
                mainHandler.postDelayed({ showSettingsGroup(group) }, 400)
            }
        }
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    val vpnStatus = cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(
            if (vpnOn) R.drawable.ic_check else R.drawable.ic_info,
            if (vpnOn) teal else gold, 42),
            text(if (vpnOn) "VPN blokir iklan sedang menyala."
                 else "VPN blokir iklan sedang mati. Tanpa VPN, iklan di " +
                     "aplikasi lain tidak bisa diblokir; kami tidak pura-pura bisa.",
                14f, muted).apply {
                setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                setLineSpacing(0f, 1.22f)
            }))
    }
    p.addView(vpnStatus)
}

internal fun MainActivity.settingsBahasa(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_globe, teal, t("choose_language"),
        "Indonesia, English, 日本語, Español, العربية. Arab tampil kanan ke kiri."))
    Logic.languages.forEach { (code, name) ->
        p.addView(settingChoice(name, R.drawable.ic_globe, teal, lang == code) {
            prefs.edit().putString("language", code).apply()
            showSettingsGroup("bahasa")
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
    }
}

internal fun MainActivity.settingsKeamanan2(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_sun, settingColor("#D97706"),
        t("kid_lock"),
        "Anak hanya membuka aplikasi yang diizinkan keluarga. Semua aplikasi, Terakhir dipakai, dan Pengaturan minta PIN keluarga. Batas jujur Android: tanpa Device Owner, anak yang paham tombol sistem masih bisa keluar lewat pengaturan HP; aktifkan pinning layar di bawah untuk kunci lebih kuat."))
    p.addView(settingToggle(t("kid_lock"),
        "Nyalakan untuk profil anak. Matikan hanya dengan PIN keluarga.",
        "kid_lock", false, group, R.drawable.ic_lock, settingColor("#D97706")))
    p.addView(settingAction("Aplikasi yang boleh dibuka anak",
        "Kosong berarti semua aplikasi boleh. Pilih supaya hanya yang aman.",
        R.drawable.ic_grid, settingColor("#D97706")) {
        showAppListPicker("kid_allowed", "Aplikasi anak",
            "Ketuk aplikasi yang boleh dibuka saat mode anak terkunci.")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(settingAction("Kunci layar Android (pinning)",
        "Android akan meminta persetujuan sistem. Keluar pinning mengikuti cara HP, lalu PIN keluarga tetap menjaga Pengaturan.",
        R.drawable.ic_lock, settingColor("#D97706")) {
        runCatching { startLockTask() }
            .onFailure { toast("Pinning layar tidak tersedia di HP ini.") }
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(sectionHeader(R.drawable.ic_clock, settingColor("#2563A8"),
        "Batas waktu layar anak",
        "Terpakai hari ini sekitar ${kidUsedSeconds() / 60} menit di mode anak."))
    p.addView(gridRow(listOf(0, 30, 60, 120).map { minutes ->
        settingChoice(if (minutes == 0) "Tanpa batas" else "$minutes menit",
            R.drawable.ic_clock, settingColor("#2563A8"),
            prefs.getInt("kid_limit_min", 0) == minutes) {
            prefs.edit().putInt("kid_limit_min", minutes).apply()
            showSettingsGroup(group)
        }
    }).apply { setPadding(0, dp(8), 0, 0) })
    p.addView(settingToggle("Jam istirahat anak",
        "Beranda berubah jadi layar istirahat pada jam yang dipilih.",
        "kid_bedtime_on", false, group,
        R.drawable.ic_moon, settingColor("#5B54C7"), refresh = true))
    if (prefs.getBoolean("kid_bedtime_on", false)) {
        p.addView(gridRow(listOf(19, 20, 21).map { hour ->
            settingChoice("Mulai $hour.00", R.drawable.ic_moon,
                settingColor("#5B54C7"), prefs.getInt("kid_bed_start", 20) == hour) {
                prefs.edit().putInt("kid_bed_start", hour).apply()
                showSettingsGroup(group)
            }
        }).apply { setPadding(0, dp(8), 0, 0) })
        p.addView(gridRow(listOf(5, 6, 7).map { hour ->
            settingChoice("Selesai $hour.00", R.drawable.ic_sun,
                settingColor("#D97706"), prefs.getInt("kid_bed_end", 6) == hour) {
                prefs.edit().putInt("kid_bed_end", hour).apply()
                showSettingsGroup(group)
            }
        }).apply { setPadding(0, dp(8), 0, 0) })
    }
    p.addView(sectionHeader(R.drawable.ic_bank, settingColor("#00529C"),
        "Kunci aplikasi sensitif",
        "Aplikasi bank dan dompet digital minta PIN keluarga sebelum dibuka."))
    p.addView(settingToggle("Kunci aplikasi keuangan",
        "Bank dan dompet digital yang dikenal otomatis minta PIN.",
        "lock_finance", false, group,
        R.drawable.ic_bank, settingColor("#00529C")))
    p.addView(settingAction("Pilih aplikasi yang dikunci PIN",
        "Tambahkan aplikasi lain yang harus minta PIN keluarga.",
        R.drawable.ic_key, settingColor("#00529C")) {
        showAppListPicker("locked_apps", "Aplikasi terkunci",
            "Ketuk aplikasi yang harus minta PIN keluarga sebelum dibuka.")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
}

internal fun MainActivity.settingsKeamanan3(p: LinearLayout, group: String) {
p.addView(sectionHeader(R.drawable.ic_key, settingColor("#B91C1C"),
    "PIN keluarga", "PIN menjaga pengaturan tidak terubah tidak sengaja."))
p.addView(settingAction("Ganti PIN keluarga",
    "Buat PIN 4 angka yang baru. PIN lama tidak dipakai lagi.",
    R.drawable.ic_key, settingColor("#B91C1C")) {
    prefs.edit().remove("pin").apply(); gatePin { showSettingsGroup(group) }
}.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
p.addView(settingAction("Kembali ke Beranda", "Selesai mengatur.",
    R.drawable.ic_back, teal, teal, Color.WHITE) { showHome() }
    .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
}

internal fun MainActivity.settingsCadangan(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_archive, settingColor("#5B54C7"),
        "Cadangan pengaturan keluarga",
        "Simpan pengaturan ke berkas, lalu impor di HP lain supaya tidak " +
        "mengatur ulang. PIN keluarga tidak ikut dicadangkan."))
    p.addView(gridRow(listOf(
        settingChoice("Ekspor cadangan", R.drawable.ic_upload,
            settingColor("#5B54C7"), true) { exportBackup() },
        settingChoice("Impor cadangan", R.drawable.ic_download,
            settingColor("#5B54C7"), false) { importBackup() }
    )).apply { setPadding(0, dp(8), 0, 0) })
    p.addView(settingToggle("Cadangan otomatis",
        "Pengaturan disimpan otomatis ke berkas di HP ini tiap aplikasi ditutup. Ekspor berkas untuk pindah HP, impor di HP baru.",
        "auto_backup", false, group,
        R.drawable.ic_archive, settingColor("#5B54C7")))
    p.addView(settingAction("Pulihkan cadangan otomatis",
        "Kembalikan pengaturan dari cadangan otomatis terakhir di HP ini.",
        R.drawable.ic_download, settingColor("#5B54C7")) {
        val f = File(filesDir, "nesthome-auto-backup.json")
        if (f.exists() && restoreBackup(f.readText(Charsets.UTF_8))) {
            toast("Cadangan otomatis dipulihkan."); showHome()
        } else toast("Belum ada cadangan otomatis.")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(sectionHeader(R.drawable.ic_cloud,
        settingColor("#2563A8"), "Cadangan Google Drive keluarga",
        "Opsional, tanpa akun dan tanpa login di NestHome. " +
        "Keluarga memilih Google Drive sendiri di pemilih " +
        "berkas HP; NestHome tidak tahu kata sandi dan tidak " +
        "mengunggah sendiri. Ekspor dan impor berkas biasa " +
        "di atas tetap bisa dipakai tanpa Drive."))
    p.addView(settingAction("Simpan cadangan ke Google Drive",
        "Pemilih berkas HP dibuka; pilih Google Drive dan " +
        "folder keluarga, lalu simpan nesthome-cadangan.json.",
        R.drawable.ic_cloud, settingColor("#2563A8")) {
        showDialog("Simpan ke Google Drive",
            "Layar berikutnya adalah pemilih berkas HP. Pilih " +
            "Google Drive, masuk dengan akun keluarga bila HP " +
            "meminta, lalu simpan berkas cadangannya. NestHome " +
            "tidak meminta atau menyimpan kata sandi Google.",
            null, "Lanjut", { exportBackup(); true })
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(settingAction("Ambil cadangan dari Google Drive",
        "Pemilih berkas HP dibuka; pilih berkas cadangan " +
        "NestHome dari Google Drive keluarga.",
        R.drawable.ic_download, settingColor("#2563A8")) {
        showDialog("Ambil dari Google Drive",
            "Layar berikutnya adalah pemilih berkas HP. Pilih " +
            "Google Drive lalu berkas nesthome-cadangan.json " +
            "yang pernah disimpan keluarga.",
            null, "Lanjut", { importBackup(); true })
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(settingAction("Bagikan cadangan ke aplikasi lain",
        "Kirim isi cadangan lewat aplikasi pilihan keluarga, " +
        "misalnya Drive atau email. PIN tidak ikut.",
        R.drawable.ic_upload, settingColor("#2563A8")) {
        runCatching {
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT,
                        "Cadangan pengaturan NestHome")
                    putExtra(Intent.EXTRA_TEXT, backupJson())
                }, "Bagikan cadangan NestHome"))
        }.onFailure { toast("Tidak ada aplikasi untuk membagikan.") }
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(settingAction("Ulangi panduan pertama",
        "Bahasa, profil, nama sapaan, dan PIN dalam empat langkah.",
        R.drawable.ic_sparkle, teal) { showOnboarding(0) }
        .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(sectionHeader(R.drawable.ic_info, teal, "Tentang",
        "NestHome, launcher pintasan untuk orang tua. Hanya pintasan, " +
        "tidak memaksa mengganti launcher bawaan."))
    val about = cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(R.drawable.ic_home, teal, 48),
            col(text("NestHome", 18f, ink, true),
                text("Versi 0.8.4 — A home screen that feels like home", 14f, muted).apply { setPadding(0, dp(2), 0, 0) },
                text("Dibuat untuk keluarga yang menyiapkan HP orang tua.",
                    14f, muted).apply {
                    setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f)
                }).apply {
                setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
            }))
    }
    p.addView(about)
    p.addView(settingAction("Kenapa Play Protect memperingatkan?",
        "Penjelasan jujur soal pemasangan dari tautan dan akses notifikasi.",
        R.drawable.ic_shield, settingColor("#B91C1C")) {
        showDialog("Kenapa Play Protect memperingatkan?",
            "NestHome dipasang dari tautan APK, bukan dari Play Store, " +
            "dan aplikasi ini menyatakan layanan akses notifikasi untuk " +
            "fitur Notifikasi besar. Google Play Protect memang memblokir " +
            "atau memperingatkan aplikasi dari luar Play Store yang bisa " +
            "membaca notifikasi, karena izin itu sering disalahgunakan " +
            "penipu untuk mencuri kode OTP.\n\n" +
            "Di NestHome, akses notifikasi mati bawaan dan hanya jalan " +
            "bila keluarga menyalakannya sendiri di pengaturan HP. Isinya " +
            "disimpan di HP ini saja. VPN blokir iklan juga mati bawaan. " +
            "Walaupun begitu, kami tidak bisa menjanjikan Play Protect " +
            "akan meloloskan APK dari tautan. Jalan paling bersih adalah " +
            "rilis lewat Play Store atau verifikasi pengembang Android. " +
            "Jangan matikan Play Protect hanya karena diminta orang lain; " +
            "pasang hanya APK yang benar-benar kamu kenal sumbernya.",
            null, "Saya mengerti", { true })
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
}
