package id.sapabapak.app.notifications

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.provider.Settings
import android.speech.tts.TextToSpeech
import java.util.Locale
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import org.json.JSONArray
import org.json.JSONObject
import android.view.*
import android.widget.*
import java.util.Calendar
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.apps.*
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.search.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Angka notifikasi di ikon, panel geser bawah, notifikasi besar. */


// ---------- NestHome v0.7.0: badge, suara/getar, hemat ----------
/** Jumlah notifikasi belum dibaca per paket, dari layanan notifikasi. */
internal fun MainActivity.badgeCount(candidates: List<String>): Int {
    if (!prefs.getBoolean("badge_notif", true)) return 0
    val json = runCatching {
        JSONObject(prefs.getString("notif_counts", "{}")) }
        .getOrDefault(JSONObject())
    return candidates.maxOfOrNull { json.optInt(it, 0) } ?: 0
}

/** Angka merah kecil di pojok ikon, seperti WhatsApp. Hilang setelah dibaca. */
internal fun MainActivity.addBadge(box: FrameLayout, candidates: List<String>) {
    val label = Logic.badgeLabel(badgeCount(candidates))
    if (label.isBlank()) return
    box.addView(text(label, 11f, Color.WHITE, true, true).oneLine().apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#DC2626"))
            setStroke(dp(2), Color.WHITE)
        }
        setPadding(dp(5), dp(2), dp(5), dp(2))
        minWidth = dp(22); minHeight = dp(22)
        contentDescription = "$label notifikasi belum dibaca"
    }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
}

/** Bunyi sapaan pagi opsional, sekali sehari, suara bahasa Indonesia. */
internal fun MainActivity.maybeMorningGreeting() {
    if (!prefs.getBoolean("sapaan_pagi_suara", false)) return
    val cal = Calendar.getInstance()
    if (cal.get(Calendar.HOUR_OF_DAY) !in 5..10) return
    val today = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
    if (prefs.getString("sapaan_pagi_terakhir", "") == today) return
    prefs.edit().putString("sapaan_pagi_terakhir", today).apply()
    runCatching {
        tts?.shutdown()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("id", "ID")
                tts?.speak("${Logic.greeting(cal.get(Calendar.HOUR_OF_DAY))}, " +
                    "${fatherName()}. Semoga sehat selalu hari ini.",
                    TextToSpeech.QUEUE_FLUSH, null, "nesthome-pagi")
            }
        }
    }
}

