package id.sapabapak.app.home

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.media.AudioManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.view.*
import android.widget.*
import java.util.Calendar
import java.util.TimeZone
import id.sapabapak.app.MainActivity
import id.sapabapak.app.MainActivity.AppItem
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.apps.*
import id.sapabapak.app.kids.*
import id.sapabapak.app.phone.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*
import id.sapabapak.app.widgets.*


/** Isi widget Beranda terpilih, simetris setengah/penuh. */
// ---------- widget Beranda terpilih, simetris setengah/penuh ----------
internal fun MainActivity.simpleWidget(title: String, iconRes: Int, color: Int,
                 lines: List<Pair<String, Boolean>>, onClick: (() -> Unit)? = null): LinearLayout {
    val box = cardBox()
    box.addView(row(iconBadge(iconRes, color, 28),
        text(title, 14f, ink, true).oneLine().apply {
            setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
        if (onClick != null) text("›", 18f, gold, true) else View(this)))
    lines.forEachIndexed { i, (line, bold) ->
        box.addView(text(line, if (bold) 17f else 13f, if (bold) ink else muted, bold)
            .apply { setPadding(0, dp(if (i == 0) 9 else 3), 0, 0); setLineSpacing(0f, 1.2f) })
    }
    box.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f))
    if (onClick != null) { box.isClickable = true; box.setOnClickListener { onClick() } }
    box.contentDescription = title
    return box
}

/** Tombol kecil di dalam widget interaktif, besar dan jelas. */
internal fun MainActivity.widgetChip(label: String, active: Boolean = false,
               action: () -> Unit): TextView =
    text(label, 15f, if (active) Color.WHITE else ink, true, true)
        .oneLine().apply {
            background = rounded(if (active) teal else bg, 16)
            setPadding(dp(8), dp(12), dp(8), dp(12))
            isClickable = true; isFocusable = true
            setOnClickListener { action() }
            contentDescription = label
        }
