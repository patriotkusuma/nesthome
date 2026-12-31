package id.sapabapak.app.settings.groups

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.AutoCloseEngine
import id.sapabapak.app.apps.*
import id.sapabapak.app.browser.*
import id.sapabapak.app.folder.*
import id.sapabapak.app.home.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.security.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

import id.sapabapak.app.settings.*

/** Pengaturan Aplikasi dan folder. */
internal fun MainActivity.settingsAplikasi(p: LinearLayout, group: String) {
p.addView(sectionHeader(R.drawable.ic_folder, settingColor("#2563A8"),
    "Folder aplikasi",
    "Tambah aplikasi terpasang ke folder. Posisi folder dan isi folder " +
    "juga bisa diseret langsung di Beranda dan di dalam folder."))
listOf("sering", "sosmed", "bank", "belanja", "belajar", "kerja", "keluarga").forEach { key ->
    val (fIcon, fColor) = folderIcon(key)
    val added = customApps(key)
    val box = cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(fIcon, fColor, 46),
            col(text(folderTitle(key), 17f, ink, true)
                    .apply { setLineSpacing(0f, 1.1f) },
                text(if (added.isEmpty()) "Belum ada aplikasi tambahan"
                     else "${added.size} aplikasi tambahan", 13f, muted)
                    .apply { setPadding(0, dp(2), 0, 0) })
                .apply { setPadding(dp(11), 0, dp(8), 0); layoutParams = lp(0, -2, 1f) },
            text("Tambah", 14f, Color.WHITE, true, true).oneLine().apply {
                background = rounded(teal, 16)
                setPadding(dp(15), dp(10), dp(15), dp(10)); isClickable = true
                setOnClickListener { showAppPicker(key) }
                contentDescription = "Tambah aplikasi ke folder ${folderTitle(key)}"
            }))
    }
    added.forEach { pkg ->
        box.addView(row(
            appIconViewPkg(appLabel(pkg), listOf(pkg), 42,
                R.drawable.ic_grid, fColor),
            text(appLabel(pkg), 16f, ink, true).apply {
                setPadding(dp(10), 0, dp(6), 0); layoutParams = lp(0, -2, 1f)
                setLineSpacing(0f, 1.12f)
            },
            iconBadge(R.drawable.ic_trash, settingColor("#B91C1C"), 40).apply {
                isClickable = true
                contentDescription = "Hapus ${appLabel(pkg)} dari folder ${folderTitle(key)}"
                setOnClickListener {
                    saveCustomApps(key, customApps(key) - pkg); showSettingsGroup(group)
                }
            }
        ).apply { setPadding(0, dp(10), 0, 0) })
    }
    p.addView(box)
}
}

