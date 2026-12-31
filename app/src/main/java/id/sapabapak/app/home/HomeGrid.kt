package id.sapabapak.app.home

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import java.util.Calendar
import java.util.TimeZone
import id.sapabapak.app.MainActivity
import id.sapabapak.app.MainActivity.AppItem
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.apps.*
import id.sapabapak.app.folder.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.notifications.*
import id.sapabapak.app.phone.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*
import id.sapabapak.app.widgets.*


/** Perakitan blok Beranda ke grid drag and drop dan titik screen. */
internal fun MainActivity.assembleHome(p: LinearLayout, cal: Calendar,
    multiScreen: Boolean, firstScreen: Boolean,
    header: HomeHeader, cards: HomeCards) {
    // ---------- Beranda bisa diedit drag and drop ----------
    // Widget, tombol depan, folder, kontak (di dalam kartu Keluarga),
    // SOS, Semua aplikasi, dan dock adalah blok dalam satu grid:
    // tekan lama, seret, lepaskan. Urutan tersimpan per profil.
    // Blok penuh selebar layar, blok setengah berpasangan simetris.
    val blocks = linkedMapOf<String, View>()
    val fullBlocks = mutableSetOf<String>()
    widgetOrder().filter { it in widgetsOn() }.forEach { id ->
        blocks["widget_$id"] = homeWidgetView(id, cal, cards, multiScreen)
        if (widgetFull(id)) fullBlocks.add("widget_$id")
    }
    frontApps().forEach { item ->
        val id = "app_${item.label}"
        blocks[id] = if (style.button == 0)
            bigButton(item.label, item.icon, item.color,
                frontSub(item.label), compact = multiScreen) {
                if (item.label == "Telepon") showPhone()
                else launchPackage(item.packages, item.label)
            }
        else wideApp(item)
        if (style.layout == 1) fullBlocks.add(id)
    }
    orderedFolderKeys().filter { it in prof.folders }.forEach { key ->
        blocks["folder_$key"] = folderCard(key,
            if (key == "bank" || key == "belanja") R.drawable.ic_wallet
            else R.drawable.ic_folder, teal, multiScreen)
        fullBlocks.add("folder_$key")
    }
    if (prefs.getBoolean("sos_aktif", false)) {
        blocks["sos"] = wideButton("SOS — minta tolong keluarga",
            R.drawable.ic_phone, Color.parseColor("#B91C1C"), Color.WHITE) {
            confirmSos()
        }
        fullBlocks.add("sos")
    }
    if (prefs.getBoolean("notif_besar", false)) {
        blocks["notifikasi"] = wideButton("Notifikasi besar",
            R.drawable.ic_chat, card, ink) { showNotifications() }
        fullBlocks.add("notifikasi")
    }
    customHomeIds().forEach { id ->
        when {
            id.startsWith("customapp_") -> {
                val pkg = id.removePrefix("customapp_")
                blocks[id] = wideApp(AppItem(appLabel(pkg), listOf(pkg),
                    R.drawable.ic_grid, teal))
                if (style.layout == 1) fullBlocks.add(id)
            }
            id.startsWith("contact_") -> {
                val i = id.removePrefix("contact_").toIntOrNull() ?: return@forEach
                if (i !in 0..2) return@forEach
                val def = listOf("Anak", "Ibu", "Cucu")[i]
                val name = prefs.getString("contact_name_$i", def) ?: def
                val number = prefs.getString("contact_number_$i", "") ?: ""
                val relation = prefs.getString("contact_relation_$i", "") ?: ""
                val colors = listOf(teal, settingColor("#C13584"),
                    settingColor("#D97706"))
                val avatar = FrameLayout(this).apply {
                    background = circle(colors[i])
                    addView(text(name.take(1).uppercase(), 20f,
                        Color.WHITE, true, true),
                        FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
                    layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
                }
                blocks[id] = row(avatar,
                    col(text(name, 17f, ink, true).oneLine(),
                        text(if (relation.isNotBlank()) relation
                             else if (number.isBlank()) "Belum diisi" else "Telepon",
                            12f, muted).oneLine())
                        .apply { setPadding(dp(10), 0, dp(6), 0)
                                 layoutParams = lp(0, -2, 1f) },
                    iconBadge(R.drawable.ic_phone, colors[i], 40)).apply {
                    background = rounded(card, 16)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    isClickable = true
                    setOnClickListener { callContact(name, number) }
                    contentDescription = "Telepon $name"
                }
                if (style.layout == 1) fullBlocks.add(id)
            }
            id.startsWith("folder_") && id !in blocks -> {
                val key = id.removePrefix("folder_")
                val (fIcon, fColor) = folderIcon(key)
                blocks[id] = folderCard(key, fIcon, fColor, multiScreen)
                fullBlocks.add(id)
            }
        }
    }
    // Blok yang dihapus keluarga dari Beranda tidak tampil lagi sampai
    // ditambah kembali lewat tombol Tambah di mode edit.
    hiddenHomeIds().forEach { blocks.remove(it); fullBlocks.remove(it) }
    blocks["semua"] = row(iconBadge(R.drawable.ic_grid, teal, 34),
        text("Semua aplikasi", 19f, Color.WHITE, true).apply { setPadding(dp(10), 0, 0, 0) },
        text("›", 22f, Color.WHITE, true).apply {
            layoutParams = lp(0, -2, 1f); gravity = Gravity.END }).apply {
        gravity = Gravity.CENTER_VERTICAL; background = rounded(teal, 28)
        setPadding(dp(16), dp(12), dp(16), dp(12)); isClickable = true
        setOnClickListener { showAllApps() }; bounceOnTap(this)
        contentDescription = "Semua aplikasi"
    }
    fullBlocks.add("semua")
    fun dock(pkg: String): LinearLayout {
        val label = dockLabel(pkg)
        val (iconRes, color) = dockIcon(pkg)
        val iconView = if (pkg.startsWith("nesthome:"))
            iconBadge(iconRes, color, 46)
        else appIconViewPkg(label, listOf(pkg), 46, iconRes, color)
        return col(iconView, text(label, 12f, muted, false, true).oneLine()
            .apply { setPadding(0, dp(3), 0, 0) }).apply {
            gravity = Gravity.CENTER_HORIZONTAL; isClickable = true
            setOnClickListener { openDockPackage(pkg) }
            contentDescription = label
        }
    }
    blocks["dock"] = col(
        row(text("Dock bawah", 12f, muted, false, true)
                .apply { layoutParams = lp(0, -2, 1f) },
            text("Launcher bawaan ›", 12f, teal, true).apply {
                isClickable = true
                setOnClickListener { openStockLauncher() }
                contentDescription = "Launcher bawaan"
            }).apply { setPadding(dp(4), dp(2), dp(4), dp(4)) },
        gridRow(dockPackages().map { dock(it) }))
    fullBlocks.add("dock")
    blocks["pengaturan"] = wideButton("Pengaturan", R.drawable.ic_settings, card, ink) {
        gatePin { showSettings() }
    }
    fullBlocks.add("pengaturan")

    hiddenHomeIds().forEach { blocks.remove(it); fullBlocks.remove(it) }
    fun homeLabel(id: String): String = when {
        id.startsWith("widget_") -> Logic.widgets
            .firstOrNull { it.id == id.removePrefix("widget_") }?.name ?: "Widget"
        id.startsWith("app_") -> id.removePrefix("app_")
        id.startsWith("folder_") -> folderTitle(id.removePrefix("folder_"))
        id.startsWith("customapp_") -> appLabel(id.removePrefix("customapp_"))
        id.startsWith("contact_") -> {
            val i = id.removePrefix("contact_").toIntOrNull() ?: 0
            prefs.getString("contact_name_$i",
                listOf("Anak", "Ibu", "Cucu").getOrElse(i) { "Keluarga" })
                ?: "Keluarga"
        }
        id == "sos" -> "SOS"
        id == "notifikasi" -> "Notifikasi besar"
        id == "semua" -> "Semua aplikasi"
        id == "dock" -> "Dock bawah"
        id == "pengaturan" -> "Pengaturan"
        else -> "Blok Beranda"
    }
    var homeBarUpdate: (Boolean) -> Unit = {}
    val homeGrid = ReorderGrid(this, if (style.layout == 1) 1 else 2, dp(style.gap),
        onOrder = { keys ->
            // Hanya blok screen aktif yang diseret; urutan screen
            // lain dipertahankan, tidak ikut terbuang.
            val others = currentHomeOrder.filter {
                blockPage(it) != homePage && it !in keys
            }
            saveHomeOrderNow(keys + others)
            toast("Posisi Beranda disimpan.")
        },
        onEditChanged = { editing -> homeBarUpdate(editing) },
        spanFull = { it in fullBlocks },
        onDelete = { id -> removeHomeBlock(id, homeLabel(id)) },
        stretchAlone = true,
        // Resize widget dari pegangan pojok kanan bawah: lebar
        // Setengah/Penuh, tinggi Pendek/Sedang/Tinggi, per profil.
        onResize = { id, full, level ->
            val widgetId = id.removePrefix("widget_")
            saveWidgetSize(widgetId, full, level)
            if (full) fullBlocks.add(id) else fullBlocks.remove(id)
            toast("Ukuran ${homeLabel(id)}: " +
                Logic.widgetSizeLabel(full, level) + ".")
        },
        sizeOf = { id ->
            if (id.startsWith("widget_")) {
                val widgetId = id.removePrefix("widget_")
                widgetFull(widgetId) to widgetHeight(widgetId)
            } else null
        },
        minHeightDp = { id ->
            if (id.startsWith("widget_"))
                Logic.widgetHeightDp(widgetHeight(id.removePrefix("widget_")))
            else 0
        },
        onPageCycle = { id -> cycleBlockPage(id, homeLabel(id)) },
        pageOf = { id -> blockPage(id) },
        // General multi screen pas satu layar tanpa gulir vertikal;
        // orang tua satu screen tetap mengalir dalam ScrollView.
        fitHeight = multiScreen)
    val defaultHomeOrder = blocks.keys.toList()
    val savedHomeOrder = (prefs.getString("home_order_${prof.id}", "") ?: "")
        .split(",").filter { it.isNotBlank() }
    currentHomeOrder = Logic.homeOrder(defaultHomeOrder, savedHomeOrder)
        .filter { it in blocks }
    homePage = Logic.clampHomePage(homePage, homePageCount())
    // Orang tua: 1 screen semua blok satu guliran ke bawah.
    // General: blok tiap screen sendiri, geser samping pindah screen.
    val pageIds = currentHomeOrder.filter { blockPage(it) == homePage }
    pageIds.forEach { id ->
        blocks[id]?.let { homeGrid.addView(deletableBlock(id, homeLabel(id), it)) }
    }
    val (homeBar, homeUpdate) = folderEditBar(homeGrid,
        onAdd = { showHomeAdd() }, compact = multiScreen)
    homeBarUpdate = homeUpdate
    activeHomeGrid = homeGrid
    p.addView(homeBar)
    if (pageIds.isEmpty()) {
        p.addView(cardBox().apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = if (multiScreen) lp(-1, 0, 1f)
                .apply { topMargin = dp(8) }
            else lp(-1, -2).apply { topMargin = dp(10) }
            addView(text(
                "Screen ${homePage + 1} masih kosong. Tekan lama blok " +
                "di screen lain, lalu ketuk lencana Screen untuk " +
                "memindahkannya ke sini, atau tambah blok baru.",
                15f, muted).apply { setLineSpacing(0f, 1.25f) })
        })
    } else {
        // Multi screen: grid mengambil sisa tinggi layar persis.
        // Orang tua: grid mengalir alami di dalam guliran.
        p.addView(homeGrid.apply {
            layoutParams = if (multiScreen) lp(-1, 0, 1f)
                .apply { topMargin = dp(2) }
            else lp(-1, -2).apply { topMargin = dp(2) }
        })
    }
    if (multiScreen) {
        // Titik screen rapi di bawah blok, di atas navigasi
        // melayang. Area ketuknya besar, titik aktif memanjang.
        val dotRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = lp(-1, dp(24)).apply { topMargin = dp(2) }
        }
        repeat(homePageCount()) { i ->
            val active = i == homePage
            val dotBox = FrameLayout(this).apply {
                isClickable = true; isFocusable = true
                contentDescription =
                    "Screen Beranda ${i + 1} dari ${homePageCount()}"
                setOnClickListener { goHomePage(i) }
            }
            dotBox.addView(View(this).apply {
                background = if (active) rounded(teal, 8) else circle(muted)
                alpha = if (active) 1f else 0.35f
            }, FrameLayout.LayoutParams(
                dp(if (active) 24 else 9), dp(9), Gravity.CENTER))
            dotRow.addView(dotBox,
                LinearLayout.LayoutParams(dp(38), dp(24)))
        }
        p.addView(dotRow)
    }

    // Perbarui jam/sapaan/tanggal/hitung mundur di tempat tiap menit,
    // tanpa membangun ulang layar (guliran dan mode edit tidak reset).
    // Bila hari berganti, Beranda dibangun ulang supaya kata hari ini,
    // jadwal, dan hitung mundur Taspen ikut berganti.
    var shownDay = cal.get(Calendar.DAY_OF_YEAR) to cal.get(Calendar.YEAR)
    homeClockRefresh = {
        val now = Calendar.getInstance()
        val today = now.get(Calendar.DAY_OF_YEAR) to now.get(Calendar.YEAR)
        if (today != shownDay && activeFolderGrid?.editMode != true) {
            shownDay = today
            runCatching { showHome() }
        } else {
            header.clockText.text = "%02d:%02d".format(
                now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
            header.tzText.text = " " + Logic.zoneLabel(
                java.util.TimeZone.getDefault().rawOffset)
            header.dateText.text = Logic.dateText(now).substringBeforeLast(" ")
            if (firstScreen) header.greetText.text =
                "${Logic.greetingLang(now.get(Calendar.HOUR_OF_DAY), lang)}, ${fatherName()}"
            val nx = Logic.nextPrayer(now)
            val nowMin2 = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            var diff2 = nx.minutes - nowMin2; if (diff2 <= 0) diff2 += 24 * 60
            cards.nextPrayerName.text = nx.name
            cards.nextPrayerTime.text = nx.text.replace('.', ':')
            cards.countdownChip.text = if (diff2 >= 60)
                "${diff2 / 60} jam ${diff2 % 60} menit lagi" else "$diff2 menit lagi"
        }
    }
    // Pisah bersih: multi screen tanpa ScrollView vertikal,
    // orang tua satu screen dengan guliran ke bawah.
    setContent(if (multiScreen) p else scroll(p))
    if (returnHomeEdit) {
        returnHomeEdit = false
        homeGrid.post { runCatching { homeGrid.enterEdit() } }
    }
}
