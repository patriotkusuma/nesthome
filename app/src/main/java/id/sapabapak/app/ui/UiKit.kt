package id.sapabapak.app.ui

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.*
import android.view.animation.OvershootInterpolator
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.R
import id.sapabapak.app.i18n.*
import id.sapabapak.app.notifications.*
import id.sapabapak.app.theme.*

/** Komponen UI dasar NestHome: teks, tombol, kartu, ikon, tata letak. */
internal fun MainActivity.dp(v: Int) = (v * resources.displayMetrics.density).toInt()


// ---------- helpers ----------
internal fun MainActivity.text(s: String, size: Float, color: Int = ink, bold: Boolean = false, center: Boolean = false): TextView =
    TextView(this).apply {
        text = s; textSize = size * fontScale; setTextColor(color)
        if (bold && style.serif && size >= 20f)
            setTypeface(Typeface.SERIF, Typeface.BOLD)
        else if (bold) setTypeface(typeface, Typeface.BOLD)
        if (center) gravity = Gravity.CENTER
        includeFontPadding = false
    }

/** Sudut membulat mengikuti gaya UI: majalah/minimal tegas, lingkaran
 *  dan anak sangat membulat, bento/melayang besar. Semua tombol, dialog,
 *  dan navigasi melayang jadi senada gaya. */

internal fun MainActivity.rounded(color: Int, radius: Int = 22): GradientDrawable =
    GradientDrawable().apply {
        setColor(color); cornerRadius = dp(styleRadius(radius)).toFloat()
        if (style.outline) setStroke(dp(if (style.id == "lansia") 2 else 1), cardStroke)
    }

/** Pastel lebih pekat untuk ubin warna/bento/anak. */
internal fun MainActivity.pastelStrong(color: Int): Int {
    fun mix(c: Int) = (c + (255 - c) * 62 / 100)
    return Color.rgb(mix(Color.red(color)), mix(Color.green(color)),
        mix(Color.blue(color)))
}

/** Ketuk memantul khusus gaya Anak; mati bila gerakan dimatikan. */
internal fun MainActivity.bounceOnTap(v: View) {
    if (style.id != "anak" || !prefs.getBoolean("animasi", true)) return
    v.setOnTouchListener { view, event ->
        when (event.action) {
            MotionEvent.ACTION_DOWN -> view.animate()
                .scaleX(0.92f).scaleY(0.92f).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.animate()
                .scaleX(1f).scaleY(1f).setDuration(260)
                .setInterpolator(OvershootInterpolator(2.2f)).start()
        }
        false
    }
}

internal fun MainActivity.circle(color: Int): GradientDrawable =
    GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

internal fun MainActivity.col(vararg views: View): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL; views.forEach { addView(it) }
}

internal fun MainActivity.row(vararg views: View): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; views.forEach { addView(it) }
}

internal fun MainActivity.lp(w: Int, h: Int, weight: Float = 0f, margin: Int = 0) =
    LinearLayout.LayoutParams(w, h, weight).apply { setMargins(dp(margin), dp(margin), dp(margin), dp(margin)) }

internal fun MainActivity.scroll(content: View): ScrollView = ScrollView(this).apply {
    // Hanya profil orang tua (1 screen) dan sublayar yang memakai
    // gulir vertikal. Screen samping general TIDAK dibungkus ini:
    // isinya pas satu layar, supaya multi screen tidak kecampur
    // scroll seperti laporan pengguna v0.8.2.
    // Isi TIDAK direntangkan setinggi layar (fillViewport mati):
    // rentangan itu membuat blok Beranda jatuh jauh ke bawah dengan
    // ruang kosong besar di tengah, dan kartu terakhir grid folder
    // memanjang tinggi kosong. Isi mengalir rapat dari atas; sisa
    // layar di bawah diisi warna latar/wallpaper akar.
    if (screen == "home" && wallpaperOn) setBackgroundColor(Color.TRANSPARENT)
    else setBackgroundColor(bg)
    isFillViewport = false
    addView(content, ViewGroup.LayoutParams(-1, -2))
}

internal fun MainActivity.page(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    gravity = Gravity.TOP
    // Atas diberi ruang setinggi status bar: indikator baterai/sinyal
    // tampil di atas latar krem, isi mulai di bawahnya.
    setPadding(dp(16), statusBarHeight() + dp(10), dp(16), dp(118))
    if (screen == "home" && wallpaperOn) setBackgroundColor(Color.TRANSPARENT)
    else setBackgroundColor(bg)
}


