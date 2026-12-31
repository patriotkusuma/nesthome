package id.sapabapak.app.settings

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.text.InputType
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.AutoCloseEngine
import id.sapabapak.app.BirthdayReminderReceiver
import id.sapabapak.app.apps.*
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.notifications.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Kerangka Pengaturan berkelompok berikon dan pencarian pengaturan. */

/** Isian Pengaturan sebagai kartu berikon, senada Beranda. */
internal fun MainActivity.field(label: String, value: String, iconRes: Int, color: Int,
                  number: Boolean = false): Pair<LinearLayout, EditText> {
    val e = themedInput(label, 18f).apply {
        setText(value)
        if (number) inputType = InputType.TYPE_CLASS_PHONE
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
    }
    val box = cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(iconRes, color, 42),
            text(label, 16f, ink, true).apply {
                setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                setLineSpacing(0f, 1.15f)
            }))
        addView(e)
    }
    return box to e
}


// ---------- ikon dan tata Pengaturan ----------
internal fun MainActivity.settingColor(hex: String) = Color.parseColor(hex)

internal fun MainActivity.groupIcon(id: String): Pair<Int, Int> = when (id) {
    "profil" -> R.drawable.ic_smile to settingColor("#C2487A")
    "avatar" -> R.drawable.ic_user to settingColor("#D97706")
    "ilustrasi" -> R.drawable.ic_photo to settingColor("#0F766E")
    "nama" -> R.drawable.ic_user to teal
    "tampilan" -> R.drawable.ic_palette to settingColor("#D97706")
    "aplikasi" -> R.drawable.ic_grid to settingColor("#2563A8")
    "keluarga" -> R.drawable.ic_people to settingColor("#0F766E")
    "widget" -> R.drawable.ic_star to settingColor("#D97706")
    "keamanan" -> R.drawable.ic_shield to settingColor("#B91C1C")
    "bahasa" -> R.drawable.ic_globe to settingColor("#0F766E")
    else -> R.drawable.ic_archive to settingColor("#5B54C7")
}

internal fun MainActivity.styleIcon(id: String): Int = when (id) {
    "bento" -> R.drawable.ic_grid
    "grid" -> R.drawable.ic_grid
    "daftar" -> R.drawable.ic_note
    "melayang" -> R.drawable.ic_cloud
    "ubin" -> R.drawable.ic_palette
    "minimal" -> R.drawable.ic_eye
    "majalah" -> R.drawable.ic_book
    "lingkaran" -> R.drawable.ic_heart
    "neon" -> R.drawable.ic_moon
    "anak" -> R.drawable.ic_sun
    "lansia" -> R.drawable.ic_contrast
    else -> R.drawable.ic_home
}

/** Kepala halaman Pengaturan: ikon besar, judul, keterangan. */
internal fun MainActivity.settingsHero(title: String, desc: String, iconRes: Int, color: Int): LinearLayout =
    cardBox().apply {
        layoutParams = lp(-1, -2).apply { bottomMargin = dp(4) }
        addView(row(iconBadge(iconRes, color, 58),
            col(text(title, 25f, ink, true).apply { setLineSpacing(0f, 1.08f) },
                text(desc, 15f, muted).apply {
                    setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.22f)
                }).apply {
                setPadding(dp(13), 0, 0, 0); layoutParams = lp(0, -2, 1f)
            }))
    }

/** Judul bagian di dalam kelompok, selalu berikon lingkaran pastel. */
internal fun MainActivity.sectionHeader(iconRes: Int, color: Int, title: String,
                          desc: String = ""): LinearLayout =
    row(iconBadge(iconRes, color, 44),
        col(text(title, 20f, ink, true).apply { setLineSpacing(0f, 1.1f) },
            if (desc.isBlank()) View(this) else text(desc, 14f, muted).apply {
                setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.22f)
            }).apply {
            setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
        }).apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(24); bottomMargin = dp(2) }
    }

