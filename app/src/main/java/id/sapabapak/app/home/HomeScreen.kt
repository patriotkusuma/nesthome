package id.sapabapak.app.home

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.provider.MediaStore
import android.view.*
import android.widget.*
import java.util.Calendar
import id.sapabapak.app.MainActivity
import id.sapabapak.app.MainActivity.AppItem
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.apps.*
import id.sapabapak.app.folder.*
import id.sapabapak.app.kids.*
import id.sapabapak.app.phone.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*
import id.sapabapak.app.widgets.*

/** Beranda NestHome: sapaan, jam, blok widget/folder/kontak, dock. */
internal fun MainActivity.storageWarningText(): String = runCatching {
    val stat = android.os.StatFs(android.os.Environment
        .getDataDirectory().absolutePath)
    Logic.storageWarning(stat.availableBytes, stat.totalBytes)
}.getOrDefault("")

/** Ilustrasi masjid garis emas seperti gambar acuan. */
internal fun MainActivity.mosqueArt(): View = object : View(this) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(2).toFloat()
        color = Color.parseColor("#D9B36A")
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F3E5C3")
    }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val dome = Path().apply {
            moveTo(w*0.28f, h*0.98f); lineTo(w*0.28f, h*0.62f)
            cubicTo(w*0.28f, h*0.38f, w*0.42f, h*0.34f, w*0.5f, h*0.16f)
            cubicTo(w*0.58f, h*0.34f, w*0.72f, h*0.38f, w*0.72f, h*0.62f)
            lineTo(w*0.72f, h*0.98f); close()
        }
        c.drawPath(dome, fill); c.drawPath(dome, paint)
        // menara kiri kanan
        for (x in listOf(0.14f, 0.82f)) {
            c.drawLine(w*x, h*0.98f, w*x, h*0.34f, paint)
            c.drawLine(w*(x-0.035f), h*0.44f, w*(x+0.035f), h*0.44f, paint)
            c.drawCircle(w*x, h*0.27f, w*0.035f, paint)
            c.drawLine(w*x, h*0.24f, w*x, h*0.12f, paint)
        }
        // bulan sabit + pintu lengkung
        c.drawArc(RectF(w*0.44f, h*0.36f, w*0.56f, h*0.52f), 70f, 220f, false, paint)
        c.drawArc(RectF(w*0.43f, h*0.68f, w*0.57f, h*0.98f), 180f, 180f, false, paint)
        c.drawLine(w*0.43f, h*0.82f, w*0.43f, h*0.98f, paint)
        c.drawLine(w*0.57f, h*0.82f, w*0.57f, h*0.98f, paint)
        c.drawLine(w*0.06f, h*0.98f, w*0.94f, h*0.98f, paint)
    }
}.apply { layoutParams = LinearLayout.LayoutParams(dp(104), dp(96)) }



/**
 * Karakter Anak Ceria: matahari vektor lucu digambar sendiri, tanpa
 * emoji. Bergerak halus naik-turun dan bergoyang pelan; gerakan
 * mengikuti saklar Gerakan avatar di Pengaturan (bisa dimatikan).
 */


