package id.sapabapak.app

import id.sapabapak.app.logic.*
import java.util.Calendar
fun main() {
    check(Logic.greeting(7) == "Selamat pagi")
    check(Logic.greeting(13) == "Selamat siang")
    check(Logic.greeting(20) == "Selamat malam")
    val cal = Calendar.getInstance().apply { set(2026, 11, 30, 7, 17) }
    check(Logic.daysToTaspen(cal) == 2) { Logic.daysToTaspen(cal) }
    cal.set(Calendar.DAY_OF_MONTH, 1); check(Logic.daysToTaspen(cal) == 0)
    check(Logic.taspenCountdown(cal) == "Cair hari ini")
    cal.set(Calendar.DAY_OF_MONTH, 31); check(Logic.taspenCountdown(cal) == "Besok cair")
    cal.set(Calendar.DAY_OF_MONTH, 30); check(Logic.taspenCountdown(cal) == "2 hari lagi")
    check(Logic.taspenAuthNote(cal).contains("Awal bulan depan"))
    cal.set(Calendar.DAY_OF_MONTH, 10)
    check(Logic.taspenAuthNote(cal) == "Bulan ini sebelum tanggal 15.")
    val p = Logic.prayers(cal)
    check(p.size == 6 && p.zipWithNext().all { (a, b) -> a.minutes < b.minutes }) { p }
    check(p[4].minutes in 17 * 60..19 * 60) { p } // Maghrib sore
    check(Logic.pinHash("1234") != Logic.pinHash("1235"))
    check(Logic.zoneLabel(7 * 3600000) == "WIB")
    check(Logic.zoneLabel(8 * 3600000) == "WITA")
    check(Logic.zoneLabel(9 * 3600000) == "WIT")
    check(Logic.profiles.size == 12)
    check(Logic.profiles.map { it.id }.distinct().size == 12)
    check(Logic.profile("petani").name == "Petani")
    check(Logic.profile("tidak-ada").id == "pns")
    check(Logic.dailyQuote(0).second.contains("Al-Insyirah"))
    check(Logic.dailyQuote(7) == Logic.dailyQuote(0))
    val ids = listOf("b","a","c"); val nm = mapOf("a" to "Apel","b" to "Buku","c" to "Ceri")
    check(Logic.sortIds(ids, nm, emptyMap(), "nama", emptyList()) == listOf("a","b","c"))
    check(Logic.sortIds(ids, nm, mapOf("c" to 9,"a" to 2), "sering", emptyList()) == listOf("c","a","b"))
    check(Logic.sortIds(ids, nm, emptyMap(), "custom", listOf("c","a")) == listOf("c","a","b"))
    check(Logic.moveId(listOf("a","b","c"), 0, 2) == listOf("b","c","a"))
    check(Logic.moveId(listOf("a","b"), 5, 0) == listOf("a","b"))
    // Posisi folder drag and drop, tersimpan per profil.
    val folderKeys = listOf("sering", "sosmed", "bank", "keluarga")
    check(Logic.folderOrder(folderKeys, emptyList()) == folderKeys)
    check(Logic.folderOrder(folderKeys, listOf("bank", "sering")) ==
        listOf("bank", "sering", "sosmed", "keluarga"))
    check(Logic.folderOrder(folderKeys, listOf("aneh", "bank", "bank")) ==
        listOf("bank", "sering", "sosmed", "keluarga"))
    check(Logic.moveId(folderKeys, 3, 0) ==
        listOf("keluarga", "sering", "sosmed", "bank"))
    check(Logic.widgets.size == 23)
    check(Logic.defaultWidgets("pns").containsAll(listOf("sholat", "taspen")))
    check("sholat" !in Logic.defaultWidgets("sederhana"))
    check("sholat" !in Logic.defaultWidgets("petani"))
    check(Logic.widgetOrder(listOf("baterai", "kata", "aneh")).take(2) == listOf("baterai", "kata"))
    check(Logic.widgetOrder(emptyList()).size == Logic.widgets.size)
    check(Logic.millisToNextMinute(0L) == 60_050L)
    check(Logic.millisToNextMinute(59_000L) == 1_050L)
    check(Logic.millisToNextMinute(60_000L) == 60_050L)
    check(Logic.ringTarget(15, 80) == 12)
    check(Logic.ringTarget(15, 100) == 15)
    check(Logic.ringTarget(0, 80) == 0)
    check(Logic.isAdHost("pagead2.googlesyndication.com"))
    check(Logic.isAdHost("doubleclick.net"))
    check(!Logic.isAdHost("taspen.co.id"))
    check(!Logic.isAdHost("notdoubleclick.net.evil.example"))
    check(Logic.isFinancePackage("id.dana"))
    check(!Logic.isFinancePackage("com.whatsapp"))
    check(Logic.suspiciousLink("http://hadiah.example"))
    check(Logic.suspiciousLink("https://192.168.0.1/login"))
    check(!Logic.suspiciousLink("https://taspen.co.id/"))
    check(Logic.homeOrder(listOf("a","b","c"), listOf("c","x")) == listOf("c","a","b"))
    check(Logic.settingsGroups.size == 11)
    check(Logic.searchSettingsGroups("volume").map { it.id } == listOf("keamanan"))
    check(Logic.searchSettingsGroups("").size == 11)
    check(Logic.profile("anakceria").folders == listOf("belajar", "bermain", "cerita"))
    check(Logic.defaultWidgets("anakceria") == listOf("cerita", "hitung", "senter", "kontak"))
    check(Logic.kidsStories.size >= 5)
    check(Logic.widgets.map { it.id }.distinct().size == 23)
    check(Logic.recentLabel(1_000_000L, 990_000L) == "Baru saja")
    check(Logic.recentLabel(1_000_000L, 700_000L) == "5 menit lalu")
    check(Logic.recentLabel(10_000_000L, 2_800_000L) == "2 jam lalu")
    check(Logic.mergeRecent(listOf(mapOf("a" to 5L, "b" to 9L),
        mapOf("a" to 12L))) == listOf("a" to 12L, "b" to 9L))
    check(Logic.calculate("12+8") == "20")
    check(Logic.calculate("7×6") == "42")
    check(Logic.calculate("10÷4") == "2.5")
    check(Logic.calculate("10÷0") == "Tidak bisa")
    check(Logic.calculate("5−9") == "-4")
    check(Logic.timerLabel(65) == "1:05")
    check(Logic.timerLabel(0) == "0:00")
    check(Logic.searchSettingsGroups("senter").map { it.id } == listOf("widget"))
    // Gaya UI: minimal 10, beda tata letak, anak sendiri, tersimpan per profil.
    check(Logic.uiStyles.size >= 10)
    check(Logic.uiStyles.map { it.id }.distinct().size == Logic.uiStyles.size)
    check(Logic.uiStyles.map { it.name }.containsAll(listOf(
        "Bento Modern","Grid Klasik","Daftar Besar","Kartu Melayang",
        "Ubin Warna","Minimal Tenang","Majalah","Lingkaran Lembut",
        "Neon Malam","Anak Ceria Animasi","Lansia Kontras","Kertas Hangat")))
    check(Logic.uiStyle("anak").header == 3 && Logic.uiStyle("anak").colorful)
    check(Logic.uiStyle("daftar").layout == 1 && Logic.uiStyle("bento").layout == 0)
    check(Logic.uiStyle("majalah").serif && Logic.uiStyle("neon").bg.isNotEmpty())
    check(Logic.uiStyle("lansia").fontBoost > 1f)
    check(Logic.uiStyle("tidak-ada").id == "bento")
    check(Logic.defaultStyle("anakceria") == "anak")
    check(Logic.defaultStyle("pns") == "kertas")
    check(Logic.profiles.all { pr -> Logic.uiStyles.any { it.id == Logic.defaultStyle(pr.id) } })
    check(Logic.searchSettingsGroups("bento").map { it.id } == listOf("tampilan"))
    check(Logic.searchSettingsGroups("gaya").map { it.id } == listOf("tampilan"))
    // Wallpaper: lebih dari 20, dewasa dan anak, bawaan per profil sah.
    check(Logic.wallpapers.size > 20)
    check(Logic.wallpapers.map { it.id }.distinct().size == Logic.wallpapers.size)
    check(Logic.wallpapers.map { it.name }.containsAll(listOf(
        "Sawah Pagi","Masjid Fajar","Pelangi Ceria","Kelinci Bunga",
        "Roket Bintang","Gajah Balon","Malam Tenang","Pantai Perahu")))
    check(Logic.profiles.all { pr ->
        val d = Logic.defaultWallpaper(pr.id)
        d == "tanpa" || Logic.wallpaper(d) != null
    })
    check(Logic.defaultWallpaper("anakceria") == "wp12")
    check(Logic.wallpaper("tidak-ada") == null)
    check(Logic.searchSettingsGroups("wallpaper").map { it.id } == listOf("tampilan"))
    // Widget setengah 2x2 berpasangan kanan-kiri, tidak dipaksa tengah:
    // Kalender setengah, berikutnya penuh, setengah lain sesudahnya.
    check(Logic.homeRows(listOf(1, 2, 1), 2) == listOf(listOf(0, 2), listOf(1)))
    check(Logic.homeRows(listOf(1, 1, 2), 2) == listOf(listOf(0, 1), listOf(2)))
    check(Logic.homeRows(listOf(2, 1), 2) == listOf(listOf(0), listOf(1)))
    check(Logic.homeRows(listOf(1, 2, 2), 2) == listOf(listOf(0), listOf(1), listOf(2)))
    check(Logic.homeRows(listOf(1, 1, 1, 1), 4) == listOf(listOf(0, 1, 2, 3)))
    check(Logic.homeRows(listOf(1, 2), 1) == listOf(listOf(0), listOf(1)))
    check(Logic.homeRows(emptyList(), 2).isEmpty())
    // Resize widget: seret pegangan kanan bawah, lebar dan tinggi.
    check(Logic.resizeWidget(false, 1, 60f, 0f) == (true to 1))
    check(Logic.resizeWidget(true, 1, -60f, 0f) == (false to 1))
    check(Logic.resizeWidget(false, 1, 10f, 10f) == (false to 1))
    check(Logic.resizeWidget(false, 1, 0f, 60f) == (false to 2))
    check(Logic.resizeWidget(false, 1, 0f, -60f) == (false to 0))
    check(Logic.resizeWidget(true, 0, 0f, 200f) == (true to 2))
    check(Logic.resizeWidget(false, 2, 0f, -200f) == (false to 0))
    check(Logic.widgetHeightDp(0) < Logic.widgetHeightDp(1))
    check(Logic.widgetHeightDp(1) < Logic.widgetHeightDp(2))
    check(Logic.widgetSizeLabel(false, 2) == "Setengah \u2022 Tinggi")
    check(Logic.widgetSizeLabel(true, 0) == "Penuh \u2022 Pendek")
    check(Logic.searchSettingsGroups("resize").isNotEmpty())
    // Wallpaper gelap: jumlah sama dengan terang, semua gelap.
    check(Logic.darkWallpapers.size == Logic.wallpapers.size)
    check(Logic.darkWallpapers.size == 24)
    check(Logic.darkWallpapers.all { it.dark })
    check(Logic.darkWallpapers.map { it.id }.distinct().size == 24)
    check(Logic.darkWallpapers.map { it.name }.containsAll(listOf(
        "Masjid Malam","Pola Islami Malam","Pelangi Malam","Kelinci Bulan",
        "Roket Malam","Gajah Bulan","Kota Tenang")))
    check(Logic.profiles.all { pr ->
        val d = Logic.defaultDarkWallpaper(pr.id)
        d == "tanpa" || Logic.darkWallpaper(d) != null
    })
    check(Logic.defaultDarkWallpaper("pns") == "wpd00")
    check(Logic.defaultDarkWallpaper("anakceria") == "wpd18")
    check(Logic.searchSettingsGroups("wallpaper").map { it.id } == listOf("tampilan"))
    check(Logic.searchSettingsGroups("gerakan").map { it.id } == listOf("tampilan"))
    // NestHome v0.6.0
    check(Logic.languages.size == 5)
    check(Logic.languages.map { it.first } == listOf("id","en","ja","es","ar"))
    check(Logic.uiStrings.values.all { it.size == 5 && it.all { v -> v.isNotBlank() } })
    check(Logic.tr("home", "ja") == "ホーム")
    check(Logic.greetingLang(8, "en") == "Good morning")
    check(Logic.isBedtime(21, 20, 6)); check(Logic.isBedtime(5, 20, 6))
    check(!Logic.isBedtime(12, 20, 6)); check(!Logic.isBedtime(21, 20, 20))
    check(Logic.screenTimeExceeded(3600, 60)); check(!Logic.screenTimeExceeded(3599, 60))
    check(!Logic.screenTimeExceeded(99999, 0))
    check(Logic.kidAllowed("a.b", emptyList())); check(!Logic.kidAllowed("a.b", listOf("c.d")))
    check(Logic.isLockedApp("id.dana", emptyList(), true))
    check(!Logic.isLockedApp("id.dana", emptyList(), false))
    check(Logic.widgets.any { it.id == "suara" })
    check(Logic.searchSettingsGroups("bahasa").map { it.id } == listOf("bahasa"))

    // NestHome v0.7.0
    check(Logic.badgeLabel(0) == ""); check(Logic.badgeLabel(3) == "3")
    check(Logic.badgeLabel(120) == "99+")
    check(Logic.searchMatches("wa keluarga", "WhatsApp", "chat keluarga"))
    check(!Logic.searchMatches("wa bank", "WhatsApp", "chat keluarga"))
    check(Logic.searchRank("wa", "WhatsApp") < Logic.searchRank("wa", "Keluarga"))
    check(Logic.iconCornerPercent("bulat") == 50)
    check(Logic.iconCornerPercent("squircle") == 28)
    check(Logic.iconCornerPercent("kotak") == 8)
    check(Logic.visibleApps(listOf("a","b","c"), listOf("b")) == listOf("a","c"))
    check(Logic.duplicateLabel("WhatsApp", "Kerja") == "WhatsApp (Kerja)")
    check(Logic.duplicateLabel("WhatsApp", "") == "WhatsApp")
    val birthdays = Logic.parseBirthdays("Ibu|5|1;Anak|30|12;rusak")
    check(birthdays.size == 2)
    check(Logic.serializeBirthdays(birthdays) == "Ibu|5|1;Anak|30|12")
    val bcal = Calendar.getInstance().apply { set(2026, 11, 30, 10, 0) }
    check(Logic.daysToBirthday(bcal, 30, 12) == 0)
    check(Logic.daysToBirthday(bcal, 31, 12) == 1)
    check(Logic.daysToBirthday(bcal, 5, 1) == 6)
    check(Logic.birthdayLabel(0) == "Hari ini")
    check(Logic.storageWarning(100L*1024*1024, 32L*1024*1024*1024).contains("hampir penuh"))
    check(Logic.storageWarning(10L*1024*1024*1024, 32L*1024*1024*1024) == "")
    check(Logic.avatars.size == 50)
    check(Logic.illustrations.size == 50)
    check(Logic.illustrationIndices("Masjid").size == 4)
    check(Logic.illustrationLabel(-1) == "Tanpa ilustrasi")
    check(Logic.illustrationLabel(-2) == "Garis emas bawaan")
    check(Logic.searchSettingsGroups("ilustrasi").any { it.id == "ilustrasi" })
    check(Logic.avatars.map { it.name }.distinct().size == 50)
    check(Logic.avatarGroups.all { (id, _) -> Logic.avatarIndices(id).isNotEmpty() })
    check(Logic.avatarIndices("anak").size >= 6)
    check(Logic.avatarIndices("lansia").size >= 6)
    check(Logic.avatarIndices("pekerjaan").size >= 12)
    check(Logic.avatars.any { it.name.contains("putri") })
    check(Logic.avatars.any { it.name.contains("putra") })
    check(Logic.searchSettingsGroups("avatar").map { it.id } == listOf("avatar"))
    check(Logic.searchSettingsGroups("badge").map { it.id } == listOf("keamanan"))
    check(Logic.searchSettingsGroups("ulang tahun").map { it.id } == listOf("keluarga"))
    check(Logic.tr("search", "ja") == "検索")

    // NestHome v0.7.2: auto close recent dengan jeda dan pengecualian.
    check(Logic.autoCloseDelays == listOf(0, 15, 30, 60, 180))
    check(Logic.autoCloseDelayLabel(0) == "Manual saja")
    check(Logic.autoCloseDelayLabel(60) == "1 jam")
    check(Logic.autoCloseDelayLabel(180) == "3 jam")
    check(Logic.autoCloseCheckIntervalMinutes(0) == 0)
    check(Logic.autoCloseCheckIntervalMinutes(15) == 15)
    check(Logic.autoCloseCheckIntervalMinutes(180) == 60)
    val openedLongAgo = Logic.RecentUsage("com.example.game",
        lastForegroundAt = 0L, lastBackgroundAt = 10L * 60_000L)
    // Baru pindah aplikasi: belum ditutup walaupun dibuka lama sebelumnya.
    check(!Logic.shouldAutoClose(11L * 60_000L, openedLongAgo, 15))
    check(!Logic.shouldAutoClose(24L * 60_000L, openedLongAgo, 15))
    check(Logic.shouldAutoClose(25L * 60_000L, openedLongAgo, 15))
    check(!Logic.shouldAutoClose(999L * 60_000L, openedLongAgo, 0))
    check(!Logic.shouldAutoClose(999L * 60_000L,
        Logic.RecentUsage("com.example.game", lastForegroundAt = 1L), 15))
    check(!Logic.shouldAutoClose(999L * 60_000L,
        Logic.RecentUsage("com.example.game",
            lastForegroundAt = 900L * 60_000L,
            lastBackgroundAt = 10L * 60_000L), 15))
    check(Logic.autoCloseProtectionReason("com.whatsapp", "WhatsApp")
        .contains("komunikasi"))
    check(Logic.autoCloseProtectionReason("id.dana", "DANA")
        .contains("keuangan"))
    check(Logic.autoCloseProtectionReason("com.spotify.music", "Spotify")
        .contains("musik"))
    check(Logic.autoCloseProtectionReason("com.google.android.apps.maps", "Maps")
        .contains("navigasi"))
    check(Logic.autoCloseProtectionReason("com.example.game", "Game",
        familyExcluded = listOf("com.example.game")).contains("keluarga"))
    check(Logic.autoCloseProtectionReason("com.example.game", "Game",
        activePackages = listOf("com.example.game")).contains("aktif"))
    check(Logic.autoCloseProtectionReason("com.android.settings", "Pengaturan",
        systemApp = true).contains("sistem"))
    check(Logic.autoCloseProtectionReason("com.example.game", "Game") == "")
    check(Logic.heavyRecentLabel(500L * 1024 * 1024,
        3L * 60 * 60_000L, 1L, 30).contains("Besar"))
    check(Logic.heavyRecentLabel(500L * 1024 * 1024,
        30L * 60_000L, 1L, 30) == "")
    check(Logic.heavyRecentLabel(50L * 1024 * 1024,
        3L * 60 * 60_000L, 1L, 30) == "")
    check(Logic.searchSettingsGroups("auto close").map { it.id } == listOf("aplikasi"))
    check(Logic.searchSettingsGroups("jeda").map { it.id } == listOf("aplikasi"))

    // v0.8.0 halaman Beranda, gestur, dock, ikon adaptif, suara.
    check(Logic.homeScreenCount(null, "anakceria") == 3)
    check(Logic.homeScreenCount(3, "mahasiswa") == 3)
    check(Logic.homeScreenCount(1, "kantoran") == 2)
    check(Logic.homeScreenCount(5, "anak") == 3)
    check(Logic.homeScreenCount(null, "pns") == 1)
    check(Logic.homeScreenCount(3, "lansia") == 1)
    check(Logic.isParentHomeProfile("pns") &&
        Logic.isParentHomeProfile("lansia") &&
        !Logic.isParentHomeProfile("anakceria"))
    check(Logic.swipeHomePage(0, 3, true) == 1)
    check(Logic.swipeHomePage(2, 3, true) == 2)
    check(Logic.swipeHomePage(0, 3, false) == 0)
    check(Logic.classifyGesture(-120f, 10f, 0f, 1, 250) == "geser-kiri")
    check(Logic.classifyGesture(120f, 10f, 0f, 1, 250) == "geser-kanan")
    check(Logic.classifyGesture(10f, -200f, 0f, 1, 250) == "")
    check(Logic.classifyGesture(0f, 0f, 80f, 2, 300) == "cubit")
    check(Logic.classifyGesture(0f, 0f, 0f, 3, 200) == "tiga-jari")
    check(Logic.classifyGesture(0f, 0f, 0f, 3, 900) == "")
    check(Logic.dockCount(2) == 3 && Logic.dockCount(9) == 5)
    // v0.8.2 klarifikasi: general 2-3 screen geser samping seperti
    // launcher umum, orang tua 1 screen scroll ke bawah.
    check(Logic.defaultHomeScreen("widget_kalender", 2) == 0)
    check(Logic.defaultHomeScreen("folder_sosmed", 2) == 1)
    check(Logic.defaultHomeScreen("semua", 2) == 1)
    check(Logic.defaultHomeScreen("semua", 3) == 2)
    check(Logic.defaultHomeScreen("folder_sosmed", 1) == 0)
    // Anak Ceria: Belajar screen matahari, Bermain screen roket,
    // Cerita screen ikan laut.
    check(Logic.defaultHomeScreen("folder_belajar", 3, "anakceria") == 0)
    check(Logic.defaultHomeScreen("folder_bermain", 3, "anakceria") == 1)
    check(Logic.defaultHomeScreen("folder_cerita", 3, "anakceria") == 2)
    check(Logic.defaultHomeScreen("folder_cerita", 2, "anakceria") == 1)
    check(Logic.defaultHomeScreen("widget_cerita", 3, "anakceria") == 0)
    // v0.8.3: isi dibagi seimbang, tiap screen pas satu layar.
    check(Logic.homeScreenCount(null, "mahasiswa") == 3)
    check(Logic.homeScreenCount(2, "mahasiswa") == 2)
    check(Logic.defaultHomeScreen("widget_sering", 3) == 1)
    check(Logic.defaultHomeScreen("widget_catatan", 3) == 2)
    check(Logic.defaultHomeScreen("widget_kontak", 3) == 2)
    check(Logic.defaultHomeScreen("widget_kontak", 2) == 1)
    check(Logic.defaultHomeScreen("app_WhatsApp", 3) == 0)
    check(Logic.defaultHomeScreen("widget_hitung", 3, "anakceria") == 1)
    check(Logic.defaultHomeScreen("widget_terakhir", 3, "anakceria") == 1)
    check(Logic.defaultHomeScreen("widget_suara", 3, "anakceria") == 2)
    check(Logic.defaultHomeScreen("app_Kamera", 3, "anakceria") == 1)
    check(Logic.defaultHomeScreen("semua", 3, "anakceria") == 1)
    check(Logic.blockHomePage(9, 3) == 2)
    // v0.8.4: minimal 10 animasi ganti screen, mengikuti jari.
    check(Logic.screenAnimations.size >= 10)
    check(Logic.screenAnimations.map { it.id }.distinct().size ==
        Logic.screenAnimations.size)
    check(Logic.screenAnimation("kubus").name == "Putar kubus")
    check(Logic.screenAnimation("tidak-ada").id == "geser")
    check(Logic.screenAnimation(null).id == "geser")
    check(Logic.screenDragProgress(180f, 360f) == 0.5f)
    check(Logic.screenDragProgress(-720f, 360f) == -1f)
    check(Logic.screenDragProgress(10f, 0f) == 0f)
    check(Logic.screenShouldSettle(-70f, 0f))
    check(Logic.screenShouldSettle(-30f, -700f))
    check(!Logic.screenShouldSettle(-30f, 700f))
    check(!Logic.screenShouldSettle(-20f, -900f))
    check(Logic.searchSettingsGroups("animasi pindah screen")
        .map { it.id } == listOf("tampilan"))
    check(Logic.blockHomePage(2, 1) == 0)
    check(Logic.adaptiveIconIndex("com.whatsapp", false, 6) in 0..5)
    check(Logic.voiceBestMatch("buka WhatsApp",
        listOf("Gmail", "WhatsApp", "Kamera")) == 1)
    check(Logic.voiceBestMatch("wa", listOf("Gmail", "WhatsApp")) == 1)
    check(Logic.voiceBestMatch("aplikasi antah berantah",
        listOf("Gmail", "WhatsApp")) == -1)
    // Obat opsional, acara keluarga, jadwal sekolah.
    val meds = Logic.parseMedicines("Vitamin|07.00,19.00|sesudah makan;Antasida|21.30|")
    check(meds.size == 2 && meds[0].times == listOf("07:00", "19:00"))
    check(Logic.parseMedicines(Logic.serializeMedicines(meds)) == meds)
    check(Logic.nextMedicineToday(meds, 8 * 60)?.second == "19:00")
    check(Logic.nextMedicineToday(meds, 22 * 60) == null)
    check(Logic.parseMedicines("rusak").isEmpty())
    val events = Logic.parseFamilyEvents(
        "Arisan|2027-01-05|09.00|Rumah Ibu;Pengajian|2026-12-31|19.30|Masjid")
    check(events.map { it.title } == listOf("Pengajian", "Arisan"))
    check(Logic.upcomingEvents(events, "2027-01-01").map { it.title } ==
        listOf("Arisan"))
    val lessons = Logic.parseSchoolLessons(
        "Matematika|1|07.00|Ruang 3;Bahasa|3|08.30|")
    check(Logic.schoolDayOfWeek(2) == 1 && Logic.schoolDayOfWeek(1) == 7)
    check(Logic.schoolToday(lessons, 2).map { it.title } == listOf("Matematika"))
    check(Logic.schoolToday(lessons, 1).isEmpty())
    // Cuaca BMKG: kode adm4 dan pilihan slot, tanpa mengarang.
    check(Logic.validAdm4("34.71.01.1001"))
    check(!Logic.validAdm4("34.71.01"))
    check(!Logic.validAdm4("yogyakarta"))
    check(Logic.bmkgCities.all { Logic.validAdm4(it.adm4) })
    check(Logic.bmkgSlotIndex(listOf("2026-12-30 13:00:00",
        "2026-12-30 16:00:00", "2026-12-30 19:00:00"),
        "2026-12-30 15:00:00") == 1)
    check(Logic.bmkgSlotIndex(listOf("2026-12-30 13:00:00"),
        "2026-12-30 23:00:00") == 0)
    check(Logic.bmkgSlotIndex(emptyList(), "2026-12-30 15:00:00") == -1)
    check(Logic.searchSettingsGroups("gestur").map { it.id }
        .containsAll(listOf("tampilan", "aplikasi")))
    check(Logic.searchSettingsGroups("obat").map { it.id }
        .containsAll(listOf("keluarga", "widget")))
    check(Logic.searchSettingsGroups("bmkg").map { it.id } == listOf("widget"))
    println("LogicTest OK: " + p.joinToString { "${it.name} ${it.text}" })
}
