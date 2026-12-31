package id.sapabapak.app.security

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.os.*
import android.media.AudioManager
import android.view.*
import android.widget.*
import java.util.Calendar
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.NestDeviceAdmin
import id.sapabapak.app.apps.*
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.phone.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** PIN keluarga, kunci aplikasi sensitif, perlindungan volume, layar kunci sederhana. */
internal fun MainActivity.protectRingVolume() {
    if (!prefsInitialized) return
    if (!prefs.getBoolean("lindungi_volume", true)) return
    runCatching {
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (audio.mode != AudioManager.MODE_NORMAL) return
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_RING)
        val target = Logic.ringTarget(max, prefs.getInt("volume_persen", 80))
        if (audio.getStreamVolume(AudioManager.STREAM_RING) < target)
            audio.setStreamVolume(AudioManager.STREAM_RING, target, 0)
    }
}

/** Kunci layar sekarang bila izin admin perangkat sudah diberikan. */
internal fun MainActivity.lockScreenNow() {
    val admin = ComponentName(this, NestDeviceAdmin::class.java)
    val manager = getSystemService(Context.DEVICE_POLICY_SERVICE)
        as android.app.admin.DevicePolicyManager
    if (manager.isAdminActive(admin)) {
        runCatching { manager.lockNow() }
            .onFailure { toast("Layar tidak bisa dikunci dari sini.") }
    } else {
        showDialog("Izin kunci layar",
            "Ketuk dua kali untuk mengunci perlu izin admin perangkat " +
            "dari pengaturan sistem HP. NestHome hanya memakai izin itu " +
            "untuk mengunci layar, tidak untuk hal lain. Layar berikutnya " +
            "adalah pengaturan sistem HP.",
            null, "Lanjut", {
                runCatching {
                    startActivity(Intent(
                        android.app.admin.DevicePolicyManager
                            .ACTION_ADD_DEVICE_ADMIN).apply {
                        putExtra(android.app.admin.DevicePolicyManager
                            .EXTRA_DEVICE_ADMIN, admin)
                        putExtra(android.app.admin.DevicePolicyManager
                            .EXTRA_ADD_EXPLANATION,
                            "Mengunci layar saat ketuk dua kali di Beranda NestHome")
                    })
                }.onFailure { toast("Pengaturan kunci layar tidak bisa dibuka.") }
                true
            })
    }
}

internal fun MainActivity.confirmLaunch(candidates: List<String>, label: String) {
    if (!prefs.getBoolean("tahan_buka", false)) {
        launchDirect(candidates, label); return
    }
    val hold = text("Tahan untuk membuka $label", 19f, Color.WHITE, true, true)
        .apply {
            background = rounded(teal, 18)
            setPadding(dp(14), dp(20), dp(14), dp(20))
            contentDescription = "Tahan untuk membuka $label"
        }
    var pressedAt = 0L
    hold.setOnTouchListener { _, ev ->
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedAt = android.os.SystemClock.uptimeMillis()
                hold.animate().scaleX(0.96f).scaleY(0.96f).setDuration(650).start()
                true
            }
            MotionEvent.ACTION_UP -> {
                hold.animate().cancel(); hold.scaleX = 1f; hold.scaleY = 1f
                if (android.os.SystemClock.uptimeMillis() - pressedAt >= 650) {
                    dismissDialog(); launchDirect(candidates, label)
                } else toast("Tahan tombolnya sedikit lebih lama.")
                true
            }
            MotionEvent.ACTION_CANCEL -> {
                hold.animate().cancel(); hold.scaleX = 1f; hold.scaleY = 1f; true
            }
            else -> true
        }
    }
    showDialog("Buka $label?",
        "Tahan tombol hijau di bawah ini sebentar untuk membuka, " +
        "supaya tidak salah pencet.", hold, showButtons = false)
}

internal fun MainActivity.showSimpleLock() {
    screen = "simple-lock"
    runCatching {
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true); setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
    }
    val cal = Calendar.getInstance()
    val p = page()
    p.gravity = Gravity.CENTER_HORIZONTAL
    p.addView(text("%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE)), 72f, teal, true, true))
    p.addView(text(Logic.dateText(cal), 18f, ink, true, true)
        .apply { setPadding(0, dp(4), 0, dp(16)) })
    val photos = prefList("family_photos")
    if (photos.isNotEmpty()) {
        val index = ((System.currentTimeMillis() / 3600000L) %
            photos.size).toInt()
        p.addView(ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(bg, 28)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) =
                    o.setRoundRect(0, 0, v.width, v.height, dp(28).toFloat())
            }
            clipToOutline = true
            layoutParams = lp(-1, dp(300))
            contentDescription = t("photo_family")
            runCatching { setImageURI(Uri.parse(photos[index])) }
        })
    } else {
        p.addView(avatarView(150, true).apply {
            layoutParams = LinearLayout.LayoutParams(dp(150), dp(150))
                .apply { gravity = Gravity.CENTER_HORIZONTAL }
        })
        p.addView(text("${Logic.greetingLang(
            cal.get(Calendar.HOUR_OF_DAY), lang)}, ${fatherName()}",
            24f, ink, true, true).apply { setPadding(0, dp(14), 0, 0) })
    }
    val target = contactList().firstOrNull { it.second.isNotBlank() }
    if (target != null) {
        p.addView(wideButton("Telepon ${target.first}",
            R.drawable.ic_phone, teal, Color.WHITE) {
            callContact(target.first, target.second)
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(20) } })
    }
    p.addView(wideButton("Buka NestHome", R.drawable.ic_home, card, ink) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 27) {
                setShowWhenLocked(false); setTurnScreenOn(false)
            }
        }
        showHome()
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
    p.addView(text("Kunci layar bawaan HP tetap menjaga keamanan HP ini.",
        13f, muted, false, true).apply { setPadding(dp(16), dp(14), dp(16), 0)
            setLineSpacing(0f, 1.25f) })
    setContent(scroll(p))
}

