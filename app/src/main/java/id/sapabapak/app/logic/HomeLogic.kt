package id.sapabapak.app.logic

import id.sapabapak.app.Logic
import id.sapabapak.app.Logic.Profile
import id.sapabapak.app.Logic.UiStyle
import id.sapabapak.app.Logic.WallpaperDef
import id.sapabapak.app.Logic.ScreenAnimation
import java.security.MessageDigest
import java.util.Calendar
import kotlin.math.*

/** Logika Beranda: profil, gaya, wallpaper, widget, screen, gestur, dock. */
internal fun Logic.profile(id: String): Profile = profiles.firstOrNull { it.id == id } ?: profiles[0]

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
internal fun Logic.uiStyle(id: String): UiStyle = uiStyles.firstOrNull { it.id == id } ?: uiStyles[0]

// ---------- wallpaper Beranda hasil generate ----------
/**
 * 24 wallpaper hasil generate (dewasa dan anak), dipilih di
 * Pengaturan Tampilan dan tersimpan per profil. Gambar dikompres
 * ringan (360x640 WebP) supaya APK tetap kecil. dark=true berarti
 * gambarnya gelap, lapisan penenang di atasnya dibuat lebih pekat
 * supaya tulisan Beranda tetap terbaca kontras.
 */
internal fun Logic.wallpaper(id: String): WallpaperDef? = wallpapers.firstOrNull { it.id == id }
/**
 * 24 wallpaper gelap hasil generate, jumlahnya sama dengan yang
 * terang, untuk tema gelap: latar dalam gelap supaya tulisan putih
 * Beranda tetap terbaca. Dipilih terpisah dari wallpaper terang dan
 * tersimpan per profil; tema gelap memakai pilihan ini.
 */
internal fun Logic.darkWallpaper(id: String): WallpaperDef? =
    darkWallpapers.firstOrNull { it.id == id }
