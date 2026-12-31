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


/** Terakhir dipakai: catatan lokal, data penggunaan, tutup semua. */
internal fun MainActivity.recordRecent(pkg: String) {
    val now = System.currentTimeMillis()
    val old = localRecent().toMutableMap()
    old[pkg] = now
    val text = old.entries.sortedByDescending { it.value }.take(12)
        .joinToString(",") { "${it.key}|${it.value}" }
    prefs.edit().putString("recent_local", text).apply()
}
internal fun MainActivity.localRecent(): Map<String, Long> =
    (prefs.getString("recent_local", "") ?: "").split(",")
        .mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size == 2) parts[0] to (parts[1].toLongOrNull() ?: 0L)
            else null
        }.filter { it.first.isNotBlank() && it.second > 0 }.toMap()


/** Izin khusus "akses data penggunaan" dari pengaturan sistem HP. */
internal fun MainActivity.hasUsageAccess(): Boolean = runCatching {
    val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    @Suppress("DEPRECATION")
    appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
        android.os.Process.myUid(), packageName) == AppOpsManager.MODE_ALLOWED
}.getOrDefault(false)

/**
 * Aplikasi terakhir dipakai di seluruh HP, dari data penggunaan
 * Android. Hanya jalan bila keluarga memberi izin di pengaturan HP;
 * tanpa izin hasilnya kosong dan daftar lokal yang dipakai.
 */
internal fun MainActivity.systemRecent(): Map<String, Long> {
    if (!hasUsageAccess()) return emptyMap()
    if (System.currentTimeMillis() - systemRecentAt < 30_000)
        return systemRecentCache
    val result = runCatching {
        val usage = getSystemService(Context.USAGE_STATS_SERVICE)
            as UsageStatsManager
        val end = System.currentTimeMillis()
        val events = usage.queryEvents(end - 7L * 24 * 60 * 60 * 1000, end)
        val latest = mutableMapOf<String, Long>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND &&
                event.packageName != packageName) {
                val pkg = event.packageName ?: continue
                if (event.timeStamp > (latest[pkg] ?: 0L))
                    latest[pkg] = event.timeStamp
            }
        }
        latest
    }.getOrDefault(emptyMap())
    systemRecentCache = result
    systemRecentAt = System.currentTimeMillis()
    return result
}


/** Daftar terakhir dipakai yang bisa dibuka: terbaru dulu, maksimal 12. */
internal fun MainActivity.recentApps(): List<Pair<String, Long>> {
    val clearedAt = prefs.getLong("recent_cleared_at", 0L)
    val closedAt = (prefs.getString("auto_closed_at", "") ?: "")
        .split(",").mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size == 2) parts[0] to (parts[1].toLongOrNull() ?: 0L)
            else null
        }.toMap()
    return Logic.mergeRecent(listOf(systemRecent(), localRecent()))
        .filter { (pkg, time) ->
            time > clearedAt && time > (closedAt[pkg] ?: 0L) &&
                runCatching {
                    packageManager.getLaunchIntentForPackage(pkg) != null
                }.getOrDefault(false)
        }
}

/**
 * Layar Terakhir dipakai buatan NestHome sendiri. Batas jujur:
 * layar recent bawaan Android (tombol kotak/gestur) tampilannya milik
 * sistem HP dan tidak bisa diganti aplikasi lain; yang bisa dibuat
 * sendiri adalah daftar ini di dalam NestHome.
 */