// ---------- aplikasi depan per profil ----------
internal fun MainActivity.frontApps(): List<AppItem> {
    val wa = AppItem("WhatsApp", listOf("com.whatsapp"), R.drawable.ic_chat, Color.parseColor("#1FA855"))
    val tel = AppItem("Telepon", listOf("com.samsung.android.dialer", "com.android.dialer"), R.drawable.ic_phone, teal)
    val qb = AppItem("Qiblatku", listOf("id.qiblatku.app"), R.drawable.ic_mosque, teal)
    val tp = AppItem("Taspen", listOf("com.taspen.tcds", "id.co.taspen.andal", "id.co.taspen.taspen", "com.taspen.mobile"), R.drawable.ic_wallet, gold)
    val cam = AppItem("Kamera", listOf("com.sec.android.app.camera", "com.android.camera2"), R.drawable.ic_camera, gold)
    val foto = AppItem("Foto", listOf("com.google.android.apps.photos", "com.sec.android.gallery3d"), R.drawable.ic_photo, gold)
    val yt = AppItem("YouTube", listOf("com.google.android.youtube"), R.drawable.ic_chat, Color.parseColor("#D93025"))
    val chrome = AppItem("Chrome", listOf("com.android.chrome"), R.drawable.ic_grid, Color.parseColor("#2563A8"))
    val maps = AppItem("Maps", listOf("com.google.android.apps.maps"), R.drawable.ic_grid, Color.parseColor("#34A853"))
    return when (prof.id) {
        "pns" -> listOf(tel, wa, qb, tp)
        "ibu" -> listOf(wa, tel, AppItem("Shopee", listOf("com.shopee.id"), R.drawable.ic_wallet, Color.parseColor("#EE4D2D")), cam)
        "petani" -> listOf(tel, wa, maps, chrome)
        "pedagang" -> listOf(AppItem("WA Bisnis", listOf("com.whatsapp.w4b", "com.whatsapp"), R.drawable.ic_chat, Color.parseColor("#1FA855")),
            AppItem("Shopee", listOf("com.shopee.id"), R.drawable.ic_wallet, Color.parseColor("#EE4D2D")),
            AppItem("DANA", listOf("id.dana"), R.drawable.ic_wallet, Color.parseColor("#108EE9")), cam)
        "guru" -> listOf(wa, AppItem("Classroom", listOf("com.google.android.apps.classroom"), R.drawable.ic_grid, Color.parseColor("#1E88C7")),
            AppItem("Drive", listOf("com.google.android.apps.docs"), R.drawable.ic_folder, gold), tel)
        "mahasiswa" -> listOf(wa, AppItem("Classroom", listOf("com.google.android.apps.classroom"), R.drawable.ic_grid, Color.parseColor("#1E88C7")),
            AppItem("Spotify", listOf("com.spotify.music"), R.drawable.ic_chat, Color.parseColor("#1DB954")), chrome)
        "anak" -> listOf(AppItem("Classroom", listOf("com.google.android.apps.classroom"), R.drawable.ic_grid, Color.parseColor("#1E88C7")),
            AppItem("YouTube Kids", listOf("com.google.android.apps.youtube.kids", "com.google.android.youtube"), R.drawable.ic_chat, Color.parseColor("#D93025")),
            AppItem("Duolingo", listOf("com.duolingo"), R.drawable.ic_grid, Color.parseColor("#58CC02")), tel)
        "anakceria" -> listOf(AppItem("Classroom", listOf("com.google.android.apps.classroom"), R.drawable.ic_book, Color.parseColor("#1E88C7")),
            AppItem("YouTube Kids", listOf("com.google.android.apps.youtube.kids", "com.google.android.youtube"), R.drawable.ic_chat, Color.parseColor("#D93025")),
            AppItem("Kamera", listOf("com.sec.android.app.camera", "com.android.camera2"), R.drawable.ic_camera, Color.parseColor("#F59E0B")),
            AppItem("Telepon", listOf("com.samsung.android.dialer", "com.android.dialer"), R.drawable.ic_phone, Color.parseColor("#0EA5A4")))
        "kantoran" -> listOf(AppItem("Gmail", listOf("com.google.android.gm"), R.drawable.ic_chat, Color.parseColor("#D93025")),
            AppItem("Kalender", listOf("com.google.android.calendar", "com.samsung.android.calendar"), R.drawable.ic_grid, Color.parseColor("#2563A8")),
            AppItem("Zoom", listOf("us.zoom.videomeetings"), R.drawable.ic_chat, Color.parseColor("#2D8CFF")), wa)
        "lansia" -> listOf(tel, wa, cam, foto)
        "muslim" -> listOf(qb, wa, yt, tel)
        else -> listOf(tel, wa, cam, foto)
    }
}

internal fun MainActivity.frontSub(label: String) = when (label) {
    "Telepon" -> "Telepon keluarga"; "WhatsApp", "WA Bisnis" -> "Chat keluarga"
    "Qiblatku" -> "Arah kiblat"; "Taspen" -> "Info pensiun"
    "Kamera" -> "Ambil foto"; "Foto" -> "Lihat foto"
    else -> "Ketuk untuk membuka"
}



// ---------- tambah / hapus blok Beranda ----------
internal fun MainActivity.prefList(key: String): List<String> =
    (prefs.getString(key, "") ?: "").split(",").filter { it.isNotBlank() }