/** Wallpaper gelap bawaan per profil; "tanpa" berarti warna gaya saja. */
internal fun Logic.defaultDarkWallpaper(profileId: String): String = when (profileId) {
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
internal fun Logic.defaultWallpaper(profileId: String): String = when (profileId) {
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
internal fun Logic.homeRows(spans: List<Int>, columns: Int): List<List<Int>> {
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
internal fun Logic.defaultStyle(profileId: String): String = when (profileId) {
    "anakceria" -> "anak"
    "anak" -> "ubin"
    "lansia" -> "daftar"
    "sederhana" -> "minimal"
    "ibu", "pedagang", "mahasiswa" -> "bento"
    "kantoran" -> "grid"
    else -> "kertas"
}

// ---------- kata hari ini (ayat pendek bersumber, berganti tiap hari) ----------
internal fun Logic.sortIds(ids: List<String>, names: Map<String, String>,
            counts: Map<String, Int>, mode: String,
            customOrder: List<String>): List<String> = when (mode) {
    "sering" -> ids.sortedWith(compareByDescending<String> { counts[it] ?: 0 }
        .thenBy { (names[it] ?: it).lowercase() })
    "custom" -> ids.sortedBy { val i = customOrder.indexOf(it); if (i < 0) Int.MAX_VALUE else i }
    else -> ids.sortedBy { (names[it] ?: it).lowercase() }
}
// ---------- widget Beranda ----------
internal fun Logic.defaultWidgets(profileId: String): List<String> = when (profileId) {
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
internal fun Logic.widgetHeightDp(level: Int): Int = when (level.coerceIn(0, 2)) {
    0 -> 104
    2 -> 204
    else -> 150
}
internal fun Logic.widgetHeightLabel(level: Int): String = when (level.coerceIn(0, 2)) {
    0 -> "Pendek"
    2 -> "Tinggi"
    else -> "Sedang"
}
internal fun Logic.widgetSizeLabel(full: Boolean, level: Int): String =
    (if (full) "Penuh" else "Setengah") + " • " + widgetHeightLabel(level)
/**
 * Ukuran baru dari seretan pegangan resize (dx/dy dalam dp dari titik
 * awal seret). Ambang 44dp supaya tidak berubah karena goyang kecil;
 * tinggi berubah satu tingkat tiap 52dp seretan tegak.
 */
internal fun Logic.resizeWidget(startFull: Boolean, startLevel: Int,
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
internal fun Logic.widgetOrder(saved: List<String>): List<String> {
    val known = widgets.map { it.id }
    return saved.filter { it in known }.distinct() + known.filter { it !in saved }
}

/**
 * Urutan posisi folder sah untuk satu profil: urutan tersimpan yang
 * masih dikenal lebih dulu, folder baru menyusul urutan bawaan.
 * Disimpan per profil, jadi tiap profil punya posisi folder sendiri.
 */
internal fun Logic.folderOrder(defaultKeys: List<String>, saved: List<String>): List<String> =
    saved.filter { it in defaultKeys }.distinct() +
        defaultKeys.filter { it !in saved }

/** Pindah satu butir pada urutan custom (drag and drop). */
internal fun Logic.moveId(order: List<String>, from: Int, to: Int): List<String> {
    if (from !in order.indices || to !in order.indices || from == to) return order
    val m = order.toMutableList(); val item = m.removeAt(from); m.add(to, item); return m
}


// ---------- NestHome v0.7.2: auto close aplikasi recent ----------
/**
 * Engine auto close memakai jeda sejak aplikasi benar-benar
 * ditinggalkan (masuk latar), bukan sejak dibuka. Jadi baru pindah
 * aplikasi tidak langsung ditutup. 0 berarti manual saja.
 */
internal fun Logic.homeOrder(defaultIds: List<String>, saved: List<String>): List<String> =
    saved.filter { it in defaultIds }.distinct() + defaultIds.filter { it !in saved }
internal fun Logic.iconCornerPercent(shape: String): Int = when (shape) {
    "bulat" -> 50
    "kotak" -> 8
    else -> 28 // squircle
}
/** Aplikasi tersembunyi tidak tampil di Semua aplikasi dan pencarian. */
internal fun Logic.avatarIndices(group: String): List<Int> =
    avatars.indices.filter { group == "semua" || avatars[it].group == group }

/** 50 ilustrasi kepala Beranda di kanan jam. -1 tanpa, -2 garis emas bawaan. */
internal fun Logic.illustrationIndices(group: String): List<Int> =
    illustrations.indices.filter { group == "Semua" || illustrations[it].second == group }
internal fun Logic.illustrationLabel(index: Int): String = when {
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
internal fun Logic.isParentHomeProfile(profileId: String): Boolean =
    profileId == "pns" || profileId == "lansia"
internal fun Logic.homeScreenCount(saved: Int?, profileId: String): Int =
    if (isParentHomeProfile(profileId)) 1
    else (saved ?: 3).coerceIn(2, 3)
internal fun Logic.clampHomePage(page: Int, count: Int): Int =
    page.coerceIn(0, count.coerceIn(1, 3) - 1)
/** Geser kiri = screen berikutnya, geser kanan = sebelumnya. Mentok berhenti. */
internal fun Logic.swipeHomePage(page: Int, count: Int, swipeLeft: Boolean): Int =
    clampHomePage(page + if (swipeLeft) 1 else -1, count)
/**
 * Animasi ganti screen Beranda (v0.8.4). Pilihan tersimpan per
 * profil; profil orang tua 1 screen tidak terpengaruh. Semua
 * animasi mengikuti jari saat digeser, lalu selesai halus.
 */
internal fun Logic.screenAnimation(saved: String?): ScreenAnimation =
    screenAnimations.firstOrNull { it.id == saved }
        ?: screenAnimations.first()
/** Kemajuan geseran jari: -1..1, tanda mengikuti arah jari. */
internal fun Logic.screenDragProgress(dxDp: Float, widthDp: Float): Float =
    if (widthDp <= 0f) 0f else (dxDp / widthDp).coerceIn(-1f, 1f)
/**
 * Lepaskan jari: pindah screen bila geseran cukup jauh, atau
 * lemparan cepat walau jaraknya lebih pendek. Geseran kecil
 * kembali ke screen semula dengan halus.
 */
internal fun Logic.screenShouldSettle(dxDp: Float, velocityDpPerSecond: Float): Boolean =
    kotlin.math.abs(dxDp) >= 64f ||
        (kotlin.math.abs(dxDp) >= 24f &&
            kotlin.math.abs(velocityDpPerSecond) >= 550f &&
            (dxDp > 0f) == (velocityDpPerSecond > 0f))
/** Penempatan eksplisit keluarga selalu dihormati, dijepit ke screen ada. */
internal fun Logic.blockHomePage(saved: Int, count: Int): Int = clampHomePage(saved, count)
/**
 * Screen bawaan blok yang belum pernah dipindah keluarga, dibagi
 * seimbang supaya tiap screen pas satu layar (v0.8.3): screen
 * pertama widget utama dan aplikasi depan, screen kedua folder dan
 * Sering dipakai, screen ketiga widget tambahan, kontak, Semua
 * aplikasi, dock, dan Pengaturan. Dengan 2 screen kelompok
 * terakhir ikut screen kedua dan tampil lebih padat. Penempatan
 * eksplisit keluarga tetap dihormati lewat blockHomePage.
 */
internal fun Logic.defaultHomeScreen(blockId: String, count: Int,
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
internal fun Logic.classifyGesture(dxDp: Float, dyDp: Float, pinchShrinkDp: Float,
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
internal fun Logic.dockCount(saved: Int): Int = saved.coerceIn(3, 5)
internal fun Logic.adaptiveIconIndex(pkg: String, darkTheme: Boolean, paletteSize: Int): Int {
    if (paletteSize <= 0) return 0
    val h = (pkg.lowercase().hashCode() and 0x7fffffff) +
        if (darkTheme) paletteSize / 2 else 0
    return h % paletteSize
}
/** Hasil suara: aplikasi terbaik hanya bila namanya benar-benar cocok. */