/** Minta izin akses notifikasi dengan penjelasan bahasa awam dulu. */
internal fun MainActivity.requestNotificationAccess() {
    showDialog("Izin akses notifikasi",
        "Angka badge dan Notifikasi besar perlu izin akses notifikasi " +
        "dari pengaturan sistem HP. NestHome hanya menghitung notifikasi " +
        "yang belum dibaca dan menampilkan judul/isi besar di HP ini saja, " +
        "tidak dikirim ke mana pun. Layar berikutnya adalah pengaturan " +
        "sistem HP, tampilannya tidak bisa kami ubah. Cari NestHome lalu " +
        "nyalakan izinnya. Bisa dimatikan kapan saja.",
        null, "Lanjut", {
            runCatching {
                startActivity(Intent(
                    "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
            }.onFailure { startActivity(Intent(Settings.ACTION_SETTINGS)) }
            true
        })
}

internal fun MainActivity.showQuickPanel() {
    screen = "quick"
    val p = page()
    p.addView(settingsHero(t("quick_panel"),
        "Senter, tema, hemat, volume, dan jalan pintas pengaturan HP.",
        R.drawable.ic_bell, teal))
    val storage = storageWarningText()
    if (storage.isNotBlank()) {
        p.addView(cardBox().apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
            addView(row(iconBadge(R.drawable.ic_alert,
                    settingColor("#B91C1C"), 46),
                text(storage, 15f, ink).apply {
                    setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                    setLineSpacing(0f, 1.25f)
                }))
        })
    }
    fun quick(label: String, desc: String, icon: Int, color: Int,
              active: Boolean, action: () -> Unit) =
        settingChoice("$label\n$desc", icon, color, active, action)
    p.addView(gridRow(listOf(
        quick("Senter", if (torchOn) "Menyala" else "Mati",
            R.drawable.ic_sun, settingColor("#D97706"), torchOn) {
            toggleTorch(); showQuickPanel()
        },
        quick("Tema", if (dark) "Gelap" else "Krem terang",
            R.drawable.ic_moon, settingColor("#5B54C7"), dark) {
            dark = !dark
            prefs.edit().putString("theme",
                if (dark) "gelap" else "terang").apply()
            prepareEdgeToEdge(); showQuickPanel()
        }
    )).apply { setPadding(0, dp(10), 0, 0) })
    p.addView(gridRow(listOf(
        quick("Hemat baterai",
            if (prefs.getBoolean("hemat_baterai", false)) "Menyala" else "Mati",
            R.drawable.ic_battery, settingColor("#2E7D32"),
            prefs.getBoolean("hemat_baterai", false)) {
            prefs.edit().putBoolean("hemat_baterai",
                !prefs.getBoolean("hemat_baterai", false)).apply()
            showQuickPanel()
        },
        quick("Hemat data",
            if (prefs.getBoolean("hemat_data", false)) "Menyala" else "Mati",
            R.drawable.ic_globe, settingColor("#2563A8"),
            prefs.getBoolean("hemat_data", false)) {
            prefs.edit().putBoolean("hemat_data",
                !prefs.getBoolean("hemat_data", false)).apply()
            showQuickPanel()
        }
    )).apply { setPadding(0, dp(8), 0, 0) })
    p.addView(gridRow(listOf(
        quick("Satu tangan",
            if (prefs.getBoolean("mode_satu_tangan", false))
                "Menyala" else "Mati",
            R.drawable.ic_home, teal,
            prefs.getBoolean("mode_satu_tangan", false)) {
            prefs.edit().putBoolean("mode_satu_tangan",
                !prefs.getBoolean("mode_satu_tangan", false)).apply()
            showHome()
        },
        quick("Cari suara", "Sebut nama aplikasi",
            R.drawable.ic_chat, settingColor("#C2487A"), false) {
            startVoiceSearch()
        }
    )).apply { setPadding(0, dp(8), 0, 0) })
    fun systemSetting(label: String, desc: String, icon: Int, color: Int,
                      action: String) {
        p.addView(settingAction(label, desc, icon, color) {
            showDialog("Pengaturan HP",
                "Layar berikutnya adalah pengaturan sistem HP, " +
                "tampilannya tidak bisa kami ubah.",
                null, "Lanjut", {
                    runCatching { startActivity(Intent(action)) }
                        .onFailure {
                            startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    true
                })
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
    }
    systemSetting("Wi-Fi", "Sambungkan atau putuskan Wi-Fi di pengaturan HP.",
        R.drawable.ic_globe, settingColor("#2563A8"),
        Settings.ACTION_WIFI_SETTINGS)
    systemSetting("Bluetooth", "Sambungkan headset atau speaker di pengaturan HP.",
        R.drawable.ic_chat, settingColor("#5B54C7"),
        Settings.ACTION_BLUETOOTH_SETTINGS)
    systemSetting("Kecerahan layar", "Atur terang layar di pengaturan HP.",
        R.drawable.ic_sun, settingColor("#D97706"),
        Settings.ACTION_DISPLAY_SETTINGS)
    systemSetting("Volume dan suara", "Atur volume dering dan media di pengaturan HP.",
        R.drawable.ic_volume, settingColor("#2563A8"),
        Settings.ACTION_SOUND_SETTINGS)
    p.addView(sectionHeader(R.drawable.ic_bell, settingColor("#C2487A"),
        "Notifikasi besar",
        "Panggilan dan pesan masuk tampil besar, disimpan di HP ini saja."))
    val items = runCatching {
        val arr = JSONArray(prefs.getString("notif_list", "[]"))
        (0 until arr.length()).map { arr.getJSONObject(it) }
    }.getOrDefault(emptyList())
    if (items.isEmpty()) {
        p.addView(cardBox().apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
            addView(text("Belum ada notifikasi yang terbaca. " +
                "Nyalakan Notifikasi besar dan angka badge di " +
                "Pengaturan Keamanan, lalu beri izin akses notifikasi.",
                15f, muted).apply { setLineSpacing(0f, 1.25f) })
        })
    }
    items.take(10).forEach { item ->
        val app = item.optString("app"); val pkg = item.optString("pkg")
        val box = cardBox().apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
            addView(row(
                if (pkg.isNotBlank()) appIconViewPkg(app, listOf(pkg), 44,
                    R.drawable.ic_bell, teal)
                else iconBadge(R.drawable.ic_bell, teal, 44),
                col(text(app, 13f, gold, true).oneLine(),
                    text(item.optString("title").ifBlank { app },
                        19f, ink, true).apply {
                        setPadding(0, dp(2), 0, 0); setLineSpacing(0f, 1.2f) },
                    text(item.optString("text"), 16f, ink).apply {
                        setPadding(0, dp(2), 0, 0); setLineSpacing(0f, 1.25f) })
                    .apply { setPadding(dp(11), 0, 0, 0)
                             layoutParams = lp(0, -2, 1f) }))
            if (pkg.isNotBlank()) {
                isClickable = true
                setOnClickListener { launchPackage(listOf(pkg), app) }
            }
        }
        p.addView(box)
    }
    setContent(scroll(p))
}

internal fun MainActivity.toggleTorch() {
    runCatching {
        val manager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return
        torchOn = !torchOn
        manager.setTorchMode(cameraId, torchOn)
    }.onFailure { toast("Senter tidak bisa dinyalakan di HP ini.") }
}

// ---------- Layar kunci sederhana NestHome ----------
/**
 * Layar kunci sederhana: jam, foto/avatar keluarga, telepon keluarga,
 * dan tombol Buka. Ini tidak mengganti keamanan sistem HP; kunci
 * layar bawaan Android/Samsung tetap yang menjaga HP.
 */


// ---------- Notifikasi besar ----------
internal fun MainActivity.showNotifications() {
    screen = "notifications"
    val p = page()
    p.addView(text("Notifikasi besar", 28f, ink, true))
    p.addView(text("Panggilan dan pesan masuk tampil besar di sini, " +
        "disimpan di HP ini saja.",
        16f, muted).apply { setPadding(0, dp(6), 0, dp(12)); setLineSpacing(0f, 1.25f) })
    val items = runCatching {
        val arr = JSONArray(prefs.getString("notif_list", "[]"))
        (0 until arr.length()).map { arr.getJSONObject(it) }
    }.getOrDefault(emptyList())
    if (items.isEmpty()) {
        p.addView(text(
            "Belum ada notifikasi yang terbaca. Bila baru diaktifkan, " +
            "notifikasi berikutnya akan muncul di sini.",
            17f, ink).apply { setLineSpacing(0f, 1.3f) })
    }
    items.forEach { item ->
        val app = item.optString("app"); val title = item.optString("title")
        val body = item.optString("text"); val time = item.optLong("time")
        val cal = Calendar.getInstance().apply { timeInMillis = time }
        val box = cardBox().apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        }
        box.addView(text(app, 14f, gold, true).oneLine())
        if (title.isNotBlank()) box.addView(text(title, 22f, ink, true)
            .apply { setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.2f) })
        if (body.isNotBlank()) box.addView(text(body, 18f, ink)
            .apply { setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.3f) })
        box.addView(text("%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)), 13f, muted)
            .apply { setPadding(0, dp(6), 0, 0) })
        val pkg = item.optString("pkg")
        if (pkg.isNotBlank()) {
            box.isClickable = true
            box.setOnClickListener { launchPackage(listOf(pkg), app) }
        }
        p.addView(box)
    }
    p.addView(wideButton("Bersihkan daftar", R.drawable.ic_settings, card, ink) {
        prefs.edit().remove("notif_list").apply(); showNotifications()
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
    setContent(scroll(p))
}