internal fun MainActivity.settingsAplikasi2(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_sort, settingColor("#D97706"),
        "Posisi Beranda",
        "Di Beranda, tekan lama widget, tombol depan, folder, atau kontak, " +
        "lalu seret dan lepaskan. Urutan tersimpan per profil."))
    p.addView(settingAction("Kembalikan posisi Beranda",
        "Urutan Beranda dan folder kembali seperti semula.",
        R.drawable.ic_home, teal) {
        val reset = prefs.edit().remove("home_order_${prof.id}")
            .remove("folder_pos_${prof.id}").remove("contact_order")
        prefs.all.keys.filter {
            it.startsWith("home_page_${prof.id}_")
        }.forEach { reset.remove(it) }
        reset.apply()
        toast("Posisi Beranda dikembalikan."); showSettingsGroup(group)
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(settingAction("Internet dengan blokir iklan",
        "Peramban bawaan NestHome, domain iklan yang dikenal diblokir.",
        R.drawable.ic_globe, settingColor("#2563A8")) { showBrowser() }
        .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(sectionHeader(R.drawable.ic_grid,
        settingColor("#2563A8"), "Jumlah screen Beranda",
        if (Logic.isParentHomeProfile(prof.id))
            "Untuk profil ${prof.name}, Beranda hanya 1 screen " +
            "yang digulir ke bawah. Semua blok terlihat dalam " +
            "satu guliran, tidak ada screen samping yang " +
            "membingungkan orang tua."
        else "Untuk profil ${prof.name}, Beranda punya 2 atau " +
            "3 screen geser samping seperti launcher pada " +
            "umumnya, bawaan 3 screen supaya isi tiap " +
            "screen pas satu layar. Pilihan 2 screen lebih " +
            "padat. Titik screen ada di bawah blok. Di mode " +
            "edit, ketuk lencana Screen pada blok untuk " +
            "memindahkannya ke screen berikutnya."))
    p.addView(gridRow(
        (if (Logic.isParentHomeProfile(prof.id)) listOf(1)
         else listOf(2, 3)).map { count ->
        settingChoice("$count screen", R.drawable.ic_grid,
            settingColor("#2563A8"), homePageCount() == count) {
            if (Logic.isParentHomeProfile(prof.id)) {
                toast("Profil orang tua hanya satu screen " +
                    "scroll ke bawah.")
            } else {
                prefs.edit().putInt("home_pages_${prof.id}", count)
                    .apply()
                homePage = Logic.clampHomePage(homePage, count)
                toast("Beranda profil ${prof.name} sekarang " +
                    "$count screen geser samping.")
                showSettingsGroup(group)
            }
        }
    }).apply { setPadding(0, dp(8), 0, 0) })
    p.addView(text(
        if (Logic.isParentHomeProfile(prof.id))
            "Geser samping tidak dipakai di profil ini."
        else "Screen pertama untuk widget utama dan aplikasi " +
            "depan, screen kedua untuk folder, screen ketiga " +
            "untuk widget tambahan, kontak, Semua aplikasi, " +
            "dock, dan Pengaturan. Tiap screen pas satu layar " +
            "tanpa gulir ke bawah. Blok yang sudah dipindah " +
            "keluarga tetap di screen pilihannya.",
        14f, muted).apply {
        setPadding(dp(4), dp(8), dp(4), 0)
        setLineSpacing(0f, 1.25f)
    })
    p.addView(sectionHeader(R.drawable.ic_home, teal, "Dock bawah",
        "Baris aplikasi di bawah Beranda. Aplikasi dan jumlahnya " +
        "bisa diganti keluarga, 3 sampai 5 tombol."))
    p.addView(gridRow((3..5).map { count ->
        settingChoice("$count tombol", R.drawable.ic_grid, teal,
            Logic.dockCount(prefs.getInt(
                "dock_count_${prof.id}", 4)) == count) {
            prefs.edit().putInt("dock_count_${prof.id}", count).apply()
            showSettingsGroup(group)
        }
    }).apply { setPadding(0, dp(8), 0, 0) })
    val dockNow = dockPackages()
    p.addView(settingAction("Pilih aplikasi dock",
        "Sekarang: " + dockNow.joinToString(", ") { dockLabel(it) } +
        ". Ketuk aplikasi untuk menambah atau mengurangi; urutan " +
        "mengikuti urutan memilih.",
        R.drawable.ic_home, teal) {
        showAppListPicker("dock_apps_${prof.id}",
            "Aplikasi dock bawah",
            "Ketuk aplikasi yang mau tampil di dock bawah " +
            "Beranda, 3 sampai 5 tombol. Telepon dan Pesan " +
            "besar NestHome tetap ada bila tidak diganti.",
            "aplikasi")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(settingAction("Kembalikan dock bawaan",
        "Telepon, Pesan, Kamera, Galeri.",
        R.drawable.ic_home, teal) {
        prefs.edit().remove("dock_apps_${prof.id}")
            .remove("dock_count_${prof.id}").apply()
        toast("Dock bawah dikembalikan.")
        showSettingsGroup(group)
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
}

internal fun MainActivity.settingsAplikasi3(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_eye, settingColor("#5B54C7"),
        "Sembunyikan aplikasi",
        "Aplikasi yang disembunyikan tidak tampil di Semua " +
        "aplikasi dan pencarian. Membuka daftarnya minta PIN " +
        "keluarga lagi, dan aplikasi bisa ditampilkan kembali " +
        "dari daftar yang sama."))
    val hiddenNow = hiddenApps()
    p.addView(settingAction("Pilih aplikasi yang disembunyikan",
        if (hiddenNow.isEmpty()) "Belum ada aplikasi yang disembunyikan."
        else "${hiddenNow.size} aplikasi sedang disembunyikan.",
        R.drawable.ic_eye, settingColor("#5B54C7")) {
        gatePin {
            showAppListPicker("hidden_apps", "Sembunyikan aplikasi",
                "Ketuk aplikasi yang mau disembunyikan dari Semua " +
                "aplikasi dan pencarian. Ketuk lagi untuk " +
                "menampilkannya kembali.", "aplikasi")
        }
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    val duplicates = cachedApps().filter { it.profileLabel.isNotBlank() }
    p.addView(sectionHeader(R.drawable.ic_grid, settingColor("#2563A8"),
        "Aplikasi ganda dan profil kerja",
        if (duplicates.isEmpty())
            "HP ini belum menunjukkan aplikasi ganda atau profil " +
            "kerja. Bila nanti diaktifkan di pengaturan HP, " +
            "aplikasinya tampil terpisah di Semua aplikasi dan " +
            "pencarian dengan tanda (Ganda) atau (Kerja)."
        else
            "${duplicates.size} aplikasi ganda/profil kerja " +
            "terdeteksi dan tampil terpisah di Semua aplikasi " +
            "dan pencarian dengan tanda (Ganda) atau (Kerja): " +
            duplicates.joinToString(", ") { it.displayLabel } + "."))
}

internal fun MainActivity.settingsAplikasi4(p: LinearLayout, group: String) {
    val self = this
    p.addView(sectionHeader(R.drawable.ic_clock,
        settingColor("#B91C1C"), "Auto close aplikasi recent",
        "Aplikasi lama ditutup sesudah jeda pilihan keluarga, " +
        "bukan langsung saat baru pindah aplikasi. Mati bawaan. " +
        "Android hanya mengizinkan NestHome meminta proses latar " +
        "ditutup; aplikasi yang sedang dipakai tidak bisa " +
        "dibunuh paksa, dan kartu recent bawaan HP tidak bisa " +
        "dihapus dari sini."))
    p.addView(settingToggle("Auto close aplikasi recent",
        "Nyalakan hanya bila keluarga mau. Aplikasi ditutup " +
        "sesudah jeda di bawah, sejak aplikasi ditinggalkan.",
        "auto_close_enabled", false, group,
        R.drawable.ic_clock, settingColor("#B91C1C"),
        refresh = true))
    p.addView(row(iconBadge(R.drawable.ic_clock,
            settingColor("#B91C1C"), 42),
        text("Jeda sebelum ditutup", 17f, ink, true).apply {
            setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
        }).apply { setPadding(0, dp(16), 0, dp(2)) })
    p.addView(gridRow(Logic.autoCloseDelays.map { minutes ->
        settingChoice(Logic.autoCloseDelayLabel(minutes),
            R.drawable.ic_clock, settingColor("#B91C1C"),
            prefs.getInt("auto_close_delay_min", 30) == minutes) {
            prefs.edit().putInt("auto_close_delay_min", minutes).apply()
            AutoCloseEngine.schedule(self)
            showSettingsGroup(group)
        }
    }).apply { setPadding(0, dp(8), 0, 0) })
    val excludedNow = AutoCloseEngine.familyExcluded(this)
    p.addView(settingAction("Aplikasi yang jangan ditutup",
        if (excludedNow.isEmpty())
            "Belum ada pengecualian keluarga. WhatsApp dan " +
                "komunikasi penting, keuangan, musik, navigasi, " +
                "telepon, dan unduhan sudah dilindungi bawaan."
        else excludedNow.size.toString() +
            " aplikasi dikecualikan keluarga, selain perlindungan bawaan.",
        R.drawable.ic_shield, teal) {
        showAppListPicker("auto_close_excluded",
            "Jangan ditutup otomatis",
            "Ketuk aplikasi yang tidak boleh ditutup otomatis. " +
                "WhatsApp, keuangan, musik, navigasi, telepon, " +
                "dan unduhan sudah dilindungi tanpa dipilih.",
            "aplikasi")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    val usageOn = AutoCloseEngine.hasUsageAccess(this)
    p.addView(settingAction(
        if (usageOn) "Izin data penggunaan menyala"
        else "Izinkan lihat aplikasi terakhir",
        if (usageOn)
            "NestHome bisa tahu kapan aplikasi ditinggalkan, " +
                "jadi jeda dihitung dengan benar."
        else
            "Tanpa izin ini auto close tidak menutup apa pun, " +
                "karena NestHome tidak tahu kapan aplikasi " +
                "ditinggalkan. Tutup semua manual tetap bisa.",
        R.drawable.ic_check, teal,
        if (usageOn) card else teal,
        if (usageOn) ink else Color.WHITE) {
        if (!usageOn) showDialog("Pengaturan HP",
            "Layar berikutnya adalah pengaturan sistem HP, " +
            "tampilannya tidak bisa kami ubah. Cari NestHome lalu " +
            "nyalakan izin akses data penggunaannya. Izin ini " +
            "hanya untuk melihat aplikasi terakhir dan kapan " +
            "ditinggalkan, di HP ini saja. Bisa dimatikan kapan saja.",
            null, "Lanjut", {
                runCatching {
                    startActivity(Intent(
                        Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }.onFailure {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                }
                true
            })
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    val lastAt = prefs.getLong("auto_close_last_at", 0L)
    val lastCount = prefs.getInt("auto_close_last_count", 0)
    p.addView(cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(R.drawable.ic_info, gold, 42),
            text(when {
                !prefs.getBoolean("auto_close_enabled", false) ->
                    "Auto close sedang mati. Tombol Tutup semua " +
                        "di Terakhir dipakai tetap bisa dipakai manual."
                prefs.getInt("auto_close_delay_min", 30) == 0 ->
                    "Pilihan manual saja: tidak ada aplikasi yang " +
                        "ditutup sendiri. Pakai Tutup semua di " +
                        "Terakhir dipakai bila perlu."
                lastAt > 0L ->
                    "Terakhir diperiksa " +
                        Logic.recentLabel(System.currentTimeMillis(),
                            lastAt).lowercase() + ": " + lastCount +
                        " aplikasi diminta ditutup. Aplikasi aktif " +
                        "dan yang dilindungi tidak disentuh."
                else ->
                    "Auto close menyala. Pemeriksaan pertama " +
                        "menunggu jeda dan jadwal berkala HP."
            }, 14f, muted).apply {
                setPadding(dp(11), 0, 0, 0)
                layoutParams = lp(0, -2, 1f)
                setLineSpacing(0f, 1.22f)
            }))
    })
}

internal fun MainActivity.settingsAplikasi5(p: LinearLayout, group: String) {
p.addView(sectionHeader(R.drawable.ic_home, settingColor("#2563A8"),
    "Jadikan layar utama di Samsung",
    "Pilihan saja, tidak memaksa. Bisa kembali ke One UI Home kapan saja."))
p.addView(text(
    "NestHome hanya pintasan, tidak memaksa. Bila keluarga mau, NestHome " +
    "bisa jadi layar utama HP Samsung ini:\n\n" +
    "1. Ketuk tombol di bawah ini.\n" +
    "2. Pilih NestHome, lalu ketuk Jadikan bawaan.\n" +
    "3. Tombol Home dan gestur geser ke atas dari bawah akan membuka NestHome.\n\n" +
    "Untuk kembali ke tampilan Samsung semula, ketuk tombol yang sama lalu " +
    "pilih One UI Home. Di Beranda NestHome juga ada tombol Launcher bawaan " +
    "untuk pindah keluar kapan saja tanpa mengubah pengaturan.",
    16f, ink).apply { setLineSpacing(0f, 1.25f) })
p.addView(settingAction("Pilih layar utama Samsung",
    "Pilih NestHome atau kembali ke One UI Home.",
    R.drawable.ic_home, settingColor("#2563A8")) {
    showDialog("Pengaturan HP Samsung",
        "Layar berikutnya adalah pengaturan bawaan HP Samsung, " +
        "tampilannya tidak bisa kami ubah. Di sana pilih NestHome " +
        "lalu Jadikan bawaan, atau pilih One UI Home untuk kembali " +
        "ke tampilan Samsung semula.",
        null, "Lanjut", {
            try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
            catch (e: Exception) {
                toast("Buka Pengaturan Samsung, Aplikasi, Aplikasi bawaan, Aplikasi layar utama.")
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
            true
        })
}.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })

}