internal fun MainActivity.savePrefList(key: String, list: List<String>) =
    prefs.edit().putString(key, list.distinct().joinToString(",")).apply()

internal fun MainActivity.hiddenHomeIds() = prefList("home_hidden_${prof.id}")

internal fun MainActivity.customHomeIds() = prefList("home_custom_${prof.id}")

internal fun MainActivity.hiddenHomeContacts() = prefList("home_contacts_hidden_${prof.id}")

/**
 * Bungkus blok dengan lencana mode edit: ikon pegangan seret di kiri
 * atas (seret dari ikon ini untuk memindah), tombol hapus di kanan
 * atas, dan untuk widget pegangan resize di kanan bawah plus label
 * ukuran di kiri bawah. Semua hanya tampil di mode edit.
 */

internal fun MainActivity.deletableBlock(id: String, label: String, content: View): FrameLayout {
    val self = this
    fun badge(tagName: String, iconRes: Int, color: Int, desc: String) =
        FrameLayout(this).apply {
            tag = tagName
            background = circle(color)
            elevation = dp(8).toFloat()
            visibility = View.GONE
            contentDescription = desc
            addView(ImageView(self).apply {
                setImageResource(iconRes); setColorFilter(Color.WHITE)
            }, FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
        }
    val isWidget = id.startsWith("widget_")
    return FrameLayout(this).apply {
        tag = id
        addView(content, FrameLayout.LayoutParams(-1, -1))
        addView(badge("drag-badge", R.drawable.ic_drag, teal,
            "Seret untuk memindah $label"),
            FrameLayout.LayoutParams(dp(34), dp(34),
                Gravity.TOP or Gravity.START)
                .apply { setMargins(dp(4), dp(4), 0, 0) })
        addView(text("", 11f, Color.WHITE, true, true).oneLine().apply {
            tag = "page-badge"
            background = rounded(settingColor("#2563A8"), 12)
            setPadding(dp(8), dp(5), dp(8), dp(5))
            elevation = dp(8).toFloat()
            visibility = View.GONE
            contentDescription = "Pindah $label ke screen lain"
        }, FrameLayout.LayoutParams(-2, -2,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            .apply { setMargins(0, dp(4), 0, 0) })
        addView(badge("delete-badge", R.drawable.ic_trash,
            Color.parseColor("#B91C1C"), "Hapus $label dari Beranda"),
            FrameLayout.LayoutParams(dp(34), dp(34),
                Gravity.TOP or Gravity.END)
                .apply { setMargins(0, dp(4), dp(4), 0) })
        if (isWidget) {
            addView(badge("resize-badge", R.drawable.ic_resize,
                settingColor("#D97706"),
                "Seret untuk mengubah ukuran $label"),
                FrameLayout.LayoutParams(dp(38), dp(38),
                    Gravity.BOTTOM or Gravity.END)
                    .apply { setMargins(0, 0, dp(4), dp(4)) })
            addView(text("", 11f, Color.WHITE, true, true).oneLine().apply {
                tag = "size-badge"
                background = rounded(settingColor("#374151"), 12)
                setPadding(dp(8), dp(4), dp(8), dp(4))
                elevation = dp(8).toFloat()
                visibility = View.GONE
                contentDescription = "Ukuran $label"
            }, FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM or Gravity.START)
                .apply { setMargins(dp(5), 0, 0, dp(6)) })
        }
    }
}

internal fun MainActivity.saveHomeOrderNow(order: List<String>) {
    currentHomeOrder = order.distinct()
    savePrefList("home_order_${prof.id}", currentHomeOrder)
}

/** Hapus dari Beranda saja; aplikasi/kontak/widget tidak dihapus dari HP. */
internal fun MainActivity.removeHomeBlock(id: String, label: String) {
    saveHomeOrderNow(currentHomeOrder.filter { it != id })
    when {
        id.startsWith("widget_") -> {
            val widgetId = id.removePrefix("widget_")
            savePrefList("widgets_on_${prof.id}",
                widgetsOn().filter { it != widgetId })
        }
        id == "sos" -> prefs.edit().putBoolean("sos_aktif", false).apply()
        id == "notifikasi" -> prefs.edit().putBoolean("notif_besar", false).apply()
        id in customHomeIds() ->
            savePrefList("home_custom_${prof.id}", customHomeIds() - id)
        else -> savePrefList("home_hidden_${prof.id}", hiddenHomeIds() + id)
    }
    returnHomeEdit = true; restoreScrollOnce = true
    toast("$label dihapus dari Beranda. Aplikasinya tidak dihapus dari HP.")
    showHome()
}

internal fun MainActivity.addHomeBlock(id: String, label: String) {
    // Blok baru muncul di halaman Beranda yang sedang dibuka.
    prefs.edit().putInt("home_page_${prof.id}_$id", homePage).apply()
    savePrefList("home_hidden_${prof.id}", hiddenHomeIds() - id)
    if (id.startsWith("customapp_") || id.startsWith("contact_") ||
        (id.startsWith("folder_") && id.removePrefix("folder_") !in prof.folders))
        savePrefList("home_custom_${prof.id}", customHomeIds() + id)
    val order = currentHomeOrder.toMutableList()
    if (id !in order) {
        val anchor = order.indexOfFirst { it in listOf("semua", "dock", "pengaturan") }
        if (anchor >= 0 && id !in listOf("semua", "dock", "pengaturan"))
            order.add(anchor, id) else order.add(id)
    }
    saveHomeOrderNow(order)
    returnHomeEdit = true; restoreScrollOnce = true
    toast("$label ditambah ke Beranda. Seret untuk mengatur posisinya.")
    showHome()
}

internal fun MainActivity.homeBlockVisible(id: String): Boolean = id in currentHomeOrder


/** Pemilih Tambah ke Beranda: aplikasi, widget, folder, kontak, blok lain. */
internal fun MainActivity.showHomeAdd() {
    screen = "home-add"
    val p = page()
    p.addView(settingsHero("Tambah ke Beranda",
        "Pilih aplikasi, widget, folder, atau kontak. Sesudah ditambah, " +
        "seret untuk mengatur posisinya. Menghapus dari Beranda tidak " +
        "menghapus aplikasi dari HP.",
        R.drawable.ic_plus, settingColor("#2E7D32")))

    fun addRow(icon: View, title: String, desc: String, already: Boolean,
               action: () -> Unit): LinearLayout {
        val box = cardBox().apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
            isClickable = !already; isFocusable = !already
            if (!already) setOnClickListener { action() }
            contentDescription = if (already) "$title sudah di Beranda"
                else "Tambah $title ke Beranda"
        }
        box.addView(row(icon,
            col(text(title, 17f, ink, true).apply { setLineSpacing(0f, 1.1f) },
                text(desc, 13f, muted).apply {
                    setPadding(0, dp(2), 0, 0); setLineSpacing(0f, 1.18f)
                }).apply {
                setPadding(dp(11), 0, dp(8), 0); layoutParams = lp(0, -2, 1f)
            },
            text(if (already) "Sudah ada" else "Tambah", 14f,
                if (already) ink else Color.WHITE, true, true).oneLine().apply {
                background = rounded(if (already) bg else settingColor("#2E7D32"), 16)
                setPadding(dp(14), dp(10), dp(14), dp(10))
            }))
        return box
    }

    // Widget
    p.addView(sectionHeader(R.drawable.ic_star, settingColor("#D97706"),
        "Widget", "Jadwal, kata hari ini, kalender, catatan, dan lainnya."))
    Logic.widgets.forEach { def ->
        val (icon, color) = widgetIcon(def.id)
        val already = homeBlockVisible("widget_${def.id}")
        p.addView(addRow(iconBadge(icon, color, 46), def.name, def.desc, already) {
            savePrefList("widgets_on_${prof.id}", widgetsOn() + def.id)
            addHomeBlock("widget_${def.id}", def.name)
        })
    }

    // Folder
    p.addView(sectionHeader(R.drawable.ic_folder, settingColor("#2563A8"),
        "Folder", "Sosmed, bank, belanja, belajar, kerja, keluarga, sering dipakai."))
    listOf("sering", "sosmed", "bank", "belanja", "belajar", "bermain", "cerita", "kerja", "keluarga")
        .forEach { key ->
            val (icon, color) = folderIcon(key)
            val already = homeBlockVisible("folder_$key")
            p.addView(addRow(iconBadge(icon, color, 46), folderTitle(key),
                "Folder aplikasi di Beranda", already) {
                addHomeBlock("folder_$key", folderTitle(key))
            })
        }

    // Kontak
    p.addView(sectionHeader(R.drawable.ic_people, settingColor("#C13584"),
        "Kontak keluarga", "Kontak besar sekali ketuk langsung menelepon."))
    val contactColors = listOf(teal, settingColor("#C13584"), settingColor("#D97706"))
    (0..2).forEach { i ->
        val def = listOf("Anak", "Ibu", "Cucu")[i]
        val name = prefs.getString("contact_name_$i", def) ?: def
        val number = prefs.getString("contact_number_$i", "") ?: ""
        val relation = prefs.getString("contact_relation_$i", "") ?: ""
        val inFamily = homeBlockVisible("widget_kontak") &&
            i.toString() !in hiddenHomeContacts()
        val already = inFamily || homeBlockVisible("contact_$i")
        val avatar = FrameLayout(this).apply { background = circle(contactColors[i]) }
        avatar.addView(text(name.take(1).uppercase(), 20f, Color.WHITE, true, true),
            FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        avatar.layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
        p.addView(addRow(avatar, name,
            listOf(relation, number).filter { it.isNotBlank() }
                .joinToString(" · ").ifBlank { "Nomor belum diisi" },
            already) {
            if (i.toString() in hiddenHomeContacts()) {
                savePrefList("home_contacts_hidden_${prof.id}",
                    hiddenHomeContacts() - i.toString())
                savePrefList("widgets_on_${prof.id}", widgetsOn() + "kontak")
                addHomeBlock("widget_kontak", "Keluarga")
            } else addHomeBlock("contact_$i", name)
        })
    }

    // Blok Beranda lain yang mungkin pernah dihapus
    p.addView(sectionHeader(R.drawable.ic_grid, teal, "Blok Beranda lain",
        "Semua aplikasi, launcher bawaan, pengaturan, SOS, notifikasi."))
    listOf(
        Triple("semua", "Semua aplikasi", R.drawable.ic_grid),
        Triple("dock", "Launcher bawaan", R.drawable.ic_home),
        Triple("pengaturan", "Pengaturan", R.drawable.ic_settings),
        Triple("sos", "SOS — minta tolong keluarga", R.drawable.ic_alert),
        Triple("notifikasi", "Notifikasi besar", R.drawable.ic_bell)
    ).forEach { (id, label, icon) ->
        p.addView(addRow(iconBadge(icon, teal, 46), label,
            "Blok besar di Beranda", homeBlockVisible(id)) {
            if (id == "sos") prefs.edit().putBoolean("sos_aktif", true).apply()
            if (id == "notifikasi")
                prefs.edit().putBoolean("notif_besar", true).apply()
            addHomeBlock(id, label)
        })
    }

    // Aplikasi terpasang, bisa dicari
    p.addView(sectionHeader(R.drawable.ic_grid, settingColor("#2563A8"),
        "Aplikasi", "Aplikasi terpasang di HP ini. Ketik untuk mencari."))
    val (searchBox, search) = searchField("Cari aplikasi")
    p.addView(searchBox.apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
    })
    val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    p.addView(holder)
    fun renderApps(query: String) {
        holder.removeAllViews()
        if (appsCache == null) {
            holder.addView(text("Menyiapkan daftar aplikasi...", 16f, muted, false, true)
                .apply { setPadding(0, dp(20), 0, dp(20)) })
            preloadApps { if (screen == "home-add") renderApps(query) }
            return
        }
        val q = query.lowercase().trim()
        val apps = cachedApps().filter {
            q.isBlank() || q in it.label.lowercase()
        }.take(60)
        if (apps.isEmpty()) {
            holder.addView(text("Tidak ada aplikasi dengan nama itu.",
                16f, muted, false, true).apply { setPadding(0, dp(20), 0, dp(20)) })
            return
        }
        apps.forEach { app ->
            val front = frontApps().firstOrNull { app.pkg in it.packages }
            val already = homeBlockVisible("customapp_${app.pkg}") ||
                (front != null && homeBlockVisible("app_${front.label}"))
            holder.addView(addRow(
                appIconViewPkg(app.label, listOf(app.pkg), 46,
                    R.drawable.ic_grid, teal),
                app.label, "Aplikasi di Beranda", already) {
                if (front != null && "app_${front.label}" in hiddenHomeIds())
                    addHomeBlock("app_${front.label}", front.label)
                else addHomeBlock("customapp_${app.pkg}", app.label)
            })
        }
        if (q.isBlank() && cachedApps().size > 60)
            holder.addView(text("Ketik nama untuk mencari aplikasi lain.",
                14f, muted, false, true).apply { setPadding(0, dp(14), 0, dp(14)) })
    }
    renderApps("")
    search.addTextChangedListener(object : android.text.TextWatcher {
        override fun afterTextChanged(s: android.text.Editable?) =
            renderApps(s?.toString() ?: "")
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    })
    setContent(scroll(p))
}