/** Satu baris utuh: teks tidak pernah patah per huruf di kolom sempit. */
internal fun TextView.oneLine(): TextView = apply {
    maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
}


/** Lingkaran pastel dengan ikon berwarna, seperti gambar yang disukai. */
internal fun MainActivity.pastel(color: Int): Int {
    fun mix(c: Int) = (c + (255 - c) * 82 / 100)
    return Color.rgb(mix(Color.red(color)), mix(Color.green(color)), mix(Color.blue(color)))
}

internal fun MainActivity.iconBadge(iconRes: Int, color: Int, size: Int = 54): FrameLayout {
    // Pilihan aktif di atas latar teal: lingkaran putih, ikon teal,
    // supaya tidak putih di atas putih.
    val onColored = color == Color.WHITE
    val f = FrameLayout(this).apply {
        background = circle(when {
            onColored -> Color.WHITE
            styleDark -> color
            else -> pastel(color)
        })
    }
    val iv = ImageView(this).apply {
        setImageResource(iconRes)
        setColorFilter(when {
            onColored -> teal
            styleDark -> Color.WHITE
            else -> color
        })
    }
    f.addView(iv, FrameLayout.LayoutParams(dp(size * 55 / 100), dp(size * 55 / 100), Gravity.CENTER))
    f.layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    return f
}

internal fun MainActivity.bigButton(label: String, iconRes: Int, color: Int, sub: String? = null,
                      compact: Boolean = false, onClick: () -> Unit): LinearLayout {
    val badgePkgs = when (label) {
        "WhatsApp", "WA Bisnis" -> listOf("com.whatsapp", "com.whatsapp.w4b")
        "Telepon" -> listOf("com.samsung.android.dialer", "com.android.dialer",
            "com.google.android.dialer")
        "Gmail" -> listOf("com.google.android.gm")
        "Pesan" -> listOf("com.samsung.android.messaging",
            "com.google.android.apps.messaging")
        else -> emptyList()
    }
    val iconBox = FrameLayout(this).apply {
        addView(iconBadge(iconRes, color,
            if (compact) 46 else when (style.id) {
                "lingkaran" -> 66; "anak" -> 60; else -> 54 }))
        addBadge(this, badgePkgs)
    }
    iconBox.layoutParams = LinearLayout.LayoutParams(-2, -2)
        .apply { gravity = Gravity.CENTER_HORIZONTAL }
    val inner = col(iconBox,
        text(label, 18f, ink, true, true).oneLine()).apply {
        gravity = Gravity.CENTER
        (getChildAt(1) as TextView).apply {
            setPadding(0, dp(8), 0, 0); maxLines = 1
            // Label panjang dikecilkan manual, bukan autosize platform:
            // autosize di sebagian ROM lama bisa melempar exception
            // saat Beranda dibuat. Label tetap utuh satu baris.
            textSize = when {
                compact && label.length <= 11 -> 16f
                compact -> 14f
                label.length <= 8 -> 18f
                label.length <= 11 -> 16f
                else -> 14f
            }
        }
        if (sub != null) addView(text(sub, 13f, muted, false, true).apply { setPadding(0, dp(2), 0, 0) })
    }
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        background = rounded(if ((style.id == "ubin" || style.id == "anak")
            && !contrast) pastelStrong(color) else card)
        elevation = dp(style.elevation).toFloat()
        setPadding(dp(6), dp(if (compact) 10 else 16), dp(6),
            dp(if (compact) 10 else 14))
        addView(inner, LinearLayout.LayoutParams(-1, -2))
        isClickable = true; isFocusable = true
        setOnClickListener { tapFeedback(); onClick() }
        bounceOnTap(this)
        contentDescription = label
    }
}

internal fun MainActivity.gridRow(buttons: List<View>): LinearLayout {
    // Tinggi anak WRAP_CONTENT, bukan MATCH_PARENT: tinggi
    // MATCH_PARENT membuat kartu baris terakhir grid folder
    // memanjang tinggi kosong mengikuti sisa layar. Sama tinggi
    // dalam satu baris dijaga dengan menyamakan tinggi terukur
    // sesudah tampil, jadi kartu tetap tetap dan tidak meregang.
    val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    buttons.forEach { r.addView(it, lp(0, -2, 1f, 5)) }
    r.post {
        val tallest = buttons.maxOfOrNull { it.height } ?: 0
        if (tallest > 0 && buttons.any { it.height in 1 until tallest }) {
            buttons.forEach { child ->
                if (child.height > 0) child.layoutParams =
                    (child.layoutParams as LinearLayout.LayoutParams)
                        .apply { height = tallest }
            }
            r.requestLayout()
        }
    }
    return r
}

