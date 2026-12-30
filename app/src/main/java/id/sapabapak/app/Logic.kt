package id.sapabapak.app

import java.security.MessageDigest
import java.util.Calendar
import kotlin.math.*

object Logic {
    fun greeting(hour: Int): String = when (hour) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..17 -> "Selamat sore"
        else -> "Selamat malam"
    }

    val dayNames = listOf("Minggu","Senin","Selasa","Rabu","Kamis","Jumat","Sabtu")
    val monthNames = listOf("Januari","Februari","Maret","April","Mei","Juni","Juli","Agustus","September","Oktober","November","Desember")

    /** Label zona waktu Indonesia yang dikenal keluarga, bukan GMT+07:00. */
    fun zoneLabel(rawOffsetMillis: Int): String = when (rawOffsetMillis / 3600000) {
        7 -> "WIB"; 8 -> "WITA"; 9 -> "WIT"
        else -> {
            val h = rawOffsetMillis / 3600000
            if (h >= 0) "GMT+$h" else "GMT$h"
        }
    }

    fun dateText(cal: Calendar): String =
        "${dayNames[cal.get(Calendar.DAY_OF_WEEK)-1]}, ${cal.get(Calendar.DAY_OF_MONTH)} ${monthNames[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.YEAR)}"

    /** Hari sampai tanggal 1 bulan depan (pensiun cair). 0 bila hari ini tanggal 1. */
    fun daysToTaspen(cal: Calendar): Int {
        val d = cal.get(Calendar.DAY_OF_MONTH)
        if (d == 1) return 0
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH) - d + 1
    }

    /** Chip hitung mundur kartu Pensiun Taspen. */
    fun taspenCountdown(cal: Calendar): String = when (val d = daysToTaspen(cal)) {
        0 -> "Cair hari ini"
        1 -> "Besok cair"
        else -> "$d hari lagi"
    }

    /**
     * Pengingat autentikasi Andal by Taspen. Menurut PT Taspen, peserta
     * pensiun diimbau autentikasi rutin tiap awal bulan sebelum tanggal 15
     * (taspen.co.id, berita 7 Mei 2026). Tanpa jumlah uang karangan.
     */
    fun taspenAuthNote(cal: Calendar): String =
        if (cal.get(Calendar.DAY_OF_MONTH) < 15)
            "Bulan ini sebelum tanggal 15."
        else
            "Awal bulan depan, sebelum tanggal 15."

    /** Milidetik sampai awal menit berikutnya (+50ms supaya menit sudah berganti). */
    fun millisToNextMinute(nowMillis: Long): Long =
        60_000L - (nowMillis % 60_000L) + 50L

    fun pinHash(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest("sapa-bapak:$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }

    data class Prayer(val name: String, val minutes: Int) {
        val text: String get() = "%02d.%02d".format(minutes / 60, minutes % 60)
    }

    /**
     * Hitungan sholat sederhana acuan Yogyakarta (-7.8, 110.4), zona WIB,
     * sudut Kemenag (Subuh 20, Isya 18) + ihtiyath 2 menit. Perkiraan;
     * jadwal tepat ada di Qiblatku.
     */
    fun prayers(cal: Calendar, lat: Double = -7.8, lon: Double = 110.4, tz: Double = 7.0): List<Prayer> {
        val doy = cal.get(Calendar.DAY_OF_YEAR).toDouble()
        val decl = -23.44 * cos(Math.toRadians(360.0 / 365.0 * (doy + 10)))
        val b = Math.toRadians(360.0 / 365.0 * (doy - 81))
        val eot = 9.87 * sin(2 * b) - 7.53 * cos(b) - 1.5 * sin(b) // menit
        val noon = 12 * 60 - eot + (tz * 15 - lon) * 4
        fun hourAngle(altDeg: Double): Double {
            val c = (sin(Math.toRadians(altDeg)) - sin(Math.toRadians(lat)) * sin(Math.toRadians(decl))) /
                    (cos(Math.toRadians(lat)) * cos(Math.toRadians(decl)))
            return Math.toDegrees(acos(c.coerceIn(-1.0, 1.0))) * 4 // menit
        }
        val sunrise = noon - hourAngle(-0.833)
        val sunset = noon + hourAngle(-0.833)
        // Ashar Syafi'i: bayangan = tinggi benda + bayangan tengah hari
        val asrAlt = Math.toDegrees(atan(1.0 / (1.0 + tan(Math.toRadians(abs(lat - decl))))))
        return listOf(
            Prayer("Subuh", (noon - hourAngle(-20.0) + 2).roundToInt()),
            Prayer("Terbit", (sunrise - 2).roundToInt()),
            Prayer("Dzuhur", (noon + 2).roundToInt()),
            Prayer("Ashar", (noon + hourAngle(asrAlt) + 2).roundToInt()),
            Prayer("Maghrib", (sunset + 2).roundToInt()),
            Prayer("Isya", (noon + hourAngle(-18.0) + 2).roundToInt())
        )
    }

    fun nextPrayer(cal: Calendar): Prayer {
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val list = prayers(cal).filter { it.name != "Terbit" }
        return list.firstOrNull { it.minutes > now } ?: list.first()
    }

    // ---------- profil ----------
    data class Profile(
        val id: String, val name: String, val desc: String,
        val bg: String, val ink: String, val muted: String,
        val primary: String, val accent: String,
        val defaultName: String, val salam: Boolean,
        val layout: Int, // 0 klasik dua kolom, 1 grid besar, 2 daftar baris
        val showPrayer: Boolean, val showTaspen: Boolean,
        val folders: List<String>, val avatar: Int
    )
    val profiles = listOf(
        Profile("pns","Pensiunan PNS","Taspen, Qiblatku, keluarga","#FFF7E8","#173B35","#5B726C","#0F766E","#C98A1B","Pak",true,0,true,true,listOf("sosmed","bank"),0),
        Profile("ibu","Ibu Rumah Tangga","Belanja, keluarga, resep","#FFF5F2","#3D2430","#7A5A68","#C2487A","#E08A3C","Bu",true,1,false,false,listOf("belanja","sosmed"),1),
        Profile("petani","Petani","Cuaca, harga, kabar desa","#F3F7E9","#24351C","#5F7052","#4C7A34","#C98A1B","Pak",true,2,false,false,listOf("sosmed","bank"),4),
        Profile("pedagang","Pedagang","Toko, pembayaran, pelanggan","#FFF6EA","#3A2A18","#7A6650","#D97706","#0F766E","Bu",true,1,false,false,listOf("belanja","bank"),5),
        Profile("guru","Guru","Kelas, berkas, jadwal","#EFF4FB","#1D2F47","#5A6E88","#2563A8","#E08A3C","Pak Guru",true,2,false,false,listOf("belajar","sosmed"),6),
        Profile("mahasiswa","Mahasiswa","Kuliah, tugas, musik","#F0F0FA","#26264A","#62628A","#5B54C7","#E05A8A","Kak",false,1,false,false,listOf("belajar","sosmed"),7),
        Profile("anak","Anak Sekolah","Belajar dan tontonan aman","#EEF7FD","#1E3A4C","#5A7A8F","#1E88C7","#F2A93B","Dik",true,1,false,false,listOf("belajar"),8),
        Profile("anakceria","Anak Ceria","Karakter lucu, belajar dan bermain","#FFF6DE","#27324D","#66708A","#F59E0B","#0EA5A4","Adik",true,1,false,false,listOf("belajar","bermain","cerita"),8),
        Profile("kantoran","Pekerja Kantoran","Email, rapat, berkas","#F2F4F6","#232B33","#5E6B76","#3D5A73","#C98A1B","Pak",false,2,false,false,listOf("kerja","bank"),9),
        Profile("lansia","Lansia Umum","Tombol paling besar, sederhana","#FFF8EC","#33291A","#75654E","#9A6A1F","#0F766E","Mbah",true,2,true,false,listOf("sosmed"),2),
        Profile("muslim","Muslim Harian","Sholat, Qur'an, dzikir","#EFF7F2","#173B35","#5B726C","#0B6B4F","#C9A227","Pak",true,0,true,false,listOf("sosmed","bank"),0),
        Profile("sederhana","Sederhana","Seperlunya saja, bersih","#F7F7F5","#262626","#6B6B6B","#3F4A4A","#8A8A7A","Pak",false,2,false,false,listOf("sosmed"),2)
    )
    fun profile(id: String): Profile = profiles.firstOrNull { it.id == id } ?: profiles[0]

    // ---------- gaya UI Beranda (terpisah dari profil dan nama) ----------
    /**
     * Gaya tampilan: tata letak, bentuk kartu, dan rasa yang benar-benar
     * beda, bukan cuma warna profil. Dipilih terpisah dari profil/nama dan
     * tersimpan per profil. Warna kosong berarti mengikuti profil aktif.
     * layout: 0 dua kolom, 1 satu kolom daftar besar.
     * header: 0 biasa, 1 majalah huruf besar, 2 minimal ringkas,
     *         3 adegan anak beranimasi, 4 neon malam.
     * button: 0 ubin besar, 1 baris lebar.
     */
    data class UiStyle(
        val id: String, val name: String, val desc: String,
        val layout: Int, val header: Int, val button: Int,
        val radius: Int, val gap: Int, val elevation: Int,
        val bg: String = "", val card: String = "", val ink: String = "",
        val muted: String = "", val primary: String = "", val accent: String = "",
        val colorful: Boolean = false, val outline: Boolean = false,
        val serif: Boolean = false, val fontBoost: Float = 1f
    )
    val uiStyles = listOf(
        UiStyle("bento","Bento Modern","Kartu-kartu besar berdampingan, rapi dan segar",
            0,0,0,28,12,2, colorful=true),
        UiStyle("grid","Grid Klasik","Ubin persegi teratur seperti launcher biasa",
            0,0,0,12,8,0, outline=true),
        UiStyle("daftar","Daftar Besar","Satu kolom baris lebar, paling mudah dibaca",
            1,0,1,16,10,1),
        UiStyle("melayang","Kartu Melayang","Kartu putih terangkat dengan bayangan lembut",
            0,0,0,32,14,14),
        UiStyle("ubin","Ubin Warna","Ubin berwarna cerah, tombol langsung terlihat",
            0,0,0,22,10,2, colorful=true),
        UiStyle("minimal","Minimal Tenang","Datar, lega, tanpa garis dan bayangan",
            0,2,1,8,16,0, bg="#FAFAF8", card="#FAFAF8", ink="#262626",
            muted="#6B6B6B", primary="#3F4A4A", accent="#8A8A7A"),
        UiStyle("majalah","Majalah","Judul besar seperti majalah, isi satu kolom",
            1,1,1,4,12,0, bg="#FDFBF6", card="#FFFFFF", ink="#1A1A1A",
            muted="#5C554A", primary="#8A3324", accent="#C98A1B",
            outline=true, serif=true),
        UiStyle("lingkaran","Lingkaran Lembut","Kartu membulat penuh, rasa ramah dan lembut",
            0,0,0,40,12,2),
        UiStyle("neon","Neon Malam","Latar gelap, garis menyala, untuk malam hari",
            0,4,0,20,12,0, bg="#0B1026", card="#151B3D", ink="#F2F5FF",
            muted="#A7B4E8", primary="#22D3EE", accent="#F472B6", outline=true),
        UiStyle("anak","Anak Ceria Animasi","Karakter bergerak, warna cerah, tombol memantul",
            0,3,0,30,12,3, bg="#FFF6DE", card="#FFFFFF", ink="#27324D",
            muted="#5B6B84", primary="#C2610A", accent="#0B7C7B", colorful=true),
        UiStyle("lansia","Lansia Kontras","Huruf paling besar, hitam putih tegas",
            1,0,1,12,12,0, bg="#FFFFFF", card="#FFFFFF", ink="#000000",
            muted="#222222", primary="#004D40", accent="#7A4D00",
            outline=true, fontBoost=1.18f),
        UiStyle("kertas","Kertas Hangat","Krem hangat seperti kertas, tenang dan akrab",
            0,0,1,18,10,1, serif=true)
    )
    fun uiStyle(id: String): UiStyle = uiStyles.firstOrNull { it.id == id } ?: uiStyles[0]

    // ---------- wallpaper Beranda hasil generate ----------
    /**
     * 24 wallpaper hasil generate (dewasa dan anak), dipilih di
     * Pengaturan Tampilan dan tersimpan per profil. Gambar dikompres
     * ringan (360x640 WebP) supaya APK tetap kecil. dark=true berarti
     * gambarnya gelap, lapisan penenang di atasnya dibuat lebih pekat
     * supaya tulisan Beranda tetap terbaca kontras.
     */
    data class WallpaperDef(val id: String, val name: String, val dark: Boolean = false)
    val wallpapers = listOf(
        WallpaperDef("wp00", "Sawah Pagi"),
        WallpaperDef("wp01", "Pola Islami Lembut"),
        WallpaperDef("wp02", "Masjid Fajar"),
        WallpaperDef("wp03", "Gelombang Batik"),
        WallpaperDef("wp04", "Sungai di Bukit"),
        WallpaperDef("wp05", "Gunung Senja"),
        WallpaperDef("wp06", "Lingkaran Mint"),
        WallpaperDef("wp07", "Lavender Pagi"),
        WallpaperDef("wp08", "Bukit Pasir"),
        WallpaperDef("wp09", "Ombak Biru"),
        WallpaperDef("wp10", "Daun Sage"),
        WallpaperDef("wp11", "Matahari Senja"),
        WallpaperDef("wp12", "Pelangi Ceria"),
        WallpaperDef("wp13", "Kelinci Bunga"),
        WallpaperDef("wp14", "Kucing Bulan"),
        WallpaperDef("wp15", "Roket Bintang"),
        WallpaperDef("wp16", "Ikan Ceria"),
        WallpaperDef("wp17", "Gajah Balon"),
        WallpaperDef("wp18", "Desa Pantai"),
        WallpaperDef("wp19", "Kopi dan Buku"),
        WallpaperDef("wp20", "Bunga Matahari"),
        WallpaperDef("wp21", "Malam Tenang", dark = true),
        WallpaperDef("wp22", "Hutan Bambu"),
        WallpaperDef("wp23", "Pantai Perahu")
    )
    fun wallpaper(id: String): WallpaperDef? = wallpapers.firstOrNull { it.id == id }
    /**
     * 24 wallpaper gelap hasil generate, jumlahnya sama dengan yang
     * terang, untuk tema gelap: latar dalam gelap supaya tulisan putih
     * Beranda tetap terbaca. Dipilih terpisah dari wallpaper terang dan
     * tersimpan per profil; tema gelap memakai pilihan ini.
     */
    val darkWallpapers = listOf(
        WallpaperDef("wpd00", "Masjid Malam", dark = true),
        WallpaperDef("wpd01", "Pola Islami Malam", dark = true),
        WallpaperDef("wpd02", "Sawah Bulan", dark = true),
        WallpaperDef("wpd03", "Gunung Bintang", dark = true),
        WallpaperDef("wpd04", "Sungai Malam", dark = true),
        WallpaperDef("wpd05", "Batik Gelap", dark = true),
        WallpaperDef("wpd06", "Ombak Malam", dark = true),
        WallpaperDef("wpd07", "Hutan Pinus Malam", dark = true),
        WallpaperDef("wpd08", "Desa Lampu Malam", dark = true),
        WallpaperDef("wpd09", "Kopi Malam", dark = true),
        WallpaperDef("wpd10", "Lavender Gelap", dark = true),
        WallpaperDef("wpd11", "Daun Malam", dark = true),
        WallpaperDef("wpd12", "Pantai Bulan", dark = true),
        WallpaperDef("wpd13", "Bukit Senja", dark = true),
        WallpaperDef("wpd14", "Lingkaran Neon", dark = true),
        WallpaperDef("wpd15", "Bambu Kunang", dark = true),
        WallpaperDef("wpd16", "Senja Ungu", dark = true),
        WallpaperDef("wpd17", "Kota Tenang", dark = true),
        WallpaperDef("wpd18", "Pelangi Malam", dark = true),
        WallpaperDef("wpd19", "Kelinci Bulan", dark = true),
        WallpaperDef("wpd20", "Kucing Bintang", dark = true),
        WallpaperDef("wpd21", "Roket Malam", dark = true),
        WallpaperDef("wpd22", "Ikan Bercahaya", dark = true),
        WallpaperDef("wpd23", "Gajah Bulan", dark = true)
    )
    fun darkWallpaper(id: String): WallpaperDef? =
        darkWallpapers.firstOrNull { it.id == id }
    /** Wallpaper gelap bawaan per profil; "tanpa" berarti warna gaya saja. */
    fun defaultDarkWallpaper(profileId: String): String = when (profileId) {
        "pns", "muslim" -> "wpd00"
        "ibu" -> "wpd10"
        "petani" -> "wpd02"
        "pedagang" -> "wpd09"
        "guru", "lansia" -> "wpd11"
        "mahasiswa" -> "wpd14"
        "anak" -> "wpd21"
        "anakceria" -> "wpd18"
        "kantoran" -> "wpd17"
        else -> "tanpa"
    }
    /** Wallpaper bawaan per profil; "tanpa" berarti warna gaya saja. */
    fun defaultWallpaper(profileId: String): String = when (profileId) {
        "pns", "muslim" -> "wp02"
        "ibu" -> "wp20"
        "petani" -> "wp00"
        "pedagang" -> "wp11"
        "guru", "lansia" -> "wp10"
        "mahasiswa" -> "wp07"
        "anak" -> "wp15"
        "anakceria" -> "wp12"
        "kantoran" -> "wp06"
        else -> "tanpa"
    }

    /**
     * Baris grid Beranda dua kolom: blok penuh (span 2) sendirian selebar
     * layar, blok setengah (span 1) berpasangan kanan-kiri. Blok setengah
     * yang berikutnya blok penuh tetap dicarikan pasangan setengah lain
     * sesudahnya, tidak dipaksa di tengah sendirian (bug widget Kalender
     * 2x2). Urutan blok tidak diubah; yang berubah hanya pasangan
     * tampilannya. Blok setengah yang benar-benar tidak punya pasangan
     * jadi baris sendiri dan direntangkan selebar layar oleh pemanggil.
     */
    fun homeRows(spans: List<Int>, columns: Int): List<List<Int>> {
        if (columns <= 1) return spans.indices.map { listOf(it) }
        if (columns > 2) {
            val rows = mutableListOf<List<Int>>()
            var i = 0
            while (i < spans.size) {
                val row = mutableListOf<Int>()
                var used = 0
                while (i < spans.size && used + spans[i] <= columns) {
                    row.add(i); used += spans[i]; i++
                }
                if (row.isEmpty()) { row.add(i); i++ }
                rows.add(row)
            }
            return rows
        }
        val used = BooleanArray(spans.size)
        val rows = mutableListOf<List<Int>>()
        for (i in spans.indices) {
            if (used[i]) continue
            if (spans[i] >= columns) {
                rows.add(listOf(i)); used[i] = true
            } else {
                val pair = (i + 1 until spans.size)
                    .firstOrNull { !used[it] && spans[it] < columns }
                if (pair != null) {
                    rows.add(listOf(i, pair)); used[i] = true; used[pair] = true
                } else {
                    rows.add(listOf(i)); used[i] = true
                }
            }
        }
        return rows
    }
    /** Gaya bawaan per profil; keluarga bisa menggantinya kapan saja. */
    fun defaultStyle(profileId: String): String = when (profileId) {
        "anakceria" -> "anak"
        "anak" -> "ubin"
        "lansia" -> "daftar"
        "sederhana" -> "minimal"
        "ibu", "pedagang", "mahasiswa" -> "bento"
        "kantoran" -> "grid"
        else -> "kertas"
    }

    // ---------- kata hari ini (ayat pendek bersumber, berganti tiap hari) ----------
    val dailyQuotes = listOf(
        "Sesungguhnya bersama kesulitan ada kemudahan." to "QS. Al-Insyirah ayat 6",
        "Maka ingatlah kepada-Ku, Aku pun akan ingat kepadamu." to "QS. Al-Baqarah ayat 152",
        "Allah tidak membebani seseorang melainkan sesuai kesanggupannya." to "QS. Al-Baqarah ayat 286",
        "Dan Dia bersamamu di mana pun kamu berada." to "QS. Al-Hadid ayat 4",
        "Maka sesungguhnya bersama kesulitan ada kemudahan." to "QS. Al-Insyirah ayat 5",
        "Mintalah pertolongan dengan sabar dan sholat." to "QS. Al-Baqarah ayat 153",
        "Dan cukuplah Allah sebagai penolong." to "QS. An-Nisa ayat 45"
    )
    fun dailyQuote(dayOfYear: Int): Pair<String, String> =
        dailyQuotes[((dayOfYear % dailyQuotes.size) + dailyQuotes.size) % dailyQuotes.size]

    // ---------- urutan folder ----------
    /** mode: nama | sering | custom. ids stabil, counts hitungan ketuk lokal. */
    fun sortIds(ids: List<String>, names: Map<String, String>,
                counts: Map<String, Int>, mode: String,
                customOrder: List<String>): List<String> = when (mode) {
        "sering" -> ids.sortedWith(compareByDescending<String> { counts[it] ?: 0 }
            .thenBy { (names[it] ?: it).lowercase() })
        "custom" -> ids.sortedBy { val i = customOrder.indexOf(it); if (i < 0) Int.MAX_VALUE else i }
        else -> ids.sortedBy { (names[it] ?: it).lowercase() }
    }
    // ---------- widget Beranda ----------
    data class WidgetDef(val id: String, val name: String, val desc: String, val full: Boolean)
    val widgets = listOf(
        WidgetDef("kata", "Kata hari ini", "Ayat pendek bersumber, berganti tiap hari", true),
        WidgetDef("sholat", "Jadwal Sholat", "Sholat berikutnya dan hitung mundur", false),
        WidgetDef("taspen", "Pensiun Taspen", "Hitung mundur cair dan autentikasi Andal", false),
        WidgetDef("kalender", "Kalender", "Tanggal hari ini dan tanggal penting", false),
        WidgetDef("cuaca", "Cuaca BMKG", "Prakiraan cuaca asli BMKG sesuai lokasi pilihan keluarga", false),
        WidgetDef("kontak", "Kontak keluarga", "Telepon keluarga sekali ketuk", true),
        WidgetDef("sering", "Sering dipakai", "Aplikasi yang paling sering dibuka", true),
        WidgetDef("catatan", "Catatan", "Catatan keluarga di Beranda", false),
        WidgetDef("pengingat", "Pengingat", "Pengingat umum keluarga", false),
        WidgetDef("foto", "Foto keluarga", "Jalan pintas galeri foto", false),
        WidgetDef("jamdunia", "Jam dunia", "Jam Jakarta, Makkah, London, New York", false),
        WidgetDef("baterai", "Baterai dan penyimpanan", "Sisa baterai dan ruang HP", false),
        WidgetDef("terakhir", "Terakhir dipakai", "Aplikasi yang baru saja dibuka", true),
        WidgetDef("senter", "Lampu senter", "Nyalakan dan matikan senter HP", false),
        WidgetDef("kalkulator", "Kalkulator besar", "Hitung tambah, kurang, kali, bagi", true),
        WidgetDef("hitung", "Penghitung", "Tasbih dan hitungan umum", false),
        WidgetDef("timer", "Timer masak", "Hitung mundur 5 sampai 30 menit", false),
        WidgetDef("musik", "Musik", "Putar, jeda, dan buka aplikasi musik", false),
        WidgetDef("peta", "Peta", "Jalan pintas membuka peta", false),
        WidgetDef("cerita", "Cerita anak", "Cerita pendek, ketuk untuk cerita lain", true),
        WidgetDef("suara", "Pesan suara keluarga", "Rekam dan putar pesan suara di Beranda", true),
        WidgetDef("obat", "Pengingat obat", "Jadwal obat dan kesehatan, opsional per profil", false),
        WidgetDef("acara", "Acara dan jadwal sekolah", "Acara keluarga terdekat dan jadwal sekolah anak hari ini", true)
    )
    /** Cerita anak pendek buatan sendiri, berganti dengan tombol Cerita lain. */
    val kidsStories = listOf(
        "Matahari Kecil" to "Matahari Kecil bangun pagi-pagi. Ia menyapa bunga, burung, dan teman-temannya. Semua tersenyum karena hari yang cerah.",
        "Kelinci dan Wortel" to "Kelinci menemukan wortel besar di kebun. Ia membaginya dengan landak dan kura-kura. Makan bersama terasa lebih enak.",
        "Roket Kertas" to "Dika membuat roket dari kertas. Roketnya terbang melewati awan, lalu mendarat pelan di taman. Dika tertawa gembira.",
        "Ikan Kecil Berani" to "Ikan Kecil berenang melewati rumput laut yang tinggi. Ia berani, tetapi tetap dekat dengan ibunya. Sampai di rumah, ia bercerita dengan bangga.",
        "Bintang yang Hilang" to "Satu bintang kecil bersembunyi di balik awan. Bulan memanggilnya pelan. Bintang itu muncul lagi dan langit berkilau."
    )
    /** Keterangan waktu terakhir dipakai, bahasa awam. */
    fun recentLabel(nowMillis: Long, thenMillis: Long): String {
        val diff = (nowMillis - thenMillis).coerceAtLeast(0)
        val minutes = diff / 60_000
        return when {
            minutes < 1 -> "Baru saja"
            minutes < 60 -> "$minutes menit lalu"
            minutes < 24 * 60 -> "${minutes / 60} jam lalu"
            minutes < 48 * 60 -> "Kemarin"
            else -> "${minutes / (24 * 60)} hari lalu"
        }
    }
    /** Gabungkan waktu terakhir dipakai dari beberapa sumber, terbaru dulu. */
    fun mergeRecent(sources: List<Map<String, Long>>, limit: Int = 12): List<Pair<String, Long>> {
        val merged = mutableMapOf<String, Long>()
        sources.forEach { source -> source.forEach { (pkg, time) ->
            if (time > (merged[pkg] ?: 0L)) merged[pkg] = time
        } }
        return merged.entries.map { it.key to it.value }
            .sortedByDescending { it.second }.take(limit)
    }
    /** Kalkulator besar: hitung berurutan tambah, kurang, kali, bagi. */
    fun calculate(expression: String): String {
        val tokens = expression.replace(" ", "")
            .replace("×", "*").replace("÷", "/").replace("−", "-")
        if (tokens.isBlank()) return "0"
        val parts = mutableListOf<String>()
        var current = ""
        tokens.forEachIndexed { index, ch ->
            if (ch in "+-*/" && index > 0 && current.isNotEmpty() &&
                current.last() !in "+-*/") {
                parts.add(current); parts.add(ch.toString()); current = ""
            } else current += ch
        }
        if (current.isNotEmpty()) parts.add(current)
        var result = parts.firstOrNull()?.toDoubleOrNull() ?: return "Tidak bisa"
        var i = 1
        while (i + 1 < parts.size) {
            val value = parts[i + 1].toDoubleOrNull() ?: return "Tidak bisa"
            result = when (parts[i]) {
                "+" -> result + value
                "-" -> result - value
                "*" -> result * value
                "/" -> if (value == 0.0) return "Tidak bisa" else result / value
                else -> return "Tidak bisa"
            }
            i += 2
        }
        return if (result == result.toLong().toDouble() &&
            kotlin.math.abs(result) < 1e15) result.toLong().toString()
        else "%.6f".format(java.util.Locale.US, result).trimEnd('0').trimEnd('.')
    }
    /** Sisa timer sebagai menit:detik. */
    fun timerLabel(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
    /** Widget bawaan per profil: non-Muslim tidak dipaksa jadwal sholat. */
    fun defaultWidgets(profileId: String): List<String> = when (profileId) {
        "pns" -> listOf("kata", "sholat", "taspen", "sering", "kontak")
        "muslim" -> listOf("kata", "sholat", "sering", "kontak")
        "lansia" -> listOf("kalender", "kontak", "sering", "baterai")
        "ibu" -> listOf("kalender", "sering", "kontak", "catatan")
        "petani" -> listOf("cuaca", "kalender", "sering", "kontak")
        "pedagang" -> listOf("kalender", "sering", "catatan", "kontak")
        "guru", "mahasiswa", "anak" -> listOf("kalender", "pengingat", "sering", "catatan")
        "anakceria" -> listOf("cerita", "hitung", "senter", "kontak")
        "kantoran" -> listOf("kalender", "jamdunia", "sering", "pengingat")
        else -> listOf("kalender", "sering", "kontak")
    }
    // ---------- resize widget Beranda ----------
    /**
     * Ukuran widget: lebar Setengah/Penuh dan tinggi Pendek/Sedang/Tinggi
     * (level 0/1/2). Di mode edit Beranda keluarga menyeret pegangan
     * resize di pojok kanan bawah widget: seret ke kanan jadi Penuh, ke
     * kiri jadi Setengah, ke bawah lebih tinggi, ke atas lebih pendek.
     * Ukuran tersimpan per profil, pasangan setengah tetap sama tinggi.
     */
    fun widgetHeightDp(level: Int): Int = when (level.coerceIn(0, 2)) {
        0 -> 104
        2 -> 204
        else -> 150
    }
    fun widgetHeightLabel(level: Int): String = when (level.coerceIn(0, 2)) {
        0 -> "Pendek"
        2 -> "Tinggi"
        else -> "Sedang"
    }
    fun widgetSizeLabel(full: Boolean, level: Int): String =
        (if (full) "Penuh" else "Setengah") + " • " + widgetHeightLabel(level)
    /**
     * Ukuran baru dari seretan pegangan resize (dx/dy dalam dp dari titik
     * awal seret). Ambang 44dp supaya tidak berubah karena goyang kecil;
     * tinggi berubah satu tingkat tiap 52dp seretan tegak.
     */
    fun resizeWidget(startFull: Boolean, startLevel: Int,
                     dxDp: Float, dyDp: Float): Pair<Boolean, Int> {
        val full = when {
            dxDp >= 44f -> true
            dxDp <= -44f -> false
            else -> startFull
        }
        val steps = when {
            dyDp >= 44f -> 1 + ((dyDp - 44f) / 52f).toInt()
            dyDp <= -44f -> -(1 + ((-dyDp - 44f) / 52f).toInt())
            else -> 0
        }
        return full to (startLevel + steps).coerceIn(0, 2)
    }
    /** Urutan widget sah: yang dikenal saja, sisanya menyusul urutan katalog. */
    fun widgetOrder(saved: List<String>): List<String> {
        val known = widgets.map { it.id }
        return saved.filter { it in known }.distinct() + known.filter { it !in saved }
    }

    /**
     * Urutan posisi folder sah untuk satu profil: urutan tersimpan yang
     * masih dikenal lebih dulu, folder baru menyusul urutan bawaan.
     * Disimpan per profil, jadi tiap profil punya posisi folder sendiri.
     */
    fun folderOrder(defaultKeys: List<String>, saved: List<String>): List<String> =
        saved.filter { it in defaultKeys }.distinct() +
            defaultKeys.filter { it !in saved }

    /** Pindah satu butir pada urutan custom (drag and drop). */
    fun moveId(order: List<String>, from: Int, to: Int): List<String> {
        if (from !in order.indices || to !in order.indices || from == to) return order
        val m = order.toMutableList(); val item = m.removeAt(from); m.add(to, item); return m
    }


    // ---------- NestHome v0.7.2: auto close aplikasi recent ----------
    /**
     * Engine auto close memakai jeda sejak aplikasi benar-benar
     * ditinggalkan (masuk latar), bukan sejak dibuka. Jadi baru pindah
     * aplikasi tidak langsung ditutup. 0 berarti manual saja.
     */
    val autoCloseDelays = listOf(0, 15, 30, 60, 180)
    fun autoCloseDelayLabel(minutes: Int): String = when (minutes) {
        0 -> "Manual saja"
        15 -> "15 menit"
        30 -> "30 menit"
        60 -> "1 jam"
        180 -> "3 jam"
        else -> "$minutes menit"
    }
    /** Pemeriksaan berkala cukup jarang supaya tidak menguras baterai. */
    fun autoCloseCheckIntervalMinutes(delayMinutes: Int): Int = when {
        delayMinutes <= 0 -> 0
        delayMinutes <= 30 -> 15
        delayMinutes <= 60 -> 30
        else -> 60
    }
    data class RecentUsage(
        val pkg: String,
        val lastForegroundAt: Long = 0L,
        val lastBackgroundAt: Long = 0L
    )
    /**
     * Aplikasi hanya boleh ditutup otomatis bila sudah masuk latar dan
     * jeda pilihan keluarga sudah lewat. Bila waktu masuk latar tidak
     * diketahui, atau aplikasi dibuka lagi sesudah itu, jangan ditutup.
     */
    fun shouldAutoClose(nowMillis: Long, usage: RecentUsage,
                        delayMinutes: Int): Boolean {
        if (delayMinutes <= 0 || usage.lastBackgroundAt <= 0L) return false
        if (usage.lastForegroundAt > usage.lastBackgroundAt) return false
        return nowMillis - usage.lastBackgroundAt >= delayMinutes * 60_000L
    }
    val communicationPackages = setOf(
        "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
        "org.thoughtcrime.securesms", "com.facebook.orca",
        "jp.naver.line.android", "com.skype.raider",
        "us.zoom.videomeetings", "com.google.android.apps.meetings",
        "com.microsoft.teams", "com.google.android.gm",
        "com.microsoft.office.outlook", "com.yahoo.mobile.client.android.mail",
        "com.samsung.android.messaging", "com.google.android.apps.messaging",
        "com.samsung.android.dialer", "com.android.dialer",
        "com.google.android.dialer", "com.samsung.android.contacts",
        "com.google.android.contacts")
    val navigationPackages = setOf(
        "com.google.android.apps.maps", "com.waze",
        "com.grabtaxi.passenger", "com.gojek.app", "com.maxim.taxi",
        "sinet.startup.inDriver", "com.here.app.maps",
        "net.osmand", "app.organicmaps")
    val musicPackages = setOf(
        "com.spotify.music", "com.google.android.apps.youtube.music",
        "com.joox.joox", "com.apple.android.music", "deezer.android.app",
        "com.aspiro.tidal", "com.soundcloud.android",
        "com.amazon.mp3", "com.samsung.android.app.music",
        "com.miui.player", "com.google.android.music")
    val downloadPackages = setOf(
        "com.android.providers.downloads.ui",
        "com.samsung.android.app.myfiles",
        "com.mi.android.globalFileexplorer",
        "com.google.android.apps.nbu.files")
    /**
     * Alasan aplikasi tidak ditutup otomatis. Kosong berarti boleh
     * dipertimbangkan. Pilihan keluarga selalu menang; aplikasi yang
     * sedang aktif (musik, navigasi, telepon, unduhan, notifikasi
     * berjalan) juga dilindungi.
     */
    fun autoCloseProtectionReason(
        pkg: String, label: String = "",
        familyExcluded: Collection<String> = emptyList(),
        activePackages: Collection<String> = emptyList(),
        systemApp: Boolean = false
    ): String {
        val p = pkg.lowercase()
        val name = label.lowercase()
        return when {
            pkg in familyExcluded -> "dikecualikan keluarga"
            pkg in activePackages -> "sedang aktif"
            isFinancePackage(pkg) -> "aplikasi keuangan"
            pkg in communicationPackages ||
                listOf("whatsapp", "telegram", "signal", "messenger",
                    "telepon", "pesan", "gmail", "outlook")
                    .any { it in name } -> "komunikasi penting"
            pkg in navigationPackages ||
                listOf("maps", "peta", "waze", "navigasi")
                    .any { it in name } -> "navigasi"
            pkg in musicPackages ||
                listOf("spotify", "joox", "musik", "music")
                    .any { it in name } -> "musik"
            pkg in downloadPackages || "download" in p ||
                "unduhan" in name -> "unduhan"
            systemApp -> "aplikasi sistem HP"
            else -> ""
        }
    }
    /**
     * Tanda aplikasi besar yang lama tidak dibuka. Ukuran dari berkas
     * aplikasi terpasang; ini tanda bantu, bukan janji RAM bebas.
     */
    fun heavyRecentLabel(sizeBytes: Long, nowMillis: Long,
                         lastUsedAt: Long, delayMinutes: Int): String {
        val idleNeeded = maxOf(delayMinutes, 60) * 60_000L
        return if (sizeBytes >= 300L * 1024 * 1024 &&
            lastUsedAt > 0L && nowMillis - lastUsedAt >= idleNeeded)
            "Besar, lama tidak dibuka"
        else ""
    }

    // ---------- v0.4.0 perlindungan, ad block, pengaturan berkelompok ----------
    /** Target volume dering dari persen keluarga (50..100), dibulatkan ke atas. */
    fun ringTarget(maxVolume: Int, percent: Int): Int {
        if (maxVolume <= 0) return 0
        val pct = percent.coerceIn(10, 100)
        return ((maxVolume * pct + 99) / 100).coerceIn(1, maxVolume)
    }
    /** Domain iklan/pelacak yang dikenal; cocok domain itu sendiri dan subdomain. */
    val adHosts = listOf(
        "doubleclick.net","googlesyndication.com","googleadservices.com",
        "adservice.google.com","ads.yahoo.com","adnxs.com","adsrvr.org",
        "amazon-adsystem.com","facebook.com/tr","connect.facebook.net",
        "analytics.google.com","google-analytics.com","googletagmanager.com",
        "scorecardresearch.com","outbrain.com","taboola.com","criteo.com",
        "pubmatic.com","rubiconproject.com","openx.net","smartadserver.com",
        "moatads.com","adsafeprotected.com","casalemedia.com","yieldmo.com",
        "adcolony.com","applovin.com","unityads.unity3d.com","vungle.com",
        "chartboost.com","inmobi.com","mopub.com","smaato.net","startapp.com"
    )
    fun isAdHost(host: String?): Boolean {
        val h = host?.lowercase()?.trim()?.trimEnd('.') ?: return false
        if (h.isBlank()) return false
        return adHosts.any { entry ->
            val domain = entry.substringBefore('/')
            h == domain || h.endsWith(".$domain")
        }
    }
    /** Paket keuangan Indonesia: membuka ini memicu peringatan penipuan. */
    val financePackages = setOf(
        "id.co.bri.brimo","id.bmri.livin","id.dana","ovo.id",
        "com.bca.mybca.omni.android","com.bca","id.co.bni.mbanking",
        "com.jenius","id.co.bankmandiri.mandirionline","com.taspen.tcds",
        "id.co.taspen.andal","com.gojek.gopay","id.co.cimbniaga.mobile.android",
        "com.akulaku.app","id.co.btpn.dc","com.dbs.id.ibanking"
    )
    fun isFinancePackage(pkg: String?): Boolean = pkg != null && pkg in financePackages
    /** Tautan mencurigakan sederhana: bukan https, IP mentah, atau kata umpan. */
    fun suspiciousLink(url: String?): Boolean {
        val u = url?.lowercase()?.trim() ?: return false
        if (u.isBlank()) return false
        if (!u.startsWith("https://")) return true
        val host = u.removePrefix("https://").substringBefore('/').substringBefore(':')
        if (host.matches(Regex("""\d+\.\d+\.\d+\.\d+"""))) return true
        val bait = listOf("hadiah","gratis","menang","undian","klik-disini","verifikasi-akun","blokir")
        return bait.any { it in u }
    }
    /** Urutan blok Beranda sah: tersimpan yang dikenal dulu, sisanya bawaan. */
    fun homeOrder(defaultIds: List<String>, saved: List<String>): List<String> =
        saved.filter { it in defaultIds }.distinct() + defaultIds.filter { it !in saved }

    data class SettingsGroup(val id: String, val name: String, val desc: String, val keywords: String)
    val settingsGroups = listOf(
        SettingsGroup("profil","Profil","Profil tampilan keluarga","profil pensiunan ibu petani guru anak ceria"),
        SettingsGroup("avatar","Avatar","50 gambar diri laki-laki, perempuan, anak, lansia, pekerjaan","avatar gambar diri laki perempuan anak remaja lansia pekerjaan foto profil"),
        SettingsGroup("ilustrasi","Ilustrasi Beranda","50 gambar di kanan jam: masjid, alam, keluarga, hewan, bunga","ilustrasi gambar kepala beranda jam masjid rumah sawah gunung pantai kota anak keluarga hewan bunga tanpa ilustrasi"),
        SettingsGroup("nama","Nama sapaan","Nama yang disapa di Beranda","nama sapaan pak bapak mbah bu ibu panggilan"),
        SettingsGroup("tampilan","Tampilan","Gaya, wallpaper, ikon, tema dan huruf, gerakan","tampilan gaya ui style bento grid daftar majalah neon anak animasi gerakan wallpaper latar gambar gelap terang tema kontras huruf besar talkback resize ukuran widget ikon paket bentuk bulat squircle kotak ukuran ikon adaptif gestur geser cubit halaman screen satu tangan jumlah screen geser samping animasi pindah screen transisi kubus lipat parallax gelombang zoom"),
        SettingsGroup("aplikasi","Aplikasi dan folder","Folder, auto close recent, sembunyikan aplikasi, aplikasi ganda, layar utama","folder aplikasi tambah urutan drag launcher layar utama samsung internet terakhir dipakai recent auto close tutup otomatis jeda manual pengecualian sembunyi hide ganda kerja clone halaman screen beranda dock bawah gestur geser cubit suara"),
        SettingsGroup("keluarga","Keluarga dan kontak","Kontak, ulang tahun, tanggal penting, SOS","kontak keluarga telepon pesan whatsapp sos darurat nomor ulang tahun tanggal penting pengingat obat kesehatan acara kalender jadwal sekolah anak"),
        SettingsGroup("widget","Widget Beranda","Pilih, urutkan, dan atur ukuran widget","widget beranda resize ukuran setengah penuh pendek sedang tinggi seret drag sholat taspen kata kalender catatan pengingat terakhir senter kalkulator timer musik peta cerita anak cuaca bmkg obat acara sekolah"),
        SettingsGroup("keamanan","Keamanan dan perlindungan","Badge, kunci layar, hemat, suara, notifikasi, iklan","volume dering sentuh kunci notifikasi badge angka penipuan iklan ad block vpn pin anak terkunci batas waktu layar istirahat aplikasi sensitif bank dompet ketuk dua kali hemat baterai data penyimpanan penuh suara getar sapaan pagi"),
        SettingsGroup("bahasa","Bahasa","Indonesia, English, 日本語, Español, العربية","bahasa language english jepang japanese espanol arabic"),
        SettingsGroup("cadangan","Cadangan dan tentang","Ekspor impor pengaturan, versi aplikasi","cadangan otomatis ekspor impor backup tentang versi panduan google drive landing github")
    )
    fun searchSettingsGroups(query: String): List<SettingsGroup> {
        val q = query.lowercase().trim()
        if (q.isBlank()) return settingsGroups
        return settingsGroups.filter {
            q in it.name.lowercase() || q in it.desc.lowercase() || q in it.keywords
        }
    }

    // ---------- NestHome v0.6.0: bahasa, anak, kunci, istirahat ----------
    /** Lima bahasa internasional; urutan id, en, ja, es, ar. Arab RTL. */
    val languages = listOf(
        "id" to "Bahasa Indonesia", "en" to "English", "ja" to "日本語",
        "es" to "Español", "ar" to "العربية")
    fun langIndex(code: String): Int =
        languages.indexOfFirst { it.first == code }.coerceAtLeast(0)
    val uiStrings: Map<String, List<String>> = mapOf(
        "home" to listOf("Beranda", "Home", "ホーム", "Inicio", "الرئيسية"),
        "all_apps" to listOf("Semua aplikasi", "All apps", "すべてのアプリ", "Todas las apps", "كل التطبيقات"),
        "apps" to listOf("Aplikasi", "Apps", "アプリ", "Apps", "التطبيقات"),
        "settings" to listOf("Pengaturan", "Settings", "設定", "Ajustes", "الإعدادات"),
        "back" to listOf("Kembali", "Back", "戻る", "Atrás", "رجوع"),
        "recent" to listOf("Terakhir dipakai", "Recently used", "最近使ったもの", "Usadas hace poco", "المستخدمة مؤخرا"),
        "recent_short" to listOf("Terakhir", "Recent", "最近", "Recientes", "الأخيرة"),
        "cancel" to listOf("Batal", "Cancel", "キャンセル", "Cancelar", "إلغاء"),
        "delete" to listOf("Hapus", "Delete", "削除", "Borrar", "حذف"),
        "done" to listOf("Selesai", "Done", "完了", "Listo", "تم"),
        "next" to listOf("Lanjut", "Next", "次へ", "Siguiente", "التالي"),
        "start" to listOf("Mulai", "Start", "はじめる", "Empezar", "ابدأ"),
        "welcome" to listOf("Selamat datang di NestHome", "Welcome to NestHome", "NestHomeへようこそ", "Bienvenido a NestHome", "مرحبا بك في NestHome"),
        "tagline" to listOf("A home screen that feels like home", "A home screen that feels like home", "A home screen that feels like home", "A home screen that feels like home", "A home screen that feels like home"),
        "healthy" to listOf("Semoga sehat selalu hari ini.", "Wishing you a healthy day.", "今日も元気で過ごせますように。", "Que tengas un día saludable.", "أتمنى لك يوما صحيا."),
        "learn_play" to listOf("Ayo belajar dan bermain hari ini.", "Let's learn and play today.", "今日は学んで遊ぼう。", "Aprendamos y juguemos hoy.", "لنتعلم ونلعب اليوم."),
        "hello" to listOf("Halo,", "Hello,", "こんにちは、", "Hola,", "مرحبا،"),
        "morning" to listOf("Selamat pagi", "Good morning", "おはようございます", "Buenos días", "صباح الخير"),
        "midday" to listOf("Selamat siang", "Good afternoon", "こんにちは", "Buenas tardes", "طاب يومك"),
        "afternoon" to listOf("Selamat sore", "Good afternoon", "こんにちは", "Buenas tardes", "مساء الخير"),
        "night" to listOf("Selamat malam", "Good evening", "こんばんは", "Buenas noches", "مساء الخير"),
        "daily_word" to listOf("Kata hari ini", "Words for today", "今日の言葉", "Palabras de hoy", "كلمات اليوم"),
        "family_settings" to listOf("Pengaturan keluarga", "Family settings", "家族の設定", "Ajustes familiares", "إعدادات العائلة"),
        "settings_desc" to listOf("Pilih kelompoknya. Bagian ini untuk keluarga yang menyiapkan HP.", "Choose a group. This part is for the family member setting up the phone.", "グループを選んでください。ここは家族向けの設定です。", "Elige un grupo. Esta parte es para quien prepara el teléfono.", "اختر مجموعة. هذا القسم لمن يجهز الهاتف."),
        "search_settings" to listOf("Cari pengaturan, contoh volume", "Search settings, e.g. volume", "設定を検索（例：音量）", "Buscar ajustes, ej. volumen", "ابحث في الإعدادات، مثل الصوت"),
        "not_found" to listOf("Tidak ditemukan", "Not found", "見つかりません", "No encontrado", "غير موجود"),
        "on" to listOf("Menyala", "On", "オン", "Activado", "مفعل"),
        "off" to listOf("Mati", "Off", "オフ", "Desactivado", "مطفأ"),
        "language" to listOf("Bahasa", "Language", "言語", "Idioma", "اللغة"),
        "choose_language" to listOf("Pilih bahasa", "Choose language", "言語を選ぶ", "Elige idioma", "اختر اللغة"),
        "choose_profile" to listOf("Pilih profil", "Choose a profile", "プロフィールを選ぶ", "Elige un perfil", "اختر ملفا"),
        "your_name" to listOf("Nama sapaan", "Name to greet", "呼び名", "Nombre de saludo", "اسم التحية"),
        "family_pin" to listOf("PIN keluarga", "Family PIN", "家族のPIN", "PIN familiar", "رمز العائلة"),
        "kid_lock" to listOf("Mode anak terkunci", "Locked kids mode", "子どもロックモード", "Modo infantil bloqueado", "وضع الأطفال المقفل"),
        "rest_title" to listOf("Waktunya istirahat", "Time to rest", "休憩の時間です", "Hora de descansar", "حان وقت الراحة"),
        "rest_desc" to listOf("Layar sudah dipakai cukup untuk sekarang. Minta orang tua membuka dengan PIN keluarga bila perlu.", "The screen has been used enough for now. Ask a parent to unlock with the family PIN if needed.", "画面の時間は十分です。必要なら家族のPINで開いてもらってください。", "La pantalla ya se usó suficiente. Pide a un adulto que desbloquee con el PIN familiar.", "استخدمت الشاشة بما يكفي الآن. اطلب من أحد الوالدين الفتح برمز العائلة عند الحاجة."),
        "unlock_parent" to listOf("Orang tua: buka dengan PIN", "Parent: unlock with PIN", "保護者：PINで開く", "Adulto: desbloquear con PIN", "للوالدين: الفتح بالرمز"),
        "photo_family" to listOf("Foto keluarga", "Family photos", "家族の写真", "Fotos familiares", "صور العائلة"),
        "voice_family" to listOf("Pesan suara keluarga", "Family voice message", "家族のボイスメッセージ", "Mensaje de voz familiar", "رسالة صوتية من العائلة"),
        "record" to listOf("Rekam", "Record", "録音", "Grabar", "تسجيل"),
        "stop" to listOf("Berhenti", "Stop", "停止", "Detener", "إيقاف"),
        "play" to listOf("Putar", "Play", "再生", "Reproducir", "تشغيل"),
        "search" to listOf("Cari", "Search", "検索", "Buscar", "بحث"),
        "search_all" to listOf("Cari aplikasi, kontak, folder, pengaturan, internet", "Search apps, contacts, folders, settings, internet", "アプリ、連絡先、フォルダ、設定、インターネットを検索", "Buscar apps, contactos, carpetas, ajustes, internet", "ابحث في التطبيقات وجهات الاتصال والمجلدات والإعدادات والإنترنت"),
        "quick_panel" to listOf("Notifikasi dan pengaturan cepat", "Notifications and quick settings", "通知とクイック設定", "Notificaciones y ajustes rápidos", "الإشعارات والإعدادات السريعة"),
        "group_profil" to listOf("Profil", "Profile", "プロフィール", "Perfil", "الملف"),
        "group_avatar" to listOf("Avatar", "Avatar", "アバター", "Avatar", "الصورة"),
        "group_avatar_desc" to listOf("50 gambar diri laki-laki, perempuan, anak, lansia, pekerjaan", "50 avatars: men, women, children, seniors, jobs", "男性、女性、子ども、高齢者、仕事の50種類", "50 avatares: hombres, mujeres, niños, mayores, trabajos", "50 صورة: رجال ونساء وأطفال وكبار ومهن"),
        "group_ilustrasi" to listOf("Ilustrasi Beranda", "Home illustration", "ホームのイラスト", "Ilustración de inicio", "رسم الرئيسية"),
        "group_ilustrasi_desc" to listOf("50 gambar di kanan jam: masjid, alam, keluarga, hewan, bunga", "50 pictures beside the clock: mosque, nature, family, animals, flowers", "時計の横の50種類：モスク、自然、家族、動物、花", "50 imágenes junto al reloj: mezquita, naturaleza, familia, animales, flores", "50 صورة بجانب الساعة: مسجد وطبيعة وعائلة وحيوانات وزهور"),
        "group_profil_desc" to listOf("Profil tampilan keluarga", "Family display profile", "家族の表示プロフィール", "Perfil de pantalla familiar", "ملف عرض العائلة"),
        "group_nama" to listOf("Nama sapaan", "Greeting name", "呼び名", "Nombre de saludo", "اسم التحية"),
        "group_nama_desc" to listOf("Nama yang disapa di Beranda", "Name greeted on Home", "ホームで呼ぶ名前", "Nombre saludado en Inicio", "الاسم في الرئيسية"),
        "group_tampilan" to listOf("Tampilan", "Appearance", "表示", "Apariencia", "المظهر"),
        "group_tampilan_desc" to listOf("Gaya, wallpaper, tema dan huruf, gerakan", "Style, wallpaper, theme, text and motion", "スタイル、壁紙、テーマ、文字、動き", "Estilo, fondo, tema, texto y movimiento", "النمط والخلفية والسمة والنص والحركة"),
        "group_aplikasi" to listOf("Aplikasi dan folder", "Apps and folders", "アプリとフォルダ", "Apps y carpetas", "التطبيقات والمجلدات"),
        "group_aplikasi_desc" to listOf("Folder, urutan, tambah aplikasi, layar utama", "Folders, order, add apps, home screen", "フォルダ、順序、アプリ追加、ホーム画面", "Carpetas, orden, añadir apps, pantalla principal", "المجلدات والترتيب وإضافة التطبيقات والشاشة الرئيسية"),
        "group_keluarga" to listOf("Keluarga dan kontak", "Family and contacts", "家族と連絡先", "Familia y contactos", "العائلة وجهات الاتصال"),
        "group_keluarga_desc" to listOf("Kontak keluarga, telepon, pesan, SOS", "Family contacts, calls, messages, SOS", "家族の連絡先、電話、メッセージ、SOS", "Contactos, llamadas, mensajes, SOS", "جهات الاتصال والمكالمات والرسائل وSOS"),
        "group_widget" to listOf("Widget Beranda", "Home widgets", "ホームウィジェット", "Widgets de inicio", "عناصر الرئيسية"),
        "group_widget_desc" to listOf("Pilih, urutkan, dan atur ukuran widget", "Choose, order and resize widgets", "ウィジェットを選んで並べ替え、サイズ変更", "Elige, ordena y cambia el tamaño", "اختر ورتب وغير حجم العناصر"),
        "group_keamanan" to listOf("Keamanan dan perlindungan", "Safety and protection", "安全と保護", "Seguridad y protección", "الأمان والحماية"),
        "group_keamanan_desc" to listOf("Volume, sentuh, notifikasi, penipuan, iklan", "Volume, touch, notifications, scams, ads", "音量、タッチ、通知、詐欺、広告", "Volumen, tacto, notificaciones, estafas, anuncios", "الصوت واللمس والإشعارات والاحتيال والإعلانات"),
        "group_bahasa" to listOf("Bahasa", "Language", "言語", "Idioma", "اللغة"),
        "group_bahasa_desc" to listOf("Indonesia, English, 日本語, Español, العربية", "Indonesia, English, 日本語, Español, العربية", "Indonesia, English, 日本語, Español, العربية", "Indonesia, English, 日本語, Español, العربية", "Indonesia, English, 日本語, Español, العربية"),
        "group_cadangan" to listOf("Cadangan dan tentang", "Backup and about", "バックアップと情報", "Copia y acerca de", "النسخ الاحتياطي وحول"),
        "group_cadangan_desc" to listOf("Ekspor impor pengaturan, versi aplikasi", "Export and import settings, app version", "設定の書き出し・読み込み、バージョン", "Exportar e importar ajustes, versión", "تصدير واستيراد الإعدادات وإصدار التطبيق")
    )
    fun tr(key: String, code: String): String =
        uiStrings[key]?.getOrNull(langIndex(code)) ?: uiStrings[key]?.firstOrNull() ?: key
    fun greetingLang(hour: Int, code: String): String = tr(when (hour) {
        in 4..10 -> "morning"; in 11..14 -> "midday"
        in 15..17 -> "afternoon"; else -> "night" }, code)
    /** Jam istirahat anak; rentang bisa melewati tengah malam. start==end mati. */
    fun isBedtime(hour: Int, start: Int, end: Int): Boolean {
        if (start == end) return false
        val h = ((hour % 24) + 24) % 24
        return if (start < end) h in start until end else h >= start || h < end
    }
    fun screenTimeExceeded(usedSeconds: Long, limitMinutes: Int): Boolean =
        limitMinutes > 0 && usedSeconds >= limitMinutes * 60L
    /** Aplikasi yang boleh dibuka mode anak: daftar keluarga, atau kosong=semua folder belajar. */
    fun kidAllowed(pkg: String, allowed: List<String>): Boolean =
        allowed.isEmpty() || pkg in allowed
    fun isLockedApp(pkg: String, locked: List<String>, lockFinance: Boolean): Boolean =
        pkg in locked || (lockFinance && isFinancePackage(pkg))

    // ---------- NestHome v0.7.0: badge, pencarian, avatar, pengingat ----------
    /** Angka badge notifikasi: 0 disembunyikan, lebih dari 99 tampil 99+. */
    fun badgeLabel(count: Int): String = when {
        count <= 0 -> ""
        count > 99 -> "99+"
        else -> count.toString()
    }
    /** Cocok pencarian satu tempat: semua kata harus ada, tidak peka huruf. */
    fun searchMatches(query: String, vararg fields: String): Boolean {
        val q = query.lowercase().trim()
        if (q.isBlank()) return true
        var hay = fields.joinToString(" ").lowercase()
        // Singkatan yang lazim dipakai keluarga.
        if ("whatsapp" in hay) hay += " wa"
        if ("instagram" in hay) hay += " ig"
        if ("facebook" in hay) hay += " fb"
        if ("youtube" in hay) hay += " yt"
        val words = hay.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
        fun subsequence(token: String, word: String): Boolean {
            var i = 0
            for (c in word) if (i < token.length && c == token[i]) i++
            return i == token.length
        }
        return q.split(Regex("\\s+")).all { token ->
            token in hay || words.any { subsequence(token, it) }
        }
    }
    /** Urutan hasil pencarian: awalan persis dulu, lalu mengandung, lalu abjad. */
    fun searchRank(query: String, label: String): Int {
        val q = query.lowercase().trim(); val l = label.lowercase()
        val alias = (q == "wa" && l.startsWith("whatsapp")) ||
            (q == "ig" && l.startsWith("instagram")) ||
            (q == "fb" && l.startsWith("facebook")) ||
            (q == "yt" && l.startsWith("youtube"))
        return when {
            q.isBlank() -> 2
            l == q -> 0
            l.startsWith(q) || alias -> 1
            q in l -> 2
            else -> 3
        }
    }
    /** Bentuk ikon aplikasi: bulat, squircle, kotak. Radius persen ukuran. */
    fun iconCornerPercent(shape: String): Int = when (shape) {
        "bulat" -> 50
        "kotak" -> 8
        else -> 28 // squircle
    }
    /** Aplikasi tersembunyi tidak tampil di Semua aplikasi dan pencarian. */
    fun visibleApps(pkgs: List<String>, hidden: List<String>): List<String> =
        pkgs.filter { it !in hidden }
    /** Label aplikasi ganda/profil kerja supaya tidak tertukar. */
    fun duplicateLabel(label: String, profileLabel: String): String =
        if (profileLabel.isBlank()) label else "$label ($profileLabel)"
    data class Birthday(val name: String, val day: Int, val month: Int)
    fun parseBirthdays(raw: String): List<Birthday> = raw.split(";")
        .mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size != 3) null else {
                val d = parts[1].toIntOrNull(); val m = parts[2].toIntOrNull()
                if (parts[0].isBlank() || d == null || m == null ||
                    d !in 1..31 || m !in 1..12) null
                else Birthday(parts[0].trim(), d, m)
            }
        }
    fun serializeBirthdays(list: List<Birthday>): String =
        list.joinToString(";") { "${it.name}|${it.day}|${it.month}" }
    /** Hari sampai ulang tahun/tanggal penting berikutnya. 0 = hari ini. */
    fun daysToBirthday(cal: Calendar, day: Int, month: Int): Int {
        val today = cal.clone() as Calendar
        today.set(Calendar.HOUR_OF_DAY, 0); today.set(Calendar.MINUTE, 0)
        today.set(Calendar.SECOND, 0); today.set(Calendar.MILLISECOND, 0)
        val target = today.clone() as Calendar
        target.set(Calendar.MONTH, month - 1)
        target.set(Calendar.DAY_OF_MONTH,
            minOf(day, target.getActualMaximum(Calendar.DAY_OF_MONTH)))
        if (target.before(today)) target.add(Calendar.YEAR, 1)
        return ((target.timeInMillis - today.timeInMillis) / 86400000L).toInt()
    }
    fun birthdayLabel(days: Int): String = when (days) {
        0 -> "Hari ini"
        1 -> "Besok"
        else -> "$days hari lagi"
    }
    /** Peringatan penyimpanan penuh bahasa awam; kosong bila masih lega. */
    fun storageWarning(freeBytes: Long, totalBytes: Long): String {
        if (totalBytes <= 0) return ""
        val freeMb = freeBytes / (1024 * 1024)
        val percent = freeBytes * 100 / totalBytes
        return when {
            freeMb < 300 -> "Penyimpanan HP hampir penuh. Sisa sekitar $freeMb MB. " +
                "Minta keluarga membantu menghapus berkas besar atau aplikasi yang tidak dipakai."
            percent < 5 -> "Penyimpanan HP mulai penuh. Sisa sekitar $freeMb MB. " +
                "Sebaiknya keluarga memeriksa foto, video, dan aplikasi besar."
            else -> ""
        }
    }
    /**
     * Katalog 50 avatar hasil generate, multi gender dan umur.
     * Kelompok: keluarga, lansia, dewasa, remaja, anak, pekerjaan.
     * Urutan sama dengan berkas avatar_1..avatar_50.
     */
    data class AvatarDef(val name: String, val group: String)
    val avatars = listOf(
        AvatarDef("Bapak berpeci", "lansia"), AvatarDef("Ibu berhijab", "dewasa"),
        AvatarDef("Bapak berkacamata", "lansia"), AvatarDef("Ibu bersanggul", "lansia"),
        AvatarDef("Petani", "pekerjaan"), AvatarDef("Pedagang", "pekerjaan"),
        AvatarDef("Guru", "pekerjaan"), AvatarDef("Mahasiswi", "remaja"),
        AvatarDef("Anak sekolah", "anak"), AvatarDef("Pekerja kantoran", "pekerjaan"),
        AvatarDef("Kakek berkacamata", "lansia"), AvatarDef("Nenek bersanggul", "lansia"),
        AvatarDef("Bapak berkumis", "dewasa"), AvatarDef("Ibu rambut ikal", "dewasa"),
        AvatarDef("Pemuda", "remaja"), AvatarDef("Pemudi", "remaja"),
        AvatarDef("Remaja putra", "remaja"), AvatarDef("Remaja putri", "remaja"),
        AvatarDef("Anak putra", "anak"), AvatarDef("Anak putri", "anak"),
        AvatarDef("Dokter putra", "pekerjaan"), AvatarDef("Dokter putri", "pekerjaan"),
        AvatarDef("Guru putra", "pekerjaan"), AvatarDef("Guru putri", "pekerjaan"),
        AvatarDef("Petani putra", "pekerjaan"), AvatarDef("Petani putri", "pekerjaan"),
        AvatarDef("Pedagang putra", "pekerjaan"), AvatarDef("Pedagang putri", "pekerjaan"),
        AvatarDef("Kantoran putra", "pekerjaan"), AvatarDef("Kantoran putri", "pekerjaan"),
        AvatarDef("Mahasiswa putra", "remaja"), AvatarDef("Mahasiswa putri", "remaja"),
        AvatarDef("Siswa putra", "remaja"), AvatarDef("Siswa putri", "remaja"),
        AvatarDef("Atlet putra", "pekerjaan"), AvatarDef("Atlet putri", "pekerjaan"),
        AvatarDef("Koki putra", "pekerjaan"), AvatarDef("Koki putri", "pekerjaan"),
        AvatarDef("Sopir putra", "pekerjaan"), AvatarDef("Sopir putri", "pekerjaan"),
        AvatarDef("Kakek berpeci", "lansia"), AvatarDef("Nenek berkerudung", "lansia"),
        AvatarDef("Ayah muda", "keluarga"), AvatarDef("Ibu muda", "keluarga"),
        AvatarDef("Bapak berjenggot", "dewasa"), AvatarDef("Ibu berhijab berkacamata", "dewasa"),
        AvatarDef("Anak rambut keriting", "anak"), AvatarDef("Anak rambut bob", "anak"),
        AvatarDef("Balita putra", "anak"), AvatarDef("Balita putri", "anak")
    )
    val avatarGroups = listOf(
        "semua" to "Semua", "keluarga" to "Keluarga", "lansia" to "Lansia",
        "dewasa" to "Dewasa", "remaja" to "Remaja", "anak" to "Anak",
        "pekerjaan" to "Pekerjaan")
    fun avatarIndices(group: String): List<Int> =
        avatars.indices.filter { group == "semua" || avatars[it].group == group }

    /** 50 ilustrasi kepala Beranda di kanan jam. -1 tanpa, -2 garis emas bawaan. */
    val illustrations: List<Pair<String,String>> = listOf(
        "Masjid kubah emas" to "Masjid", "Rumah matahari" to "Alam", "Sawah terasering" to "Alam",
        "Gunung terbit" to "Alam", "Pantai kelapa" to "Alam", "Kota" to "Lainnya",
        "Anak layang" to "Keluarga", "Keluarga rumah" to "Keluarga", "Kucing oranye" to "Hewan",
        "Bunga matahari" to "Bunga", "Masjid senja" to "Masjid", "Desa jalan" to "Alam",
        "Jembatan sungai" to "Alam", "Gunung berapi" to "Alam", "Mercusuar" to "Alam",
        "Kereta desa" to "Lainnya", "Anak membaca" to "Keluarga", "Kakek nenek cucu" to "Keluarga",
        "Kelinci putih" to "Hewan", "Tulip" to "Bunga", "Masjid malam" to "Masjid",
        "Peternakan" to "Alam", "Air terjun" to "Alam", "Gurun kaktus" to "Alam",
        "Perahu nelayan" to "Alam", "Balon udara" to "Lainnya", "Anak sepak bola" to "Keluarga",
        "Ibu anak memasak" to "Keluarga", "Panda bambu" to "Hewan", "Mawar" to "Bunga",
        "Kakbah" to "Masjid", "Rumah pohon" to "Alam", "Hutan bambu" to "Alam",
        "Pondok salju" to "Alam", "Ikan karang" to "Hewan", "Sepeda bunga" to "Bunga",
        "Anak layang pelangi" to "Keluarga", "Ayah anak memancing" to "Keluarga",
        "Burung hantu" to "Hewan", "Sakura" to "Bunga", "Roket" to "Lainnya",
        "Gajah" to "Hewan", "Jerapah" to "Hewan", "Kupu-kupu" to "Hewan",
        "Pelangi" to "Alam", "Kopi buku" to "Lainnya", "Gitar" to "Lainnya",
        "Pesawat" to "Lainnya", "Kura-kura" to "Hewan", "Matahari bulan" to "Alam")
    val illustrationGroups = listOf("Semua","Masjid","Alam","Keluarga","Hewan","Bunga","Lainnya")
    fun illustrationIndices(group: String): List<Int> =
        illustrations.indices.filter { group == "Semua" || illustrations[it].second == group }
    fun illustrationLabel(index: Int): String = when {
        index == -1 -> "Tanpa ilustrasi"
        index == -2 -> "Garis emas bawaan"
        else -> illustrations.getOrNull(index)?.first ?: "Garis emas bawaan"
    }

    // ---------- NestHome v0.8.0: screen, gestur, dock, obat, acara, cuaca ----------
    /**
     * Jumlah screen Beranda seperti launcher pada umumnya (klarifikasi
     * pengguna v0.8.2, dirapikan v0.8.3): profil orang tua
     * pensiunan/lansia hanya 1 screen yang digulir ke bawah; profil
     * general, anak, mahasiswa, dan pekerja 2 sampai 3 screen geser
     * samping. Bawaan general 3 screen supaya isi tiap screen pas satu
     * layar dan tidak menumpuk seperti guliran panjang; keluarga tetap
     * bisa memilih 2 screen yang lebih padat. Pilihan lama 1/4/5
     * screen pada profil general dijepit ke 2..3 supaya blok tidak hilang.
     */
    fun isParentHomeProfile(profileId: String): Boolean =
        profileId == "pns" || profileId == "lansia"
    fun homeScreenCount(saved: Int?, profileId: String): Int =
        if (isParentHomeProfile(profileId)) 1
        else (saved ?: 3).coerceIn(2, 3)
    fun clampHomePage(page: Int, count: Int): Int =
        page.coerceIn(0, count.coerceIn(1, 3) - 1)
    /** Geser kiri = screen berikutnya, geser kanan = sebelumnya. Mentok berhenti. */
    fun swipeHomePage(page: Int, count: Int, swipeLeft: Boolean): Int =
        clampHomePage(page + if (swipeLeft) 1 else -1, count)
    /**
     * Animasi ganti screen Beranda (v0.8.4). Pilihan tersimpan per
     * profil; profil orang tua 1 screen tidak terpengaruh. Semua
     * animasi mengikuti jari saat digeser, lalu selesai halus.
     */
    data class ScreenAnimation(val id: String, val name: String,
                               val desc: String)
    val screenAnimations = listOf(
        ScreenAnimation("geser", "Geser halus",
            "Screen mengikuti jari seperti launcher umum."),
        ScreenAnimation("memudar", "Memudar",
            "Screen lama memudar, screen baru muncul lembut."),
        ScreenAnimation("zoom-masuk", "Zoom masuk",
            "Screen baru membesar mendekat ke mata."),
        ScreenAnimation("zoom-keluar", "Zoom keluar",
            "Screen lama membesar lalu berganti."),
        ScreenAnimation("kubus", "Putar kubus",
            "Dua screen berputar seperti sisi kubus."),
        ScreenAnimation("lipat", "Lipat halaman",
            "Screen terlipat seperti membalik halaman buku."),
        ScreenAnimation("melambung", "Melambung",
            "Screen berpindah dengan pantulan halus."),
        ScreenAnimation("skala", "Skala kartu",
            "Screen mengecil seperti kartu lalu berganti."),
        ScreenAnimation("parallax", "Parallax dalam",
            "Screen bergerak berlapis, terasa lebih dalam."),
        ScreenAnimation("miring", "Putar miring",
            "Screen miring mengikuti arah geseran."),
        ScreenAnimation("gelombang", "Gelombang",
            "Screen bergerak naik turun seperti gelombang."),
        ScreenAnimation("tanpa", "Tanpa animasi",
            "Screen langsung berganti, paling ringan."))
    fun screenAnimation(saved: String?): ScreenAnimation =
        screenAnimations.firstOrNull { it.id == saved }
            ?: screenAnimations.first()
    /** Kemajuan geseran jari: -1..1, tanda mengikuti arah jari. */
    fun screenDragProgress(dxDp: Float, widthDp: Float): Float =
        if (widthDp <= 0f) 0f else (dxDp / widthDp).coerceIn(-1f, 1f)
    /**
     * Lepaskan jari: pindah screen bila geseran cukup jauh, atau
     * lemparan cepat walau jaraknya lebih pendek. Geseran kecil
     * kembali ke screen semula dengan halus.
     */
    fun screenShouldSettle(dxDp: Float, velocityDpPerSecond: Float): Boolean =
        kotlin.math.abs(dxDp) >= 64f ||
            (kotlin.math.abs(dxDp) >= 24f &&
                kotlin.math.abs(velocityDpPerSecond) >= 550f &&
                (dxDp > 0f) == (velocityDpPerSecond > 0f))
    /** Penempatan eksplisit keluarga selalu dihormati, dijepit ke screen ada. */
    fun blockHomePage(saved: Int, count: Int): Int = clampHomePage(saved, count)
    /**
     * Screen bawaan blok yang belum pernah dipindah keluarga, dibagi
     * seimbang supaya tiap screen pas satu layar (v0.8.3): screen
     * pertama widget utama dan aplikasi depan, screen kedua folder dan
     * Sering dipakai, screen ketiga widget tambahan, kontak, Semua
     * aplikasi, dock, dan Pengaturan. Dengan 2 screen kelompok
     * terakhir ikut screen kedua dan tampil lebih padat. Penempatan
     * eksplisit keluarga tetap dihormati lewat blockHomePage.
     */
    fun defaultHomeScreen(blockId: String, count: Int,
                          profileId: String = ""): Int {
        val screens = count.coerceIn(1, 3)
        if (screens == 1) return 0
        val primaryWidgets = setOf(
            "widget_kata", "widget_sholat", "widget_taspen",
            "widget_kalender", "widget_cuaca", "widget_cerita")
        val middleWidgets = setOf("widget_sering")
        val kidsMiddleWidgets = setOf(
            "widget_hitung", "widget_senter", "widget_terakhir",
            "widget_foto")
        return when {
            // Anak Ceria: Belajar di screen matahari, Bermain di screen
            // roket, Cerita di screen terakhir ikan laut (atau screen
            // kedua bila hanya 2 screen). Widget lucu dibagi mengikuti
            // adegannya supaya tidak menumpuk di satu screen.
            profileId == "anakceria" && blockId == "folder_belajar" -> 0
            profileId == "anakceria" && blockId == "folder_bermain" -> 1
            profileId == "anakceria" && blockId == "folder_cerita" ->
                screens - 1
            profileId == "anakceria" && blockId in kidsMiddleWidgets -> 1
            // Anak Ceria dibagi rata tiga screen: Kamera/Telepon dan
            // Semua aplikasi di screen roket, supaya screen ikan tidak
            // menumpuk kontak, folder, dock, dan Pengaturan sekaligus.
            profileId == "anakceria" &&
                blockId in setOf("app_Kamera", "app_Telepon", "semua") -> 1
            blockId in primaryWidgets || blockId.startsWith("app_") -> 0
            blockId.startsWith("folder_") || blockId in middleWidgets -> 1
            else -> screens - 1
        }
    }
    /**
     * Klasifikasi gestur layar Beranda dari gerakan sentuh (dp).
     * "geser-kiri"/"geser-kanan" pindah halaman, "cubit" masuk mode edit,
     * "tiga-jari" senter, "" bukan gestur (gulir tegak/ketuk biasa tetap jalan).
     */
    fun classifyGesture(dxDp: Float, dyDp: Float, pinchShrinkDp: Float,
                        pointerCount: Int, durationMs: Long): String = when {
        pointerCount >= 3 && durationMs in 1..600 -> "tiga-jari"
        pointerCount == 2 && pinchShrinkDp >= 48f -> "cubit"
        pointerCount == 1 && durationMs in 1..600 &&
            kotlin.math.abs(dxDp) >= 72f &&
            kotlin.math.abs(dxDp) > kotlin.math.abs(dyDp) * 1.6f ->
            if (dxDp < 0) "geser-kiri" else "geser-kanan"
        else -> ""
    }
    /** Dock bawah: jumlah tombol 3..5, aplikasi pilihan keluarga. */
    fun dockCount(saved: Int): Int = saved.coerceIn(3, 5)
    val dockDefaultPackages = listOf(
        "nesthome:telepon", "nesthome:pesan",
        "com.sec.android.app.camera", "com.google.android.apps.photos")
    /** Ikon adaptif: indeks warna latar mengikuti wallpaper/tema dan aplikasi. */
    fun adaptiveIconIndex(pkg: String, darkTheme: Boolean, paletteSize: Int): Int {
        if (paletteSize <= 0) return 0
        val h = (pkg.lowercase().hashCode() and 0x7fffffff) +
            if (darkTheme) paletteSize / 2 else 0
        return h % paletteSize
    }
    /** Hasil suara: aplikasi terbaik hanya bila namanya benar-benar cocok. */
    fun voiceBestMatch(spoken: String, labels: List<String>): Int {
        val q = spoken.lowercase().trim()
            .removePrefix("buka ").removePrefix("tolong buka ").trim()
        if (q.isBlank()) return -1
        var best = -1; var bestRank = 99
        labels.forEachIndexed { i, label ->
            if (searchMatches(q, label)) {
                val rank = searchRank(q, label)
                if (rank < bestRank) { bestRank = rank; best = i }
            }
        }
        return if (bestRank <= 2) best else -1
    }
    // Pengingat obat opsional per profil. Format simpan:
    // nama|07.00,19.00|catatan;nama lain|08.00|
    data class Medicine(val name: String, val times: List<String>, val note: String)
    fun parseMedicines(raw: String): List<Medicine> = raw.split(";")
        .mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size < 2 || parts[0].isBlank()) null else {
                val times = parts[1].split(",").map { it.trim() }
                    .filter { it.matches(Regex("""\d{1,2}[.:]\d{2}""")) }
                    .map { it.replace('.', ':').padStart(5, '0') }
                    .distinct().sorted()
                if (times.isEmpty()) null
                else Medicine(parts[0].trim(), times,
                    parts.getOrNull(2)?.trim() ?: "")
            }
        }
    fun serializeMedicines(list: List<Medicine>): String =
        list.joinToString(";") {
            "${it.name.replace(";", " ").replace("|", " ")}|" +
            it.times.joinToString(",") + "|" +
            it.note.replace(";", " ").replace("|", " ") }
    /** Dosis berikutnya hari ini sesudah jam sekarang; null bila sudah lewat semua. */
    fun nextMedicineToday(list: List<Medicine>, nowMinutes: Int):
            Pair<Medicine, String>? =
        list.flatMap { med -> med.times.map { med to it } }
            .map { it to (it.second.substringBefore(':').toInt() * 60 +
                it.second.substringAfter(':').toInt()) }
            .filter { it.second >= nowMinutes }
            .minByOrNull { it.second }?.first
    // Acara keluarga: judul|2026-12-31|09.00|tempat
    data class FamilyEvent(val title: String, val date: String,
                           val time: String, val place: String)
    fun parseFamilyEvents(raw: String): List<FamilyEvent> = raw.split(";")
        .mapNotNull { entry ->
            val p = entry.split("|")
            if (p.size < 2 || p[0].isBlank() ||
                !p[1].trim().matches(Regex("""\d{4}-\d{2}-\d{2}"""))) null
            else FamilyEvent(p[0].trim(), p[1].trim(),
                p.getOrNull(2)?.trim()?.replace('.', ':') ?: "",
                p.getOrNull(3)?.trim() ?: "")
        }.sortedWith(compareBy({ it.date }, { it.time }))
    fun serializeFamilyEvents(list: List<FamilyEvent>): String =
        list.joinToString(";") {
            "${it.title.replace(";", " ").replace("|", " ")}|${it.date}|" +
            "${it.time}|${it.place.replace(";", " ").replace("|", " ")}" }
    fun upcomingEvents(list: List<FamilyEvent>, today: String,
                       limit: Int = 3): List<FamilyEvent> =
        list.filter { it.date >= today }.take(limit)
    // Jadwal sekolah mingguan: mata pelajaran|hari 1=Senin..7=Minggu|07.00|ruang
    data class SchoolLesson(val title: String, val day: Int,
                            val time: String, val place: String)
    fun parseSchoolLessons(raw: String): List<SchoolLesson> = raw.split(";")
        .mapNotNull { entry ->
            val p = entry.split("|")
            val day = p.getOrNull(1)?.trim()?.toIntOrNull()
            if (p.size < 3 || p[0].isBlank() || day == null || day !in 1..7) null
            else SchoolLesson(p[0].trim(), day,
                p[2].trim().replace('.', ':'), p.getOrNull(3)?.trim() ?: "")
        }.sortedWith(compareBy({ it.day }, { it.time }))
    fun serializeSchoolLessons(list: List<SchoolLesson>): String =
        list.joinToString(";") {
            "${it.title.replace(";", " ").replace("|", " ")}|${it.day}|" +
            "${it.time}|${it.place.replace(";", " ").replace("|", " ")}" }
    /** Calendar.DAY_OF_WEEK (1=Minggu) ke hari sekolah (1=Senin..7=Minggu). */
    fun schoolDayOfWeek(calendarDayOfWeek: Int): Int =
        if (calendarDayOfWeek == 1) 7 else calendarDayOfWeek - 1
    fun schoolToday(list: List<SchoolLesson>, calendarDayOfWeek: Int):
            List<SchoolLesson> =
        list.filter { it.day == schoolDayOfWeek(calendarDayOfWeek) }
    val schoolDayNames = listOf("Senin","Selasa","Rabu","Kamis","Jumat","Sabtu","Minggu")
    /**
     * Cuaca BMKG: prakiraan per kelurahan/desa memakai kode wilayah
     * Kemendagri tingkat IV (adm4). Kota contoh di bawah kode kelurahan
     * yang terverifikasi dari daftar kode Kemendagri/contoh BMKG;
     * keluarga juga bisa menulis kode kelurahan/desa sendiri, dan nama
     * lokasi yang tampil selalu dari jawaban BMKG, bukan tebakan.
     * Sumber data wajib disebut: BMKG.
     */
    data class BmkgCity(val name: String, val adm4: String)
    val bmkgCities = listOf(
        BmkgCity("Yogyakarta (Kricak, Tegalrejo)", "34.71.01.1001"),
        BmkgCity("Jakarta Pusat (Gambir)", "31.71.01.1001"),
        BmkgCity("Jakarta Pusat (Kemayoran)", "31.71.03.1001"),
        BmkgCity("Kota Tangerang (Karawaci)", "36.71.07.1001"),
        BmkgCity("Kab. Tangerang (Kelapa Dua)", "36.03.28.1001"),
        BmkgCity("Kota Bekasi (Bekasi Utara)", "32.75.01.1001"),
        BmkgCity("Kota Bandung (Bandung Wetan)", "32.73.01.1001"),
        BmkgCity("Kota Surabaya (Karang Pilang)", "35.78.01.1001"),
        BmkgCity("Kota Denpasar (Denpasar Utara)", "51.71.01.1001"))
    fun validAdm4(code: String): Boolean =
        code.trim().matches(Regex("""\d{2}\.\d{2}\.\d{2}\.\d{4}"""))
    /**
     * Pilih slot prakiraan BMKG terdekat yang belum lewat dari daftar
     * local_datetime ("2026-12-30 16:00:00"). Bila semua lewat, slot
     * terakhir; kosong bila tidak ada data. Tidak mengarang cuaca.
     */
    fun bmkgSlotIndex(localDatetimes: List<String>, nowLocal: String): Int {
        if (localDatetimes.isEmpty()) return -1
        val idx = localDatetimes.indexOfFirst { it >= nowLocal }
        return if (idx >= 0) idx else localDatetimes.size - 1
    }
}