/** Baris aksi Pengaturan: ikon kiri, judul + keterangan, panah kanan. */
internal fun MainActivity.settingAction(label: String, desc: String, iconRes: Int, color: Int,
                          fill: Int = card, fg: Int = ink,
                          action: () -> Unit): LinearLayout =
    row(iconBadge(iconRes, color, 46),
        col(text(label, 17f, fg, true).apply { setLineSpacing(0f, 1.12f) },
            if (desc.isBlank()) View(this) else text(desc, 13f,
                if (fg == Color.WHITE) Color.parseColor("#D7EFE8") else muted).apply {
                setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f)
            }).apply {
            setPadding(dp(11), 0, dp(6), 0); layoutParams = lp(0, -2, 1f)
        },
        ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron)
            setColorFilter(if (fg == Color.WHITE) Color.WHITE else gold)
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
        }).apply {
        background = GradientDrawable().apply {
            setColor(fill); cornerRadius = dp(18).toFloat()
            setStroke(dp(1), cardStroke)
        }
        setPadding(dp(13), dp(12), dp(13), dp(12))
        isClickable = true; isFocusable = true
        setOnClickListener { action() }
        contentDescription = label
    }

/** Pilihan berdampingan (tema, ukuran huruf, volume) dengan ikon. */
internal fun MainActivity.settingChoice(label: String, iconRes: Int, color: Int,
                          active: Boolean, action: () -> Unit): LinearLayout =
    col(iconBadge(iconRes, if (active) Color.WHITE else color, 42),
        text(label, 15f, if (active) Color.WHITE else ink, true, true)
            .apply { setPadding(0, dp(7), 0, 0); maxLines = 2
                setLineSpacing(0f, 1.15f) }).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        background = GradientDrawable().apply {
            setColor(if (active) teal else card); cornerRadius = dp(18).toFloat()
            setStroke(dp(1), cardStroke)
        }
        setPadding(dp(6), dp(12), dp(6), dp(12))
        isClickable = true; isFocusable = true
        setOnClickListener { action() }
        contentDescription = label
    }

internal fun MainActivity.showSettings() {
    val self = this
    screen = "settings"; settingsSub = ""
    val p = page()
    p.addView(settingsHero(t("family_settings"), t("settings_desc"),
        R.drawable.ic_settings, teal))
    val (searchBox, search) = searchField(t("search_settings"))
    p.addView(searchBox.apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
    })
    val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    p.addView(holder)
    fun render(query: String) {
        holder.removeAllViews()
        val groups = Logic.searchSettingsGroups(query)
        if (groups.isEmpty()) {
            val empty = cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
                addView(row(iconBadge(R.drawable.ic_search, gold, 46),
                    col(text("Tidak ditemukan", 18f, ink, true),
                        text("Tidak ada pengaturan dengan kata itu. Coba kata lain.",
                            14f, muted).apply {
                            setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f)
                        }).apply {
                        setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                    }))
            }
            holder.addView(empty)
            return
        }
        groups.forEach { group ->
            val (icon, color) = groupIcon(group.id)
            val box = cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                isClickable = true; isFocusable = true
                setOnClickListener { showSettingsGroup(group.id) }
                contentDescription = t("group_" + group.id)
            }
            box.addView(row(
                iconBadge(icon, color, 52),
                col(text(t("group_" + group.id), 19f, ink, true)
                        .apply { setLineSpacing(0f, 1.12f) },
                    text(t("group_" + group.id + "_desc"), 14f, muted)
                        .apply { setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f) })
                    .apply { setPadding(dp(12), 0, dp(6), 0); layoutParams = lp(0, -2, 1f) },
                ImageView(self).apply {
                    setImageResource(R.drawable.ic_chevron); setColorFilter(gold)
                    layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                }))
            holder.addView(box)
        }
    }
    render("")
    search.addTextChangedListener(object : android.text.TextWatcher {
        override fun afterTextChanged(s: android.text.Editable?) =
            render(s?.toString() ?: "")
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    })
    setContent(scroll(p))
}