// ---------- v0.8.0 screen Beranda, gestur, dock ----------
/**
 * Jumlah screen profil ini: orang tua pensiunan/lansia selalu 1
 * screen scroll ke bawah; profil general 2 sampai 3 screen geser
 * samping seperti launcher umum, bawaan 2 (klarifikasi v0.8.2).
 */

/** Aplikasi dock bawah pilihan keluarga, jumlahnya 3..5. */
internal fun MainActivity.dockPackages(): List<String> {
    val saved = prefList("dock_apps_${prof.id}")
    val base = if (saved.isEmpty()) Logic.dockDefaultPackages else saved
    return base.take(Logic.dockCount(
        prefs.getInt("dock_count_${prof.id}", 4)))
}

internal fun MainActivity.dockLabel(pkg: String): String = when (pkg) {
    "nesthome:telepon" -> "Telepon"
    "nesthome:pesan" -> "Pesan"
    "com.sec.android.app.camera", "com.android.camera2" -> "Kamera"
    "com.google.android.apps.photos", "com.sec.android.gallery3d" -> "Galeri"
    else -> appLabel(pkg)
}

internal fun MainActivity.dockIcon(pkg: String): Pair<Int, Int> = when {
    pkg == "nesthome:telepon" -> R.drawable.ic_phone to teal
    pkg == "nesthome:pesan" -> R.drawable.ic_chat to settingColor("#1FA855")
    "camera" in pkg -> R.drawable.ic_camera to gold
    "photos" in pkg || "gallery" in pkg -> R.drawable.ic_photo to gold
    else -> R.drawable.ic_grid to teal
}