internal fun MainActivity.gatePin(action: () -> Unit) {
    val saved = prefs.getString("pin", null)
    var pin = ""
    val dots = (0..3).map {
        View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT)
                setStroke(dp(2), teal)
            }
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                setMargins(dp(10), 0, dp(10), 0)
            }
        }
    }
    // Tinggi tetap: papan angka tidak melompat saat pesan salah muncul.
    val error = text("", 15f, Color.parseColor("#B91C1C"), true, true).apply {
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(-1, dp(30))
    }
    fun refreshDots() {
        dots.forEachIndexed { i, dot ->
            dot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (i < pin.length) teal else Color.TRANSPARENT)
                setStroke(dp(2), teal)
            }
        }
    }
    val pad = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    pad.addView(row(*dots.toTypedArray()).apply { gravity = Gravity.CENTER })
    pad.addView(error)
    fun press(digit: String) {
        if (pin.length >= 4) return
        error.text = ""
        pin += digit; refreshDots()
        runCatching { pad.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
        if (pin.length < 4) return
        when {
            saved == null -> {
                prefs.edit().putString("pin", Logic.pinHash(pin)).apply()
                dismissDialog(); toast("PIN keluarga sudah dibuat."); action()
            }
            Logic.pinHash(pin) == saved -> { dismissDialog(); action() }
            else -> {
                error.text = "PIN salah. Coba lagi."
                pad.animate().translationX(dp(10).toFloat()).setDuration(55)
                    .withEndAction {
                        pad.animate().translationX(-dp(10).toFloat()).setDuration(55)
                            .withEndAction {
                                pad.animate().translationX(0f).setDuration(55).start()
                            }.start()
                    }.start()
                pin = ""; refreshDots()
            }
        }
    }
    // Papan angka rapi simetris: tiga kolom sama lebar, tinggi tombol
    // tetap 58dp, baris terakhir Batal | 0 | Hapus (tidak ada sel
    // kosong, tidak ada tombol Batal dobel). Kompak untuk layar kecil
    // supaya dialog tidak terpotong atas/bawah seperti sebelumnya.
    fun key(label: String, size: Float, fill: Int, fg: Int,
            actionKey: () -> Unit) =
        text(label, size, fg, true, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(fill); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), cardStroke)
            }
            isClickable = true; isFocusable = true
            setOnClickListener {
                animate().scaleX(0.94f).scaleY(0.94f).setDuration(70)
                    .withEndAction {
                        animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                    }.start()
                actionKey()
            }
            contentDescription = if (label.length == 1 && label[0].isDigit())
                "Angka $label" else label
        }
    fun keyRow(keys: List<View>) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        keys.forEach { k ->
            addView(k, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                setMargins(dp(4), dp(4), dp(4), dp(4))
            })
        }
    }
    listOf(listOf("1", "2", "3"), listOf("4", "5", "6"),
           listOf("7", "8", "9")).forEach { rowKeys ->
        pad.addView(keyRow(rowKeys.map { d -> key(d, 27f, bg, ink) { press(d) } }))
    }
    val hapusKey = key("Hapus", 17f, tealSoft, teal) {
        error.text = ""
        if (pin.isNotEmpty()) { pin = pin.dropLast(1); refreshDots() }
    }.apply {
        contentDescription = "Hapus angka terakhir, tekan lama hapus semua"
        setOnLongClickListener {
            pin = ""; refreshDots(); true
        }
    }
    pad.addView(keyRow(listOf(
        key("Batal", 17f, bg, muted) { dismissDialog() },
        key("0", 27f, bg, ink) { press("0") },
        hapusKey
    )))
    showDialog(
        if (saved == null) "Buat PIN keluarga" else "PIN keluarga",
        if (saved == null)
            "Buat PIN 4 angka supaya pengaturan tidak terubah tidak sengaja. Ingat PIN ini baik-baik."
        else "Masukkan PIN keluarga untuk membuka pengaturan.",
        pad, showButtons = false)
}