internal fun MainActivity.widgetShell(title: String, iconRes: Int, color: Int): LinearLayout {
    val box = cardBox()
    box.addView(row(iconBadge(iconRes, color, 28),
        text(title, 14f, ink, true).oneLine().apply {
            setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
    box.contentDescription = title
    return box
}
internal fun MainActivity.homeWidgetView(id: String, cal: Calendar,
    cards: HomeCards, multiScreen: Boolean): View = when (id) {
    "kata" -> cards.kataCard
    "sholat" -> cards.sholatCard
    "taspen" -> cards.taspenCard
    "sering" -> folderCard("sering", R.drawable.ic_grid, gold, multiScreen)
    "kontak" -> cards.fam
    "kalender" -> {
        val besok = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        simpleWidget("Kalender", R.drawable.ic_grid, teal, listOf(
            Logic.dateText(cal) to true,
            "Besok: ${Logic.dateText(besok).substringBeforeLast(" ")}" to false,
            "Tanggal 1 berikutnya: ${Logic.taspenCountdown(cal).lowercase()}" to false
        )) {
            runCatching {
                startActivity(Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_APP_CALENDAR))
            }.onFailure { toast("Aplikasi kalender tidak bisa dibuka.") }
        }
    }
    "cuaca" -> weatherWidget()
    "catatan" -> simpleWidget("Catatan", R.drawable.ic_folder, gold, listOf(
        (prefs.getString("widget_catatan", "") ?: "")
            .ifBlank { "Belum ada catatan." } to true,
        "Ketuk untuk menulis" to false
    )) { editTextWidget("widget_catatan", "Catatan keluarga", "Tulis catatan") }
    "pengingat" -> simpleWidget("Pengingat", R.drawable.ic_settings, teal, listOf(
        (prefs.getString("widget_pengingat", "") ?: "")
            .ifBlank { "Belum ada pengingat." } to true,
        "Ketuk untuk menulis" to false
    )) { editTextWidget("widget_pengingat", "Pengingat keluarga", "Tulis pengingat") }
    "foto" -> familyPhotoWidget()
    "suara" -> voiceWidget()
    "jamdunia" -> {
        fun jamDi(zone: String): String {
            val c = Calendar.getInstance(TimeZone.getTimeZone(zone))
            return "%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
        }
        simpleWidget("Jam dunia", R.drawable.ic_grid, teal, listOf(
            "Jakarta  ${jamDi("Asia/Jakarta")}" to true,
            "Makkah  ${jamDi("Asia/Riyadh")}   London  ${jamDi("Europe/London")}" to false,
            "New York  ${jamDi("America/New_York")}" to false
        ))
    }
    "baterai" -> {
        val level = runCatching {
            val intent = registerReceiver(null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val l = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val sc = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (l >= 0 && sc > 0) l * 100 / sc else -1
        }.getOrDefault(-1)
        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val freeGb = if (stat != null) stat.availableBytes / 1073741824.0 else -1.0
        simpleWidget("Baterai dan penyimpanan", R.drawable.ic_battery, teal, listOf(
            (if (level >= 0) "Baterai $level%" else "Baterai tidak terbaca") to true,
            (if (freeGb >= 0) "Ruang kosong %.1f GB".format(freeGb)
             else "Penyimpanan tidak terbaca") to false
        ))
    }
    "terakhir" -> {
        val box = widgetShell("Terakhir dipakai", R.drawable.ic_clock,
            settingColor("#2563A8"))
        val recents = recentApps().take(3)
        val nowMs = System.currentTimeMillis()
        if (recents.isEmpty()) {
            box.addView(text(
                "Belum ada yang tercatat. Buka satu aplikasi, nanti " +
                "muncul di sini.", 14f, muted).apply {
                setPadding(0, dp(9), 0, 0); setLineSpacing(0f, 1.22f) })
        }
        recents.forEach { (pkg, time) ->
            val label = appLabel(pkg)
            box.addView(row(
                appIconViewPkg(label, listOf(pkg), 40,
                    R.drawable.ic_grid, teal),
                col(text(label, 16f, ink, true).oneLine(),
                    text(Logic.recentLabel(nowMs, time), 12f, muted)
                        .oneLine())
                    .apply { setPadding(dp(10), 0, dp(6), 0)
                             layoutParams = lp(0, -2, 1f) },
                text("›", 20f, gold, true)).apply {
                setPadding(0, dp(8), 0, 0)
                isClickable = true; isFocusable = true
                setOnClickListener { launchPackage(listOf(pkg), label) }
                contentDescription = "Buka lagi $label"
            })
        }
        box.addView(widgetChip("Lihat semua terakhir dipakai", true) {
            showRecent()
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        box
    }
    "senter" -> {
        val box = widgetShell("Lampu senter", R.drawable.ic_sun,
            settingColor("#D97706"))
        val state = text(if (torchOn) "Senter menyala" else "Senter mati",
            17f, ink, true).apply { setPadding(0, dp(9), 0, 0) }
        box.addView(state)
        lateinit var button: TextView
        button = widgetChip(
            if (torchOn) "Matikan senter" else "Nyalakan senter", torchOn) {
            val ok = runCatching {
                val manager = getSystemService(Context.CAMERA_SERVICE)
                    as CameraManager
                val cameraId = manager.cameraIdList.firstOrNull { id ->
                    manager.getCameraCharacteristics(id).get(
                        CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                } ?: return@runCatching false
                manager.setTorchMode(cameraId, !torchOn)
                torchOn = !torchOn
                true
            }.getOrDefault(false)
            if (ok) {
                state.text = if (torchOn) "Senter menyala" else "Senter mati"
                button.text = if (torchOn) "Matikan senter"
                              else "Nyalakan senter"
                button.setTextColor(if (torchOn) Color.WHITE else ink)
                button.background = rounded(if (torchOn) teal else bg, 16)
                button.contentDescription = button.text
            } else toast("Senter tidak tersedia di HP ini.")
        }
        box.addView(button.apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
        box
    }
    "kalkulator" -> {
        val box = widgetShell("Kalkulator besar", R.drawable.ic_grid,
            settingColor("#5B54C7"))
        var expression = prefs.getString("widget_calc", "") ?: ""
        val display = text(expression.ifBlank { "0" }, 30f, ink, true)
            .oneLine().apply {
                gravity = Gravity.END
                background = rounded(bg, 14)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                layoutParams = lp(-1, -2).apply { topMargin = dp(9) }
            }
        box.addView(display)
        fun press(key: String) {
            expression = when (key) {
                "C" -> ""
                "=" -> Logic.calculate(expression)
                else -> if (expression == "Tidak bisa") key
                        else expression + key
            }
            prefs.edit().putString("widget_calc", expression).apply()
            display.text = expression.ifBlank { "0" }
        }
        listOf(listOf("7", "8", "9", "÷"), listOf("4", "5", "6", "×"),
               listOf("1", "2", "3", "−"), listOf("C", "0", ".", "+")
        ).forEach { keys ->
            box.addView(gridRow(keys.map { key ->
                widgetChip(key) { press(key) }
            }).apply { setPadding(0, dp(4), 0, 0) })
        }
        box.addView(widgetChip("=", true) { press("=") }.apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(6) } })
        box
    }
    "hitung" -> {
        val box = widgetShell("Penghitung", R.drawable.ic_star,
            settingColor("#0EA5A4"))
        var count = prefs.getInt("widget_hitung", 0)
        val countText = text(count.toString(), 34f, teal, true, true)
            .apply { setPadding(0, dp(6), 0, 0) }
        box.addView(countText)
        box.addView(text("Tasbih dan hitungan umum", 12f, muted,
            false, true))
        fun setCount(value: Int) {
            count = value.coerceAtLeast(0)
            prefs.edit().putInt("widget_hitung", count).apply()
            countText.text = count.toString()
            if (count == 33) toast("Sudah 33. Lanjut atau ulang dari awal.")
        }
        box.addView(gridRow(listOf(
            widgetChip("Kurang") { setCount(count - 1) },
            widgetChip("Tambah", true) { setCount(count + 1) },
            widgetChip("Ulang") { setCount(0) }
        )).apply { setPadding(0, dp(8), 0, 0) })
        box
    }
    "timer" -> {
        val box = widgetShell("Timer masak", R.drawable.ic_clock,
            settingColor("#B91C1C"))
        val display = text("0:00", 34f, ink, true, true)
            .apply { setPadding(0, dp(6), 0, 0) }
        box.addView(display)
        fun refreshTimer() {
            val end = prefs.getLong("widget_timer_end", 0L)
            val sisa = (end - System.currentTimeMillis()) / 1000
            when {
                end == 0L -> display.text = "0:00"
                sisa > 0 -> display.text = Logic.timerLabel(sisa)
                else -> {
                    prefs.edit().remove("widget_timer_end").apply()
                    display.text = "Selesai"
                    runCatching {
                        val vibrator = getSystemService(
                            Context.VIBRATOR_SERVICE) as Vibrator
                        if (Build.VERSION.SDK_INT >= 26)
                            vibrator.vibrate(VibrationEffect.createWaveform(
                                longArrayOf(0, 350, 180, 350), -1))
                        else @Suppress("DEPRECATION") vibrator.vibrate(500)
                    }
                    toast("Timer masak selesai.")
                }
            }
        }
        timerRefresh = { refreshTimer() }
        refreshTimer()
        box.addView(gridRow(listOf(5, 10, 15, 30).map { minutes ->
            widgetChip("$minutes mnt") {
                prefs.edit().putLong("widget_timer_end",
                    System.currentTimeMillis() + minutes * 60_000L).apply()
                refreshTimer()
                toast("Timer $minutes menit dimulai.")
            }
        }).apply { setPadding(0, dp(8), 0, 0) })
        box.addView(widgetChip("Berhenti") {
            prefs.edit().remove("widget_timer_end").apply()
            display.text = "0:00"
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(6) } })
        box.addView(text("Timer bergetar saat selesai selama " +
            "NestHome terbuka.", 11f, muted, false, true)
            .apply { setPadding(0, dp(6), 0, 0) })
        box
    }
    "musik" -> {
        val box = widgetShell("Musik", R.drawable.ic_chat,
            settingColor("#1DB954"))
        box.addView(text("Putar atau jeda musik", 15f, ink, true)
            .apply { setPadding(0, dp(9), 0, 0) })
        box.addView(gridRow(listOf(
            widgetChip("Putar / Jeda", true) {
                runCatching {
                    val audio = getSystemService(Context.AUDIO_SERVICE)
                        as AudioManager
                    val down = KeyEvent(KeyEvent.ACTION_DOWN,
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    val up = KeyEvent(KeyEvent.ACTION_UP,
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    audio.dispatchMediaKeyEvent(down)
                    audio.dispatchMediaKeyEvent(up)
                }.onFailure { toast("Musik tidak bisa dikendalikan.") }
            },
            widgetChip("Buka musik") {
                launchPackage(listOf("com.spotify.music",
                    "com.google.android.apps.youtube.music",
                    "com.samsung.android.app.music",
                    "com.miui.player"), "Musik")
            }
        )).apply { setPadding(0, dp(8), 0, 0) })
        box
    }
    "peta" -> simpleWidget("Peta", R.drawable.ic_globe,
        settingColor("#34A853"), listOf(
        "Buka peta" to true,
        "Ketuk untuk melihat jalan dan tempat" to false
    )) {
        launchPackage(listOf("com.google.android.apps.maps",
            "com.samsung.android.maps", "app.organicmaps"), "Peta")
    }
    "cerita" -> {
        val box = widgetShell("Cerita anak", R.drawable.ic_book,
            settingColor("#7C3AED"))
        var index = prefs.getInt("widget_cerita", 0)
            .coerceIn(0, Logic.kidsStories.size - 1)
        val title = text("", 19f, ink, true)
            .apply { setPadding(0, dp(8), 0, 0) }
        val body = text("", 15f, muted).apply {
            setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.25f) }
        fun showStory() {
            val (storyTitle, storyBody) = Logic.kidsStories[index]
            title.text = storyTitle; body.text = storyBody
        }
        showStory()
        val content = row(mascotArt(72),
            col(title, body).apply {
                setPadding(dp(10), 0, 0, 0); layoutParams = lp(0, -2, 1f)
            })
        box.addView(content)
        box.addView(widgetChip("Cerita lain", true) {
            index = (index + 1) % Logic.kidsStories.size
            prefs.edit().putInt("widget_cerita", index).apply()
            showStory()
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        box
    }
    "obat" -> {
        val box = widgetShell("Pengingat obat", R.drawable.ic_heart,
            settingColor("#C2487A"))
        val on = prefs.getBoolean("obat_on_${prof.id}", false)
        val meds = Logic.parseMedicines(
            prefs.getString("obat_list_${prof.id}", "") ?: "")
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 +
            cal.get(Calendar.MINUTE)
        val next = Logic.nextMedicineToday(meds, nowMin)
        box.addView(text(when {
            !on -> "Pengingat obat mati untuk profil ini."
            meds.isEmpty() -> "Belum ada jadwal obat. Keluarga bisa " +
                "menulisnya di Pengaturan, Keluarga dan kontak."
            next != null -> "Berikutnya ${next.first.name} " +
                "jam ${next.second}" +
                if (next.first.note.isNotBlank())
                    ". ${next.first.note}" else ""
            else -> "Jadwal obat hari ini sudah lewat semua. " +
                "Besok mulai lagi jam " +
                (meds.flatMap { it.times }.minOrNull() ?: "-") + "."
        }, 16f, ink, true).apply {
            setPadding(0, dp(9), 0, 0); setLineSpacing(0f, 1.22f) })
        if (on && meds.isNotEmpty()) {
            box.addView(text(meds.joinToString("\n") {
                "${it.name}: ${it.times.joinToString(", ")}"
            }, 13f, muted).apply {
                setPadding(0, dp(5), 0, 0); setLineSpacing(0f, 1.25f) })
            val todayKey = "%04d-%02d-%02d".format(
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH))
            val taken = prefList("obat_taken_$todayKey")
            if (next != null) {
                val doseId = "${next.first.name}|${next.second}"
                box.addView(widgetChip(
                    if (doseId in taken) "Sudah diminum" else "Sudah minum",
                    doseId in taken) {
                    if (doseId !in taken) {
                        savePrefList("obat_taken_$todayKey",
                            taken + doseId)
                        toast("${next.first.name} ditandai sudah diminum.")
                        showHome()
                    }
                }.apply {
                    layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
            }
        } else {
            box.addView(widgetChip("Atur pengingat obat", true) {
                gatePin { showSettingsGroup("keluarga") }
            }.apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
        }
        box
    }
    "acara" -> {
        val box = widgetShell("Acara dan jadwal sekolah",
            R.drawable.ic_calendar, settingColor("#2563A8"))
        val todayKey = "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH))
        val events = Logic.upcomingEvents(Logic.parseFamilyEvents(
            prefs.getString("family_events", "") ?: ""), todayKey)
        val lessons = Logic.schoolToday(Logic.parseSchoolLessons(
            prefs.getString("school_lessons", "") ?: ""),
            cal.get(Calendar.DAY_OF_WEEK))
        if (events.isEmpty() && lessons.isEmpty()) {
            box.addView(text(
                "Belum ada acara keluarga atau jadwal sekolah. " +
                "Keluarga bisa menulisnya di Pengaturan, " +
                "Keluarga dan kontak.", 15f, muted).apply {
                setPadding(0, dp(9), 0, 0); setLineSpacing(0f, 1.22f) })
        }
        lessons.forEach { lesson ->
            box.addView(text(
                "Sekolah ${lesson.time} — ${lesson.title}" +
                if (lesson.place.isNotBlank()) " (${lesson.place})" else "",
                15f, ink, true).apply {
                setPadding(0, dp(7), 0, 0); setLineSpacing(0f, 1.2f) })
        }
        events.forEach { event ->
            val dayLabel = if (event.date == todayKey) "Hari ini"
                else event.date
            box.addView(text(
                "$dayLabel ${event.time} — ${event.title}" +
                if (event.place.isNotBlank()) " (${event.place})" else "",
                15f, ink, lessons.isEmpty()).apply {
                setPadding(0, dp(7), 0, 0); setLineSpacing(0f, 1.2f) })
        }
        box.addView(widgetChip("Atur acara dan jadwal", false) {
            gatePin { showSettingsGroup("keluarga") }
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
        box
    }
    else -> cards.kataCard
}
internal fun MainActivity.wideApp(item: AppItem): LinearLayout {
    val icon: View = appIconView(item, 42)
    return row(icon, col(text(item.label, 17f, ink, true).oneLine(),
            text(frontSub(item.label), 12f, muted).oneLine())
        .apply { setPadding(dp(10), 0, 0, 0) }).apply {
        background = rounded(if ((style.id == "ubin" || style.id == "anak")
            && !contrast) pastelStrong(item.color) else card, 16)
        elevation = dp(style.elevation).toFloat()
        setPadding(dp(12), dp(10), dp(12), dp(10)); isClickable = true
        setOnClickListener {
            if (item.label == "Telepon") showPhone()
            else launchPackage(item.packages, item.label)
        }
        bounceOnTap(this)
        contentDescription = item.label
    }
}