internal fun MainActivity.wideButton(label: String, iconRes: Int, fill: Int, textColor: Int, onClick: () -> Unit): LinearLayout {
    val t = text(label, 19f, textColor, true, true)
    return row(iconBadge(iconRes, teal, 40), t).apply {
        gravity = Gravity.CENTER; background = rounded(fill)
        elevation = dp(style.elevation).toFloat()
        setPadding(dp(10), dp(12), dp(10), dp(12)); isClickable = true
        t.setPadding(dp(10), 0, 0, 0); setOnClickListener { tapFeedback(); onClick() }
        bounceOnTap(this)
        contentDescription = label
    }
}


/** Pemberitahuan sendiri senada tema, bukan Toast bawaan Android. */
internal fun MainActivity.toast(s: String) {
    val banner = toastBanner ?: return
    banner.text = s
    banner.visibility = View.VISIBLE
    banner.alpha = 0f; banner.translationY = dp(12).toFloat()
    banner.animate().alpha(1f).translationY(0f).setDuration(200).start()
    mainHandler.removeCallbacksAndMessages("toast")
    mainHandler.postAtTime({
        banner.animate().alpha(0f).translationY(dp(12).toFloat())
            .setDuration(220)
            .withEndAction { banner.visibility = View.GONE }.start()
    }, "toast", android.os.SystemClock.uptimeMillis() + 2800)
}

/** Suara dan getar ketukan, bisa diatur keluarga. Mati bawaan suara. */
internal fun MainActivity.tapFeedback() {
    if (!prefsInitialized) return
    if (prefs.getBoolean("getar_ketuk", false)) {
        runCatching {
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE)
                as android.os.Vibrator
            if (Build.VERSION.SDK_INT >= 26)
                vibrator.vibrate(android.os.VibrationEffect
                    .createOneShot(18, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            else @Suppress("DEPRECATION") vibrator.vibrate(18)
        }
    }
    if (prefs.getBoolean("suara_ketuk", false)) {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 45)
            mainHandler.postDelayed({ runCatching { tone.release() } }, 120)
        }
    }
}

internal fun MainActivity.cardBox(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    // Bento/Ubin/Anak: kartu Beranda berwarna pastel bergantian,
    // tetap terbaca karena tulisan gelap di atas pastel.
    val fill = if (style.colorful && screen == "home" && !contrast) {
        val palette = listOf(teal, gold, Color.parseColor("#C2487A"),
            Color.parseColor("#2563A8"), Color.parseColor("#7C3AED"),
            Color.parseColor("#0EA5A4"))
        val c = palette[cardTintIndex % palette.size]; cardTintIndex++
        if (style.id == "ubin") pastelStrong(c) else pastel(c)
    } else card
    background = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(style.radius).toFloat()
        setStroke(dp(if (style.outline) 2 else 1), cardStroke)
    }
    elevation = dp(style.elevation).toFloat()
    val pad = if (style.layout == 1) 16 else 14
    setPadding(dp(pad), dp(12), dp(pad), dp(12))
}

/** Kotak cari berikon, input desain sendiri senada tema. */
internal fun MainActivity.searchField(hint: String): Pair<FrameLayout, EditText> {
    val self = this
    val input = themedInput(hint, 17f).apply {
        setPadding(dp(52), dp(14), dp(16), dp(14))
        layoutParams = FrameLayout.LayoutParams(-1, -2)
    }
    val box = FrameLayout(this).apply {
        addView(input)
        addView(ImageView(self).apply {
            setImageResource(R.drawable.ic_search); setColorFilter(teal)
        }, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER_VERTICAL).apply {
            leftMargin = dp(16)
        })
    }
    return box to input
}

/**
 * Pengaturan digrouping bahasa awam supaya tidak pusing: enam kelompok,
 * tiap kelompok halaman sendiri, ada pencarian pengaturan. Navigasi
 * melayang tetap mudah dijangkau jempol.
 */