internal fun MainActivity.showRecent() {
    val self = this
    if (kidLock) { gatePin { prefs.edit().putBoolean("kid_lock", false).apply(); showRecent() }; return }
    screen = "recent"
    val p = page()
    p.addView(settingsHero("Terakhir dipakai",
        "Aplikasi yang baru saja dibuka. Ketuk untuk membukanya lagi.",
        R.drawable.ic_clock, teal))
    val usageOn = hasUsageAccess()
    val info = cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(R.drawable.ic_info, gold, 42),
            text(if (usageOn)
                "Daftar ini dari aplikasi yang terakhir dibuka di HP ini. " +
                "Izinnya bisa dimatikan kapan saja di pengaturan HP."
            else
                "Daftar di bawah ini dari aplikasi yang dibuka lewat " +
                "NestHome. Supaya semua aplikasi di HP ikut terlihat, " +
                "keluarga bisa memberi izin data penggunaan.",
                14f, muted).apply {
                setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                setLineSpacing(0f, 1.22f)
            }))
        if (!usageOn) addView(settingAction("Izinkan lihat aplikasi terakhir",
            "Satu kali di pengaturan HP, bisa dimatikan kapan saja.",
            R.drawable.ic_check, teal, teal, Color.WHITE) {
            showDialog("Pengaturan HP",
                "Layar berikutnya adalah pengaturan sistem HP, tampilannya " +
                "tidak bisa kami ubah. Cari NestHome lalu nyalakan izin " +
                "akses data penggunaannya. Sesudah itu kembali ke sini: " +
                "daftar terakhir dipakai dari semua aplikasi akan tampil.",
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
    }
    p.addView(info)
    val autoOn = prefs.getBoolean("auto_close_enabled", false)
    val autoDelay = prefs.getInt("auto_close_delay_min", 30)
    val autoInfo = cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(R.drawable.ic_clock,
                settingColor("#B91C1C"), 44),
            col(text("Tutup aplikasi lama", 17f, ink, true),
                text(if (autoOn && autoDelay > 0)
                    "Otomatis menyala: aplikasi ditutup sesudah " +
                        Logic.autoCloseDelayLabel(autoDelay) +
                        " tidak dipakai. Baru pindah aplikasi tidak " +
                        "langsung ditutup. WhatsApp, keuangan, musik, " +
                        "navigasi, telepon, dan unduhan dilindungi."
                    else
                    "Tutup semua menutup aplikasi recent yang tidak " +
                        "dilindungi dan membersihkan daftar ini. " +
                        "WhatsApp, keuangan, musik, navigasi, telepon, " +
                        "dan unduhan tidak ikut ditutup.",
                    14f, muted).apply {
                    setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.22f)
                }).apply {
                setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
            }))
        addView(settingAction("Tutup semua",
            "Aplikasi yang dilindungi tetap jalan. Daftar recent " +
                "NestHome dibersihkan.",
            R.drawable.ic_ban, settingColor("#B91C1C"),
            settingColor("#B91C1C"), Color.WHITE) {
            val plan = AutoCloseEngine.plan(self, manual = true)
            val message = when {
                plan.blockedReason.isNotBlank() ->
                    "Sekarang tidak ditutup karena " + plan.blockedReason +
                        ". Coba lagi sesudah selesai."
                plan.candidates.isEmpty() ->
                    "Tidak ada aplikasi yang perlu ditutup. " +
                        plan.protectedCount +
                        " aplikasi dilindungi tetap jalan. Daftar " +
                        "recent NestHome tetap dibersihkan."
                else ->
                    "${plan.candidates.size} aplikasi akan diminta " +
                        "ditutup sejauh Android mengizinkan. " +
                        "${plan.protectedCount} aplikasi dilindungi " +
                        "tetap jalan. Kartu recent bawaan HP tidak " +
                        "bisa dihapus NestHome."
            }
            showDialog("Tutup semua aplikasi recent?", message, null,
                "Tutup semua", {
                    val attempted = AutoCloseEngine.execute(
                        self, plan, clearRecent = true)
                    toast(if (attempted > 0)
                        "$attempted aplikasi diminta ditutup. Daftar dibersihkan."
                    else "Daftar recent NestHome dibersihkan.")
                    showRecent(); true
                })
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
    }
    p.addView(autoInfo)
    val recents = recentApps()
    if (recents.isEmpty()) {
        val empty = cardBox().apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
            addView(row(iconBadge(R.drawable.ic_clock, teal, 46),
                col(text("Belum ada yang tercatat", 17f, ink, true),
                    text("Buka satu aplikasi dari Beranda, nanti aplikasi " +
                        "itu muncul di sini.", 14f, muted).apply {
                        setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.22f)
                    }).apply {
                    setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                }))
        }
        p.addView(empty)
    }
    val now = System.currentTimeMillis()
    recents.forEach { (pkg, time) ->
        val label = appLabel(pkg)
        val protection = AutoCloseEngine.protectionReason(this, pkg, label)
        val heavy = Logic.heavyRecentLabel(
            AutoCloseEngine.appSizeBytes(this, pkg), now, time,
            prefs.getInt("auto_close_delay_min", 30))
        val notes = listOf(
            if (protection.isNotBlank())
                "Tidak ditutup otomatis: $protection" else "",
            heavy).filter { it.isNotBlank() }
        val details = col(text(label, 18f, ink, true).oneLine(),
            text(Logic.recentLabel(now, time), 13f, muted).oneLine()
                .apply { setPadding(0, dp(2), 0, 0) })
        notes.forEach { note ->
            details.addView(text(note, 12f,
                if (note == heavy) settingColor("#B91C1C") else teal,
                true).apply {
                setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.15f)
            })
        }
        p.addView(row(
            appIconViewPkg(label, listOf(pkg), 48, R.drawable.ic_grid, teal),
            details.apply { setPadding(dp(12), 0, dp(6), 0)
                         layoutParams = lp(0, -2, 1f) },
            ImageView(this).apply {
                setImageResource(R.drawable.ic_chevron)
                setColorFilter(gold)
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
            }).apply {
            background = GradientDrawable().apply {
                setColor(card); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), cardStroke)
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
            isClickable = true; isFocusable = true
            setOnClickListener { launchPackage(listOf(pkg), label) }
            contentDescription = "Buka lagi $label"
        })
    }
    setContent(scroll(p))
}