/**
 * Saklar Pengaturan diubah di tempat: layar tidak dibangun ulang,
 * jadi guliran tidak lompat ke atas (bug Gerakan avatar). Hanya
 * saklar yang memunculkan tombol tambahan yang meminta refresh,
 * dan itu pun posisi gulir dipertahankan oleh setContent.
 */

internal fun MainActivity.settingToggle(label: String, desc: String, key: String,
                          default: Boolean, group: String,
                          iconRes: Int = R.drawable.ic_settings,
                          color: Int = teal,
                          refresh: Boolean = false): LinearLayout {
    val self = this
    var on = prefs.getBoolean(key, default)
    val box = cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
    }
    box.addView(row(
        iconBadge(iconRes, color, 46),
        col(text(label, 17f, ink, true).apply { setLineSpacing(0f, 1.12f) },
            text(desc, 14f, muted).apply {
                setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.22f) })
            .apply { setPadding(dp(11), 0, dp(8), 0); layoutParams = lp(0, -2, 1f) },
        text(if (on) t("on") else t("off"), 14f,
            if (on) Color.WHITE else ink, true, true).oneLine().apply {
            background = rounded(if (on) teal else bg, 18)
            setPadding(dp(14), dp(11), dp(14), dp(11)); isClickable = true
            setOnClickListener {
                on = !on
                prefs.edit().putBoolean(key, on).apply()
                text = if (on) t("on") else t("off")
                setTextColor(if (on) Color.WHITE else ink)
                background = rounded(if (on) teal else bg, 18)
                contentDescription = "$label ${if (on) "menyala" else "mati"}"
                if (key == "birthday_reminder" && on)
                    BirthdayReminderReceiver.scheduleBirthdayReminder(self)
                if (key == "sapaan_pagi_suara" && on) maybeMorningGreeting()
                if (key == "auto_close_enabled") {
                    AutoCloseEngine.schedule(self)
                    if (on) Thread {
                        runCatching {
                            AutoCloseEngine.runAutomatic(self)
                        }
                    }.start()
                }
                if (refresh) showSettingsGroup(group)
            }
            contentDescription = "$label ${if (on) "menyala" else "mati"}"
        }))
    return box
}


/** Pilih aplikasi untuk daftar mode anak / aplikasi terkunci. */
internal fun MainActivity.showAppListPicker(prefKey: String, title: String, desc: String,
                              backGroup: String = "keamanan") {
    screen = "picker"
    val p = page()
    p.addView(text(title, 25f, ink, true))
    p.addView(text(desc, 16f, muted).apply { setPadding(0, dp(6), 0, dp(10)); setLineSpacing(0f, 1.25f) })
    val chosen = prefList(prefKey).toMutableSet()
    if (appsCache == null) preloadApps { if (screen == "picker")
        showAppListPicker(prefKey, title, desc, backGroup) }
    cachedApps().distinctBy { it.pkg }.forEach { app ->
        val mark = text(if (app.pkg in chosen) "Dipilih" else "Pilih", 16f, teal, true)
        p.addView(row(appIconViewPkg(app.displayLabel, listOf(app.pkg), 48,
                R.drawable.ic_grid, teal, app.cacheKey),
            text(app.displayLabel, 18f, ink, true).oneLine().apply {
                setPadding(dp(12), 0, 0, 0); layoutParams = lp(0, -2, 1f) }, mark).apply {
            background = rounded(card); setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = lp(-1, -2).apply { topMargin = dp(6) }
            isClickable = true
            setOnClickListener {
                if (app.pkg in chosen) { chosen.remove(app.pkg); mark.text = "Pilih" }
                else { chosen.add(app.pkg); mark.text = "Dipilih" }
                savePrefList(prefKey, chosen.toList())
            }
        })
    }
    p.addView(wideButton(t("done"), R.drawable.ic_check, teal, Color.WHITE) {
        showSettingsGroup(backGroup)
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
    setContent(scroll(p))
}
