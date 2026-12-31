package id.sapabapak.app.folder

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.content.pm.LauncherApps
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.MainActivity.AppItem
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.apps.*
import id.sapabapak.app.home.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Folder Beranda: isi, urutan, tambah aplikasi, mode edit posisi. */
internal val MainActivity.sosmedDefaults get() = listOf(
    AppItem("Facebook", listOf("com.facebook.katana"), R.drawable.ic_people, Color.parseColor("#1877F2")),
    AppItem("YouTube", listOf("com.google.android.youtube"), R.drawable.ic_chat, Color.parseColor("#D93025")),
    AppItem("Instagram", listOf("com.instagram.android"), R.drawable.ic_camera, Color.parseColor("#C13584")),
    AppItem("TikTok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), R.drawable.ic_chat, Color.parseColor("#222222"))
)

internal val MainActivity.bankDefaults get() = listOf(
    AppItem("BRImo", listOf("id.co.bri.brimo"), R.drawable.ic_bank, Color.parseColor("#00529C")),
    AppItem("Livin'", listOf("id.bmri.livin"), R.drawable.ic_bank, Color.parseColor("#003D79")),
    AppItem("DANA", listOf("id.dana"), R.drawable.ic_wallet, Color.parseColor("#108EE9")),
    AppItem("OVO", listOf("ovo.id"), R.drawable.ic_wallet, Color.parseColor("#4C2A86"))
)

internal fun MainActivity.folderDefaults(key: String) = when (key) {
    "sosmed" -> sosmedDefaults
    "bank" -> bankDefaults
    "belanja" -> listOf(
        AppItem("Shopee", listOf("com.shopee.id"), R.drawable.ic_wallet, Color.parseColor("#EE4D2D")),
        AppItem("Tokopedia", listOf("com.tokopedia.tkpd"), R.drawable.ic_wallet, Color.parseColor("#42B549")),
        AppItem("Gojek", listOf("com.gojek.app"), R.drawable.ic_grid, Color.parseColor("#00AA13")),
        AppItem("Grab", listOf("com.grabtaxi.passenger"), R.drawable.ic_grid, Color.parseColor("#00B14F"))
    )
    "belajar" -> listOf(
        AppItem("Classroom", listOf("com.google.android.apps.classroom"), R.drawable.ic_grid, Color.parseColor("#1E88C7")),
        AppItem("Drive", listOf("com.google.android.apps.docs"), R.drawable.ic_folder, Color.parseColor("#F2A93B")),
        AppItem("Zoom", listOf("us.zoom.videomeetings"), R.drawable.ic_chat, Color.parseColor("#2D8CFF")),
        AppItem("YouTube", listOf("com.google.android.youtube"), R.drawable.ic_chat, Color.parseColor("#D93025"))
    )
    "kerja" -> listOf(
        AppItem("Gmail", listOf("com.google.android.gm"), R.drawable.ic_chat, Color.parseColor("#D93025")),
        AppItem("Kalender", listOf("com.google.android.calendar", "com.samsung.android.calendar"), R.drawable.ic_grid, Color.parseColor("#2563A8")),
        AppItem("Drive", listOf("com.google.android.apps.docs"), R.drawable.ic_folder, Color.parseColor("#F2A93B")),
        AppItem("Zoom", listOf("us.zoom.videomeetings"), R.drawable.ic_chat, Color.parseColor("#2D8CFF"))
    )
    "bermain" -> listOf(
        AppItem("YouTube Kids", listOf("com.google.android.apps.youtube.kids"), R.drawable.ic_chat, Color.parseColor("#D93025")),
        AppItem("Duolingo", listOf("com.duolingo"), R.drawable.ic_grid, Color.parseColor("#58CC02")),
        AppItem("Khan Academy Kids", listOf("org.khankids.android"), R.drawable.ic_book, Color.parseColor("#1865F2")),
        AppItem("Spotify", listOf("com.spotify.music"), R.drawable.ic_chat, Color.parseColor("#1DB954"))
    )
    "cerita" -> listOf(
        AppItem("Play Buku", listOf("com.google.android.apps.books"), R.drawable.ic_book, Color.parseColor("#1E88C7")),
        AppItem("YouTube Kids", listOf("com.google.android.apps.youtube.kids"), R.drawable.ic_chat, Color.parseColor("#D93025")),
        AppItem("Duolingo", listOf("com.duolingo"), R.drawable.ic_grid, Color.parseColor("#58CC02")),
        AppItem("Spotify", listOf("com.spotify.music"), R.drawable.ic_chat, Color.parseColor("#1DB954"))
    )
    "sering" -> emptyList()
    else -> listOf(
        AppItem("WhatsApp", listOf("com.whatsapp"), R.drawable.ic_chat, Color.parseColor("#1FA855")),
        AppItem("Telepon", listOf("com.samsung.android.dialer", "com.android.dialer"), R.drawable.ic_phone, teal)
    )
}

internal fun MainActivity.folderTitle(key: String) = when (key) {
    "sosmed" -> "Sosmed"; "bank" -> "Bank dan Keuangan"
    "belanja" -> "Belanja"; "belajar" -> "Belajar"; "kerja" -> "Kerja"
    "sering" -> "Sering dipakai"; "bermain" -> "Bermain"
    "cerita" -> "Cerita"; else -> "Keluarga"
}

internal fun MainActivity.itemId(item: AppItem) = item.packages.firstOrNull() ?: item.label

internal fun MainActivity.tapCount(item: AppItem) =
    item.packages.maxOfOrNull { prefs.getInt("count_$it", 0) } ?: 0

internal fun MainActivity.customApps(key: String): List<String> =
    (prefs.getString("folder_$key", "") ?: "").split(",").filter { it.isNotBlank() }

internal fun MainActivity.saveCustomApps(key: String, list: List<String>) =
    prefs.edit().putString("folder_$key", list.joinToString(",")).apply()

/**
 * Muat daftar aplikasi di latar sekali; layar tidak pernah menunggu.
 * Memakai LauncherApps supaya aplikasi ganda dan profil kerja tampil
 * terpisah berlabel (Kerja)/(Ganda) bila HP mendukung; bila gagal,
 * kembali ke daftar aplikasi layar utama biasa.
 */

internal fun MainActivity.folderItems(key: String): List<AppItem> {
    val base = if (key == "sering") {
        // Otomatis dari hitungan ketuk lokal + yang disematkan keluarga.
        val auto = cachedApps().map { app ->
            AppItem(app.label, listOf(app.pkg),
                R.drawable.ic_grid, teal) to prefs.getInt("count_${app.pkg}", 0)
        }.filter { it.second > 0 }.sortedByDescending { it.second }
            .take(8).map { it.first }
        val pinned = customApps(key).map { pkg ->
            AppItem(appLabel(pkg), listOf(pkg), R.drawable.ic_grid, teal)
        }
        (pinned + auto).distinctBy { itemId(it) }
    } else folderDefaults(key) + customApps(key).map { pkg ->
        AppItem(appLabel(pkg), listOf(pkg), R.drawable.ic_grid, teal)
    }
    val mode = prefs.getString("sort_$key", if (key == "sering") "sering" else "custom") ?: "custom"
    val order = (prefs.getString("order_$key", "") ?: "").split(",").filter { it.isNotBlank() }
    val ids = Logic.sortIds(base.map { itemId(it) },
        base.associate { itemId(it) to it.label },
        base.associate { itemId(it) to tapCount(it) }, mode, order)
    val byId = base.associateBy { itemId(it) }
    return ids.mapNotNull { byId[it] }
}



// ---------- posisi folder: tekan lama, seret, lepaskan ----------
/** Semua folder profil ini; urutannya bisa diatur drag and drop. */
internal fun MainActivity.allFolderKeys(): List<String> =
    (listOf("sering") + prof.folders + listOf("keluarga")).distinct()

internal fun MainActivity.orderedFolderKeys(): List<String> = Logic.folderOrder(
    allFolderKeys(),
    (prefs.getString("folder_pos_${prof.id}", "") ?: "")
        .split(",").filter { it.isNotBlank() })

internal fun MainActivity.saveFolderOrder(keys: List<String>) {
    prefs.edit().putString("folder_pos_${prof.id}", keys.joinToString(",")).apply()
}

/** Beranda hanya menampilkan sebagian folder; simpan ke urutan penuh. */
internal fun MainActivity.saveFolderSubsetOrder(subset: List<String>) {
    val full = orderedFolderKeys().toMutableList()
    val slots = full.indices.filter { full[it] in subset }
    slots.forEachIndexed { i, slot -> if (i < subset.size) full[slot] = subset[i] }
    saveFolderOrder(full)
}

/**
 * Grid kartu folder yang posisinya bisa diedit drag and drop biar enak:
 * tekan lama kartu masuk mode edit (kartu bergoyang halus, ada tombol
 * Selesai), lalu seret kartu ke tempat baru — kartu lain bergeser halus
 * memberi ruang, bisa pindah antar baris, lepaskan untuk menyimpan.
 * Ketuk biasa tetap membuka folder dan gulir layar tetap jalan:
 * tekanan lama yang memicu edit, gerakan gulir membatalkan tekanan lama,
 * dan selama menyeret gulir layar dikunci supaya tidak bentrok.
 */

internal fun MainActivity.folderEditBar(grid: ReorderGrid,
                          onAdd: (() -> Unit)? = null,
                          compact: Boolean = false): Pair<View, (Boolean) -> Unit> {
    val hint = text("Tekan lama untuk mengatur posisinya.",
        13f, muted).oneLine().apply { layoutParams = lp(0, -2, 1f) }
    val done = text("Selesai", 15f, Color.WHITE, true, true).oneLine().apply {
        background = rounded(teal, 18)
        setPadding(dp(18), dp(9), dp(18), dp(9)); isClickable = true
        visibility = View.GONE; contentDescription = "Selesai mengatur posisi"
        setOnClickListener { grid.exitEdit() }
    }
    val add = row(iconBadge(R.drawable.ic_plus, Color.WHITE, 30),
        text("Tambah", 15f, Color.WHITE, true).oneLine()
            .apply { setPadding(dp(6), 0, 0, 0) }).apply {
        background = rounded(settingColor("#2E7D32"), 18)
        setPadding(dp(10), dp(7), dp(14), dp(7)); isClickable = true
        visibility = View.GONE
        contentDescription = "Tambah aplikasi, widget, folder, atau kontak ke Beranda"
        setOnClickListener { onAdd?.invoke() }
    }
    val bar = if (onAdd != null) row(hint, add, done).apply {
        layoutParams = lp(-1, dp(if (compact) 36 else 46))
            .apply { topMargin = dp(if (compact) 2 else 4) }
    } else row(hint, done).apply {
        layoutParams = lp(-1, dp(44)).apply { topMargin = dp(4) }
    }
    val update: (Boolean) -> Unit = { editing ->
        hint.text = when {
            editing && onAdd != null ->
                "Seret titik / pojok."
            editing -> "Seret ikon titik, lalu lepaskan."
            onAdd != null -> "Tekan lama: atur posisi dan ukuran."
            else -> "Tekan lama untuk mengatur posisinya."
        }
        hint.setTextColor(if (editing) ink else muted)
        hint.setTypeface(hint.typeface,
            if (editing) Typeface.BOLD else Typeface.NORMAL)
        done.visibility = if (editing) View.VISIBLE else View.GONE
        add.visibility = if (editing && onAdd != null) View.VISIBLE else View.GONE
    }
    return bar to update
}


// ---------- Folder ----------
internal fun MainActivity.showFolder(key: String) {
    screen = "folder"; folderKey = key
    val p = page()
    p.addView(row(iconBadge(R.drawable.ic_folder, teal, 48),
        text(folderTitle(key), 28f, ink, true).apply { setPadding(dp(12), 0, 0, 0) }))
    p.addView(text(
        if (key == "sering")
            "Otomatis dari aplikasi yang paling sering dibuka, ditambah yang disematkan keluarga."
        else "Ketuk aplikasi untuk membukanya.",
        16f, muted).apply { setPadding(0, dp(6), 0, dp(10)); setLineSpacing(0f, 1.2f) })
    // Tambah aplikasi mudah ditemukan di atas, bukan hanya di bawah.
    p.addView(wideButton("Tambah aplikasi", R.drawable.ic_plus, teal, Color.WHITE) {
        gatePin { showAppPicker(key) }
    }.apply { layoutParams = lp(-1, -2) })

    // Urutan: nama / sering dipakai / atur sendiri (seret dan letakkan)
    val mode = prefs.getString("sort_$key", if (key == "sering") "sering" else "custom") ?: "custom"
    p.addView(text("Urutan aplikasi", 16f, ink, true).apply { setPadding(0, dp(14), 0, dp(6)) })
    fun sortChip(label: String, value: String) = text(label, 14f,
        if (mode == value) Color.WHITE else ink, true, true).oneLine().apply {
        background = rounded(if (mode == value) teal else card, 18)
        setPadding(dp(8), dp(9), dp(8), dp(9)); isClickable = true
        setOnClickListener {
            prefs.edit().putString("sort_$key", value).apply(); showFolder(key)
        }
        contentDescription = "Urutkan $label"
    }
    p.addView(gridRow(listOf(
        sortChip("Nama", "nama"), sortChip("Sering dipakai", "sering"),
        sortChip("Atur sendiri", "custom"))))
    if (mode == "custom") p.addView(text(
        "Tekan lama aplikasi, lalu seret ke tempat yang diinginkan dan lepaskan.",
        14f, muted).apply { setPadding(0, dp(8), 0, 0) })

    val items = folderItems(key)
    if (items.isEmpty()) {
        p.addView(text(
            "Belum ada aplikasi di sini. Aplikasi yang sering dibuka akan " +
            "muncul sendiri, atau ketuk Tambah aplikasi di atas.",
            16f, muted).apply { setPadding(0, dp(16), 0, dp(6)); setLineSpacing(0f, 1.25f) })
    }
    val cells = items.mapIndexed { index, item ->
        val installed = isInstalled(item.packages)
        col(appIconView(item, 52),
            text(item.label, 16f, ink, true, true).oneLine().apply {
                setPadding(0, dp(6), 0, 0) },
            text(when {
                !installed -> "Belum terpasang"
                tapCount(item) > 0 -> "Dibuka ${tapCount(item)} kali"
                else -> ""
            }, 12f, muted, false, true).oneLine()).apply {
            gravity = Gravity.CENTER_HORIZONTAL; background = rounded(card)
            // Tinggi tetap sama untuk semua kartu folder, termasuk
            // baris terakhir yang isinya cuma satu aplikasi.
            minimumHeight = dp(118)
            setPadding(dp(6), dp(14), dp(6), dp(12)); isClickable = true
            setOnClickListener { launchPackage(item.packages, item.label) }
            contentDescription = item.label
            if (mode == "custom") {
                setOnLongClickListener {
                    val data = ClipData.newPlainText("folder", index.toString())
                    runCatching {
                        if (Build.VERSION.SDK_INT >= 24)
                            startDragAndDrop(data, View.DragShadowBuilder(this), index, 0)
                        else @Suppress("DEPRECATION")
                            startDrag(data, View.DragShadowBuilder(this), index, 0)
                    }
                    true
                }
                setOnDragListener { _, event ->
                    when (event.action) {
                        DragEvent.ACTION_DRAG_STARTED -> true
                        DragEvent.ACTION_DROP -> {
                            val from = event.localState as? Int ?: return@setOnDragListener false
                            val order = Logic.moveId(items.map { itemId(it) }, from, index)
                            prefs.edit().putString("order_$key", order.joinToString(","))
                                .putString("sort_$key", "custom").apply()
                            showFolder(key); true
                        }
                        else -> true
                    }
                }
            }
        }
    }.toMutableList<View>()
    cells.chunked(3).forEach { chunk ->
        val views = chunk.toMutableList()
        while (views.size < 3) views.add(View(this))
        p.addView(gridRow(views).apply { setPadding(0, dp(8), 0, 0) })
    }
    p.addView(wideButton("Kembali", R.drawable.ic_back, teal, Color.WHITE) { showHome() }
        .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
    setContent(scroll(p))
}

internal fun MainActivity.folderIcon(key: String): Pair<Int, Int> = when (key) {
    "sering" -> R.drawable.ic_star to settingColor("#D97706")
    "sosmed" -> R.drawable.ic_people to settingColor("#1877F2")
    "bank" -> R.drawable.ic_bank to settingColor("#00529C")
    "belanja" -> R.drawable.ic_shopping to settingColor("#EE4D2D")
    "belajar" -> R.drawable.ic_book to settingColor("#1E88C7")
    "kerja" -> R.drawable.ic_work to settingColor("#3D5A73")
    "bermain" -> R.drawable.ic_sparkle to settingColor("#F59E0B")
    "cerita" -> R.drawable.ic_book to settingColor("#7C3AED")
    else -> R.drawable.ic_heart to settingColor("#C13584")
}

internal fun MainActivity.showAppPicker(key: String) {
    screen = "picker"
    val p = page()
    p.addView(text("Tambah ke folder ${folderTitle(key)}", 25f, ink, true))
    p.addView(text("Ketuk aplikasi terpasang untuk menambahkannya.", 16f, muted)
        .apply { setPadding(0, dp(6), 0, dp(10)) })
    val chosen = customApps(key).toMutableSet()
    if (appsCache == null) {
        p.addView(text("Menyiapkan daftar aplikasi...", 16f, muted, false, true)
            .apply { setPadding(0, dp(20), 0, dp(20)) })
        preloadApps { if (screen == "picker") showAppPicker(key) }
    }
    cachedApps().forEach { app ->
        val label = app.label
        val pkg = app.pkg
        val mark = text(if (pkg in chosen) "Sudah ditambah" else "Tambah", 16f, teal, true)
        val iv = appIconViewPkg(label, listOf(pkg), 48, R.drawable.ic_grid, teal)
        p.addView(row(iv, text(label, 19f, ink, true).apply {
            setPadding(dp(12), 0, 0, 0); layoutParams = lp(0, -2, 1f)
        }, mark).apply {
            background = rounded(card)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = lp(-1, -2).apply { topMargin = dp(6) }
            isClickable = true
            setOnClickListener {
                if (pkg in chosen) { chosen.remove(pkg); mark.text = "Tambah" }
                else { chosen.add(pkg); mark.text = "Sudah ditambah" }
                saveCustomApps(key, chosen.toList())
            }
        })
    }
    p.addView(wideButton("Selesai, kembali ke folder", R.drawable.ic_back, teal, Color.WHITE) {
        restoreScrollOnce = true; showFolder(key)
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
    setContent(scroll(p))
}
