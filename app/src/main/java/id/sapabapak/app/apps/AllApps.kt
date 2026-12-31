package id.sapabapak.app.apps

import id.sapabapak.app.logic.*

import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.provider.Settings
import android.content.pm.LauncherApps
import android.os.UserManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.MainActivity.AppItem
import id.sapabapak.app.MainActivity.CachedApp
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.AutoCloseEngine
import id.sapabapak.app.folder.*
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.kids.*
import id.sapabapak.app.notifications.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*


/** Semua aplikasi: daftar besar sederhana per abjad, langsung tampil dari cache. */
// ---------- Semua aplikasi ----------
internal fun MainActivity.showAllApps() {
    if (kidLock) { gatePin { prefs.edit().putBoolean("kid_lock", false).apply(); showAllApps() }; return }
    screen = "all"
    val p = page()
    p.addView(text("Semua aplikasi", 28f, teal, true))
    p.addView(text("Aplikasi buatan launcher ini", 14f, muted).apply { setPadding(0, dp(2), 0, dp(10)) })
    val search = themedInput("Cari aplikasi...", 17f).apply {
        background = null; setPadding(dp(4), dp(13), dp(12), dp(13))
        layoutParams = lp(0, -2, 1f)
    }
    val searchBox = row(iconBadge(R.drawable.ic_search, teal, 38), search).apply {
        background = GradientDrawable().apply {
            setColor(card); cornerRadius = dp(minOf(style.radius, 20)).toFloat()
            setStroke(dp(1), cardStroke)
        }
        setPadding(dp(10), dp(4), dp(6), dp(4))
        layoutParams = lp(-1, -2).apply { bottomMargin = dp(10) }
    }
    search.setOnFocusChangeListener { _, focused ->
        (searchBox.background as? GradientDrawable)?.setStroke(
            dp(if (focused) 2 else 1),
            if (focused) teal
            else cardStroke)
    }
    p.addView(searchBox)

    // Kartu folder seperti gambar kanan: sama tinggi, ikon mini 2x2 rapi
    // di tengah (tanpa margin grid yang membuat ikon berantakan/terpotong).
    fun miniGrid(views: List<View>): LinearLayout {
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        }
        views.chunked(2).forEachIndexed { r, pair ->
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            }
            pair.forEachIndexed { c, v ->
                rowView.addView(v, LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                    if (c == 1) leftMargin = dp(8)
                })
            }
            grid.addView(rowView, LinearLayout.LayoutParams(-2, -2).apply {
                if (r == 1) topMargin = dp(8)
            })
        }
        return grid
    }
    fun folderMini(key: String): LinearLayout {
        val items = folderItems(key)
        val box = cardBox().apply { setPadding(dp(10), dp(12), dp(10), dp(12)) }
        if (key == "keluarga") {
            val cells = listOf("Anak", "Ibu", "Cucu").mapIndexed { i, def ->
                val name = prefs.getString("contact_name_$i", def) ?: def
                val colors = listOf(teal, Color.parseColor("#C13584"), Color.parseColor("#D97706"))
                FrameLayout(this).apply {
                    background = circle(colors[i])
                    addView(text(name.take(1).uppercase(), 14f, Color.WHITE, true, true),
                        FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
                }
            }.toMutableList<View>()
            cells.add(FrameLayout(this).apply {
                background = circle(tealSoft)
                addView(text("+", 18f, teal, true, true),
                    FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
            })
            box.addView(miniGrid(cells))
        } else {
            val icons = items.take(4).map { appIconView(it, 32) }.toMutableList<View>()
            while (icons.size < 4) icons.add(View(this).apply {
                background = circle(tealSoft)
            })
            box.addView(miniGrid(icons))
        }
        box.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f))
        box.addView(text(folderTitle(key),
            if (folderTitle(key).length > 14) 12f else 14f, teal, true).oneLine()
            .apply { setPadding(0, dp(10), 0, 0) })
        box.addView(row(
            text(if (key == "keluarga") "3 kontak" else "${items.size} aplikasi", 11f, muted)
                .oneLine().apply { layoutParams = lp(0, -2, 1f) },
            text("›", 16f, gold, true)))
        box.isClickable = true; box.setOnClickListener { showFolder(key) }
        box.contentDescription = folderTitle(key)
        return box
    }
    // Semua folder profil ini, posisi bisa diedit drag and drop
    // (tekan lama, seret antar baris, lepaskan), tersimpan per profil
    // dan sama dengan urutan folder di Beranda.
    var allBarUpdate: (Boolean) -> Unit = {}
    val allFolderGrid = ReorderGrid(this, 2, dp(10),
        onOrder = { keys ->
            saveFolderOrder(keys)
            toast("Posisi folder disimpan.")
        },
        onEditChanged = { editing -> allBarUpdate(editing) })
    orderedFolderKeys().forEach { key ->
        allFolderGrid.addView(deletableBlock(key, folderTitle(key), folderMini(key)))
    }
    val (allBar, allUpdate) = folderEditBar(allFolderGrid)
    allBarUpdate = allUpdate
    p.addView(allBar)
    p.addView(allFolderGrid.apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(2) } })

    val listHolder = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; background = rounded(card, 18)
        setPadding(dp(6), dp(4), dp(6), dp(4))
        layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
    }
    p.addView(listHolder)
    fun render(query: String) {
        val token = ++renderToken
        listHolder.removeAllViews()
        val apps = appsCache
        if (apps == null) {
            // Layar langsung tampil; daftar menyusul dari cache latar.
            listHolder.addView(text("Menyiapkan daftar aplikasi...", 16f, muted, false, true)
                .apply { setPadding(0, dp(20), 0, dp(20)) })
            preloadApps { if (screen == "all") render(search.text.toString()) }
            return
        }
        val filtered = apps.filter { it.pkg !in hiddenApps() }
            .filter { Logic.searchMatches(query, it.displayLabel, it.pkg) }
        if (filtered.isEmpty()) {
            listHolder.addView(text("Tidak ada aplikasi dengan nama itu.", 16f, muted, false, true)
                .apply { setPadding(0, dp(20), 0, dp(20)) })
            return
        }
        // Baris ditambah bertahap per potongan supaya layar tidak macet.
        fun addChunk(from: Int) {
            if (token != renderToken || screen != "all") return
            val until = minOf(from + 30, filtered.size)
            for (idx in from until until) {
                val app = filtered[idx]
                listHolder.addView(row(
                    text(app.label.take(1).uppercase(), 15f, gold, true, true)
                        .apply { layoutParams = LinearLayout.LayoutParams(dp(26), -2) },
                    appIconViewCached(app, 42),
                    text(app.displayLabel, 18f, ink, true).oneLine().apply {
                        setPadding(dp(12), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
                    text("›", 20f, muted)
                ).apply {
                    setPadding(dp(8), dp(9), dp(8), dp(9)); isClickable = true
                    setOnClickListener { launchCached(app) }
                    contentDescription = app.displayLabel
                })
            }
            if (until < filtered.size)
                mainHandler.postDelayed({ addChunk(until) }, 16)
        }
        addChunk(0)
    }
    render("")
    search.addTextChangedListener(object : android.text.TextWatcher {
        override fun afterTextChanged(s: android.text.Editable?) = render(s?.toString() ?: "")
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    })
    p.addView(row(iconBadge(R.drawable.ic_back, teal, 34),
        text("Kembali", 19f, Color.WHITE, true).apply { setPadding(dp(10), 0, 0, 0) }).apply {
        gravity = Gravity.CENTER; background = rounded(teal, 28); setPadding(dp(16), dp(12), dp(16), dp(12))
        layoutParams = lp(-1, -2).apply { topMargin = dp(14) }; isClickable = true
        setOnClickListener { showHome() }; contentDescription = "Kembali"
    })
    setContent(scroll(p))
}

// ---------- PIN & Pengaturan keluarga ----------
/**
 * PIN keluarga dengan papan angka sendiri senada tema: titik PIN dan
 * tombol angka besar, tanpa keyboard dan tanpa dialog bawaan Android.
 * Empat angka langsung diperiksa; salah bergetar halus dan bisa coba lagi.
 */