internal fun MainActivity.openDockPackage(pkg: String) {
    when (pkg) {
        "nesthome:telepon" -> showPhone()
        "nesthome:pesan" -> showMessages()
        "com.sec.android.app.camera", "com.android.camera2" ->
            runCatching {
                startActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
            }.onFailure { launchPackage(listOf(pkg), dockLabel(pkg)) }
        "com.google.android.apps.photos", "com.sec.android.gallery3d" ->
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        "image/*") })
            }.onFailure { launchPackage(listOf(pkg), dockLabel(pkg)) }
        else -> launchPackage(listOf(pkg), dockLabel(pkg))
    }
}


// ---------- Beranda ----------
internal fun MainActivity.showHome() {
    val self = this
    if (kidRestNeeded()) { showKidRest(); return }
    screen = "home"; cardTintIndex = 0
    homePage = Logic.clampHomePage(homePage, homePageCount())
    val cal = Calendar.getInstance()
    val p = page()
    // Pisah bersih (v0.8.3): general multi screen adalah halaman
    // tetap pas satu layar tanpa gulir vertikal; orang tua satu
    // screen gulir ke bawah. Kepala besar hanya di screen pertama,
    // screen berikutnya judul ringkas supaya blok tidak terdorong
    // jatuh dan isi tidak terasa seperti satu guliran panjang.
    val multiScreen = homePageCount() > 1
    val firstScreen = !multiScreen || homePage == 0
    if (multiScreen) p.setPadding(dp(16),
        statusBarHeight() + dp(8), dp(16), dp(86))

    val header = buildHomeHeader(p, cal, multiScreen, firstScreen)
    val cards = buildHomeCards(cal)
    assembleHome(p, cal, multiScreen, firstScreen, header, cards)
}
