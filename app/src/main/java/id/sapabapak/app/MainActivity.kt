package id.sapabapak.app

import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.provider.Settings
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.location.Geocoder
import android.location.LocationManager
import java.net.HttpURLConnection
import java.net.URL
import android.content.pm.LauncherApps
import android.os.UserHandle
import android.os.UserManager
import java.util.Locale
import java.io.File
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.VpnService
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import android.text.InputType
import android.view.*
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import java.util.Calendar
import java.util.TimeZone

class MainActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    private var screen = "home"
    private var folderKey = ""
    private var settingsGroup = ""
    // Subhalaman Pengaturan Tampilan: gaya | wallpaper | tema | gerakan.
    private var settingsSub = ""
    // Posisi gulir dipertahankan: mengubah saklar/pilihan di Pengaturan
    // (mis. Gerakan avatar) tidak boleh membuat layar lompat ke atas.
    // Layar yang sama dibangun ulang -> guliran sama; tombol kembali ->
    // guliran layar sebelumnya dipulihkan; layar baru mulai dari atas.
    private var currentScrollView: ScrollView? = null
    private var currentScrollKey = ""
    private val scrollPositions = mutableMapOf<String, Int>()
    private var restoreScrollOnce = false
    private var torchOn = false
    private var timerRefresh: (() -> Unit)? = null
    private val timerTick = object : Runnable {
        override fun run() {
            if (screen == "home" && !dialogOpen)
                runCatching { timerRefresh?.invoke() }
            runCatching { tickKidUsage() }
            mainHandler.postDelayed(this, 500)
        }
    }
    // Grid folder yang sedang mode edit posisi (tekan lama untuk masuk).
    private var activeFolderGrid: ReorderGrid? = null
    private var returnHomeEdit = false
    private var currentHomeOrder: List<String> = emptyList()
    // Akar layar: isi + navigasi melayang + pemberitahuan + dialog sendiri.
    // Tidak ada alert/input bawaan Android di alur aplikasi; semua didesain
    // senada tema profil aktif. Layar izin/pengaturan sistem HP adalah
    // batas jujur: dijelaskan bahasa awam sebelum dibuka.
    private var rootLayout: FrameLayout? = null
    private var toastBanner: TextView? = null
    private var dialogOverlay: FrameLayout? = null
    private var dialogOpen = false
    private var dark = false
    private var avatarFilter = "semua"
    private var ilustrasiFilter = "Semua"
    private var lastHomeTapAt = 0L
    private var pullDownStartY = -1f
    private var tts: TextToSpeech? = null
    // WebView peramban aktif, untuk tombol kembali dan dibersihkan
    // saat pindah layar supaya tidak bocor.
    private var browserWeb: WebView? = null
    private var screenReceiver: BroadcastReceiver? = null
    // v0.8.0: halaman Beranda aktif, grid Beranda untuk gestur cubit,
    // dan keadaan gestur layar (geser halaman, cubit edit, tiga jari).
    private var homePage = 0
    private var activeHomeGrid: ReorderGrid? = null
    private var gestureStartX = 0f; private var gestureStartY = 0f
    private var gestureStartAt = 0L; private var gesturePointers = 0
    private var gesturePinchStart = 0f; private var gestureConsumed = false
    // v0.8.4 animasi ganti screen: isi Beranda mengikuti jari, lalu
    // transisi selesai halus. currentContentView hanya isi layar,
    // wallpaper dan navigasi melayang tetap tenang.
    private var currentContentView: View? = null
    private var pageDragActive = false
    private var pageTransitionRunning = false
    private var gestureLastX = 0f; private var gestureLastAt = 0L
    private var gestureVelocityDp = 0f
    private var pendingScreenAnimPreview = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var weatherFetching = false

    // Cache daftar aplikasi + ikon, dimuat di latar sejak aplikasi dibuka
    // supaya Semua aplikasi langsung tampil, tidak loading lama.
    data class CachedApp(val label: String, val pkg: String,
                         val profileLabel: String = "",
                         val component: String = "",
                         val userSerial: Long = -1L) {
        val displayLabel: String get() = Logic.duplicateLabel(label, profileLabel)
        val cacheKey: String get() = "$pkg|$userSerial"
    }
    private var appsCache: List<CachedApp>? = null
    private var appsLoading = false
    private val appsWaiters = mutableListOf<() -> Unit>()
    private val iconCache = mutableMapOf<String, Drawable>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var renderToken = 0

    // Jam Beranda selalu sinkron waktu sistem: diperbarui di tempat tiap
    // awal menit, saat kembali ke depan, dan saat jam/zona/tanggal sistem
    // berubah. Sebelumnya jam hanya digambar sekali saat Beranda dibuat,
    // jadi berhenti di waktu lama selama layar tetap terbuka (launcher).
    private var homeClockRefresh: (() -> Unit)? = null
    private var clockReceiver: BroadcastReceiver? = null
    private val clockTick = object : Runnable {
        override fun run() {
            if (screen == "home" && !dialogOpen) runCatching { homeClockRefresh?.invoke() }
            scheduleClockTick()
        }
    }
    private fun scheduleClockTick() {
        mainHandler.removeCallbacks(clockTick)
        mainHandler.postDelayed(clockTick,
            Logic.millisToNextMinute(System.currentTimeMillis()))
    }
    private fun refreshClockNow() {
        if (screen == "home" && !dialogOpen) runCatching { homeClockRefresh?.invoke() }
        scheduleClockTick()
    }

    // Perlindungan volume: dering dikembalikan ke tingkat keluarga bila
    // tidak sengaja dikecilkan. Diperiksa saat kembali ke depan, saat
    // volume berubah, dan berkala selama aplikasi di depan.
    private var volumeReceiver: BroadcastReceiver? = null
    private val volumeTick = object : Runnable {
        override fun run() { protectRingVolume(); mainHandler.postDelayed(this, 5000) }
    }
    private fun protectRingVolume() {
        if (!::prefs.isInitialized) return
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

    // Palette mengikuti profil + gaya UI terpilih; gelap hanya pilihan
    // keluarga. Gaya dipilih terpisah dari profil dan nama, tersimpan
    // per profil, dan mengubah tata letak/bentuk, bukan cuma warna.
    private val prof get() = Logic.profile(prefs.getString("profile", "pns") ?: "pns")
    private val style get() = Logic.uiStyle(
        prefs.getString("style_${prof.id}", Logic.defaultStyle(prof.id))
            ?: Logic.defaultStyle(prof.id))
    private val contrast get() = prefs.getBoolean("kontras_tinggi", false)
    // Wallpaper Beranda hasil generate, tersimpan per profil. Kontras
    // tinggi mematikan wallpaper supaya tulisan tetap hitam di putih.
    private val wallpaperRes = listOf(
        R.drawable.wp_00, R.drawable.wp_01, R.drawable.wp_02, R.drawable.wp_03,
        R.drawable.wp_04, R.drawable.wp_05, R.drawable.wp_06, R.drawable.wp_07,
        R.drawable.wp_08, R.drawable.wp_09, R.drawable.wp_10, R.drawable.wp_11,
        R.drawable.wp_12, R.drawable.wp_13, R.drawable.wp_14, R.drawable.wp_15,
        R.drawable.wp_16, R.drawable.wp_17, R.drawable.wp_18, R.drawable.wp_19,
        R.drawable.wp_20, R.drawable.wp_21, R.drawable.wp_22, R.drawable.wp_23)
    private val wallpaperDarkRes = listOf(
        R.drawable.wpd_00, R.drawable.wpd_01, R.drawable.wpd_02, R.drawable.wpd_03,
        R.drawable.wpd_04, R.drawable.wpd_05, R.drawable.wpd_06, R.drawable.wpd_07,
        R.drawable.wpd_08, R.drawable.wpd_09, R.drawable.wpd_10, R.drawable.wpd_11,
        R.drawable.wpd_12, R.drawable.wpd_13, R.drawable.wpd_14, R.drawable.wpd_15,
        R.drawable.wpd_16, R.drawable.wpd_17, R.drawable.wpd_18, R.drawable.wpd_19,
        R.drawable.wpd_20, R.drawable.wpd_21, R.drawable.wpd_22, R.drawable.wpd_23)
    /** Pilihan wallpaper terang dan gelap terpisah jelas, per profil. */
    private val lightWallpaperId get() =
        prefs.getString("wallpaper_${prof.id}", Logic.defaultWallpaper(prof.id))
            ?: Logic.defaultWallpaper(prof.id)
    private val darkWallpaperId get() =
        prefs.getString("wallpaper_gelap_${prof.id}",
            Logic.defaultDarkWallpaper(prof.id))
            ?: Logic.defaultDarkWallpaper(prof.id)
    /** Tema/gaya gelap memakai wallpaper gelap, tulisan tetap terbaca. */
    private val wallpaperId get() =
        if (styleDark) darkWallpaperId else lightWallpaperId
    private fun wallpaperDefOf(id: String): Logic.WallpaperDef? =
        Logic.wallpaper(id) ?: Logic.darkWallpaper(id)
    private val wallpaperOn get() =
        !contrast && wallpaperDefOf(wallpaperId) != null
    private fun wallpaperResOf(id: String): Int {
        val d = Logic.darkWallpapers.indexOfFirst { it.id == id }
        if (d in wallpaperDarkRes.indices) return wallpaperDarkRes[d]
        val i = Logic.wallpapers.indexOfFirst { it.id == id }
        return if (i in wallpaperRes.indices) wallpaperRes[i] else wallpaperRes[0]
    }
    private val fontScale get() = (prefs.getFloat("ukuran_huruf", 1f)
        .coerceIn(1f, 1.3f) * style.fontBoost).coerceAtMost(1.45f)
    /** Gaya berlatar sendiri (neon, anak, minimal) menentukan terang/gelapnya. */
    private val styleDark get(): Boolean {
        if (style.bg.isEmpty()) return dark
        val c = Color.parseColor(style.bg)
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) +
            0.114 * Color.blue(c)) < 110
    }
    private fun styleColor(hex: String, fallback: Int) =
        if (hex.isEmpty()) fallback else Color.parseColor(hex)
    private val bg get() = when {
        contrast -> Color.WHITE
        style.bg.isNotEmpty() -> Color.parseColor(style.bg)
        dark -> Color.parseColor("#14201D")
        else -> Color.parseColor(prof.bg)
    }
    private val card get() = when {
        contrast -> Color.WHITE
        style.card.isNotEmpty() -> Color.parseColor(style.card)
        dark -> Color.parseColor("#1E332E")
        else -> Color.WHITE
    }
    private val ink get() = when {
        contrast -> Color.BLACK
        style.ink.isNotEmpty() -> Color.parseColor(style.ink)
        dark -> Color.parseColor("#FFF7E8")
        else -> Color.parseColor(prof.ink)
    }
    private val muted get() = when {
        contrast -> Color.parseColor("#222222")
        style.muted.isNotEmpty() -> Color.parseColor(style.muted)
        dark -> Color.parseColor("#B9D2CB")
        else -> Color.parseColor(prof.muted)
    }
    private val teal get() = if (contrast) Color.parseColor("#004D40")
        else styleColor(style.primary, Color.parseColor(prof.primary))
    private val tealSoft get() = if (styleDark) Color.parseColor("#14534C") else pastel(teal)
    private val gold get() = styleColor(style.accent, Color.parseColor(prof.accent))
    private val goldSoft get() = if (styleDark) Color.parseColor("#4A3A14") else pastel(gold)
    /** Garis tepi kartu senada gaya: neon menyala, lansia tegas, lain lembut. */
    private val cardStroke get() = when {
        contrast -> Color.BLACK
        style.id == "neon" -> Color.parseColor("#2DD4EE")
        styleDark -> Color.parseColor("#2A4A43")
        style.id == "minimal" -> bg
        else -> Color.parseColor("#EFE3CB")
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun fatherName() = if (prefs.getBoolean("father_custom", false))
        (prefs.getString("father", prof.defaultName) ?: prof.defaultName) else prof.defaultName
    private val lang get() = prefs.getString("language", "id") ?: "id"
    private fun t(key: String) = Logic.tr(key, lang)
    private val kidLock get() = prefs.getBoolean("kid_lock", false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("sapa", MODE_PRIVATE)
        // Bawaan selalu krem terang seperti gambar yang disukai keluarga;
        // tema gelap hanya bila dipilih sendiri di Pengaturan keluarga.
        dark = prefs.getString("theme", "terang") == "gelap"
        // Full layar disiapkan sebelum isi tampil, tetapi bagian yang butuh
        // decor (insetsController) baru dijalankan sesudah setContentView di
        // setContent(). Di sebagian HP (MIUI POCO M3) mengakses
        // window.insetsController sebelum decor ada melempar NPE di dalam
        // getter platform dan aplikasi force close sebelum Beranda tampil
        // (bug v0.1.1). Semua langkah dijaga: gagal satu bagian tidak
        // menutup aplikasi, tampilan hanya kurang full layar.
        prepareEdgeToEdge()
        // Status senter mengikuti HP, termasuk bila diubah dari panel atas.
        runCatching {
            val manager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            manager.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    torchOn = enabled
                }
            }, mainHandler)
        }
        preloadApps()
        try {
            if (!prefs.getBoolean("onboard_done", false)) showOnboarding(0)
            else showHome()
        } catch (e: Exception) {
            showFallbackHome()
        }
    }

    /** Langkah full layar yang aman sebelum setContentView. */
    private fun prepareEdgeToEdge() {
        runCatching {
            if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        }
        runCatching { window.statusBarColor = Color.TRANSPARENT }
        runCatching { window.navigationBarColor = Color.TRANSPARENT }
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        }
    }

    /** Full screen bawah: tombol navbar tertutup (geser tepi bawah
     *  memunculkannya sementara), tetapi status bar di atas TETAP tampil
     *  supaya indikator baterai, sinyal, dan jam sistem terlihat, menyatu
     *  dengan latar krem (ikon gelap di tema terang). Hanya sesudah decor
     *  ada, selalu dijaga supaya tidak force close di POCO M3 / Samsung A16. */
    private fun applySystemBars() {
        runCatching {
            if (Build.VERSION.SDK_INT >= 30) {
                if (window.peekDecorView() == null) return@runCatching
                val controller = window.insetsController ?: return@runCatching
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.show(WindowInsets.Type.statusBars())
                controller.hide(WindowInsets.Type.navigationBars())
                controller.setSystemBarsAppearance(
                    if (styleDark) 0 else WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility =
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    (if (styleDark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)
            }
        }
    }

    /** Tinggi status bar sistem, supaya isi tidak tertutup indikator. */
    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(24)
    }

    /**
     * Semua layar lewat sini: isi dulu, baru bar sistem (decor sudah ada).
     * Isi dibungkus akar berisi navigasi melayang di bawah (navigation bar
     * sistem tersembunyi, jadi tombol Kembali/Beranda/Semua aplikasi/
     * Pengaturan harus mudah dijangkau jempol), pemberitahuan sendiri, dan
     * lapisan dialog sendiri. Beranda versi ringkas supaya tetap bersih.
     */
    private fun screenKey(): String = when (screen) {
        "settings-group" -> "settings-group:$settingsGroup:$settingsSub"
        "folder", "picker" -> "$screen:$folderKey"
        else -> screen
    }

    private fun setContent(view: View) {
        if (screen != "browser") browserWeb?.let {
            browserWeb = null
            runCatching { it.stopLoading(); it.destroy() }
        }
        // Simpan guliran layar lama sebelum diganti.
        currentScrollView?.let { scrollPositions[currentScrollKey] = it.scrollY }
        val newKey = screenKey()
        val restoreY = when {
            newKey == currentScrollKey -> scrollPositions[newKey] ?: 0
            restoreScrollOnce -> scrollPositions[newKey] ?: 0
            else -> 0
        }
        restoreScrollOnce = false
        currentScrollKey = newKey
        currentScrollView = view as? ScrollView
        currentContentView = view
        val root = FrameLayout(this).apply { setBackgroundColor(bg)
            layoutDirection = if (lang == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR }
        // Wallpaper hanya di Beranda, di belakang isi, dengan lapisan
        // penenang warna latar gaya supaya sapaan, jam, dan petunjuk
        // tetap terbaca kontras di atas gambar apa pun.
        if (screen == "home" && wallpaperOn) {
            root.addView(ImageView(this).apply {
                setImageResource(wallpaperResOf(wallpaperId))
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = null
            }, FrameLayout.LayoutParams(-1, -1))
            val def = wallpaperDefOf(wallpaperId)
            // Wallpaper gelap: lapisan gelap tipis saja, gambar tetap
            // terlihat dan tulisan putih tetap terbaca kontras.
            val alpha = if (def?.dark == true) 96 else 118
            root.addView(View(this).apply {
                setBackgroundColor(Color.argb(alpha,
                    Color.red(bg), Color.green(bg), Color.blue(bg)))
            }, FrameLayout.LayoutParams(-1, -1))
        }
        // Mode satu tangan: isi Beranda turun mendekati jempol, wallpaper
        // tetap penuh. Dimatikan dari panel cepat atau Pengaturan.
        val oneHand = screen == "home" &&
            prefs.getBoolean("mode_satu_tangan", false)
        root.addView(view, FrameLayout.LayoutParams(-1, -1).apply {
            if (oneHand) topMargin =
                (resources.displayMetrics.heightPixels * 0.34f).toInt()
        })
        if (oneHand) root.addView(text(
            "Mode satu tangan menyala. Ketuk di sini untuk kembali penuh.",
            13f, ink, true, true).apply {
            background = rounded(card, 18)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            elevation = dp(8).toFloat()
            isClickable = true; isFocusable = true
            setOnClickListener {
                prefs.edit().putBoolean("mode_satu_tangan", false).apply()
                showHome()
            }
            contentDescription = "Matikan mode satu tangan"
        }, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply {
            setMargins(dp(20), dp(52), dp(20), 0)
        })
        if (screen != "onboarding" && screen != "simple-lock")
            root.addView(floatingNav(), FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
                setMargins(dp(16), 0, dp(16), dp(14))
            })
        val banner = text("", 15f, Color.WHITE, true, true).apply {
            background = rounded(Color.parseColor("#0B4F4A"), 18)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            elevation = dp(10).toFloat(); visibility = View.GONE
        }
        root.addView(banner, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(dp(24), 0, dp(24), dp(96))
        })
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#8A14201D"))
            visibility = View.GONE; isClickable = true
            setOnClickListener { dismissDialog() }
        }
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        rootLayout = root; toastBanner = banner; dialogOverlay = overlay
        dialogOpen = false
        setContentView(root)
        applySystemBars()
        // Pulihkan guliran sesudah isi terukur. Isi yang menyusul bertahap
        // (daftar aplikasi) membuat tinggi bertambah; coba lagi sebentar
        // hanya bila pengguna belum menggeser sendiri.
        val sv = currentScrollView
        if (sv != null && restoreY > 0) {
            var userTouched = false
            sv.setOnTouchListener { _, _ -> userTouched = true; false }
            fun restore() {
                if (userTouched || currentScrollView !== sv) return
                val maxY = ((sv.getChildAt(0)?.height ?: 0) - sv.height)
                    .coerceAtLeast(0)
                if (maxY > 0) sv.scrollTo(0, minOf(restoreY, maxY))
            }
            sv.post { restore() }
            mainHandler.postDelayed({ restore() }, 90)
            mainHandler.postDelayed({ restore() }, 300)
        }
    }

    /** Navigasi melayang senada tema, mudah dijangkau jempol. */
    private fun floatingNav(): LinearLayout {
        data class NavItem(val label: String, val icon: Int, val active: Boolean,
                           val action: () -> Unit)
        val items = if (kidLock && screen == "home") listOf(
            NavItem(t("home"), R.drawable.ic_home, true) { showHome() },
            NavItem(t("settings"), R.drawable.ic_settings, false) {
                gatePin { showSettings() } }
        ) else if (screen == "home") listOf(
            NavItem(t("search"), R.drawable.ic_search, false) { showSearch() },
            NavItem(t("recent"), R.drawable.ic_clock, false) { showRecent() },
            NavItem(t("all_apps"), R.drawable.ic_grid, false) { showAllApps() },
            NavItem(t("settings"), R.drawable.ic_settings, false) {
                gatePin { showSettings() } }
        ) else listOf(
            NavItem(t("back"), R.drawable.ic_back, false) { goBack() },
            NavItem(t("home"), R.drawable.ic_home, false) { showHome() },
            NavItem(t("search"), R.drawable.ic_search, screen == "search") {
                if (screen != "search") showSearch() },
            NavItem(t("recent_short"), R.drawable.ic_clock, screen == "recent") {
                if (screen != "recent") showRecent() },
            NavItem(t("apps"), R.drawable.ic_grid, screen == "all") {
                if (screen != "all") showAllApps() },
            NavItem(t("settings"), R.drawable.ic_settings,
                screen == "settings" || screen == "picker") {
                if (screen != "settings") gatePin { showSettings() } }
        )
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(card); cornerRadius = dp(styleRadius(26)).toFloat()
                setStroke(dp(if (style.outline) 2 else 1), cardStroke)
            }
            elevation = dp(maxOf(12, style.elevation)).toFloat()
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        items.forEach { item ->
            val icon = ImageView(this).apply {
                setImageResource(item.icon)
                setColorFilter(if (item.active) teal else muted)
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
            }
            bar.addView(col(icon,
                text(item.label, if (items.size > 4) 9.5f else 10.5f,
                    if (item.active) teal else muted,
                    item.active, true).oneLine().apply { setPadding(0, dp(2), 0, 0) })
                .apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    if (item.active) background = rounded(tealSoft, 20)
                    setPadding(dp(2), dp(7), dp(2), dp(7))
                    isClickable = true; isFocusable = true
                    setOnClickListener { tapFeedback(); item.action() }
                    contentDescription = item.label
                }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return bar
    }

    /** Kembali yang mudah dijangkau: sublayar pulang ke tempat asalnya. */
    private fun goBack() {
        if (screen == "onboarding" || screen == "kid-rest") return
        restoreScrollOnce = true
        val grid = activeFolderGrid
        when {
            grid != null && grid.editMode -> grid.exitEdit()
            screen == "browser" && browserWeb?.canGoBack() == true ->
                browserWeb?.goBack()
            screen == "home-add" -> { returnHomeEdit = true; showHome() }
            screen == "picker" && folderKey.isNotBlank() -> showFolder(folderKey)
            screen == "settings-group" && settingsSub.isNotBlank() ->
                showSettingsGroup(settingsGroup, "")
            screen == "settings-group" -> showSettings()
            screen != "home" -> showHome()
        }
    }

    /**
     * Dialog sendiri senada tema profil aktif, pengganti AlertDialog
     * bawaan Android. Ketuk di luar kartu atau tombol kembali menutupnya.
     */
    private fun showDialog(title: String, message: String, content: View? = null,
                           primaryLabel: String? = null,
                           onPrimary: (() -> Boolean)? = null,
                           secondaryLabel: String = "Batal",
                           showButtons: Boolean = true) {
        val overlay = dialogOverlay ?: return
        overlay.removeAllViews()
        val cardBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(card); cornerRadius = dp(style.radius).toFloat()
                setStroke(dp(if (style.outline) 2 else 1), cardStroke)
            }
            elevation = dp(16).toFloat()
            setPadding(dp(22), dp(20), dp(22), dp(18))
            isClickable = true; setOnClickListener { /* ketuk kartu tidak menutup */ }
        }
        cardBox.addView(text(title, 22f, ink, true))
        if (message.isNotBlank()) cardBox.addView(text(message, 16f, muted).apply {
            setPadding(0, dp(8), 0, 0); setLineSpacing(0f, 1.25f)
        })
        if (content != null) cardBox.addView(content.apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(16) }
        })
        fun dialogButton(label: String, fill: Int, fg: Int, action: () -> Unit) =
            text(label, 17f, fg, true, true).oneLine().apply {
                background = rounded(fill, 16)
                setPadding(dp(10), dp(14), dp(10), dp(14))
                isClickable = true; setOnClickListener { action() }
                contentDescription = label
            }
        val buttons = mutableListOf<View>(
            dialogButton(secondaryLabel, bg, ink) { dismissDialog() })
        if (primaryLabel != null) buttons.add(
            dialogButton(primaryLabel, teal, Color.WHITE) {
                if (onPrimary?.invoke() != false) dismissDialog()
            })
        if (showButtons) cardBox.addView(gridRow(buttons).apply { setPadding(0, dp(16), 0, 0) })
        overlay.addView(cardBox, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER).apply {
            setMargins(dp(24), dp(24), dp(24), dp(24))
        })
        overlay.visibility = View.VISIBLE; dialogOpen = true
        overlay.alpha = 0f; overlay.animate().alpha(1f).setDuration(160).start()
        cardBox.scaleX = 0.94f; cardBox.scaleY = 0.94f; cardBox.alpha = 0f
        cardBox.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(200).start()
    }
    private fun dismissDialog() {
        val overlay = dialogOverlay ?: return
        if (!dialogOpen) return
        dialogOpen = false
        overlay.animate().alpha(0f).setDuration(140)
            .withEndAction {
                overlay.visibility = View.GONE; overlay.removeAllViews()
                overlay.alpha = 1f
            }.start()
    }

    /**
     * Input teks didesain sendiri senada tema: kartu membulat, garis tepi
     * menyala saat disentuh, tanpa garis bawah bawaan Android.
     */
    private fun themedInput(hintText: String, size: Float = 18f): EditText {
        fun bgFor(focused: Boolean) = GradientDrawable().apply {
            setColor(card); cornerRadius = dp(minOf(style.radius, 20)).toFloat()
            setStroke(dp(if (focused) 2 else 1),
                if (focused) teal
                else cardStroke)
        }
        return EditText(this).apply {
            hint = hintText; textSize = size * fontScale; setTextColor(ink); setHintTextColor(muted)
            background = bgFor(false)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnFocusChangeListener { _, focused -> background = bgFor(focused) }
            if (Build.VERSION.SDK_INT >= 29)
                runCatching { textCursorDrawable = GradientDrawable().apply {
                    setColor(teal); setSize(dp(2), dp(22)) } }
        }
    }

    /** Beranda darurat bila pembuatan Beranda gagal: tetap bisa dipakai. */
    private fun showFallbackHome() {
        screen = "home"
        val p = page()
        p.addView(text("NestHome", 34f, teal, true))
        p.addView(text("Ada bagian yang gagal dimuat. Ketuk tombol di bawah ini.",
            18f, ink).apply { setPadding(0, dp(10), 0, dp(16)) })
        p.addView(wideButton("Coba buka Beranda lagi", R.drawable.ic_home, teal, Color.WHITE) {
            runCatching { showHome() }
        }.apply { layoutParams = lp(-1, -2) })
        p.addView(wideButton("Semua aplikasi", R.drawable.ic_grid, card, ink) {
            runCatching { showAllApps() }
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
        p.addView(wideButton("Launcher bawaan", R.drawable.ic_home, card, ink) {
            runCatching { openStockLauncher() }
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
        setContent(scroll(p))
    }
    override fun onResume() {
        super.onResume()
        // Dengarkan perubahan jam/zona/tanggal sistem selama di depan.
        if (clockReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    refreshClockNow()
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
            }
            runCatching { registerReceiver(receiver, filter) }
                .onSuccess { clockReceiver = receiver }
        }
        if (volumeReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    mainHandler.postDelayed({ protectRingVolume() }, 600)
                }
            }
            runCatching {
                registerReceiver(receiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"))
            }.onSuccess { volumeReceiver = receiver }
        }
        protectRingVolume()
        AutoCloseEngine.schedule(this)
        Thread {
            runCatching { AutoCloseEngine.runAutomatic(this@MainActivity) }
        }.start()
        BirthdayReminderReceiver.scheduleBirthdayReminder(this)
        maybeMorningGreeting()
        if (screenReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action == Intent.ACTION_SCREEN_ON &&
                        prefs.getBoolean("layar_kunci_sederhana", false)) {
                        // Bangunkan layar sejauh Android mengizinkan; layar
                        // kunci sistem tetap di atas dan tidak diganti.
                        runCatching {
                            val pm = getSystemService(Context.POWER_SERVICE)
                                as android.os.PowerManager
                            @Suppress("DEPRECATION")
                            pm.newWakeLock(
                                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                                    android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                                "nesthome:layar-kunci").acquire(3000)
                        }
                        mainHandler.postDelayed({
                            if (screen == "home") showSimpleLock()
                        }, 350)
                    }
                }
            }
            runCatching {
                registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_ON))
            }.onSuccess { screenReceiver = receiver }
        }
        mainHandler.removeCallbacks(timerTick)
        mainHandler.postDelayed(timerTick, 500)
        mainHandler.removeCallbacks(volumeTick)
        mainHandler.postDelayed(volumeTick, 5000)
        if (screen == "home" && !dialogOpen) runCatching { showHome() }
            .onFailure { runCatching { showFallbackHome() } }
        refreshClockNow()
    }

    override fun onPause() {
        super.onPause()
        runCatching {
            val e = prefs.edit()
            prefs.all.keys.filter { it.startsWith("app_lock_unlocked_") }
                .forEach { e.remove(it) }
            e.apply()
            if (prefs.getBoolean("auto_backup", false)) writeAutoBackup()
        }
        mainHandler.removeCallbacks(clockTick)
        mainHandler.removeCallbacks(timerTick)
        mainHandler.removeCallbacks(volumeTick)
        clockReceiver?.let { runCatching { unregisterReceiver(it) } }
        clockReceiver = null
        volumeReceiver?.let { runCatching { unregisterReceiver(it) } }
        volumeReceiver = null
        screenReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenReceiver = null
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // One UI: gestur/tombol kembali dari folder/semua aplikasi pulang ke Beranda.
        // Di Beranda tidak keluar (aman bila jadi layar utama Samsung).
        if (dialogOpen) { dismissDialog(); return }
        restoreScrollOnce = true
        val grid = activeFolderGrid
        if (grid != null && grid.editMode) grid.exitEdit()
        else if (screen == "browser" && browserWeb?.canGoBack() == true)
            browserWeb?.goBack()
        else if (screen == "home-add") { returnHomeEdit = true; showHome() }
        else if (screen == "settings-group" && settingsSub.isNotBlank())
            showSettingsGroup(settingsGroup, "")
        else if (screen == "settings-group") showSettings()
        else if (screen != "home") showHome()
    }

    // ---------- helpers ----------
    private fun text(s: String, size: Float, color: Int = ink, bold: Boolean = false, center: Boolean = false): TextView =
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
    private fun styleRadius(radius: Int): Int = when (style.id) {
        "minimal" -> minOf(radius, 8)
        "majalah" -> minOf(radius, 5)
        "grid", "lansia" -> minOf(radius, 12)
        "lingkaran" -> maxOf(radius, 34)
        "anak" -> maxOf(radius, 24)
        "bento", "melayang" -> maxOf(radius, 22)
        "neon" -> maxOf(radius, 16)
        else -> radius
    }
    private fun rounded(color: Int, radius: Int = 22): GradientDrawable =
        GradientDrawable().apply {
            setColor(color); cornerRadius = dp(styleRadius(radius)).toFloat()
            if (style.outline) setStroke(dp(if (style.id == "lansia") 2 else 1), cardStroke)
        }
    /** Pastel lebih pekat untuk ubin warna/bento/anak. */
    private fun pastelStrong(color: Int): Int {
        fun mix(c: Int) = (c + (255 - c) * 62 / 100)
        return Color.rgb(mix(Color.red(color)), mix(Color.green(color)),
            mix(Color.blue(color)))
    }
    /** Ketuk memantul khusus gaya Anak; mati bila gerakan dimatikan. */
    private fun bounceOnTap(v: View) {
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

    private fun circle(color: Int): GradientDrawable =
        GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

    private fun col(vararg views: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; views.forEach { addView(it) }
    }
    private fun row(vararg views: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; views.forEach { addView(it) }
    }
    private fun lp(w: Int, h: Int, weight: Float = 0f, margin: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply { setMargins(dp(margin), dp(margin), dp(margin), dp(margin)) }

    private fun scroll(content: View): ScrollView = ScrollView(this).apply {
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
    private fun page(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.TOP
        // Atas diberi ruang setinggi status bar: indikator baterai/sinyal
        // tampil di atas latar krem, isi mulai di bawahnya.
        setPadding(dp(16), statusBarHeight() + dp(10), dp(16), dp(118))
        if (screen == "home" && wallpaperOn) setBackgroundColor(Color.TRANSPARENT)
        else setBackgroundColor(bg)
    }

    /** Satu baris utuh: teks tidak pernah patah per huruf di kolom sempit. */
    private fun TextView.oneLine(): TextView = apply {
        maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
    }

    /** Lingkaran pastel dengan ikon berwarna, seperti gambar yang disukai. */
    private fun pastel(color: Int): Int {
        fun mix(c: Int) = (c + (255 - c) * 82 / 100)
        return Color.rgb(mix(Color.red(color)), mix(Color.green(color)), mix(Color.blue(color)))
    }
    private fun iconBadge(iconRes: Int, color: Int, size: Int = 54): FrameLayout {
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

    private fun bigButton(label: String, iconRes: Int, color: Int, sub: String? = null, onClick: () -> Unit): LinearLayout {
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
                when (style.id) { "lingkaran" -> 66; "anak" -> 60; else -> 54 }))
            addBadge(this, badgePkgs)
        }
        val inner = col(iconBox,
            text(label, 18f, ink, true, true)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            (getChildAt(1) as TextView).apply {
                setPadding(0, dp(8), 0, 0); maxLines = 1
                // Label panjang dikecilkan manual, bukan autosize platform:
                // autosize di sebagian ROM lama bisa melempar exception
                // saat Beranda dibuat. Label tetap utuh satu baris.
                textSize = when {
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
            setPadding(dp(6), dp(16), dp(6), dp(14))
            addView(inner); isClickable = true; isFocusable = true
            setOnClickListener { tapFeedback(); onClick() }
            bounceOnTap(this)
            contentDescription = label
        }
    }

    private fun gridRow(buttons: List<View>): LinearLayout {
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

    private fun wideButton(label: String, iconRes: Int, fill: Int, textColor: Int, onClick: () -> Unit): LinearLayout {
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
    private fun toast(s: String) {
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


    // ---------- NestHome v0.7.0: badge, suara/getar, hemat ----------
    /** Jumlah notifikasi belum dibaca per paket, dari layanan notifikasi. */
    private fun badgeCount(candidates: List<String>): Int {
        if (!prefs.getBoolean("badge_notif", true)) return 0
        val json = runCatching {
            JSONObject(prefs.getString("notif_counts", "{}")) }
            .getOrDefault(JSONObject())
        return candidates.maxOfOrNull { json.optInt(it, 0) } ?: 0
    }
    /** Angka merah kecil di pojok ikon, seperti WhatsApp. Hilang setelah dibaca. */
    private fun addBadge(box: FrameLayout, candidates: List<String>) {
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
    /** Suara dan getar ketukan, bisa diatur keluarga. Mati bawaan suara. */
    private fun tapFeedback() {
        if (!::prefs.isInitialized) return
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
    /** Bunyi sapaan pagi opsional, sekali sehari, suara bahasa Indonesia. */
    private fun maybeMorningGreeting() {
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
    private fun hiddenApps(): List<String> = prefList("hidden_apps")
    private fun storageWarningText(): String = runCatching {
        val stat = android.os.StatFs(android.os.Environment
            .getDataDirectory().absolutePath)
        Logic.storageWarning(stat.availableBytes, stat.totalBytes)
    }.getOrDefault("")
    /** Buka aplikasi ganda/profil kerja lewat LauncherApps, tetap lewat kunci. */
    private fun launchCached(app: CachedApp) {
        if (app.component.isBlank() || app.userSerial < 0) {
            launchPackage(listOf(app.pkg), app.displayLabel); return
        }
        if (kidLock && !Logic.kidAllowed(app.pkg, prefList("kid_allowed"))) {
            showDialog(t("kid_lock"),
                "Aplikasi ini belum diizinkan keluarga untuk mode anak.",
                null, t("unlock_parent"),
                { gatePin { launchCached(app) }; true }); return
        }
        if (Logic.isLockedApp(app.pkg, prefList("locked_apps"),
                prefs.getBoolean("lock_finance", false)) &&
            !prefs.getBoolean("app_lock_unlocked_${app.pkg}", false)) {
            gatePin {
                prefs.edit().putBoolean("app_lock_unlocked_${app.pkg}", true).apply()
                launchCached(app)
            }; return
        }
        runCatching {
            val launcher = getSystemService(Context.LAUNCHER_APPS_SERVICE)
                as LauncherApps
            val userManager = getSystemService(Context.USER_SERVICE)
                as UserManager
            val user = userManager.getUserForSerialNumber(app.userSerial)
                ?: android.os.Process.myUserHandle()
            prefs.edit().putInt("count_${app.pkg}",
                prefs.getInt("count_${app.pkg}", 0) + 1).apply()
            recordRecent(app.pkg)
            launcher.startMainActivity(
                ComponentName.unflattenFromString(app.component), user, null, null)
        }.onFailure { launchPackage(listOf(app.pkg), app.displayLabel) }
    }
    /** Minta izin akses notifikasi dengan penjelasan bahasa awam dulu. */
    private fun requestNotificationAccess() {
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
    /** Kunci layar sekarang bila izin admin perangkat sudah diberikan. */
    private fun lockScreenNow() {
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

    private fun launchPackage(candidates: List<String>, label: String) {
        val pkg = candidates.firstOrNull {
            runCatching { packageManager.getLaunchIntentForPackage(it) != null }
                .getOrDefault(false)
        }
        if (pkg == null) { toast("$label belum terpasang di HP ini."); return }
        if (kidLock && !Logic.kidAllowed(pkg, prefList("kid_allowed"))) {
            showDialog(t("kid_lock"),
                "Aplikasi ini belum diizinkan keluarga untuk mode anak. " +
                "Minta orang tua membuka Pengaturan dengan PIN keluarga.",
                null, t("unlock_parent"), { gatePin { launchPackage(candidates, label) }; true })
            return
        }
        if (Logic.isLockedApp(pkg, prefList("locked_apps"),
                prefs.getBoolean("lock_finance", false)) &&
            !prefs.getBoolean("app_lock_unlocked_$pkg", false)) {
            gatePin {
                prefs.edit().putBoolean("app_lock_unlocked_$pkg", true).apply()
                launchPackage(candidates, label)
            }
            return
        }
        // Peringatan penipuan untuk aplikasi keuangan: bahasa awam, sekali
        // per pembukaan, bisa dimatikan keluarga di Pengaturan.
        if (prefs.getBoolean("peringatan_penipuan", true) &&
            Logic.isFinancePackage(pkg)) {
            showDialog("Hati-hati penipuan",
                "Pastikan ini aplikasi $label yang resmi. Bank dan Taspen " +
                "tidak pernah meminta PIN, kata sandi, atau kode OTP lewat " +
                "telepon dan pesan. Bila ada yang meminta, tutup dan hubungi keluarga.",
                null, "Saya mengerti, buka $label", {
                    confirmLaunch(candidates, label); true
                })
            return
        }
        confirmLaunch(candidates, label)
    }

    /**
     * Perlindungan sentuh tidak sengaja: bila keluarga menyalakannya,
     * membuka aplikasi harus menahan tombol besar sebentar, jadi tangan
     * gemetar tidak salah pencet. Mati bawaan supaya tetap cepat.
     */
    private fun confirmLaunch(candidates: List<String>, label: String) {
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

    private fun launchDirect(candidates: List<String>, label: String) {
        for (pkg in candidates) {
            val intent = packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                runCatching {
                    prefs.edit().putInt("count_$pkg", prefs.getInt("count_$pkg", 0) + 1).apply()
                    recordRecent(pkg)
                }
                runCatching { startActivity(intent) }
                    .onFailure { toast("$label tidak bisa dibuka.") }
                return
            }
        }
        toast("$label belum terpasang di HP ini.")
    }

    // ---------- Terakhir dipakai (UI sendiri) ----------
    /**
     * Catatan lokal aplikasi yang dibuka dari NestHome, supaya daftar
     * Terakhir dipakai tetap berguna walaupun izin data penggunaan HP
     * belum diberikan keluarga. Tersimpan di HP ini saja.
     */
    private fun recordRecent(pkg: String) {
        val now = System.currentTimeMillis()
        val old = localRecent().toMutableMap()
        old[pkg] = now
        val text = old.entries.sortedByDescending { it.value }.take(12)
            .joinToString(",") { "${it.key}|${it.value}" }
        prefs.edit().putString("recent_local", text).apply()
    }
    private fun localRecent(): Map<String, Long> =
        (prefs.getString("recent_local", "") ?: "").split(",")
            .mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size == 2) parts[0] to (parts[1].toLongOrNull() ?: 0L)
                else null
            }.filter { it.first.isNotBlank() && it.second > 0 }.toMap()

    /** Izin khusus "akses data penggunaan" dari pengaturan sistem HP. */
    private fun hasUsageAccess(): Boolean = runCatching {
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
    private var systemRecentCache: Map<String, Long> = emptyMap()
    private var systemRecentAt = 0L
    private fun systemRecent(): Map<String, Long> {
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
    private fun recentApps(): List<Pair<String, Long>> {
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
    private fun showRecent() {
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
                val plan = AutoCloseEngine.plan(this@MainActivity, manual = true)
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
                            this@MainActivity, plan, clearRecent = true)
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

    private fun isInstalled(candidates: List<String>) =
        candidates.any {
            runCatching { packageManager.getLaunchIntentForPackage(it) != null }
                .getOrDefault(false)
        }

    // ---------- data ----------
    data class AppItem(val label: String, val packages: List<String>, val icon: Int, val color: Int)
    private val sosmedDefaults = listOf(
        AppItem("Facebook", listOf("com.facebook.katana"), R.drawable.ic_people, Color.parseColor("#1877F2")),
        AppItem("YouTube", listOf("com.google.android.youtube"), R.drawable.ic_chat, Color.parseColor("#D93025")),
        AppItem("Instagram", listOf("com.instagram.android"), R.drawable.ic_camera, Color.parseColor("#C13584")),
        AppItem("TikTok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), R.drawable.ic_chat, Color.parseColor("#222222"))
    )
    private val bankDefaults = listOf(
        AppItem("BRImo", listOf("id.co.bri.brimo"), R.drawable.ic_bank, Color.parseColor("#00529C")),
        AppItem("Livin'", listOf("id.bmri.livin"), R.drawable.ic_bank, Color.parseColor("#003D79")),
        AppItem("DANA", listOf("id.dana"), R.drawable.ic_wallet, Color.parseColor("#108EE9")),
        AppItem("OVO", listOf("ovo.id"), R.drawable.ic_wallet, Color.parseColor("#4C2A86"))
    )
    private fun folderDefaults(key: String) = when (key) {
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
    private fun folderTitle(key: String) = when (key) {
        "sosmed" -> "Sosmed"; "bank" -> "Bank dan Keuangan"
        "belanja" -> "Belanja"; "belajar" -> "Belajar"; "kerja" -> "Kerja"
        "sering" -> "Sering dipakai"; "bermain" -> "Bermain"
        "cerita" -> "Cerita"; else -> "Keluarga"
    }
    private fun itemId(item: AppItem) = item.packages.firstOrNull() ?: item.label
    private fun tapCount(item: AppItem) =
        item.packages.maxOfOrNull { prefs.getInt("count_$it", 0) } ?: 0
    private fun customApps(key: String): List<String> =
        (prefs.getString("folder_$key", "") ?: "").split(",").filter { it.isNotBlank() }
    private fun saveCustomApps(key: String, list: List<String>) =
        prefs.edit().putString("folder_$key", list.joinToString(",")).apply()

    /**
     * Muat daftar aplikasi di latar sekali; layar tidak pernah menunggu.
     * Memakai LauncherApps supaya aplikasi ganda dan profil kerja tampil
     * terpisah berlabel (Kerja)/(Ganda) bila HP mendukung; bila gagal,
     * kembali ke daftar aplikasi layar utama biasa.
     */
    private fun preloadApps(onReady: (() -> Unit)? = null) {
        if (appsCache != null) { onReady?.invoke(); return }
        if (onReady != null) appsWaiters.add(onReady)
        if (appsLoading) return
        appsLoading = true
        Thread {
            val list = runCatching {
                val launcher = getSystemService(Context.LAUNCHER_APPS_SERVICE)
                    as LauncherApps
                val userManager = getSystemService(Context.USER_SERVICE)
                    as UserManager
                val myUser = android.os.Process.myUserHandle()
                val out = mutableListOf<CachedApp>()
                launcher.profiles.forEach { user ->
                    val serial = runCatching {
                        userManager.getSerialNumberForUser(user) }.getOrDefault(-1L)
                    val profileLabel = when {
                        user == myUser -> ""
                        launcher.getActivityList(null, user).isEmpty() -> ""
                        else -> {
                            val name = runCatching {
                                userManager.getUserName() }.getOrNull().orEmpty()
                            if (name.contains("work", true) ||
                                name.contains("kerja", true)) "Kerja" else "Ganda"
                        }
                    }
                    launcher.getActivityList(null, user)
                        .filter { it.componentName.packageName != packageName }
                        .forEach { info ->
                            out.add(CachedApp(
                                info.label.toString(),
                                info.componentName.packageName,
                                profileLabel,
                                info.componentName.flattenToString(),
                                serial))
                            runCatching {
                                synchronized(iconCache) {
                                    iconCache["${info.componentName.packageName}|$serial"] =
                                        info.getBadgedIcon(0)
                                }
                            }
                        }
                }
                out.distinctBy { it.cacheKey + it.component }
                    .sortedWith(compareBy({ it.label.lowercase() },
                        { it.profileLabel }))
            }.getOrElse {
                runCatching {
                    val intent = Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                    packageManager.queryIntentActivities(intent, 0)
                        .filter { it.activityInfo.packageName != packageName }
                        .distinctBy { it.activityInfo.packageName }
                        .map { CachedApp(it.loadLabel(packageManager).toString(),
                            it.activityInfo.packageName) }
                        .sortedBy { it.label.lowercase() }
                }.getOrDefault(emptyList())
            }
            mainHandler.post {
                appsCache = list; appsLoading = false
                val waiters = appsWaiters.toList(); appsWaiters.clear()
                waiters.forEach { runCatching { it() } }
            }
            list.forEach { app ->
                if (synchronized(iconCache) { iconCache[app.cacheKey] } == null)
                    runCatching {
                        val d = packageManager.getApplicationIcon(app.pkg)
                        synchronized(iconCache) { iconCache[app.cacheKey] = d }
                    }
            }
        }.start()
    }
    private fun cachedApps(): List<CachedApp> {
        if (appsCache == null) preloadApps()
        return appsCache ?: emptyList()
    }
    private fun appLabel(pkg: String): String =
        appsCache?.firstOrNull { it.pkg == pkg }?.displayLabel ?: try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) { pkg }

    // ---------- ikon aplikasi asli (cache, dimuat bertahap) ----------
    private fun cachedIcon(candidates: List<String>): Drawable? =
        synchronized(iconCache) { candidates.firstNotNullOfOrNull { iconCache[it] } }
    private fun appIconView(item: AppItem, size: Int): View =
        appIconViewPkg(item.label, item.packages, size, item.icon, item.color)
    private fun appIconViewCached(app: CachedApp, size: Int): View =
        appIconViewPkg(app.displayLabel, listOf(app.pkg), size,
            R.drawable.ic_grid, teal, app.cacheKey)
    /**
     * Ikon aplikasi asli dengan paket ikon, bentuk, dan ukuran pilihan
     * keluarga, plus angka badge notifikasi di pojok. Paket NestHome
     * memakai ikon vektor pastel sendiri; Monokrom membuat ikon abu-abu;
     * Lembut memudarkan warna. Bentuk bulat/squircle/kotak memotong ikon.
     */
    private fun appIconViewPkg(label: String, candidates: List<String>, size: Int,
                               fallbackIcon: Int, fallbackColor: Int,
                               cacheKey: String? = null): View {
        val scale = prefs.getFloat("icon_size", 1f).coerceIn(0.85f, 1.2f)
        val shown = (size * scale).toInt().coerceAtLeast(24)
        val box = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(shown), dp(shown))
            contentDescription = label
        }
        val pack = prefs.getString("icon_pack", "hp") ?: "hp"
        fun shaped(view: View): View {
            val radiusPct = Logic.iconCornerPercent(
                prefs.getString("icon_shape", "squircle") ?: "squircle")
            view.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) {
                    if (radiusPct >= 50) o.setOval(0, 0, v.width, v.height)
                    else o.setRoundRect(0, 0, v.width, v.height,
                        v.width * radiusPct / 100f)
                }
            }
            view.clipToOutline = true
            return view
        }
        fun addIcon(drawable: Drawable?) {
            box.removeAllViews()
            if (pack == "adaptif") {
                // Ikon adaptif: latar pastel mengikuti warna utama gaya,
                // aksen, dan wallpaper terang/gelap; ikon aplikasi tetap
                // asli di atasnya dengan bingkai senada tema.
                val palette = listOf(teal, gold,
                    settingColor("#C2487A"), settingColor("#2563A8"),
                    settingColor("#7C3AED"), settingColor("#0EA5A4"))
                val base = palette[Logic.adaptiveIconIndex(
                    candidates.firstOrNull() ?: label, styleDark, palette.size)]
                val frame = FrameLayout(this).apply {
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(if (styleDark) pastelStrong(base)
                                   else pastel(base),
                            if (wallpaperOn) pastel(gold) else bg))
                }
                if (drawable != null) frame.addView(ImageView(this).apply {
                    setImageDrawable(drawable)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }, FrameLayout.LayoutParams(
                    (shown * 0.78f).toInt(), (shown * 0.78f).toInt(),
                    Gravity.CENTER))
                else frame.addView(iconBadge(fallbackIcon, base, shown),
                    FrameLayout.LayoutParams(-1, -1))
                box.addView(shaped(frame), FrameLayout.LayoutParams(-1, -1))
            } else if (pack == "nesthome" || drawable == null) {
                box.addView(shaped(iconBadge(fallbackIcon, fallbackColor, shown)
                    .apply { if (drawable == null && pack != "nesthome") alpha = 0.55f }),
                    FrameLayout.LayoutParams(-1, -1))
            } else {
                box.addView(shaped(ImageView(this).apply {
                    setImageDrawable(drawable)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    if (pack == "monokrom") colorFilter =
                        ColorMatrixColorFilter(ColorMatrix().apply {
                            setSaturation(0f) })
                    if (pack == "lembut") alpha = 0.82f
                }), FrameLayout.LayoutParams(-1, -1))
            }
            addBadge(box, candidates)
        }
        val ready = if (cacheKey != null)
            synchronized(iconCache) { iconCache[cacheKey] }
            else cachedIcon(candidates)
        addIcon(ready)
        if (ready == null && pack != "nesthome") {
            Thread {
                val found = candidates.firstNotNullOfOrNull { pkg ->
                    runCatching { pkg to packageManager.getApplicationIcon(pkg) }
                        .getOrNull()
                }
                if (found != null) {
                    synchronized(iconCache) {
                        iconCache[cacheKey ?: found.first] = found.second
                        iconCache[found.first] = found.second
                    }
                    mainHandler.post { runCatching { addIcon(found.second) } }
                }
            }.start()
        }
        return box
    }
    private var cardTintIndex = 0
    private fun cardBox(): LinearLayout = LinearLayout(this).apply {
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
    private fun folderItems(key: String): List<AppItem> {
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
    /** Ilustrasi masjid garis emas seperti gambar acuan. */
    private fun mosqueArt(): View = object : View(this) {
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
    private fun mascotArt(size: Int = 104): View = object : View(this) {
        private val ray = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B"); strokeWidth = dp(6).toFloat()
            strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE
        }
        private val face = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD166")
        }
        private val cheek = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF9E9E")
        }
        private val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#27324D")
        }
        private val smile = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#27324D"); strokeWidth = dp(3).toFloat()
            strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE
        }
        private val star = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0EA5A4")
        }
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val cx = w / 2; val cy = h / 2; val r = minOf(w, h) * 0.30f
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                c.drawLine(cx + (r * 1.18f * kotlin.math.cos(a)).toFloat(),
                    cy + (r * 1.18f * kotlin.math.sin(a)).toFloat(),
                    cx + (r * 1.45f * kotlin.math.cos(a)).toFloat(),
                    cy + (r * 1.45f * kotlin.math.sin(a)).toFloat(), ray)
            }
            c.drawCircle(cx, cy, r, face)
            c.drawCircle(cx - r * 0.55f, cy + r * 0.28f, r * 0.20f, cheek)
            c.drawCircle(cx + r * 0.55f, cy + r * 0.28f, r * 0.20f, cheek)
            c.drawCircle(cx - r * 0.34f, cy - r * 0.12f, r * 0.09f, inkPaint)
            c.drawCircle(cx + r * 0.34f, cy - r * 0.12f, r * 0.09f, inkPaint)
            c.drawArc(RectF(cx - r * 0.38f, cy - r * 0.05f,
                cx + r * 0.38f, cy + r * 0.55f), 15f, 150f, false, smile)
            // Bintang kecil di sudut, karakter tambahan tanpa emoji.
            fun drawStar(x: Float, y: Float, rad: Float) {
                val path = Path()
                for (i in 0 until 10) {
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    val rr = if (i % 2 == 0) rad else rad * 0.45f
                    val px = x + (rr * kotlin.math.cos(a)).toFloat()
                    val py = y + (rr * kotlin.math.sin(a)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close(); c.drawPath(path, star)
            }
            drawStar(w * 0.14f, h * 0.16f, w * 0.07f)
            drawStar(w * 0.88f, h * 0.82f, w * 0.055f)
        }
    }.apply {
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size * 92 / 100))
        contentDescription = "Matahari ceria"
        if (prefs.getBoolean("animasi", true)) post {
            runCatching {
                ObjectAnimator.ofFloat(this, "translationY", 0f, -dp(6).toFloat()).apply {
                    duration = 1300; repeatMode = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE; start()
                }
                ObjectAnimator.ofFloat(this, "rotation", -3f, 3f).apply {
                    duration = 1300; repeatMode = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE; start()
                }
            }
        }
    }

    /**
     * Adegan Anak Ceria Animasi: banyak karakter vektor digambar sendiri
     * tanpa emoji — matahari melompat dan melambai, awan bergerak, bintang
     * berkelip, pelangi, kelinci melompat, burung terbang mengepak, kucing
     * menggerakkan ekor, bunga bergoyang. Ketuk adegan: matahari melompat
     * lebih tinggi. Gerakan mengikuti saklar Gerakan avatar; bila mati,
     * adegan diam. Animator berhenti saat layar diganti (tidak bocor,
     * tidak force close di HP kecil).
     */
    private fun kidsScene(screenIndex: Int = 0): View {
        val animate = prefs.getBoolean("animasi", true)
        return object : View(this) {
            private var phase = 0f
            private var jump = 0f
            private var animator: ValueAnimator? = null
            private fun paint(hex: String) = Paint(Paint.ANTI_ALIAS_FLAG)
                .apply { color = Color.parseColor(hex) }
            private fun stroke(hex: String, w: Float) = paint(hex).apply {
                style = Paint.Style.STROKE; strokeWidth = w
                strokeCap = Paint.Cap.ROUND
            }
            override fun onAttachedToWindow() {
                super.onAttachedToWindow()
                if (!animate || animator != null) return
                animator = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
                    duration = 6000; repeatCount = ValueAnimator.INFINITE
                    interpolator = android.view.animation.LinearInterpolator()
                    addUpdateListener { phase = it.animatedValue as Float; invalidate() }
                    start()
                }
            }
            override fun onDetachedFromWindow() {
                animator?.cancel(); animator = null
                super.onDetachedFromWindow()
            }
            init {
                contentDescription = when (screenIndex) {
                    1 -> "Roket dan bintang menyapa. Ketuk untuk melompat."
                    2 -> "Ikan dan laut menyapa. Ketuk untuk melompat."
                    else -> "Matahari, kelinci, burung, dan kucing " +
                        "menyapa. Ketuk untuk melompat."
                }
                isClickable = true
                setOnClickListener {
                    if (!animate) return@setOnClickListener
                    ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 650
                        addUpdateListener {
                            val t = it.animatedValue as Float
                            jump = kotlin.math.sin(t * Math.PI).toFloat()
                            invalidate()
                        }
                        start()
                    }
                    runCatching { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
                }
            }
            private fun star(c: Canvas, x: Float, y: Float, r: Float, hex: String) {
                val path = Path()
                for (i in 0 until 10) {
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    val rr = if (i % 2 == 0) r else r * 0.45f
                    val px = x + (rr * kotlin.math.cos(a)).toFloat()
                    val py = y + (rr * kotlin.math.sin(a)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close(); c.drawPath(path, paint(hex))
            }
            private fun cloud(c: Canvas, x: Float, y: Float, s: Float) {
                val white = paint("#FFFFFF")
                c.drawCircle(x, y, s * 0.55f, white)
                c.drawCircle(x + s * 0.55f, y + s * 0.12f, s * 0.42f, white)
                c.drawCircle(x - s * 0.55f, y + s * 0.14f, s * 0.40f, white)
                c.drawRoundRect(RectF(x - s * 0.9f, y, x + s * 0.95f, y + s * 0.5f),
                    s * 0.25f, s * 0.25f, white)
            }
            /** Screen 2 Anak Ceria: roket meluncur, bintang berkelip. */
            private fun drawRocketScene(c: Canvas, w: Float, h: Float,
                                        sin: Float, cos: Float) {
                val clip = Path().apply {
                    addRoundRect(RectF(0f, 0f, w, h), dp(30).toFloat(),
                        dp(30).toFloat(), Path.Direction.CW)
                }
                c.save(); c.clipPath(clip)
                c.drawRect(0f, 0f, w, h, paint("#1E1B4B"))
                c.drawRect(0f, h * 0.55f, w, h, paint("#312E81"))
                // Bintang berkelip di mana-mana.
                listOf(0.06f to 0.14f, 0.18f to 0.42f, 0.30f to 0.10f,
                    0.44f to 0.30f, 0.58f to 0.12f, 0.70f to 0.44f,
                    0.82f to 0.16f, 0.93f to 0.38f, 0.12f to 0.72f,
                    0.90f to 0.70f).forEachIndexed { i, (fx, fy) ->
                    val tw = 0.6f + 0.4f * kotlin.math.sin(
                        phase.toDouble() * 3 + i * 1.9).toFloat()
                    star(c, w * fx, h * fy, dp(8).toFloat() * tw,
                        if (i % 3 == 0) "#FDE68A" else "#FFFFFF")
                }
                // Bulan sabit tersenyum di kanan atas.
                val moonX = w * 0.86f; val moonY = h * 0.24f
                c.drawCircle(moonX, moonY, dp(24).toFloat(), paint("#FDE68A"))
                c.drawCircle(moonX + dp(13), moonY - dp(7),
                    dp(21).toFloat(), paint("#1E1B4B"))
                c.drawCircle(moonX - dp(9), moonY - dp(3),
                    dp(3).toFloat(), paint("#92400E"))
                c.drawArc(RectF(moonX - dp(16), moonY - dp(4),
                    moonX - dp(2), moonY + dp(10)), 20f, 130f, false,
                    stroke("#92400E", dp(2).toFloat()))
                // Planet cincin di kiri bawah.
                val plX = w * 0.16f; val plY = h * 0.78f
                c.drawCircle(plX, plY, dp(22).toFloat(), paint("#F472B6"))
                c.drawCircle(plX - dp(7), plY - dp(6),
                    dp(6).toFloat(), paint("#F9A8D4"))
                c.drawOval(RectF(plX - dp(40), plY - dp(9),
                    plX + dp(40), plY + dp(13)),
                    stroke("#FBBF24", dp(5).toFloat()))
                // Roket di tengah, bergoyang dan melompat saat diketuk.
                val rx = w * 0.50f + sin * dp(8)
                val ry = h * 0.52f + cos * dp(7) - jump * dp(30)
                c.save(); c.rotate(sin * 7f, rx, ry)
                // Api roket berkelip di bawah.
                val flame = 1f + 0.35f * kotlin.math.sin(
                    phase.toDouble() * 9).toFloat()
                val fire = Path().apply {
                    moveTo(rx - dp(13), ry + dp(42))
                    quadTo(rx, ry + dp(42) + dp(38) * flame,
                        rx + dp(13), ry + dp(42))
                    close()
                }
                c.drawPath(fire, paint("#F97316"))
                val fireIn = Path().apply {
                    moveTo(rx - dp(7), ry + dp(42))
                    quadTo(rx, ry + dp(42) + dp(24) * flame,
                        rx + dp(7), ry + dp(42))
                    close()
                }
                c.drawPath(fireIn, paint("#FDE68A"))
                // Sirip roket.
                listOf(-1, 1).forEach { side ->
                    val fin = Path().apply {
                        moveTo(rx + side * dp(17), ry + dp(12))
                        quadTo(rx + side * dp(38), ry + dp(34),
                            rx + side * dp(34), ry + dp(48))
                        lineTo(rx + side * dp(15), ry + dp(44)); close()
                    }
                    c.drawPath(fin, paint("#EF4444"))
                }
                // Badan roket.
                val body = Path().apply {
                    moveTo(rx, ry - dp(58))
                    quadTo(rx + dp(24), ry - dp(30), rx + dp(20), ry + dp(18))
                    lineTo(rx + dp(16), ry + dp(44))
                    lineTo(rx - dp(16), ry + dp(44))
                    lineTo(rx - dp(20), ry + dp(18))
                    quadTo(rx - dp(24), ry - dp(30), rx, ry - dp(58))
                    close()
                }
                c.drawPath(body, paint("#FFFFFF"))
                c.drawArc(RectF(rx - dp(20), ry - dp(58),
                    rx + dp(20), ry - dp(18)), 180f, 180f, true,
                    paint("#EF4444"))
                // Jendela roket dengan wajah lucu.
                c.drawCircle(rx, ry - dp(8), dp(14).toFloat(),
                    paint("#BAE6FD"))
                c.drawCircle(rx, ry - dp(8), dp(14).toFloat(),
                    stroke("#0EA5A4", dp(4).toFloat()))
                c.drawCircle(rx - dp(5), ry - dp(11),
                    dp(3).toFloat(), paint("#27324D"))
                c.drawCircle(rx + dp(5), ry - dp(11),
                    dp(3).toFloat(), paint("#27324D"))
                c.drawArc(RectF(rx - dp(6), ry - dp(11),
                    rx + dp(6), ry), 20f, 140f, false,
                    stroke("#27324D", dp(2).toFloat()))
                c.drawCircle(rx - dp(9), ry - dp(4),
                    dp(4).toFloat(), paint("#FF9E9E"))
                c.drawCircle(rx + dp(9), ry - dp(4),
                    dp(4).toFloat(), paint("#FF9E9E"))
                c.restore()
                // Awan kecil di bawah roket.
                cloud(c, w * 0.34f + sin * dp(6), h * 0.90f,
                    dp(20).toFloat())
                cloud(c, w * 0.68f - sin * dp(6), h * 0.93f,
                    dp(16).toFloat())
                c.restore()
                c.drawRoundRect(RectF(dp(1).toFloat(), dp(1).toFloat(),
                    w - dp(1), h - dp(1)), dp(30).toFloat(), dp(30).toFloat(),
                    stroke("#A5B4FC", dp(2).toFloat()))
            }
            /** Screen 3 Anak Ceria: ikan berenang, gelembung naik. */
            private fun drawSeaScene(c: Canvas, w: Float, h: Float,
                                     sin: Float, cos: Float) {
                val clip = Path().apply {
                    addRoundRect(RectF(0f, 0f, w, h), dp(30).toFloat(),
                        dp(30).toFloat(), Path.Direction.CW)
                }
                c.save(); c.clipPath(clip)
                c.drawRect(0f, 0f, w, h, paint("#7DD3FC"))
                c.drawRect(0f, h * 0.45f, w, h, paint("#38BDF8"))
                c.drawRect(0f, h * 0.75f, w, h, paint("#0284C7"))
                // Sinar matahari menembus air.
                listOf(0.18f, 0.42f, 0.66f, 0.88f).forEach { fx ->
                    val ray = Path().apply {
                        moveTo(w * fx, 0f); lineTo(w * fx + dp(16), 0f)
                        lineTo(w * fx - dp(8), h * 0.62f)
                        lineTo(w * fx - dp(26), h * 0.62f); close()
                    }
                    c.drawPath(ray, paint("#E0F2FE").apply { alpha = 90 })
                }
                // Ombak permukaan bergerak.
                val wave = Path().apply {
                    moveTo(0f, h * 0.10f)
                    var x = 0f
                    while (x < w) {
                        quadTo(x + dp(18),
                            h * 0.10f + sin * dp(5) - dp(7),
                            x + dp(36), h * 0.10f)
                        x += dp(36)
                    }
                    lineTo(w, 0f); lineTo(0f, 0f); close()
                }
                c.drawPath(wave, paint("#E0F2FE"))
                // Gelembung naik berputar.
                listOf(0.14f, 0.30f, 0.62f, 0.80f, 0.92f)
                    .forEachIndexed { i, fx ->
                    val rise = ((phase / (2 * Math.PI).toFloat()) +
                        i * 0.23f) % 1f
                    val by = h * (0.95f - rise * 0.75f)
                    val bx = w * fx + kotlin.math.sin(
                        phase.toDouble() * 3 + i).toFloat() * dp(6)
                    c.drawCircle(bx, by, dp(5 + i % 3 * 2).toFloat(),
                        stroke("#FFFFFF", dp(2).toFloat()))
                }
                // Ikan besar lucu berenang di tengah, ekor bergoyang.
                val fishX = w * 0.48f + sin * dp(18)
                val fishY = h * 0.50f + cos * dp(8) - jump * dp(26)
                val tailWag = kotlin.math.sin(phase.toDouble() * 6).toFloat()
                val tail = Path().apply {
                    moveTo(fishX - dp(34), fishY)
                    lineTo(fishX - dp(62), fishY - dp(24) + tailWag * dp(10))
                    lineTo(fishX - dp(56), fishY)
                    lineTo(fishX - dp(62), fishY + dp(24) + tailWag * dp(10))
                    close()
                }
                c.drawPath(tail, paint("#F97316"))
                c.drawOval(RectF(fishX - dp(42), fishY - dp(27),
                    fishX + dp(44), fishY + dp(27)), paint("#FB923C"))
                // Garis belang ikan.
                listOf(-16, 2, 20).forEach { off ->
                    c.drawArc(RectF(fishX + dp(off) - dp(12),
                        fishY - dp(26), fishX + dp(off) + dp(12),
                        fishY + dp(26)), -70f, 140f, false,
                        stroke("#FFFFFF", dp(6).toFloat()))
                }
                // Sirip atas dan samping mengepak.
                val finTop = Path().apply {
                    moveTo(fishX - dp(8), fishY - dp(24))
                    quadTo(fishX + dp(6), fishY - dp(44),
                        fishX + dp(20), fishY - dp(22)); close()
                }
                c.drawPath(finTop, paint("#F97316"))
                val finSide = Path().apply {
                    moveTo(fishX + dp(2), fishY + dp(8))
                    quadTo(fishX - dp(14),
                        fishY + dp(26) + tailWag * dp(6),
                        fishX + dp(16), fishY + dp(20)); close()
                }
                c.drawPath(finSide, paint("#EA580C"))
                c.drawCircle(fishX + dp(28), fishY - dp(8),
                    dp(6).toFloat(), paint("#FFFFFF"))
                c.drawCircle(fishX + dp(30), fishY - dp(8),
                    dp(3).toFloat(), paint("#27324D"))
                c.drawArc(RectF(fishX + dp(26), fishY - dp(2),
                    fishX + dp(42), fishY + dp(12)), 20f, 120f, false,
                    stroke("#9A3412", dp(3).toFloat()))
                c.drawCircle(fishX + dp(20), fishY + dp(4),
                    dp(5).toFloat(), paint("#FF9E9E"))
                // Ikan kecil teman berenang berlawanan.
                val smX = w * 0.82f - sin * dp(14)
                val smY = h * 0.28f + cos * dp(5)
                val smTail = Path().apply {
                    moveTo(smX + dp(18), smY)
                    lineTo(smX + dp(34), smY - dp(13))
                    lineTo(smX + dp(34), smY + dp(13)); close()
                }
                c.drawPath(smTail, paint("#0EA5A4"))
                c.drawOval(RectF(smX - dp(24), smY - dp(15),
                    smX + dp(22), smY + dp(15)), paint("#2DD4BF"))
                c.drawCircle(smX - dp(13), smY - dp(4),
                    dp(3).toFloat(), paint("#27324D"))
                // Rumput laut bergoyang dan karang di dasar.
                listOf(0.08f, 0.20f, 0.70f, 0.88f).forEachIndexed { i, fx ->
                    val sway = sin * dp(8) * (if (i % 2 == 0) 1 else -1)
                    val weed = Path().apply {
                        moveTo(w * fx, h)
                        quadTo(w * fx + sway, h * 0.82f,
                            w * fx - sway, h * 0.68f)
                    }
                    c.drawPath(weed, stroke("#16A34A", dp(7).toFloat()))
                }
                listOf(0.34f, 0.56f).forEach { fx ->
                    c.drawCircle(w * fx, h * 0.97f, dp(16).toFloat(),
                        paint("#F472B6"))
                    c.drawCircle(w * fx + dp(18), h * 0.99f,
                        dp(12).toFloat(), paint("#FB7185"))
                    c.drawCircle(w * fx - dp(16), h * 0.99f,
                        dp(11).toFloat(), paint("#F9A8D4"))
                }
                // Bintang laut di dasar.
                star(c, w * 0.46f, h * 0.92f, dp(13).toFloat(), "#FBBF24")
                c.restore()
                c.drawRoundRect(RectF(dp(1).toFloat(), dp(1).toFloat(),
                    w - dp(1), h - dp(1)), dp(30).toFloat(), dp(30).toFloat(),
                    stroke("#BAE6FD", dp(2).toFloat()))
            }
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val h = height.toFloat()
                if (w <= 0f || h <= 0f) return
                val sin = kotlin.math.sin(phase.toDouble()).toFloat()
                val cos = kotlin.math.cos(phase.toDouble()).toFloat()
                if (screenIndex == 1) {
                    drawRocketScene(c, w, h, sin, cos); return
                }
                if (screenIndex >= 2) {
                    drawSeaScene(c, w, h, sin, cos); return
                }
                // Langit membulat senada kartu anak.
                val clip = Path().apply {
                    addRoundRect(RectF(0f, 0f, w, h), dp(30).toFloat(),
                        dp(30).toFloat(), Path.Direction.CW)
                }
                c.save(); c.clipPath(clip)
                c.drawRect(0f, 0f, w, h, paint("#BDEBFF"))
                // Pelangi di kanan atas.
                listOf("#F87171", "#FBBF24", "#34D399", "#38BDF8").forEachIndexed { i, hex ->
                    val r = w * (0.34f - i * 0.035f)
                    c.drawArc(RectF(w * 0.98f - r, h * 0.72f - r, w * 0.98f + r,
                        h * 0.72f + r), 180f, 90f, false,
                        stroke(hex, dp(7).toFloat()))
                }
                // Bintang berkelip.
                listOf(0.08f to 0.16f, 0.30f to 0.10f, 0.52f to 0.18f,
                    0.70f to 0.08f, 0.90f to 0.20f).forEachIndexed { i, (fx, fy) ->
                    val tw = 0.65f + 0.35f *
                        kotlin.math.sin(phase.toDouble() * 3 + i * 1.7).toFloat()
                    star(c, w * fx, h * fy, dp(9).toFloat() * tw,
                        if (i % 2 == 0) "#F59E0B" else "#0EA5A4")
                }
                // Awan bergerak pelan melintasi langit.
                val drift = ((phase / (2 * Math.PI).toFloat()) * w * 1.3f) % (w * 1.3f)
                cloud(c, drift - w * 0.15f, h * 0.20f, dp(26).toFloat())
                cloud(c, w * 0.78f - drift * 0.35f, h * 0.34f, dp(19).toFloat())
                // Bukit hijau dua lapis.
                c.drawCircle(w * 0.18f, h * 1.22f, w * 0.42f, paint("#86EFAC"))
                c.drawCircle(w * 0.85f, h * 1.26f, w * 0.46f, paint("#4ADE80"))
                c.drawRect(0f, h * 0.86f, w, h, paint("#4ADE80"))
                // Matahari melompat dan melambai di kiri.
                val sunX = w * 0.17f
                val sunY = h * 0.40f - kotlin.math.abs(sin) * dp(10) - jump * dp(26)
                val sunR = dp(30).toFloat()
                val rayPaint = stroke("#F59E0B", dp(6).toFloat())
                for (i in 0 until 8) {
                    val a = phase * 0.25 + i * Math.PI / 4
                    c.drawLine(sunX + (sunR * 1.18f * kotlin.math.cos(a)).toFloat(),
                        sunY + (sunR * 1.18f * kotlin.math.sin(a)).toFloat(),
                        sunX + (sunR * 1.48f * kotlin.math.cos(a)).toFloat(),
                        sunY + (sunR * 1.48f * kotlin.math.sin(a)).toFloat(), rayPaint)
                }
                // Tangan melambai.
                val wave = kotlin.math.sin(phase.toDouble() * 4).toFloat()
                c.drawLine(sunX + sunR * 0.85f, sunY + sunR * 0.25f,
                    sunX + sunR * 1.45f, sunY - sunR * (0.35f + wave * 0.22f),
                    stroke("#F59E0B", dp(7).toFloat()))
                c.drawCircle(sunX + sunR * 1.48f,
                    sunY - sunR * (0.38f + wave * 0.22f), dp(7).toFloat(),
                    paint("#FFD166"))
                c.drawCircle(sunX, sunY, sunR, paint("#FFD166"))
                c.drawCircle(sunX - sunR * 0.55f, sunY + sunR * 0.28f,
                    sunR * 0.20f, paint("#FF9E9E"))
                c.drawCircle(sunX + sunR * 0.55f, sunY + sunR * 0.28f,
                    sunR * 0.20f, paint("#FF9E9E"))
                c.drawCircle(sunX - sunR * 0.34f, sunY - sunR * 0.12f,
                    sunR * 0.09f, paint("#27324D"))
                c.drawCircle(sunX + sunR * 0.34f, sunY - sunR * 0.12f,
                    sunR * 0.09f, paint("#27324D"))
                c.drawArc(RectF(sunX - sunR * 0.38f, sunY - sunR * 0.05f,
                    sunX + sunR * 0.38f, sunY + sunR * 0.55f), 15f, 150f, false,
                    stroke("#27324D", dp(3).toFloat()))
                // Burung terbang mengepak di tengah atas.
                val birdX = w * 0.50f + sin * dp(16)
                val birdY = h * 0.26f + cos * dp(6)
                val flap = kotlin.math.sin(phase.toDouble() * 6).toFloat()
                c.drawOval(RectF(birdX - dp(20), birdY - dp(13),
                    birdX + dp(20), birdY + dp(13)), paint("#38BDF8"))
                c.drawCircle(birdX + dp(18), birdY - dp(10), dp(11).toFloat(),
                    paint("#38BDF8"))
                val beak = Path().apply {
                    moveTo(birdX + dp(27), birdY - dp(12))
                    lineTo(birdX + dp(40), birdY - dp(7))
                    lineTo(birdX + dp(27), birdY - dp(3)); close()
                }
                c.drawPath(beak, paint("#F59E0B"))
                c.drawCircle(birdX + dp(21), birdY - dp(13), dp(3).toFloat(),
                    paint("#27324D"))
                val wing = Path().apply {
                    moveTo(birdX - dp(4), birdY)
                    quadTo(birdX - dp(22),
                        birdY - dp(26) - flap * dp(12),
                        birdX - dp(34), birdY - dp(4) - flap * dp(8))
                    quadTo(birdX - dp(16), birdY + dp(6),
                        birdX - dp(4), birdY)
                    close()
                }
                c.drawPath(wing, paint("#0284C7"))
                // Kelinci melompat di tengah bawah, telinga bergoyang.
                val rabX = w * 0.46f
                val rabY = h * 0.80f - kotlin.math.abs(
                    kotlin.math.sin(phase.toDouble() * 2)).toFloat() * dp(12)
                val earSway = sin * dp(5)
                listOf(-9, 9).forEach { off ->
                    c.save(); c.rotate(earSway / dp(1) * 0.6f,
                        rabX + dp(off), rabY - dp(24))
                    c.drawOval(RectF(rabX + dp(off) - dp(7), rabY - dp(58),
                        rabX + dp(off) + dp(7), rabY - dp(22)), paint("#FFFFFF"))
                    c.drawOval(RectF(rabX + dp(off) - dp(4), rabY - dp(52),
                        rabX + dp(off) + dp(4), rabY - dp(27)), paint("#F9A8D4"))
                    c.restore()
                }
                c.drawOval(RectF(rabX - dp(24), rabY - dp(8),
                    rabX + dp(24), rabY + dp(26)), paint("#FFFFFF"))
                c.drawCircle(rabX, rabY - dp(16), dp(19).toFloat(), paint("#FFFFFF"))
                c.drawCircle(rabX - dp(7), rabY - dp(19), dp(3).toFloat(),
                    paint("#27324D"))
                c.drawCircle(rabX + dp(7), rabY - dp(19), dp(3).toFloat(),
                    paint("#27324D"))
                c.drawCircle(rabX, rabY - dp(13), dp(3).toFloat(), paint("#F472B6"))
                c.drawArc(RectF(rabX - dp(7), rabY - dp(16),
                    rabX + dp(7), rabY - dp(4)), 20f, 140f, false,
                    stroke("#27324D", dp(2).toFloat()))
                c.drawOval(RectF(rabX - dp(26), rabY + dp(20),
                    rabX - dp(4), rabY + dp(30)), paint("#FFFFFF"))
                c.drawOval(RectF(rabX + dp(4), rabY + dp(20),
                    rabX + dp(26), rabY + dp(30)), paint("#FFFFFF"))
                // Kucing duduk di kanan, ekor bergoyang.
                val catX = w * 0.80f; val catY = h * 0.82f
                val tail = kotlin.math.sin(phase.toDouble() * 3).toFloat()
                val tailPath = Path().apply {
                    moveTo(catX + dp(20), catY + dp(16))
                    quadTo(catX + dp(44), catY + dp(10),
                        catX + dp(40) + tail * dp(8), catY - dp(22))
                }
                c.drawPath(tailPath, stroke("#F59E0B", dp(8).toFloat()))
                c.drawOval(RectF(catX - dp(23), catY - dp(6),
                    catX + dp(23), catY + dp(28)), paint("#FBBF24"))
                listOf(-14, 14).forEach { off ->
                    val ear = Path().apply {
                        moveTo(catX + dp(off) - dp(9), catY - dp(30))
                        lineTo(catX + dp(off), catY - dp(50))
                        lineTo(catX + dp(off) + dp(9), catY - dp(30)); close()
                    }
                    c.drawPath(ear, paint("#FBBF24"))
                }
                c.drawCircle(catX, catY - dp(18), dp(20).toFloat(), paint("#FBBF24"))
                c.drawCircle(catX - dp(7), catY - dp(21), dp(3).toFloat(),
                    paint("#27324D"))
                c.drawCircle(catX + dp(7), catY - dp(21), dp(3).toFloat(),
                    paint("#27324D"))
                c.drawCircle(catX, catY - dp(15), dp(3).toFloat(), paint("#F472B6"))
                c.drawArc(RectF(catX - dp(7), catY - dp(18),
                    catX + dp(7), catY - dp(6)), 20f, 140f, false,
                    stroke("#27324D", dp(2).toFloat()))
                // Bunga bergoyang di rumput.
                listOf(0.08f, 0.30f, 0.62f, 0.93f).forEachIndexed { i, fx ->
                    val fxPx = w * fx + sin * dp(3) * (if (i % 2 == 0) 1 else -1)
                    val fyPx = h * 0.93f
                    c.drawLine(w * fx, h, fxPx, fyPx, stroke("#16A34A", dp(3).toFloat()))
                    val petal = listOf("#F472B6", "#F59E0B", "#A78BFA", "#F87171")[i]
                    for (k in 0 until 5) {
                        val a = k * 2 * Math.PI / 5
                        c.drawCircle(fxPx + (dp(6) * kotlin.math.cos(a)).toFloat(),
                            fyPx + (dp(6) * kotlin.math.sin(a)).toFloat(),
                            dp(5).toFloat(), paint(petal))
                    }
                    c.drawCircle(fxPx, fyPx, dp(4).toFloat(), paint("#FFD166"))
                }
                c.restore()
                // Garis tepi lembut.
                c.drawRoundRect(RectF(dp(1).toFloat(), dp(1).toFloat(),
                    w - dp(1), h - dp(1)), dp(30).toFloat(), dp(30).toFloat(),
                    stroke("#FDE68A", dp(2).toFloat()))
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(168))
                .apply { topMargin = dp(10) }
            elevation = dp(3).toFloat()
        }
    }

    // ---------- avatar bawaan 50 hasil generate, multi gender dan umur ----------
    private val avatarRes = listOf(
        R.drawable.avatar_1_bapak_peci, R.drawable.avatar_2_ibu_hijab,
        R.drawable.avatar_3_bapak_kacamata, R.drawable.avatar_4_ibu_sanggul,
        R.drawable.avatar_5_petani, R.drawable.avatar_6_pedagang,
        R.drawable.avatar_7_guru, R.drawable.avatar_8_mahasiswi,
        R.drawable.avatar_9_anak_sekolah, R.drawable.avatar_10_kantoran,
        R.drawable.avatar_11_kakek_kacamata, R.drawable.avatar_12_nenek_sanggul,
        R.drawable.avatar_13_bapak_kumis, R.drawable.avatar_14_ibu_rambut_ikal,
        R.drawable.avatar_15_pemuda, R.drawable.avatar_16_pemudi,
        R.drawable.avatar_17_remaja_putra, R.drawable.avatar_18_remaja_putri,
        R.drawable.avatar_19_anak_putra, R.drawable.avatar_20_anak_putri,
        R.drawable.avatar_21_dokter_putra, R.drawable.avatar_22_dokter_putri,
        R.drawable.avatar_23_guru_putra, R.drawable.avatar_24_guru_putri,
        R.drawable.avatar_25_petani_putra, R.drawable.avatar_26_petani_putri,
        R.drawable.avatar_27_pedagang_putra, R.drawable.avatar_28_pedagang_putri,
        R.drawable.avatar_29_kantoran_putra, R.drawable.avatar_30_kantoran_putri,
        R.drawable.avatar_31_mahasiswa_putra, R.drawable.avatar_32_mahasiswa_putri,
        R.drawable.avatar_33_siswa_putra, R.drawable.avatar_34_siswa_putri,
        R.drawable.avatar_35_atlet_putra, R.drawable.avatar_36_atlet_putri,
        R.drawable.avatar_37_koki_putra, R.drawable.avatar_38_koki_putri,
        R.drawable.avatar_39_sopir_putra, R.drawable.avatar_40_sopir_putri,
        R.drawable.avatar_41_kakek_peci, R.drawable.avatar_42_nenek_kerudung,
        R.drawable.avatar_43_ayah_muda, R.drawable.avatar_44_ibu_muda,
        R.drawable.avatar_45_bapak_berjenggot,
        R.drawable.avatar_46_ibu_berhijab_kacamata,
        R.drawable.avatar_47_anak_keriting, R.drawable.avatar_48_anak_bob,
        R.drawable.avatar_49_balita_putra, R.drawable.avatar_50_balita_putri)
    // ---------- 50 ilustrasi kepala Beranda di kanan jam ----------
    private val ilustrasiRes = listOf(
        R.drawable.ilustrasi_01_masjid_kubah_emas,
        R.drawable.ilustrasi_02_rumah_matahari,
        R.drawable.ilustrasi_03_sawah_terasering,
        R.drawable.ilustrasi_04_gunung_terbit,
        R.drawable.ilustrasi_05_pantai_kelapa,
        R.drawable.ilustrasi_06_kota,
        R.drawable.ilustrasi_07_anak_layang,
        R.drawable.ilustrasi_08_keluarga_rumah,
        R.drawable.ilustrasi_09_kucing_oranye,
        R.drawable.ilustrasi_10_bunga_matahari,
        R.drawable.ilustrasi_11_masjid_senja,
        R.drawable.ilustrasi_12_desa_jalan,
        R.drawable.ilustrasi_13_jembatan_sungai,
        R.drawable.ilustrasi_14_gunung_berapi,
        R.drawable.ilustrasi_15_mercusuar,
        R.drawable.ilustrasi_16_kereta_desa,
        R.drawable.ilustrasi_17_anak_membaca,
        R.drawable.ilustrasi_18_kakek_nenek_cucu,
        R.drawable.ilustrasi_19_kelinci_putih,
        R.drawable.ilustrasi_20_tulip,
        R.drawable.ilustrasi_21_masjid_malam,
        R.drawable.ilustrasi_22_peternakan,
        R.drawable.ilustrasi_23_air_terjun,
        R.drawable.ilustrasi_24_gurun_kaktus,
        R.drawable.ilustrasi_25_perahu_nelayan,
        R.drawable.ilustrasi_26_balon_udara,
        R.drawable.ilustrasi_27_anak_sepak_bola,
        R.drawable.ilustrasi_28_ibu_anak_memasak,
        R.drawable.ilustrasi_29_panda_bambu,
        R.drawable.ilustrasi_30_mawar,
        R.drawable.ilustrasi_31_kakbah,
        R.drawable.ilustrasi_32_rumah_pohon,
        R.drawable.ilustrasi_33_hutan_bambu,
        R.drawable.ilustrasi_34_pondok_salju,
        R.drawable.ilustrasi_35_ikan_karang,
        R.drawable.ilustrasi_36_sepeda_bunga,
        R.drawable.ilustrasi_37_anak_layang_pelangi,
        R.drawable.ilustrasi_38_ayah_anak_memancing,
        R.drawable.ilustrasi_39_burung_hantu,
        R.drawable.ilustrasi_40_sakura,
        R.drawable.ilustrasi_41_roket,
        R.drawable.ilustrasi_42_gajah,
        R.drawable.ilustrasi_43_jerapah,
        R.drawable.ilustrasi_44_kupu_kupu,
        R.drawable.ilustrasi_45_pelangi,
        R.drawable.ilustrasi_46_kopi_buku,
        R.drawable.ilustrasi_47_gitar,
        R.drawable.ilustrasi_48_pesawat,
        R.drawable.ilustrasi_49_kura_kura,
        R.drawable.ilustrasi_50_matahari_bulan)
    /** -1 tanpa ilustrasi, -2 garis emas bawaan, 0..49 gambar pilihan. */
    private fun ilustrasiIndex(): Int =
        prefs.getInt("ilustrasi_${prof.id}", -2).coerceIn(-2, ilustrasiRes.size - 1)
    private fun ilustrasiView(index: Int, w: Int = 104, h: Int = 96): View =
        if (index in ilustrasiRes.indices) ImageView(this).apply {
            setImageResource(ilustrasiRes[index])
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(card, 18)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) =
                    o.setRoundRect(0, 0, v.width, v.height, dp(18).toFloat())
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(dp(w), dp(h))
            contentDescription = "Ilustrasi ${Logic.illustrationLabel(index)}"
        } else mosqueArt()
    private val avatarNames get() = Logic.avatars.map { it.name }
    /** Avatar tersimpan per profil; pilihan lama jadi cadangan awal. */
    private fun avatarIndex(): Int {
        val key = "avatar_${prof.id}"
        val saved = if (prefs.contains(key)) prefs.getInt(key, prof.avatar)
            else prefs.getInt("avatar", prof.avatar)
        return saved.coerceIn(0, avatarRes.size - 1)
    }
    private fun avatarView(size: Int, animate: Boolean): ImageView =
        ImageView(this).apply {
            setImageResource(avatarRes[avatarIndex()])
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(goldSoft)
                setStroke(dp(3), gold)
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) =
                    o.setOval(0, 0, v.width, v.height)
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
            contentDescription = "Avatar ${avatarNames[avatarIndex()]}"
            if (animate && prefs.getBoolean("animasi", true) &&
                !prefs.getBoolean("hemat_baterai", false)) {
                post {
                    runCatching {
                        ObjectAnimator.ofFloat(this, "translationY", 0f, -dp(4).toFloat()).apply {
                            duration = 1600; repeatMode = ValueAnimator.REVERSE
                            repeatCount = ValueAnimator.INFINITE; start()
                        }
                        ObjectAnimator.ofFloat(this, "scaleX", 1f, 1.03f).apply {
                            duration = 1600; repeatMode = ValueAnimator.REVERSE
                            repeatCount = ValueAnimator.INFINITE; start()
                        }
                        ObjectAnimator.ofFloat(this, "scaleY", 1f, 1.03f).apply {
                            duration = 1600; repeatMode = ValueAnimator.REVERSE
                            repeatCount = ValueAnimator.INFINITE; start()
                        }
                    }
                }
            }
        }

    // ---------- aplikasi depan per profil ----------
    private fun frontApps(): List<AppItem> {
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
    private fun frontSub(label: String) = when (label) {
        "Telepon" -> "Telepon keluarga"; "WhatsApp", "WA Bisnis" -> "Chat keluarga"
        "Qiblatku" -> "Arah kiblat"; "Taspen" -> "Info pensiun"
        "Kamera" -> "Ambil foto"; "Foto" -> "Lihat foto"
        else -> "Ketuk untuk membuka"
    }

    // ---------- widget Beranda ----------
    private fun widgetsOn(): List<String> {
        val saved = prefs.getString("widgets_on_${prof.id}", null)
        return if (saved == null) Logic.defaultWidgets(prof.id)
        else saved.split(",").filter { it.isNotBlank() }
    }
    private fun widgetOrder(): List<String> = Logic.widgetOrder(
        (prefs.getString("widgets_order", "") ?: "").split(",").filter { it.isNotBlank() })
    /** Lebar widget tersimpan per profil; kunci lama global jadi cadangan. */
    private fun widgetFull(id: String): Boolean {
        val def = Logic.widgets.first { it.id == id }
        val key = "widget_full_${prof.id}_$id"
        return if (prefs.contains(key)) prefs.getBoolean(key, def.full)
        else prefs.getBoolean("widget_full_$id", def.full)
    }
    /** Tinggi widget Pendek/Sedang/Tinggi (0/1/2), tersimpan per profil. */
    private fun widgetHeight(id: String): Int =
        prefs.getInt("widget_height_${prof.id}_$id", 1).coerceIn(0, 2)
    private fun saveWidgetSize(id: String, full: Boolean, level: Int) {
        prefs.edit()
            .putBoolean("widget_full_${prof.id}_$id", full)
            .putInt("widget_height_${prof.id}_$id", level.coerceIn(0, 2))
            .apply()
    }
    private fun editTextWidget(key: String, title: String, hint: String) {
        val input = themedInput(hint).apply {
            setText(prefs.getString(key, "") ?: "")
            setSelection(text.length)
        }
        showDialog(title, "Tulis di bawah ini, lalu ketuk Simpan.", input, "Simpan", {
            prefs.edit().putString(key, input.text.toString().trim()).apply()
            restoreScrollOnce = true; showHome(); true
        })
    }


    // ---------- posisi folder: tekan lama, seret, lepaskan ----------
    /** Semua folder profil ini; urutannya bisa diatur drag and drop. */
    private fun allFolderKeys(): List<String> =
        (listOf("sering") + prof.folders + listOf("keluarga")).distinct()
    private fun orderedFolderKeys(): List<String> = Logic.folderOrder(
        allFolderKeys(),
        (prefs.getString("folder_pos_${prof.id}", "") ?: "")
            .split(",").filter { it.isNotBlank() })
    private fun saveFolderOrder(keys: List<String>) {
        prefs.edit().putString("folder_pos_${prof.id}", keys.joinToString(",")).apply()
    }
    /** Beranda hanya menampilkan sebagian folder; simpan ke urutan penuh. */
    private fun saveFolderSubsetOrder(subset: List<String>) {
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
    private inner class ReorderGrid(
        private val columns: Int,
        private val gap: Int,
        private val onOrder: (List<String>) -> Unit,
        private val onEditChanged: (Boolean) -> Unit,
        private val spanFull: (String) -> Boolean = { false },
        private val onDelete: ((String) -> Unit)? = null,
        // Beranda: blok setengah yang benar-benar tidak punya pasangan
        // direntangkan selebar layar, bukan dipaksa di tengah.
        private val stretchAlone: Boolean = false,
        // Resize widget: pegangan pojok kanan bawah, seret untuk mengubah
        // lebar Setengah/Penuh dan tinggi Pendek/Sedang/Tinggi.
        private val onResize: ((String, Boolean, Int) -> Unit)? = null,
        private val sizeOf: ((String) -> Pair<Boolean, Int>?)? = null,
        private val minHeightDp: ((String) -> Int)? = null,
        // Pindah blok antar screen Beranda dari lencana Screen di mode edit.
        private val onPageCycle: ((String) -> Unit)? = null,
        private val pageOf: ((String) -> Int)? = null,
        // Screen samping general: grid tepat setinggi ruang yang tersedia,
        // tanpa gulir vertikal. Baris dibagi proporsional supaya isi pas
        // satu layar, tidak jatuh ke bawah dan tidak menyisakan ruang
        // kosong besar. Profil orang tua tidak memakai ini.
        private val fitHeight: Boolean = false
    ) : ViewGroup(this@MainActivity) {
        var editMode = false
            private set
        private val order = mutableListOf<View>()
        private val slots = mutableMapOf<View, Rect>()
        private var downX = 0f; private var downY = 0f
        private var lastY = 0f
        private var downChild: View? = null
        private var pendingChild: View? = null
        private var dragChild: View? = null
        private var deleteChild: View? = null
        private var pageChild: View? = null
        private var resizeChild: View? = null
        private var resizeStart: Pair<Boolean, Int> = false to 1
        private var resizeNow: Pair<Boolean, Int> = false to 1
        // Ukuran pratinjau selama pegangan resize diseret; disimpan saat
        // dilepaskan, pasangan setengah tetap sama tinggi.
        private val previewSize = mutableMapOf<String, Pair<Boolean, Int>>()
        private val wiggle = mutableListOf<ObjectAnimator>()
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private val longPress = Runnable {
            val child = downChild ?: return@Runnable
            pendingChild = child
            runCatching {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            enterEdit()
        }

        override fun addView(child: View) {
            super.addView(child); order.add(child)
        }
        fun keys(): List<String> = order.map { it.tag as String }

        private fun colWidth(width: Int) =
            (width - gap * (columns - 1)).coerceAtLeast(0) / columns

        private fun spanOf(child: View): Int {
            val key = child.tag as? String ?: ""
            val full = previewSize[key]?.first ?: spanFull(key)
            return if (columns > 1 && full) columns else 1
        }
        private fun minHeightOf(child: View): Int {
            val key = child.tag as? String ?: ""
            val level = previewSize[key]?.second
            return if (level != null) dp(Logic.widgetHeightDp(level))
            else dp(minHeightDp?.invoke(key) ?: 0)
        }

        /**
         * Lebar efektif tiap blok: blok penuh selebar layar; blok
         * setengah berpasangan kanan-kiri dengan setengah lain (dicari
         * sesudahnya bila berikutnya blok penuh, mis. widget Kalender
         * 2x2 tidak lagi dipaksa di tengah sendirian); setengah yang
         * benar-benar sendirian direntangkan selebar layar di Beranda.
         */
        private fun effectiveSpans(): List<Int> {
            val spans = order.map { spanOf(it) }
            if (!stretchAlone || columns != 2) return spans
            val rows = Logic.homeRows(spans, columns)
            val effective = spans.toMutableList()
            rows.forEach { row ->
                if (row.size == 1 && spans[row[0]] < columns)
                    effective[row[0]] = columns
            }
            return effective
        }

        /**
         * Posisi tiap urutan; blok mengalir rapat dari atas, jarak antar
         * baris tetap sebesar gap, tidak ada ruang kosong besar. Bila
         * targetHeight diberikan (screen samping general), tinggi baris
         * dibagi proporsional dari tinggi alaminya dan jumlahnya tepat
         * targetHeight: isi pas satu layar, tidak perlu gulir vertikal,
         * blok tidak jatuh dan sisa layar tidak kosong besar.
         */
        private fun computeSlots(width: Int,
                                 targetHeight: Int? = null): List<Rect> {
            val colW = colWidth(width)
            val spans = order.map { spanOf(it) }
            val effective = effectiveSpans()
            val rows = Logic.homeRows(spans, columns)
            val natural = rows.map { rowIdx ->
                rowIdx.maxOf { order[it].measuredHeight }.coerceAtLeast(1)
            }
            val rowHeights = if (targetHeight == null || rows.isEmpty()) {
                natural
            } else {
                val available = (targetHeight - gap * (rows.size - 1))
                    .coerceAtLeast(rows.size)
                val total = natural.sum().coerceAtLeast(1)
                val exact = natural.map {
                    available.toDouble() * it / total
                }
                val heights = exact.map { it.toInt().coerceAtLeast(1) }
                    .toMutableList()
                var remainder = available - heights.sum()
                val byFraction = exact.indices.sortedByDescending {
                    exact[it] - exact[it].toInt()
                }
                var cursor = 0
                while (remainder > 0 && byFraction.isNotEmpty()) {
                    heights[byFraction[cursor % byFraction.size]]++
                    remainder--; cursor++
                }
                while (remainder < 0) {
                    val idx = heights.indices.maxByOrNull { heights[it] }
                        ?: break
                    if (heights[idx] <= 1) break
                    heights[idx]--; remainder++
                }
                heights
            }
            val result = arrayOfNulls<Rect>(order.size)
            var y = 0
            rows.forEachIndexed { rowNumber, rowIdx ->
                val rowH = rowHeights[rowNumber]
                var x = 0
                rowIdx.forEach { idx ->
                    val span = effective[idx]
                    val w = span * colW + (span - 1) * gap
                    result[idx] = Rect(x, y, x + w, y + rowH); x += w + gap
                }
                y += rowH + gap
            }
            return result.map { it ?: Rect() }
        }

        override fun onMeasure(wSpec: Int, hSpec: Int) {
            val width = MeasureSpec.getSize(wSpec)
            val colW = colWidth(width)
            val effective = effectiveSpans()
            order.forEachIndexed { i, child ->
                val w = effective[i] * colW + (effective[i] - 1) * gap
                child.measure(
                    MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
                // Tinggi widget Pendek/Sedang/Tinggi: minimal setinggi itu,
                // isi yang lebih tinggi tetap tidak terpotong.
                val minH = minHeightOf(child)
                if (minH > child.measuredHeight) child.measure(
                    MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(minH, MeasureSpec.EXACTLY))
            }
            val fitTarget = if (fitHeight &&
                MeasureSpec.getMode(hSpec) != MeasureSpec.UNSPECIFIED)
                MeasureSpec.getSize(hSpec) else null
            val rects = computeSlots(width, fitTarget)
            if (fitTarget != null) {
                // Ukur ulang tepat sebesar slot hasil pembagian, supaya
                // kartu benar-benar mengisi screen-nya.
                order.forEachIndexed { i, child ->
                    child.measure(
                        MeasureSpec.makeMeasureSpec(
                            rects[i].width(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(
                            rects[i].height(), MeasureSpec.EXACTLY))
                }
                setMeasuredDimension(width, fitTarget)
            } else {
                val height = if (rects.isEmpty()) 0
                    else rects.maxOf { it.bottom }
                setMeasuredDimension(width, height)
            }
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val rects = computeSlots(r - l,
                if (fitHeight) b - t else null)
            order.forEachIndexed { i, child ->
                val rect = rects[i]; slots[child] = rect
                // Kartu setengah sama tinggi dan sama lebar dengan
                // pasangannya; yang direntangkan diukur ulang selebar slot.
                if (child.measuredHeight != rect.height() ||
                    child.measuredWidth != rect.width()) runCatching {
                    child.measure(
                        MeasureSpec.makeMeasureSpec(rect.width(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(rect.height(), MeasureSpec.EXACTLY))
                }
                child.layout(rect.left, rect.top, rect.right, rect.bottom)
            }
        }

        private fun childAt(x: Float, y: Float): View? =
            order.lastOrNull { child ->
                val rect = slots[child] ?: return@lastOrNull false
                x >= rect.left + child.translationX && x < rect.right + child.translationX &&
                    y >= rect.top + child.translationY && y < rect.bottom + child.translationY
            }

        fun enterEdit() {
            if (editMode) return
            if (prefs.getBoolean("kunci_tata_letak", false)) {
                toast("Tata letak dikunci keluarga. Buka kuncinya di Pengaturan.")
                return
            }
            editMode = true; activeFolderGrid = this
            order.forEach { child ->
                child.foreground = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT); cornerRadius = dp(18).toFloat()
                    setStroke(dp(2), teal)
                }
                if (child is FrameLayout) {
                    if (onDelete != null)
                        child.findViewWithTag<View>("delete-badge")?.visibility = View.VISIBLE
                    // Ikon pegangan seret jelas di tiap blok mode edit.
                    child.findViewWithTag<View>("drag-badge")?.visibility = View.VISIBLE
                    if (onPageCycle != null)
                        child.findViewWithTag<TextView>("page-badge")?.apply {
                            val key = child.tag as? String ?: ""
                            text = "Screen ${pageOf?.invoke(key)?.plus(1) ?: 1} ›"
                            visibility = View.VISIBLE
                        }
                    // Pegangan resize + label ukuran hanya untuk widget.
                    if (onResize != null) {
                        child.findViewWithTag<View>("resize-badge")?.visibility =
                            View.VISIBLE
                        child.findViewWithTag<TextView>("size-badge")?.apply {
                            val key = child.tag as? String ?: ""
                            val size = previewSize[key] ?: sizeOf?.invoke(key)
                            if (size != null) {
                                text = Logic.widgetSizeLabel(size.first, size.second)
                                visibility = View.VISIBLE
                            }
                        }
                    }
                }
            }
            startWiggle()
            onEditChanged(true)
        }
        fun exitEdit() {
            if (!editMode) return
            editMode = false
            if (activeFolderGrid == this) activeFolderGrid = null
            stopWiggle()
            order.forEach { child ->
                child.foreground = null; child.rotation = 0f
                if (child is FrameLayout) {
                    child.findViewWithTag<View>("delete-badge")?.visibility = View.GONE
                    child.findViewWithTag<View>("drag-badge")?.visibility = View.GONE
                    child.findViewWithTag<View>("page-badge")?.visibility = View.GONE
                    child.findViewWithTag<View>("resize-badge")?.visibility = View.GONE
                    child.findViewWithTag<View>("size-badge")?.visibility = View.GONE
                }
            }
            onEditChanged(false)
        }
        private fun startWiggle() {
            stopWiggle()
            if (!prefs.getBoolean("animasi", true)) return
            order.forEachIndexed { i, child ->
                if (child == dragChild) return@forEachIndexed
                val amp = if (i % 2 == 0) 0.7f else -0.7f
                wiggle.add(ObjectAnimator.ofFloat(child, "rotation", -amp, amp).apply {
                    duration = 190; repeatMode = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE; start()
                })
            }
        }
        private fun stopWiggle() {
            wiggle.forEach { it.cancel() }; wiggle.clear()
            order.forEach { if (it != dragChild) it.rotation = 0f }
        }

        private fun inDeleteZone(child: View?, x: Float, y: Float): Boolean {
            if (onDelete == null || child == null) return false
            val rect = slots[child] ?: return false
            val zone = dp(56).toFloat()
            return x >= rect.right - zone && x < rect.right &&
                y >= rect.top && y < rect.top + zone
        }
        /** Lencana halaman di tengah atas blok, hanya mode edit Beranda. */
        private fun inPageZone(child: View?, x: Float, y: Float): Boolean {
            if (onPageCycle == null || child == null) return false
            val rect = slots[child] ?: return false
            val zoneW = dp(96).toFloat(); val zoneH = dp(48).toFloat()
            val cx = (rect.left + rect.right) / 2f
            return x >= cx - zoneW / 2 && x < cx + zoneW / 2 &&
                y >= rect.top && y < rect.top + zoneH
        }
        /** Pegangan resize di pojok kanan bawah widget, zona sentuh besar. */
        private fun inResizeZone(child: View?, x: Float, y: Float): Boolean {
            if (onResize == null || child == null) return false
            val key = child.tag as? String ?: return false
            if (sizeOf?.invoke(key) == null) return false
            val rect = slots[child] ?: return false
            val zone = dp(64).toFloat()
            return x >= rect.right - zone && x < rect.right &&
                y >= rect.bottom - zone && y < rect.bottom
        }
        /** Ikon pegangan seret di pojok kiri atas tiap blok. */
        private fun inDragZone(child: View?, x: Float, y: Float): Boolean {
            if (child == null) return false
            val rect = slots[child] ?: return false
            val zone = dp(56).toFloat()
            return x >= rect.left && x < rect.left + zone &&
                y >= rect.top && y < rect.top + zone
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x; downY = ev.y; lastY = ev.rawY
                    downChild = childAt(ev.x, ev.y)
                    if (editMode) {
                        deleteChild = if (inDeleteZone(downChild, ev.x, ev.y))
                            downChild else null
                        pageChild = if (deleteChild == null &&
                            inPageZone(downChild, ev.x, ev.y)) downChild else null
                        if (deleteChild == null && pageChild == null &&
                            inResizeZone(downChild, ev.x, ev.y)) startResize(downChild!!)
                        return downChild != null
                    }
                    if (downChild != null)
                        mainHandler.postDelayed(longPress,
                            ViewConfiguration.getLongPressTimeout().toLong())
                    return false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (pendingChild != null) return true
                    if (kotlin.math.abs(ev.x - downX) > slop ||
                        kotlin.math.abs(ev.y - downY) > slop)
                        mainHandler.removeCallbacks(longPress)
                    return false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPress)
                    // Tekanan lama sudah masuk mode edit: ketuk ini jangan
                    // ikut membuka folder.
                    if (pendingChild != null) { pendingChild = null; return true }
                    return false
                }
            }
            return false
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x; downY = ev.y; lastY = ev.rawY
                    downChild = childAt(ev.x, ev.y)
                    if (editMode && deleteChild == null && pageChild == null &&
                        resizeChild == null) {
                        if (inDeleteZone(downChild, ev.x, ev.y))
                            deleteChild = downChild
                        else if (inPageZone(downChild, ev.x, ev.y))
                            pageChild = downChild
                        else if (inResizeZone(downChild, ev.x, ev.y))
                            startResize(downChild!!)
                    }
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (resizeChild != null) { updateResize(ev); return true }
                    if ((deleteChild != null || pageChild != null) &&
                        kotlin.math.abs(ev.x - downX) <= slop &&
                        kotlin.math.abs(ev.y - downY) <= slop) return true
                    deleteChild = null; pageChild = null
                    val child = pendingChild ?: downChild ?: return true
                    // Di mode edit, seret dari ikon pegangan (atau badan
                    // blok) untuk memindah; gulir layar tetap jalan dengan
                    // menyeret tegak dari badan blok tanpa pegangan.
                    if (editMode && dragChild == null && pendingChild == null &&
                        !inDragZone(child, downX, downY) &&
                        kotlin.math.abs(ev.y - downY) > slop &&
                        kotlin.math.abs(ev.y - downY) >
                            kotlin.math.abs(ev.x - downX) * 2) {
                        var p = parent
                        while (p != null && p !is ScrollView) p = p.parent
                        (p as? ScrollView)?.scrollBy(0, (lastY - ev.rawY).toInt())
                        lastY = ev.rawY
                        return true
                    }
                    if (dragChild == null &&
                        (kotlin.math.abs(ev.x - downX) > slop ||
                         kotlin.math.abs(ev.y - downY) > slop)) startDrag(child)
                    if (dragChild != null) updateDrag(ev)
                    lastY = ev.rawY
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPress)
                    val toDelete = deleteChild
                    val toPage = pageChild
                    deleteChild = null; pageChild = null
                    if (resizeChild != null) {
                        if (ev.actionMasked == MotionEvent.ACTION_UP) finishResize()
                        else cancelResize()
                    } else if (toDelete != null &&
                        ev.actionMasked == MotionEvent.ACTION_UP &&
                        inDeleteZone(toDelete, ev.x, ev.y)) {
                        runCatching {
                            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        }
                        onDelete?.invoke(toDelete.tag as String)
                    } else if (toPage != null &&
                        ev.actionMasked == MotionEvent.ACTION_UP &&
                        inPageZone(toPage, ev.x, ev.y)) {
                        runCatching {
                            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        }
                        onPageCycle?.invoke(toPage.tag as String)
                    } else if (dragChild != null) finishDrag()
                    pendingChild = null; downChild = null
                    return true
                }
            }
            return true
        }

        private fun startResize(child: View) {
            val key = child.tag as? String ?: return
            resizeChild = child
            resizeStart = previewSize[key] ?: sizeOf?.invoke(key) ?: (false to 1)
            resizeNow = resizeStart
            stopWiggle(); child.rotation = 0f
            child.bringToFront()
            child.elevation = dp(10).toFloat()
            parent?.requestDisallowInterceptTouchEvent(true)
            runCatching { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
        }
        private fun updateResize(ev: MotionEvent) {
            val child = resizeChild ?: return
            val key = child.tag as? String ?: return
            val density = resources.displayMetrics.density
            val next = Logic.resizeWidget(resizeStart.first, resizeStart.second,
                (ev.x - downX) / density, (ev.y - downY) / density)
            if (next == resizeNow) return
            resizeNow = next
            previewSize[key] = next
            (child as? FrameLayout)?.findViewWithTag<TextView>("size-badge")
                ?.text = Logic.widgetSizeLabel(next.first, next.second)
            runCatching { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
            requestLayout()
        }
        private fun finishResize() {
            val child = resizeChild ?: return
            val key = child.tag as? String ?: return
            resizeChild = null
            child.elevation = 0f
            parent?.requestDisallowInterceptTouchEvent(false)
            // Simpan dulu ke profil, baru pratinjau dilepas supaya ukuran
            // tidak melompat kembali.
            onResize?.invoke(key, resizeNow.first, resizeNow.second)
            previewSize.remove(key)
            requestLayout()
            if (editMode) startWiggle()
        }
        private fun cancelResize() {
            val child = resizeChild ?: return
            val key = child.tag as? String ?: return
            resizeChild = null
            child.elevation = 0f
            previewSize.remove(key)
            parent?.requestDisallowInterceptTouchEvent(false)
            requestLayout()
            if (editMode) startWiggle()
        }

        private fun startDrag(child: View) {
            dragChild = child; pendingChild = null
            stopWiggle(); child.rotation = 0f
            child.bringToFront()
            child.elevation = dp(10).toFloat()
            child.animate().scaleX(1.03f).scaleY(1.03f).setDuration(120).start()
            parent?.requestDisallowInterceptTouchEvent(true)
            runCatching { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
        }

        private fun updateDrag(ev: MotionEvent) {
            val child = dragChild ?: return
            child.translationX = ev.x - downX
            child.translationY = ev.y - downY
            val rects = computeSlots(width)
            val cx = child.left + child.translationX + child.width / 2f
            val cy = child.top + child.translationY + child.height / 2f
            var target = order.indexOf(child); var best = Float.MAX_VALUE
            rects.forEachIndexed { i, rect ->
                val dx = cx - rect.centerX(); val dy = cy - rect.centerY()
                val dist = dx * dx + dy * dy
                if (dist < best) { best = dist; target = i }
            }
            val from = order.indexOf(child)
            if (target != from) {
                order.removeAt(from); order.add(target, child)
                // Kartu lain bergeser halus ke tempat barunya.
                val newRects = computeSlots(width)
                order.forEachIndexed { i, other ->
                    if (other != child) other.animate()
                        .translationX((newRects[i].left - other.left).toFloat())
                        .translationY((newRects[i].top - other.top).toFloat())
                        .setDuration(180).start()
                }
            }
        }

        private fun finishDrag() {
            val child = dragChild ?: return
            dragChild = null
            val rects = computeSlots(width)
            val slot = rects[order.indexOf(child)]
            child.animate()
                .translationX((slot.left - child.left).toFloat())
                .translationY((slot.top - child.top).toFloat())
                .scaleX(1f).scaleY(1f).setDuration(180)
                .withEndAction {
                    order.forEach {
                        it.animate().cancel()
                        it.translationX = 0f; it.translationY = 0f
                        it.scaleX = 1f; it.scaleY = 1f; it.elevation = 0f
                    }
                    requestLayout()
                    onOrder(keys())
                    if (editMode) startWiggle()
                }.start()
            parent?.requestDisallowInterceptTouchEvent(false)
        }
    }

    /**
     * Bilah di atas grid folder: petunjuk tekan lama, berubah jadi mode
     * edit dengan tombol Selesai. Tingginya sama supaya layar tidak melompat.
     */
    private fun folderEditBar(grid: ReorderGrid,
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


    // ---------- tambah / hapus blok Beranda ----------
    private fun prefList(key: String): List<String> =
        (prefs.getString(key, "") ?: "").split(",").filter { it.isNotBlank() }
    private fun savePrefList(key: String, list: List<String>) =
        prefs.edit().putString(key, list.distinct().joinToString(",")).apply()
    private fun hiddenHomeIds() = prefList("home_hidden_${prof.id}")
    private fun customHomeIds() = prefList("home_custom_${prof.id}")
    private fun hiddenHomeContacts() = prefList("home_contacts_hidden_${prof.id}")

    /**
     * Bungkus blok dengan lencana mode edit: ikon pegangan seret di kiri
     * atas (seret dari ikon ini untuk memindah), tombol hapus di kanan
     * atas, dan untuk widget pegangan resize di kanan bawah plus label
     * ukuran di kiri bawah. Semua hanya tampil di mode edit.
     */
    private fun deletableBlock(id: String, label: String, content: View): FrameLayout {
        fun badge(tagName: String, iconRes: Int, color: Int, desc: String) =
            FrameLayout(this).apply {
                tag = tagName
                background = circle(color)
                elevation = dp(8).toFloat()
                visibility = View.GONE
                contentDescription = desc
                addView(ImageView(this@MainActivity).apply {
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

    private fun saveHomeOrderNow(order: List<String>) {
        currentHomeOrder = order.distinct()
        savePrefList("home_order_${prof.id}", currentHomeOrder)
    }
    /** Hapus dari Beranda saja; aplikasi/kontak/widget tidak dihapus dari HP. */
    private fun removeHomeBlock(id: String, label: String) {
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
    private fun addHomeBlock(id: String, label: String) {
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
    private fun homeBlockVisible(id: String): Boolean = id in currentHomeOrder

    /** Pemilih Tambah ke Beranda: aplikasi, widget, folder, kontak, blok lain. */
    private fun showHomeAdd() {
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
    private fun homePageCount(): Int = Logic.homeScreenCount(
        if (prefs.contains("home_pages_${prof.id}"))
            prefs.getInt("home_pages_${prof.id}", 2) else null, prof.id)
    private fun blockPage(id: String): Int {
        val count = homePageCount()
        val key = "home_page_${prof.id}_$id"
        return if (prefs.contains(key))
            Logic.blockHomePage(prefs.getInt(key, 0), count)
        else Logic.defaultHomeScreen(id, count, prof.id)
    }
    private fun cycleBlockPage(id: String, label: String) {
        val count = homePageCount()
        if (count <= 1) {
            toast("Profil orang tua hanya satu screen yang digulir " +
                "ke bawah, jadi blok tidak dipindah ke screen lain.")
            return
        }
        val next = (blockPage(id) + 1) % count
        prefs.edit().putInt("home_page_${prof.id}_$id", next).apply()
        homePage = next
        returnHomeEdit = true; restoreScrollOnce = true
        toast("$label pindah ke screen ${next + 1} dari $count.")
        showHome()
    }
    /** Animasi ganti screen pilihan profil ini (v0.8.4). */
    private fun screenAnimation(): Logic.ScreenAnimation =
        Logic.screenAnimation(prefs.getString(
            "screen_anim_${prof.id}", "geser"))
    private fun resetScreenTransform(view: View) {
        view.animate().cancel()
        view.translationX = 0f; view.translationY = 0f
        view.scaleX = 1f; view.scaleY = 1f
        view.rotation = 0f; view.rotationY = 0f; view.alpha = 1f
        view.pivotX = view.width / 2f; view.pivotY = view.height / 2f
    }
    /**
     * Bentuk satu screen pada kemajuan transisi. signed -1..1 adalah
     * perpindahan relatif lebar layar: screen lama mengikuti tanda
     * jari, screen baru masuk dari sisi berlawanan. Hanya transform
     * yang diubah, jadi ringan di HP kecil dan tidak mengukur ulang
     * tata letak tiap frame.
     */
    private fun applyScreenTransform(view: View, styleId: String,
                                     signed: Float) {
        val w = if (view.width > 0) view.width.toFloat()
            else resources.displayMetrics.widthPixels.toFloat()
        val a = kotlin.math.abs(signed).coerceIn(0f, 1f)
        view.cameraDistance = dp(1400).toFloat()
        view.pivotX = w / 2f
        view.pivotY = if (view.height > 0) view.height / 2f
            else resources.displayMetrics.heightPixels / 2f
        view.translationX = 0f; view.translationY = 0f
        view.scaleX = 1f; view.scaleY = 1f
        view.rotation = 0f; view.rotationY = 0f; view.alpha = 1f
        when (styleId) {
            "tanpa" -> Unit
            "memudar" -> {
                view.translationX = signed * w * 0.18f
                view.alpha = 1f - a * 0.88f
            }
            "zoom-masuk" -> {
                view.translationX = signed * w * 0.55f
                val scale = 1f - a * 0.18f
                view.scaleX = scale; view.scaleY = scale
                view.alpha = 1f - a * 0.45f
            }
            "zoom-keluar" -> {
                view.translationX = signed * w * 0.55f
                val scale = 1f + a * 0.16f
                view.scaleX = scale; view.scaleY = scale
                view.alpha = 1f - a * 0.55f
            }
            "kubus" -> {
                view.pivotX = if (signed > 0f) 0f else w
                view.translationX = signed * w * 0.82f
                view.rotationY = -signed * 55f
                val scale = 1f - a * 0.04f
                view.scaleX = scale; view.scaleY = scale
                view.alpha = 1f - a * 0.25f
            }
            "lipat" -> {
                view.pivotX = if (signed > 0f) 0f else w
                view.translationX = signed * w * 0.45f
                view.rotationY = -signed * 72f
                view.scaleX = 1f - a * 0.22f
                view.alpha = 1f - a * 0.35f
            }
            "melambung" -> {
                view.translationX = signed * w
                view.translationY =
                    -kotlin.math.sin(a * Math.PI).toFloat() * dp(28)
                view.rotation = signed * 3f
                view.alpha = 1f - a * 0.12f
            }
            "skala" -> {
                view.translationX = signed * w * 0.72f
                val scale = 1f - a * 0.28f
                view.scaleX = scale; view.scaleY = scale
                view.alpha = 1f - a * 0.4f
            }
            "parallax" -> {
                view.translationX = signed * w * 0.48f
                val scale = 1f - a * 0.08f
                view.scaleX = scale; view.scaleY = scale
                view.alpha = 1f - a * 0.35f
            }
            "miring" -> {
                view.pivotY = if (view.height > 0) view.height.toFloat()
                    else resources.displayMetrics.heightPixels.toFloat()
                view.translationX = signed * w * 0.86f
                view.translationY = a * dp(36)
                view.rotation = signed * 7f
                view.alpha = 1f - a * 0.2f
            }
            "gelombang" -> {
                view.translationX = signed * w * 0.9f
                view.translationY =
                    kotlin.math.sin(signed * Math.PI).toFloat() * dp(26)
                view.rotation =
                    kotlin.math.sin(signed * Math.PI).toFloat() * 4f
                val scale = 1f - a * 0.06f
                view.scaleX = scale; view.scaleY = scale
                view.alpha = 1f - a * 0.15f
            }
            else -> { // geser halus
                view.translationX = signed * w
                view.alpha = 1f - a * 0.12f
            }
        }
    }
    /**
     * Selesaikan pindah screen dengan dua screen terlihat bersama:
     * screen lama ditangkap sebagai gambar sekali, screen baru dibangun
     * di bawahnya, lalu keduanya dianimasikan berlawanan sampai pas.
     * Tanpa ini screen lama hilang seketika dan animasinya terasa jelek.
     */
    private fun animateHomePage(target: Int, direction: Float,
                                startProgress: Float) {
        val style = screenAnimation()
        if (style.id == "tanpa" || !prefs.getBoolean("animasi", true) ||
            homePageCount() <= 1) {
            homePage = target; restoreScrollOnce = false; showHome(); return
        }
        val oldView = currentContentView
        val bitmap = if (oldView != null && oldView.width > 0 &&
            oldView.height > 0) runCatching {
            Bitmap.createBitmap(oldView.width, oldView.height,
                Bitmap.Config.ARGB_8888).also { bmp ->
                oldView.draw(Canvas(bmp))
            }
        }.getOrNull() else null
        val oldParams = oldView?.layoutParams as? FrameLayout.LayoutParams
        homePage = target; restoreScrollOnce = false; showHome()
        val newView = currentContentView ?: return
        val root = rootLayout
        var overlay: ImageView? = null
        if (bitmap != null && root != null) {
            overlay = ImageView(this).apply {
                setImageBitmap(bitmap)
                scaleType = ImageView.ScaleType.FIT_XY
                contentDescription = null
            }
            val params = FrameLayout.LayoutParams(-1, -1).apply {
                if (oldParams != null) setMargins(oldParams.leftMargin,
                    oldParams.topMargin, oldParams.rightMargin,
                    oldParams.bottomMargin)
            }
            val index = root.indexOfChild(newView)
            root.addView(overlay, if (index >= 0) index + 1 else root.childCount,
                params)
        }
        val start = startProgress.coerceIn(0f, 0.92f)
        fun frame(progress: Float) {
            overlay?.let {
                applyScreenTransform(it, style.id, direction * progress)
            }
            applyScreenTransform(newView, style.id,
                -direction * (1f - progress))
        }
        frame(start)
        pageTransitionRunning = true
        ValueAnimator.ofFloat(start, 1f).apply {
            duration = (150 + (1f - start) * 190).toLong()
            interpolator = if (style.id == "melambung")
                OvershootInterpolator(0.9f) else DecelerateInterpolator(1.6f)
            addUpdateListener { frame(it.animatedValue as Float) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    overlay?.let { root?.removeView(it) }
                    bitmap?.recycle()
                    if (currentContentView === newView)
                        resetScreenTransform(newView)
                    pageTransitionRunning = false
                }
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    overlay?.let { root?.removeView(it) }
                    bitmap?.recycle()
                    if (currentContentView === newView)
                        resetScreenTransform(newView)
                    pageTransitionRunning = false
                }
            })
            start()
        }
    }
    private fun animateHomePageBack(dxDp: Float) {
        val view = currentContentView ?: return
        val style = screenAnimation()
        if (style.id == "tanpa" || !prefs.getBoolean("animasi", true)) {
            resetScreenTransform(view); return
        }
        val widthDp = resources.displayMetrics.widthPixels /
            resources.displayMetrics.density
        val start = Logic.screenDragProgress(dxDp, widthDp)
        pageTransitionRunning = true
        ValueAnimator.ofFloat(start, 0f).apply {
            duration = 190
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                if (currentContentView === view)
                    applyScreenTransform(view, style.id,
                        it.animatedValue as Float)
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (currentContentView === view) resetScreenTransform(view)
                    pageTransitionRunning = false
                }
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    if (currentContentView === view) resetScreenTransform(view)
                    pageTransitionRunning = false
                }
            })
            start()
        }
    }
    private fun goHomePage(page: Int) {
        val target = Logic.clampHomePage(page, homePageCount())
        if (target == homePage || pageTransitionRunning) return
        animateHomePage(target, if (target > homePage) -1f else 1f, 0f)
    }
    /**
     * Gestur layar Beranda: geser kiri/kanan pindah screen mengikuti
     * jari lalu selesai halus, cubit dua jari masuk mode edit, ketuk
     * tiga jari senter. Tiap gestur bisa dimatikan di Pengaturan.
     * Ketuk biasa tidak diganggu: geseran hanya diambil alih sesudah
     * arah mendatarnya jelas, dan anak sentuh menerima pembatalan.
     * Profil orang tua 1 screen tidak terpengaruh sama sekali.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!::prefs.isInitialized || screen != "home" || dialogOpen)
            return super.dispatchTouchEvent(ev)
        if (pageTransitionRunning) return true
        val density = resources.displayMetrics.density
        fun pinchDistance(): Float {
            if (ev.pointerCount < 2) return 0f
            val dx = ev.getX(0) - ev.getX(1)
            val dy = ev.getY(0) - ev.getY(1)
            return kotlin.math.sqrt(dx * dx + dy * dy) / density
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gestureStartX = ev.x; gestureStartY = ev.y
                gestureLastX = ev.x
                gestureStartAt = android.os.SystemClock.uptimeMillis()
                gestureLastAt = gestureStartAt
                gestureVelocityDp = 0f
                gesturePointers = 1; gesturePinchStart = 0f
                gestureConsumed = false; pageDragActive = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                gesturePointers = maxOf(gesturePointers, ev.pointerCount)
                if (ev.pointerCount == 2) gesturePinchStart = pinchDistance()
                if (pageDragActive) {
                    pageDragActive = false; gestureConsumed = true
                    animateHomePageBack((gestureLastX - gestureStartX) / density)
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (gestureConsumed) return true
                val now = android.os.SystemClock.uptimeMillis()
                val duration = now - gestureStartAt
                val dx = (ev.x - gestureStartX) / density
                val dy = (ev.y - gestureStartY) / density
                val dt = now - gestureLastAt
                if (dt > 0 && ev.pointerCount == 1) {
                    val instant = ((ev.x - gestureLastX) / density) /
                        (dt / 1000f)
                    gestureVelocityDp = gestureVelocityDp * 0.65f +
                        instant * 0.35f
                }
                gestureLastX = ev.x; gestureLastAt = now
                val pinchShrink = if (gesturePinchStart > 0f)
                    gesturePinchStart - pinchDistance() else 0f
                val gesture = Logic.classifyGesture(dx, dy, pinchShrink,
                    ev.pointerCount, duration)
                val editing = activeFolderGrid?.editMode == true ||
                    activeHomeGrid?.editMode == true
                if (gesture == "cubit" &&
                    prefs.getBoolean("gestur_cubit_edit", true) && !editing) {
                    gestureConsumed = true
                    runCatching { activeHomeGrid?.enterEdit() }
                    return true
                }
                val canSwipe = prefs.getBoolean("gestur_geser_halaman", true) &&
                    homePageCount() > 1 && !editing
                if (!pageDragActive && canSwipe && ev.pointerCount == 1 &&
                    kotlin.math.abs(dx) >= 16f &&
                    kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.35f) {
                    pageDragActive = true
                    // Batalkan tekanan anak sentuh supaya tombol/blok
                    // tidak ikut tertekan atau masuk tekan lama.
                    val cancel = MotionEvent.obtain(ev).apply {
                        action = MotionEvent.ACTION_CANCEL
                    }
                    super.dispatchTouchEvent(cancel); cancel.recycle()
                }
                if (pageDragActive) {
                    val target = Logic.swipeHomePage(homePage,
                        homePageCount(), dx < 0f)
                    // Di ujung screen geseran terasa berat (karet),
                    // bukan bergerak penuh lalu berhenti mendadak.
                    val shownDx = if (target == homePage) dx * 0.35f else dx
                    val widthDp = resources.displayMetrics.widthPixels / density
                    currentContentView?.let {
                        applyScreenTransform(it, screenAnimation().id,
                            Logic.screenDragProgress(shownDx, widthDp))
                    }
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val duration = android.os.SystemClock.uptimeMillis() - gestureStartAt
                val wasConsumed = gestureConsumed
                val pointers = gesturePointers
                val wasDragging = pageDragActive
                val dx = (ev.x - gestureStartX) / density
                gestureConsumed = false; gesturePointers = 0
                pageDragActive = false
                if (wasDragging) {
                    val target = Logic.swipeHomePage(homePage,
                        homePageCount(), dx < 0f)
                    val settle = ev.actionMasked == MotionEvent.ACTION_UP &&
                        target != homePage &&
                        Logic.screenShouldSettle(dx, gestureVelocityDp)
                    if (settle) {
                        val widthDp = resources.displayMetrics.widthPixels / density
                        animateHomePage(target, if (dx < 0f) -1f else 1f,
                            kotlin.math.abs(
                                Logic.screenDragProgress(dx, widthDp)))
                    } else animateHomePageBack(
                        if (target == homePage) dx * 0.35f else dx)
                    return true
                }
                if (wasConsumed) return true
                if (ev.actionMasked == MotionEvent.ACTION_UP &&
                    Logic.classifyGesture(0f, 0f, 0f, pointers, duration) ==
                        "tiga-jari" &&
                    prefs.getBoolean("gestur_tiga_jari_senter", true)) {
                    toggleTorch()
                    toast(if (torchOn) "Senter menyala." else "Senter mati.")
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
    /** Aplikasi dock bawah pilihan keluarga, jumlahnya 3..5. */
    private fun dockPackages(): List<String> {
        val saved = prefList("dock_apps_${prof.id}")
        val base = if (saved.isEmpty()) Logic.dockDefaultPackages else saved
        return base.take(Logic.dockCount(
            prefs.getInt("dock_count_${prof.id}", 4)))
    }
    private fun dockLabel(pkg: String): String = when (pkg) {
        "nesthome:telepon" -> "Telepon"
        "nesthome:pesan" -> "Pesan"
        "com.sec.android.app.camera", "com.android.camera2" -> "Kamera"
        "com.google.android.apps.photos", "com.sec.android.gallery3d" -> "Galeri"
        else -> appLabel(pkg)
    }
    private fun dockIcon(pkg: String): Pair<Int, Int> = when {
        pkg == "nesthome:telepon" -> R.drawable.ic_phone to teal
        pkg == "nesthome:pesan" -> R.drawable.ic_chat to settingColor("#1FA855")
        "camera" in pkg -> R.drawable.ic_camera to gold
        "photos" in pkg || "gallery" in pkg -> R.drawable.ic_photo to gold
        else -> R.drawable.ic_grid to teal
    }
    private fun openDockPackage(pkg: String) {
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
    private fun showHome() {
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

        // Kepala: sapaan, avatar bergerak, tombol Pengaturan mudah ditemukan
        val avatarSize = if (multiScreen) 56 else 72
        val profileBox = FrameLayout(this)
        profileBox.addView(avatarView(avatarSize, true))
        val dot = View(this).apply { background = circle(Color.parseColor("#22C55E")) }
        profileBox.addView(dot, FrameLayout.LayoutParams(
            dp(if (multiScreen) 13 else 16),
            dp(if (multiScreen) 13 else 16), Gravity.BOTTOM or Gravity.END))
        profileBox.layoutParams = LinearLayout.LayoutParams(
            dp(avatarSize), dp(avatarSize))
        profileBox.isClickable = true
        profileBox.contentDescription = "Pengaturan"
        profileBox.setOnClickListener { gatePin { showSettings() } }
        val gear = iconBadge(R.drawable.ic_settings, teal, 44).apply {
            isClickable = true; contentDescription = "Pengaturan"
            setOnClickListener { gatePin { showSettings() } }
        }
        val screenTitle = when {
            firstScreen ->
                "${Logic.greetingLang(cal.get(Calendar.HOUR_OF_DAY), lang)}, ${fatherName()}"
            prof.id == "anakceria" && homePage == 1 -> "Screen roket"
            prof.id == "anakceria" -> "Screen ikan laut"
            homePage == 1 -> "Folder dan aplikasi"
            else -> "Alat dan keluarga"
        }
        val greetText = text(screenTitle,
            if (multiScreen && !firstScreen) 24f
            else when (style.header) { 1 -> 29f; 2 -> 20f; 3 -> 26f; else -> 24f },
            teal, true).apply { setPadding(0, dp(2), 0, 0) }
        val greet = col(
            text(if (!firstScreen) "Screen ${homePage + 1} dari ${homePageCount()}"
                 else if (prof.salam) "Assalamu'alaikum," else t("hello"),
                16f, muted),
            greetText,
            text(if (!firstScreen) "Geser samping untuk screen lain."
                 else if (style.id == "anak" || prof.id == "anakceria")
                     t("learn_play")
                 else t("healthy"), 14f, muted)
                .apply { setPadding(0, dp(3), 0, 0) }
        )
        p.addView(row(greet.apply { layoutParams = lp(0, -2, 1f) }, gear, profileBox))
        // Pegangan geser bawah: notifikasi dan pengaturan cepat besar.
        val pullHandle = col(
            View(this).apply {
                background = rounded(muted, 8)
                layoutParams = LinearLayout.LayoutParams(dp(54), dp(6))
                    .apply { gravity = Gravity.CENTER_HORIZONTAL }
            },
            text("Geser bawah untuk notifikasi dan pengaturan cepat",
                11f, muted, false, true).apply {
                setPadding(0, dp(5), 0, 0)
                // Screen samping: pegangan ringkas saja, teksnya tidak
                // diulang supaya blok pas satu layar.
                if (multiScreen) visibility = View.GONE
            }
        ).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(if (multiScreen) 7 else 10), 0,
                dp(if (multiScreen) 2 else 4)); isClickable = true
            contentDescription = t("quick_panel")
            setOnClickListener { showQuickPanel() }
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { pullDownStartY = event.rawY; true }
                    MotionEvent.ACTION_MOVE -> {
                        if (pullDownStartY >= 0 &&
                            event.rawY - pullDownStartY > dp(56)) {
                            pullDownStartY = -1f; showQuickPanel()
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        pullDownStartY = -1f; true
                    }
                    else -> true
                }
            }
        }
        p.addView(pullHandle)
        // Ketuk dua kali area kosong Beranda untuk mengunci layar.
        p.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_UP &&
                prefs.getBoolean("ketuk_dua_kunci", false)) {
                val now = android.os.SystemClock.uptimeMillis()
                if (now - lastHomeTapAt in 1..380) {
                    lastHomeTapAt = 0L; lockScreenNow()
                } else lastHomeTapAt = now
            }
            false
        }
        // Anak Ceria: tiap screen animasi karakter beda — screen 1
        // matahari dan kelinci, screen 2 roket dan bintang, screen 3
        // ikan dan laut. Gerakan bisa dimatikan di Pengaturan.
        if (prof.id == "anakceria" || style.id == "anak") {
            val scene = kidsScene(homePage)
            if (multiScreen) scene.layoutParams =
                LinearLayout.LayoutParams(-1, dp(112))
                    .apply { topMargin = dp(6) }
            p.addView(scene)
        }

        // Jam besar + ilustrasi masjid garis emas
        val tz = Logic.zoneLabel(java.util.TimeZone.getDefault().rawOffset)
        val clockText = text(
            "%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)),
            when (style.header) { 1 -> 64f; 2 -> 36f; 4 -> 54f; else -> 46f },
            teal, true)
        val tzText = text(" $tz", 18f, gold, true).apply { setPadding(0, dp(24), 0, 0) }
        val dateText = text(Logic.dateText(cal).substringBeforeLast(" "), 17f, ink, true)
            .apply { setPadding(0, dp(2), 0, 0) }
        val clock = col(row(clockText, tzText), dateText)
        val headerArt: View? = when {
            ilustrasiIndex() == -1 -> null // tanpa ilustrasi, pilihan keluarga
            (prof.id == "anakceria" || style.id == "anak") &&
                ilustrasiIndex() == -2 -> null // adegan anak sudah di atas
            ilustrasiIndex() >= 0 -> ilustrasiView(ilustrasiIndex())
            style.header == 2 || style.header == 1 -> null // minimal/majalah bersih
            style.header == 4 -> iconBadge(R.drawable.ic_moon, gold, 84)
            prof.id == "anakceria" -> mascotArt()
            else -> mosqueArt()
        }
        // Jam besar hanya screen pertama. Anak Ceria multi screen
        // memakai adegan animasi sebagai kepala, jadi jam tidak
        // ditumpuk di atasnya; jam sistem tetap terlihat di status bar.
        val showClock = firstScreen &&
            !(multiScreen && (prof.id == "anakceria" || style.id == "anak"))
        if (showClock) p.addView(row(clock.apply {
            layoutParams = lp(0, -2, 1f) }, headerArt ?: View(this))
            .apply { setPadding(0, dp(6), 0, 0) })
        if (showClock && style.header == 1) p.addView(View(this).apply {
            background = rounded(ink, 2)
            layoutParams = lp(-1, dp(3)).apply { topMargin = dp(10) }
        })

        // Pencarian satu tempat di screen pertama; screen berikutnya
        // tetap bisa mencari dari navigasi melayang di bawah.
        if (firstScreen) p.addView(row(iconBadge(R.drawable.ic_search, teal, 40),
            col(text(t("search"), 17f, ink, true),
                text(t("search_all"), 12f, muted).oneLine()
                    .apply { setPadding(0, dp(2), 0, 0) })
                .apply { setPadding(dp(11), 0, 0, 0)
                         layoutParams = lp(0, -2, 1f) },
            iconBadge(R.drawable.ic_chat, settingColor("#C2487A"), 40).apply {
                isClickable = true
                contentDescription = "Cari dengan suara"
                setOnClickListener { startVoiceSearch() }
            },
            text("›", 22f, gold, true)).apply {
            background = GradientDrawable().apply {
                setColor(card); cornerRadius = dp(20).toFloat()
                setStroke(dp(1), cardStroke)
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
            isClickable = true; isFocusable = true
            setOnClickListener { tapFeedback(); showSearch() }
            contentDescription = t("search_all")
        })
        // Peringatan penyimpanan penuh dan ulang tahun dekat, bahasa awam.
        val storageText = storageWarningText()
        if (firstScreen && storageText.isNotBlank()) {
            p.addView(cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(R.drawable.ic_alert,
                        settingColor("#B91C1C"), 44),
                    text(storageText, 15f, ink).apply {
                        setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                        setLineSpacing(0f, 1.25f)
                    }))
            })
        }
        val dueBirthdays = Logic.parseBirthdays(
            prefs.getString("birthdays", "") ?: "")
            .map { it to Logic.daysToBirthday(cal, it.day, it.month) }
            .filter { it.second <= 7 }.sortedBy { it.second }
        if (firstScreen && dueBirthdays.isNotEmpty()) {
            p.addView(cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(R.drawable.ic_heart,
                        settingColor("#C2487A"), 44),
                    col(text("Ulang tahun dan tanggal penting",
                            16f, ink, true),
                        text(dueBirthdays.joinToString(", ") {
                            "${it.first.name}: ${Logic.birthdayLabel(it.second)}"
                        }, 14f, muted).apply {
                            setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.25f)
                        }).apply {
                        setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                    }))
            })
        }
        if (firstScreen && (prefs.getBoolean("hemat_baterai", false) ||
            prefs.getBoolean("hemat_data", false))) {
            p.addView(text(
                listOfNotNull(
                    if (prefs.getBoolean("hemat_baterai", false))
                        "Hemat baterai menyala: gerakan dikurangi." else null,
                    if (prefs.getBoolean("hemat_data", false))
                        "Hemat data menyala: gambar situs tidak dimuat otomatis."
                    else null).joinToString(" "),
                12f, muted).apply {
                setPadding(dp(4), dp(8), dp(4), 0); setLineSpacing(0f, 1.25f)
            })
        }

        // Kata hari ini mengisi ruang kosong di bawah jam (ayat bersumber).
        val (quote, source) = Logic.dailyQuote(cal.get(Calendar.DAY_OF_YEAR))
        val kataCard = cardBox().apply {
            addView(row(iconBadge(R.drawable.ic_mosque, gold, 30),
                col(text(t("daily_word"), 13f, gold, true),
                    text("\u201C$quote\u201D", 16f, ink, true).apply {
                        setPadding(0, dp(2), 0, 0); setLineSpacing(0f, 1.2f) },
                    text(source, 12f, muted).apply { setPadding(0, dp(3), 0, 0) })
                    .apply { setPadding(dp(10), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
        }

        // Kartu Jadwal Sholat + kartu hijau Pensiun Taspen
        val prayers = Logic.prayers(cal)
        val next = Logic.nextPrayer(cal)
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        var diff = next.minutes - nowMin; if (diff <= 0) diff += 24 * 60
        val countdown = if (diff >= 60) "${diff / 60} jam ${diff % 60} menit lagi"
            else "$diff menit lagi"
        val nextPrayerName = text(next.name, 20f, ink, true)
        val nextPrayerTime = text(next.text.replace('.', ':'), 24f, teal, true).oneLine()
        val countdownChip = text(countdown, 11f, Color.WHITE, true).oneLine()
        val sholatCard = cardBox().apply {
            addView(row(iconBadge(R.drawable.ic_mosque, teal, 28),
                col(text("Jadwal Sholat", 14f, ink, true).oneLine(),
                    text("Qiblatku", 12f, muted).oneLine())
                    .apply { setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
                text("›", 20f, gold, true)))
            addView(text("Berikutnya", 12f, muted).apply { setPadding(0, dp(10), 0, 0) })
            addView(nextPrayerName)
            addView(nextPrayerTime)
            addView(countdownChip.apply {
                background = rounded(teal, 10); setPadding(dp(7), dp(3), dp(7), dp(3))
                layoutParams = lp(-2, -2).apply { topMargin = dp(4) }
            })
            // Empat waktu dalam 2 baris x 2 kolom tanpa margin grid:
            // kolom cukup lebar, nama dan jam tidak patah per huruf.
            listOf(listOf("Subuh", "Dzuhur"), listOf("Ashar", "Isya")).forEach { pair ->
                val r = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                pair.forEach { name ->
                    val pr = prayers.first { it.name == name }
                    r.addView(col(
                        text(name, 12f, muted, false, true).oneLine(),
                        text(pr.text.replace('.', ':'), 13f, ink, true, true).oneLine()
                    ).apply {
                        if (name == next.name) background = rounded(goldSoft, 8)
                        setPadding(dp(2), dp(4), dp(2), dp(4))
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                }
                addView(r.apply { setPadding(0, dp(6), 0, 0) })
            }
            isClickable = true
            setOnClickListener { launchPackage(listOf("id.qiblatku.app"), "Qiblatku") }
        }
        val taspenDays = Logic.daysToTaspen(cal)
        val taspenCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#0F766E"), Color.parseColor("#0B4F4A")))
                .apply { cornerRadius = dp(18).toFloat() }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            addView(row(iconBadge(R.drawable.ic_mosque, gold, 34),
                col(text("Pensiun", 16f, Color.WHITE, true),
                    text("Taspen", 18f, Color.parseColor("#F5C451"), true))
                    .apply { setPadding(dp(8), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
                text("›", 22f, Color.parseColor("#F5C451"), true)))
            // Isi bawah kartu mengimbangi tinggi kartu Jadwal Sholat di
            // sampingnya: hitung mundur, pengingat autentikasi resmi Taspen,
            // dan tombol Andal menempel di dasar kartu (spacer berbobot).
            addView(text("Berikutnya", 12f, Color.parseColor("#BFE3DB"))
                .apply { setPadding(0, dp(10), 0, 0) })
            addView(text(if (taspenDays == 0) "Hari ini" else "Tanggal 1",
                21f, Color.WHITE, true).oneLine())
            addView(text(Logic.taspenCountdown(cal), 11f,
                Color.parseColor("#0B4F4A"), true).oneLine().apply {
                background = rounded(Color.parseColor("#F5C451"), 10)
                setPadding(dp(7), dp(3), dp(7), dp(3))
                layoutParams = lp(-2, -2).apply { topMargin = dp(4) }
            })
            addView(View(this@MainActivity).apply {
                setBackgroundColor(Color.parseColor("#2A7A6E"))
                layoutParams = lp(-1, dp(1)).apply { topMargin = dp(9) }
            })
            addView(text("Autentikasi Andal", 13f, Color.parseColor("#F5C451"), true)
                .oneLine().apply { setPadding(0, dp(8), 0, 0) })
            addView(text(Logic.taspenAuthNote(cal), 12f, Color.parseColor("#D7EFE8"))
                .apply { setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f) })
            addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 0, 1f))
            addView(text("Buka Andal  ›", 13f,
                Color.parseColor("#0B4F4A"), true, true).oneLine().apply {
                background = rounded(Color.WHITE, 14)
                setPadding(dp(8), dp(9), dp(8), dp(9))
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
            })
            isClickable = true
            setOnClickListener {
                launchPackage(listOf("com.taspen.tcds", "id.co.taspen.andal", "id.co.taspen.taspen",
                    "com.taspen.mobile"), "Taspen")
            }
        }

        // Kartu folder berisi aplikasi di depan + Sering dipakai otomatis
        fun folderCard(key: String, iconRes: Int, color: Int): LinearLayout {
            val items = folderItems(key)
            val box = cardBox()
            box.addView(row(iconBadge(iconRes, color, 30),
                text(folderTitle(key), 17f, ink, true).oneLine().apply {
                    setPadding(dp(8), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
                text("${items.size} aplikasi  ›", 12f, muted)).apply {
                isClickable = true; setOnClickListener { showFolder(key) }
            })
            if (items.isEmpty()) {
                box.addView(text(
                    "Aplikasi yang sering dibuka akan muncul sendiri di sini. " +
                    "Ketuk judul folder untuk menambah aplikasi.",
                    14f, muted).apply { setPadding(0, dp(8), 0, 0); setLineSpacing(0f, 1.2f) })
            } else {
                val cells = items.take(4).map { item ->
                    col(appIconView(item, 46),
                        text(item.label, 12f, ink, false, true).oneLine().apply {
                            setPadding(0, dp(4), 0, 0) }).apply {
                        gravity = Gravity.CENTER_HORIZONTAL; isClickable = true
                        setOnClickListener { launchPackage(item.packages, item.label) }
                        bounceOnTap(this)
                        contentDescription = item.label
                    }
                }.toMutableList<View>()
                while (cells.size < 4) cells.add(View(this))
                val cellRow = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                cells.forEach { cellRow.addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
                box.addView(cellRow.apply { setPadding(0, dp(8), 0, 0) })
            }
            return box
        }

        // Keluarga
        val fam = cardBox()
        fam.addView(row(iconBadge(R.drawable.ic_people, teal, 30),
            text("Keluarga", 17f, ink, true).oneLine().apply {
                setPadding(dp(8), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
            text("Kontak dekat  ›", 12f, muted)).apply {
            isClickable = true; setOnClickListener { showFolder("keluarga") }
        })
        val cells = mutableListOf<View>()
        val contactOrder = Logic.homeOrder(listOf("0", "1", "2"),
            (prefs.getString("contact_order", "") ?: "").split(",")
                .filter { it.isNotBlank() }).map { it.toInt() }
        contactOrder.filter { it.toString() !in hiddenHomeContacts() }.forEach { i ->
            val def = listOf("Anak", "Ibu", "Cucu")[i]
            val name = prefs.getString("contact_name_$i", def) ?: def
            val number = prefs.getString("contact_number_$i", "") ?: ""
            val relation = prefs.getString("contact_relation_$i", "") ?: ""
            val colors = listOf(teal, Color.parseColor("#C13584"), Color.parseColor("#D97706"))
            val avatar = FrameLayout(this).apply { background = circle(colors[i]) }
            avatar.addView(text(name.take(1).uppercase(), 22f, Color.WHITE, true, true),
                FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
            avatar.layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
            cells.add(deletableBlock(i.toString(), name, col(avatar,
                text(name, 14f, ink, true, true).oneLine().apply { setPadding(0, dp(5), 0, 0) },
                text(if (relation.isNotBlank()) relation
                     else if (number.isBlank()) "Belum diisi" else "Telepon",
                     11f, muted, false, true).oneLine()).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                isClickable = true; setOnClickListener { callContact(name, number) }
                contentDescription = "Telepon $name"
            }))
        }
        val plus = FrameLayout(this).apply { background = circle(tealSoft) }
        plus.addView(text("+", 26f, teal, true, true), FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        plus.layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
        cells.add(col(plus, text("Tambah", 12f, ink, false, true).oneLine().apply { setPadding(0, dp(4), 0, 0) })
            .apply {
                tag = "tambah"
                gravity = Gravity.CENTER_HORIZONTAL; isClickable = true
                setOnClickListener { gatePin { showSettings() } }
            })
        // Kontak keluarga bisa diseret: tekan lama, seret, lepaskan.
        val famGrid = ReorderGrid(4, dp(6),
            onOrder = { keys ->
                prefs.edit().putString("contact_order",
                    keys.filter { it != "tambah" }.joinToString(",")).apply()
                toast("Posisi kontak disimpan.")
            },
            onEditChanged = { },
            onDelete = { key ->
                if (key != "tambah") {
                    savePrefList("home_contacts_hidden_${prof.id}",
                        hiddenHomeContacts() + key)
                    returnHomeEdit = true
                    toast("Kontak dihapus dari Beranda. Kontaknya tidak dihapus dari HP.")
                    showHome()
                }
            })
        cells.forEach { famGrid.addView(it) }
        fam.addView(famGrid.apply { setPadding(0, dp(8), 0, 0) })

        // ---------- widget Beranda terpilih, simetris setengah/penuh ----------
        fun simpleWidget(title: String, iconRes: Int, color: Int,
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
        fun widgetChip(label: String, active: Boolean = false,
                       action: () -> Unit): TextView =
            text(label, 15f, if (active) Color.WHITE else ink, true, true)
                .oneLine().apply {
                    background = rounded(if (active) teal else bg, 16)
                    setPadding(dp(8), dp(12), dp(8), dp(12))
                    isClickable = true; isFocusable = true
                    setOnClickListener { action() }
                    contentDescription = label
                }
        fun widgetShell(title: String, iconRes: Int, color: Int): LinearLayout {
            val box = cardBox()
            box.addView(row(iconBadge(iconRes, color, 28),
                text(title, 14f, ink, true).oneLine().apply {
                    setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
            box.contentDescription = title
            return box
        }
        fun widgetView(id: String): View = when (id) {
            "kata" -> kataCard
            "sholat" -> sholatCard
            "taspen" -> taspenCard
            "sering" -> folderCard("sering", R.drawable.ic_grid, gold)
            "kontak" -> fam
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
            else -> kataCard
        }
        fun wideApp(item: AppItem): LinearLayout {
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
        // ---------- Beranda bisa diedit drag and drop ----------
        // Widget, tombol depan, folder, kontak (di dalam kartu Keluarga),
        // SOS, Semua aplikasi, dan dock adalah blok dalam satu grid:
        // tekan lama, seret, lepaskan. Urutan tersimpan per profil.
        // Blok penuh selebar layar, blok setengah berpasangan simetris.
        val blocks = linkedMapOf<String, View>()
        val fullBlocks = mutableSetOf<String>()
        widgetOrder().filter { it in widgetsOn() }.forEach { id ->
            blocks["widget_$id"] = widgetView(id)
            if (widgetFull(id)) fullBlocks.add("widget_$id")
        }
        frontApps().forEach { item ->
            val id = "app_${item.label}"
            blocks[id] = if (style.button == 0)
                bigButton(item.label, item.icon, item.color, frontSub(item.label)) {
                    if (item.label == "Telepon") showPhone()
                    else launchPackage(item.packages, item.label)
                }
            else wideApp(item)
            if (style.layout == 1) fullBlocks.add(id)
        }
        orderedFolderKeys().filter { it in prof.folders }.forEach { key ->
            blocks["folder_$key"] = folderCard(key,
                if (key == "bank" || key == "belanja") R.drawable.ic_wallet
                else R.drawable.ic_folder, teal)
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
                    blocks[id] = folderCard(key, fIcon, fColor)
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
        val homeGrid = ReorderGrid(if (style.layout == 1) 1 else 2, dp(style.gap),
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
                clockText.text = "%02d:%02d".format(
                    now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
                tzText.text = " " + Logic.zoneLabel(
                    java.util.TimeZone.getDefault().rawOffset)
                dateText.text = Logic.dateText(now).substringBeforeLast(" ")
                if (firstScreen) greetText.text =
                    "${Logic.greetingLang(now.get(Calendar.HOUR_OF_DAY), lang)}, ${fatherName()}"
                val nx = Logic.nextPrayer(now)
                val nowMin2 = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                var diff2 = nx.minutes - nowMin2; if (diff2 <= 0) diff2 += 24 * 60
                nextPrayerName.text = nx.name
                nextPrayerTime.text = nx.text.replace('.', ':')
                countdownChip.text = if (diff2 >= 60)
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

    // ---------- Telepon & pesan besar di dalam aplikasi ----------
    private fun contactList(): List<Triple<String, String, String>> =
        (0..2).map { i ->
            Triple(prefs.getString("contact_name_$i", listOf("Anak","Ibu","Cucu")[i])
                ?: listOf("Anak","Ibu","Cucu")[i],
                prefs.getString("contact_number_$i", "") ?: "",
                prefs.getString("contact_relation_$i", "") ?: "")
        }



    // ---------- Pencarian suara ----------
    /**
     * Sebut nama aplikasi, langsung terbuka. Izin mikrofon dijelaskan
     * bahasa awam dulu; pengenalan suara memakai layanan suara HP,
     * NestHome tidak merekam atau mengirim suara sendiri.
     */
    private fun startVoiceSearch() {
        if (kidLock) { toast("Mode anak terkunci. Minta orang tua membuka dengan PIN."); return }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Pencarian suara tidak tersedia di HP ini. Ketik saja namanya.")
            showSearch(); return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED) {
            showDialog("Izin mikrofon",
                "NestHome memakai mikrofon hanya saat keluarga menekan " +
                "Cari dengan suara, supaya nama aplikasi yang disebut " +
                "bisa dikenali layanan suara HP. NestHome tidak merekam " +
                "atau menyimpan suara. Layar izin berikutnya dari sistem HP.",
                null, "Lanjut", {
                    requestPermissions(arrayOf(
                        android.Manifest.permission.RECORD_AUDIO), 44)
                    true
                })
            return
        }
        showDialog("Sebut nama aplikasinya",
            "Contoh: WhatsApp, Kamera, atau Qiblatku. Dengarkan sebentar...",
            null, null, null, "Batal")
        runCatching {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    dismissDialog()
                    if (spoken.isBlank()) {
                        toast("Suara tidak terdengar jelas. Coba lagi atau ketik.")
                        return
                    }
                    val hidden = hiddenApps()
                    val apps = cachedApps().filter { it.pkg !in hidden }
                    val idx = Logic.voiceBestMatch(spoken,
                        apps.map { it.displayLabel })
                    if (idx in apps.indices) {
                        toast("Membuka ${apps[idx].displayLabel}.")
                        launchCached(apps[idx])
                    } else {
                        toast("Tidak ada aplikasi bernama $spoken. " +
                            "Hasil pencarian ditampilkan.")
                        showSearch(spoken.removePrefix("buka ").trim())
                    }
                }
                override fun onError(error: Int) {
                    dismissDialog()
                    toast("Pencarian suara gagal. Coba lagi atau ketik namanya.")
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            recognizer.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE,
                        when (lang) { "en" -> "en-US"; "ja" -> "ja-JP"
                            "es" -> "es-ES"; "ar" -> "ar-SA"; else -> "id-ID" })
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                })
        }.onFailure {
            dismissDialog()
            toast("Pencarian suara tidak bisa dimulai di HP ini.")
        }
    }

    // ---------- Cuaca asli BMKG ----------
    /**
     * Prakiraan cuaca terbuka BMKG per kelurahan/desa (kode adm4
     * Kemendagri). Data diambil langsung dari BMKG, disimpan di HP
     * sebagai cache satu jam, dan sumbernya disebut di widget.
     * Gagal mengambil berarti tampil jujur belum tersedia atau data
     * terakhir dengan waktunya; cuaca tidak pernah dikarang.
     */
    private fun weatherAdm4(): String =
        prefs.getString("cuaca_adm4", "") ?: ""
    private fun weatherWidget(): View {
        val box = cardBox()
        box.addView(row(iconBadge(R.drawable.ic_cloud,
                settingColor("#1E88C7"), 28),
            text("Cuaca BMKG", 14f, ink, true).oneLine().apply {
                setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
            text("›", 18f, gold, true)))
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL }
        box.addView(body)
        fun render() {
            body.removeAllViews()
            val adm4 = weatherAdm4()
            if (!Logic.validAdm4(adm4)) {
                body.addView(text(
                    "Lokasi cuaca belum dipilih. Keluarga memilih kota " +
                    "atau menulis kode kelurahan/desa di Pengaturan, " +
                    "Widget Beranda, Cuaca BMKG.", 15f, ink, true).apply {
                    setPadding(0, dp(9), 0, 0); setLineSpacing(0f, 1.22f) })
                body.addView(text("Sumber data prakiraan: BMKG.",
                    12f, muted).apply { setPadding(0, dp(4), 0, 0) })
                return
            }
            val parsed = parseWeatherCache()
            if (parsed == null) {
                body.addView(text(
                    if (weatherFetching) "Mengambil prakiraan dari BMKG..."
                    else "Prakiraan BMKG belum tersedia. Periksa internet, " +
                        "lalu ketuk widget ini untuk mencoba lagi.",
                    15f, ink, true).apply {
                    setPadding(0, dp(9), 0, 0); setLineSpacing(0f, 1.22f) })
                body.addView(text("Sumber data prakiraan: BMKG.",
                    12f, muted).apply { setPadding(0, dp(4), 0, 0) })
                return
            }
            val (location, slots, fetchedAt) = parsed
            val nowLocal = "%04d-%02d-%02d %02d:%02d:00".format(
                Calendar.getInstance().get(Calendar.YEAR),
                Calendar.getInstance().get(Calendar.MONTH) + 1,
                Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
                Calendar.getInstance().get(Calendar.MINUTE))
            val idx = Logic.bmkgSlotIndex(slots.map { it.first }, nowLocal)
            val slot = slots.getOrNull(idx)
            if (slot == null) {
                body.addView(text("Prakiraan BMKG belum tersedia untuk " +
                    "lokasi ini.", 15f, ink, true).apply {
                    setPadding(0, dp(9), 0, 0); setLineSpacing(0f, 1.22f) })
                return
            }
            body.addView(text(slot.second, 19f, ink, true).apply {
                setPadding(0, dp(8), 0, 0); setLineSpacing(0f, 1.15f) })
            body.addView(text(location, 13f, muted).apply {
                setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f) })
            val stale = System.currentTimeMillis() - fetchedAt > 3_600_000L
            body.addView(text(
                (if (weatherFetching) "Memperbarui dari BMKG. " else "") +
                "Sumber: BMKG, diambil " +
                Logic.recentLabel(System.currentTimeMillis(), fetchedAt)
                    .lowercase() +
                if (stale) ". Data terakhir, ketuk untuk memperbarui." else ".",
                12f, muted).apply {
                setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.2f) })
        }
        render()
        box.isClickable = true
        box.contentDescription = "Cuaca BMKG"
        box.setOnClickListener { showWeatherDetail { render() } }
        maybeFetchWeather { if (screen == "home") render() }
        return box
    }
    /** Cache BMKG: lokasi, slot (local_datetime, ringkasan), waktu ambil. */
    private fun parseWeatherCache():
            Triple<String, List<Pair<String, String>>, Long>? {
        val adm4 = weatherAdm4()
        if (prefs.getString("cuaca_cache_adm4", "") != adm4) return null
        val raw = prefs.getString("cuaca_cache", "") ?: ""
        if (raw.isBlank()) return null
        return runCatching {
            val root = JSONObject(raw)
            val loc = root.optJSONObject("lokasi")
            val location = listOf(
                loc?.optString("desa") ?: "",
                loc?.optString("kecamatan") ?: "",
                loc?.optString("kotkab") ?: "",
                loc?.optString("provinsi") ?: "")
                .filter { it.isNotBlank() }.joinToString(", ")
                .ifBlank { "Lokasi pilihan keluarga" }
            val days = root.optJSONArray("data")
                ?.optJSONObject(0)?.optJSONArray("cuaca")
            val slots = mutableListOf<Pair<String, String>>()
            if (days != null) for (d in 0 until days.length()) {
                val day = days.optJSONArray(d) ?: continue
                for (i in 0 until day.length()) {
                    val slot = day.optJSONObject(i) ?: continue
                    val local = slot.optString("local_datetime")
                    if (local.isBlank()) continue
                    val desc = slot.optString("weather_desc")
                        .ifBlank { "Prakiraan BMKG" }
                    val temp = slot.opt("t")?.toString()?.toDoubleOrNull()
                    val humidity = slot.opt("hu")?.toString()
                    val wind = slot.opt("ws")?.toString()
                    val summary = desc +
                        (if (temp != null) ", ${temp.toInt()}°C" else "") +
                        (if (!humidity.isNullOrBlank() && humidity != "null")
                            ", lembap $humidity%" else "") +
                        (if (!wind.isNullOrBlank() && wind != "null")
                            ", angin $wind km/jam" else "") +
                        " (jam " + local.substring(11, 16).replace(':', '.') + ")"
                    slots.add(local to summary)
                }
            }
            if (slots.isEmpty()) null
            else Triple(location, slots.sortedBy { it.first },
                prefs.getLong("cuaca_cache_at", 0L))
        }.getOrNull()
    }
    private fun maybeFetchWeather(onDone: () -> Unit) {
        val adm4 = weatherAdm4()
        if (!Logic.validAdm4(adm4) || weatherFetching) return
        val fresh = prefs.getString("cuaca_cache_adm4", "") == adm4 &&
            System.currentTimeMillis() -
                prefs.getLong("cuaca_cache_at", 0L) < 3_600_000L
        if (fresh) return
        weatherFetching = true
        Thread {
            val body = fetchBmkg(adm4)
            mainHandler.post {
                weatherFetching = false
                if (body != null) {
                    prefs.edit().putString("cuaca_cache", body)
                        .putString("cuaca_cache_adm4", adm4)
                        .putLong("cuaca_cache_at",
                            System.currentTimeMillis()).apply()
                }
                onDone()
            }
        }.start()
    }
    private fun fetchBmkg(adm4: String): String? {
        // Alamat baru BMKG lebih dulu, alamat lama sebagai cadangan.
        val urls = listOf(
            "https://www.bmkg.go.id/publik/cuaca/$adm4",
            "https://api.bmkg.go.id/publik/prakiraan-cuaca?adm4=$adm4")
        for (url in urls) {
            val text = runCatching {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                conn.setRequestProperty("User-Agent", "NestHome/0.8.4")
                conn.setRequestProperty("Accept", "application/json")
                if (conn.responseCode !in 200..299) null
                else conn.inputStream.bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                    .takeIf { it.contains("\"cuaca\"") }
            }.getOrNull()
            if (text != null) return text
        }
        return null
    }
    private fun showWeatherDetail(onDone: () -> Unit) {
        val adm4 = weatherAdm4()
        val parsed = parseWeatherCache()
        val message = when {
            !Logic.validAdm4(adm4) ->
                "Lokasi cuaca belum dipilih. Keluarga memilih kota atau " +
                "menulis kode kelurahan/desa (adm4) di Pengaturan, " +
                "Widget Beranda, Cuaca BMKG. Sumber data: BMKG."
            parsed == null ->
                "Prakiraan BMKG belum tersedia. Periksa internet HP, " +
                "lalu coba Perbarui. NestHome tidak mengarang cuaca. " +
                "Sumber data: BMKG."
            else -> {
                val (location, slots, fetchedAt) = parsed
                val nowLocal = "%04d-%02d-%02d %02d:%02d:00".format(
                    Calendar.getInstance().get(Calendar.YEAR),
                    Calendar.getInstance().get(Calendar.MONTH) + 1,
                    Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
                    Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
                    Calendar.getInstance().get(Calendar.MINUTE))
                val idx = Logic.bmkgSlotIndex(slots.map { it.first }, nowLocal)
                "Lokasi dari BMKG: $location.\n\n" +
                slots.drop(idx.coerceAtLeast(0)).take(6)
                    .joinToString("\n") { it.second } +
                "\n\nSumber data prakiraan cuaca: BMKG, diambil " +
                Logic.recentLabel(System.currentTimeMillis(), fetchedAt)
                    .lowercase() + ". Ini prakiraan, bukan pengamatan " +
                "cuaca saat ini."
            }
        }
        showDialog("Cuaca BMKG", message, null, "Perbarui", {
            prefs.edit().remove("cuaca_cache_at").apply()
            maybeFetchWeather {
                onDone()
                toast(if (parseWeatherCache() != null)
                    "Cuaca BMKG diperbarui."
                else "BMKG belum bisa dihubungi. Data terakhir tetap tampil.")
            }
            true
        }, "Tutup")
    }


    /** Nama daerah dari lokasi HP, membantu memilih lokasi cuaca BMKG. */
    private fun showGpsAreaName() {
        if (checkSelfPermission(
                android.Manifest.permission.ACCESS_COARSE_LOCATION) !=
                PackageManager.PERMISSION_GRANTED) {
            showDialog("Izin lokasi",
                "NestHome memakai lokasi kasar HP hanya untuk " +
                "menampilkan nama daerah di sini, supaya keluarga " +
                "mudah memilih kota cuaca BMKG yang dekat. Lokasi " +
                "tidak dikirim ke mana pun. Layar izin berikutnya " +
                "dari sistem HP.",
                null, "Lanjut", {
                    requestPermissions(arrayOf(
                        android.Manifest.permission.ACCESS_COARSE_LOCATION), 45)
                    true
                })
            return
        }
        toast("Mencari nama daerah dari lokasi HP...")
        Thread {
            val name = runCatching {
                val manager = getSystemService(Context.LOCATION_SERVICE)
                    as LocationManager
                val location = listOf(
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.GPS_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER)
                    .firstNotNullOfOrNull { provider ->
                        runCatching {
                            manager.getLastKnownLocation(provider)
                        }.getOrNull()
                    } ?: return@runCatching ""
                @Suppress("DEPRECATION")
                val addresses = Geocoder(this, Locale("id", "ID"))
                    .getFromLocation(location.latitude,
                        location.longitude, 1)
                val address = addresses?.firstOrNull()
                    ?: return@runCatching ""
                listOf(address.subLocality ?: "", address.locality ?: "",
                    address.subAdminArea ?: "", address.adminArea ?: "")
                    .filter { it.isNotBlank() }.distinct()
                    .joinToString(", ")
            }.getOrDefault("")
            mainHandler.post {
                if (name.isBlank()) {
                    showDialog("Lokasi HP",
                        "Nama daerah belum bisa dibaca dari HP ini. " +
                        "Pilih kota contoh yang paling dekat, atau " +
                        "tulis kode kelurahan/desa sendiri.",
                        null, "Saya mengerti", { true })
                } else {
                    prefs.edit().putString("cuaca_gps_nama", name).apply()
                    showDialog("Lokasi HP sekarang",
                        "HP ini berada di sekitar: $name.\n\n" +
                        "BMKG memakai kode kelurahan/desa, jadi pilih " +
                        "kota contoh terdekat di atas atau tulis kode " +
                        "kelurahan/desa daerah ini. Nama lokasi cuaca " +
                        "yang tampil tetap dari jawaban BMKG.",
                        null, "Saya mengerti", { true })
                }
            }
        }.start()
    }

    // ---------- Pencarian satu tempat ----------
    /**
     * Cari aplikasi, kontak keluarga, folder, widget, pengaturan, dan
     * internet dalam satu tempat. Hasil langsung tampil saat mengetik,
     * dari cache aplikasi yang sudah dimuat di latar. Aplikasi
     * tersembunyi tidak ikut tampil.
     */
    private fun showSearch(initialQuery: String = "") {
        if (kidLock) { gatePin { prefs.edit().putBoolean("kid_lock", false).apply(); showSearch() }; return }
        screen = "search"
        val p = page()
        p.addView(settingsHero(t("search"), t("search_all"),
            R.drawable.ic_search, teal))
        val (searchBox, search) = searchField(t("search_all"))
        p.addView(searchBox.apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
        })
        val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        p.addView(holder)
        fun resultRow(icon: View, title: String, desc: String,
                      action: () -> Unit): LinearLayout =
            row(icon, col(text(title, 18f, ink, true).oneLine(),
                    text(desc, 13f, muted).oneLine()
                        .apply { setPadding(0, dp(2), 0, 0) })
                    .apply { setPadding(dp(12), 0, dp(6), 0)
                             layoutParams = lp(0, -2, 1f) },
                ImageView(this).apply {
                    setImageResource(R.drawable.ic_chevron); setColorFilter(gold)
                    layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                }).apply {
                background = GradientDrawable().apply {
                    setColor(card); cornerRadius = dp(18).toFloat()
                    setStroke(dp(1), cardStroke)
                }
                setPadding(dp(13), dp(11), dp(13), dp(11))
                layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
                isClickable = true; isFocusable = true
                setOnClickListener { tapFeedback(); action() }
                contentDescription = title
            }
        fun render(query: String) {
            holder.removeAllViews()
            val q = query.trim()
            var shown = 0
            fun section(title: String) {
                holder.addView(sectionHeader(R.drawable.ic_search, teal, title))
            }
            // Aplikasi, termasuk ganda/profil kerja, tanpa yang tersembunyi.
            val hidden = hiddenApps()
            val apps = cachedApps()
                .filter { it.pkg !in hidden }
                .filter { Logic.searchMatches(q, it.displayLabel, it.pkg) }
                .sortedWith(compareBy({ Logic.searchRank(q, it.displayLabel) },
                    { it.displayLabel.lowercase() }))
                .take(if (q.isBlank()) 6 else 20)
            if (apps.isNotEmpty()) {
                section("Aplikasi")
                apps.forEach { app ->
                    holder.addView(resultRow(appIconViewCached(app, 46),
                        app.displayLabel,
                        if (app.profileLabel.isBlank()) "Aplikasi"
                        else "Aplikasi ${app.profileLabel.lowercase()}, terpisah") {
                        launchCached(app)
                    }); shown++
                }
            }
            val contacts = contactList().filter {
                Logic.searchMatches(q, it.first, it.third, it.second) }
            if (contacts.isNotEmpty() && q.isNotBlank()) {
                section("Kontak keluarga")
                contacts.forEach { (name, number, relation) ->
                    holder.addView(resultRow(
                        iconBadge(R.drawable.ic_people, teal, 46), name,
                        relation.ifBlank { "Telepon keluarga" }) {
                        callContact(name, number)
                    }); shown++
                }
            }
            val folders = orderedFolderKeys().filter {
                Logic.searchMatches(q, folderTitle(it), it) }
            if (folders.isNotEmpty() && q.isNotBlank()) {
                section("Folder")
                folders.forEach { key ->
                    val (icon, color) = folderIcon(key)
                    holder.addView(resultRow(iconBadge(icon, color, 46),
                        folderTitle(key), "Folder aplikasi") { showFolder(key) })
                    shown++
                }
            }
            val widgets = Logic.widgets.filter {
                Logic.searchMatches(q, it.name, it.desc) }
            if (widgets.isNotEmpty() && q.isNotBlank()) {
                section("Widget Beranda")
                widgets.take(6).forEach { widget ->
                    val (icon, color) = widgetIcon(widget.id)
                    holder.addView(resultRow(iconBadge(icon, color, 46),
                        widget.name, widget.desc) {
                        gatePin { showSettingsGroup("widget") }
                    }); shown++
                }
            }
            val groups = Logic.searchSettingsGroups(q)
            if (groups.isNotEmpty() && q.isNotBlank()) {
                section("Pengaturan")
                groups.forEach { group ->
                    val (icon, color) = groupIcon(group.id)
                    holder.addView(resultRow(iconBadge(icon, color, 46),
                        t("group_" + group.id), t("group_" + group.id + "_desc")) {
                        gatePin { showSettingsGroup(group.id) }
                    }); shown++
                }
            }
            if (q.isNotBlank()) {
                section("Internet")
                holder.addView(resultRow(
                    iconBadge(R.drawable.ic_globe, settingColor("#2563A8"), 46),
                    "Cari \"$q\" di internet",
                    "Peramban NestHome dengan blokir iklan") {
                    showBrowser("https://www.google.com/search?q=" + Uri.encode(q))
                }); shown++
            }
            if (shown == 0) {
                holder.addView(cardBox().apply {
                    layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
                    addView(text("Tidak ditemukan. Coba kata lain, " +
                        "atau cari di internet dari hasil di bawah.",
                        16f, ink).apply { setLineSpacing(0f, 1.25f) })
                })
            }
        }
        if (initialQuery.isNotBlank()) search.setText(initialQuery)
        render(initialQuery)
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) =
                render(s?.toString() ?: "")
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        // Cari dengan suara: sebut nama aplikasi, langsung terbuka.
        p.addView(settingAction("Cari dengan suara",
            "Sebut nama aplikasinya, contoh: WhatsApp. Mikrofon hanya " +
            "dipakai saat tombol ini diketuk.",
            R.drawable.ic_chat, settingColor("#C2487A")) { startVoiceSearch() }
            .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
        setContent(scroll(p))
        if (initialQuery.isBlank()) search.post { search.requestFocus() }
    }

    // ---------- Panel geser bawah: notifikasi + pengaturan cepat ----------
    /**
     * Geser bawah dari Beranda membuka panel ini: notifikasi besar dan
     * pengaturan cepat besar buatan NestHome sendiri. Wi-Fi, Bluetooth,
     * dan kecerahan adalah pengaturan sistem HP, dijelaskan sebelum dibuka.
     */
    private fun showQuickPanel() {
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
    private fun toggleTorch() {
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
    private fun showSimpleLock() {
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

    private fun showPhone() {
        screen = "phone"
        val p = page()
        p.addView(text("Telepon keluarga", 28f, ink, true))
        p.addView(text("Ketuk nama untuk menelepon. Tombol besar, tidak perlu mencari nomor.",
            16f, muted).apply { setPadding(0, dp(6), 0, dp(12)); setLineSpacing(0f, 1.25f) })
        contactList().forEachIndexed { i, (name, number, relation) ->
            val colors = listOf(teal, Color.parseColor("#C13584"), Color.parseColor("#D97706"))
            val avatar = FrameLayout(this).apply { background = circle(colors[i]) }
            avatar.addView(text(name.take(1).uppercase(), 28f, Color.WHITE, true, true),
                FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
            avatar.layoutParams = LinearLayout.LayoutParams(dp(68), dp(68))
            p.addView(row(avatar,
                col(text(name, 23f, ink, true).oneLine(),
                    text(when {
                        number.isBlank() -> "Nomor belum diisi keluarga"
                        relation.isNotBlank() -> relation
                        else -> number
                    }, 15f, muted).oneLine())
                    .apply { setPadding(dp(14), 0, 0, 0); layoutParams = lp(0, -2, 1f) },
                iconBadge(R.drawable.ic_phone, teal, 52)).apply {
                background = rounded(card, 20)
                setPadding(dp(16), dp(14), dp(16), dp(14)); isClickable = true
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                setOnClickListener { callContact(name, number) }
                contentDescription = "Telepon $name"
            })
            if (number.isNotBlank()) p.addView(gridRow(listOf(
                wideButton("WhatsApp $name", R.drawable.ic_chat, card, ink) {
                    openWhatsApp(name, number)
                },
                wideButton("Pesan SMS", R.drawable.ic_chat, card, ink) {
                    openSms(name, number)
                }
            )).apply { setPadding(0, dp(4), 0, 0) })
        }
        // Papan nomor besar untuk nomor lain.
        var dialed = ""
        val dialText = text("Nomor lain", 24f, ink, true, true).apply {
            background = rounded(card, 16); setPadding(dp(12), dp(16), dp(12), dp(16))
            layoutParams = lp(-1, -2).apply { topMargin = dp(18) }
        }
        p.addView(dialText)
        listOf(listOf("1","2","3"), listOf("4","5","6"), listOf("7","8","9"),
               listOf("Hapus","0","+")).forEach { rowKeys ->
            p.addView(gridRow(rowKeys.map { key ->
                text(key, 24f, ink, true, true).apply {
                    background = rounded(card, 16)
                    setPadding(dp(8), dp(16), dp(8), dp(16)); isClickable = true
                    setOnClickListener {
                        dialed = when (key) {
                            "Hapus" -> dialed.dropLast(1)
                            else -> (dialed + key).take(18)
                        }
                        dialText.text = dialed.ifBlank { "Nomor lain" }
                    }
                    contentDescription = "Angka $key"
                }
            }).apply { setPadding(0, dp(4), 0, 0) })
        }
        p.addView(wideButton("Telepon nomor ini", R.drawable.ic_phone, teal, Color.WHITE) {
            if (dialed.isBlank()) toast("Ketik nomornya dulu.")
            else callContact(dialed, dialed)
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
        setContent(scroll(p))
    }

    private fun openWhatsApp(name: String, number: String) {
        val digits = number.filter { it.isDigit() }
        val intl = when {
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62" + digits.drop(1)
            else -> digits
        }
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW,
                Uri.parse("https://wa.me/$intl")))
        }.onFailure { toast("WhatsApp tidak bisa dibuka.") }
    }

    private fun openSms(name: String, number: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")))
        }.onFailure { toast("Pesan SMS tidak bisa dibuka.") }
    }

    private fun showMessages() {
        screen = "messages"
        val p = page()
        p.addView(text("Pesan keluarga", 28f, ink, true))
        p.addView(text("Pilih keluarga, lalu WhatsApp atau SMS. Hurufnya besar.",
            16f, muted).apply { setPadding(0, dp(6), 0, dp(12)) })
        contactList().forEach { (name, number, relation) ->
            val box = cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
            }
            box.addView(text(name, 23f, ink, true).oneLine())
            box.addView(text(if (number.isBlank()) "Nomor belum diisi keluarga"
                else relation.ifBlank { number }, 15f, muted).oneLine()
                .apply { setPadding(0, dp(3), 0, dp(10)) })
            if (number.isNotBlank()) box.addView(gridRow(listOf(
                wideButton("WhatsApp", R.drawable.ic_chat,
                    Color.parseColor("#1FA855"), Color.WHITE) { openWhatsApp(name, number) },
                wideButton("SMS", R.drawable.ic_chat, card, ink) { openSms(name, number) }
            )))
            p.addView(box)
        }
        p.addView(wideButton("Buka WhatsApp", R.drawable.ic_chat, card, ink) {
            launchPackage(listOf("com.whatsapp"), "WhatsApp")
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
        setContent(scroll(p))
    }

    // ---------- Notifikasi besar ----------
    private fun showNotifications() {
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

    // ---------- SOS opsional ----------
    private fun confirmSos() {
        val target = contactList().firstOrNull { it.second.isNotBlank() }
        if (target == null) {
            toast("Nomor keluarga belum diisi. Minta keluarga mengisinya di Pengaturan.")
            return
        }
        showDialog("Minta tolong keluarga?",
            "Pesan SOS akan disiapkan untuk ${target.first}. " +
            "Bila izin lokasi diberikan, tautan lokasi ikut disertakan. " +
            "Kamu masih bisa memeriksa pesannya sebelum terkirim.",
            null, "Siapkan pesan SOS", { sendSos(target.first, target.second); true })
    }

    private fun sendSos(name: String, number: String) {
        var locationText = ""
        runCatching {
            if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED) {
                val lm = getSystemService(Context.LOCATION_SERVICE)
                    as android.location.LocationManager
                val loc = lm.getLastKnownLocation(
                    android.location.LocationManager.NETWORK_PROVIDER)
                    ?: lm.getLastKnownLocation(
                        android.location.LocationManager.PASSIVE_PROVIDER)
                if (loc != null)
                    locationText = " Lokasi saya: https://maps.google.com/?q=" +
                        "${loc.latitude},${loc.longitude}"
            } else {
                requestPermissions(arrayOf(
                    android.Manifest.permission.ACCESS_COARSE_LOCATION), 11)
            }
        }
        val body = "SOS, saya ${fatherName()} minta tolong. Tolong hubungi saya." + locationText
        runCatching {
            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))
                .putExtra("sms_body", body))
        }.onFailure {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://wa.me/${number.filter { it.isDigit() }}?text=" +
                        Uri.encode(body))))
            }.onFailure { toast("Pesan SOS tidak bisa disiapkan.") }
        }
    }

    // ---------- Peramban dengan blokir iklan di dalam aplikasi ----------
    private fun showBrowser(startUrl: String = "https://www.google.com") {
        screen = "browser"
        // Peramban TIDAK dibungkus ScrollView: dulu WebView setinggi
        // 520dp di dalam ScrollView halaman, sentuhan gulir direbut
        // induknya sehingga halaman web tidak bisa digulir sama sekali
        // (laporan pengguna v0.7.0, halaman Google macet). Sekarang
        // kepala ringkas tetap di atas dan WebView mengisi sisa layar,
        // jadi gulir, zoom cubit, dan tautan langsung milik halaman.
        val p = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Ruang bawah setinggi navigasi melayang + marginnya, supaya
            // isi web paling bawah tidak tertutup navigasi.
            setPadding(dp(16), statusBarHeight() + dp(10), dp(16), dp(104))
            setBackgroundColor(bg)
        }
        p.addView(row(text("Internet", 24f, ink, true),
            text(if (prefs.getBoolean("adblock_browser", true))
                    "Iklan dikenal diblokir" else "Blokir iklan mati",
                13f, muted).apply { setPadding(dp(12), 0, 0, 0) }))
        val address = themedInput("Tulis alamat situs, contoh taspen.co.id", 16f)
            .apply {
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_URI
                imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
                setSingleLine(true)
            }
        lateinit var web: WebView
        fun openAddress() {
            var url = address.text.toString().trim()
            if (url.isBlank()) return
            if (!url.contains("://")) url =
                if (url.contains(".") && !url.contains(" ")) "https://$url"
                else "https://www.google.com/search?q=" + Uri.encode(url)
            if (prefs.getBoolean("peringatan_penipuan", true) &&
                Logic.suspiciousLink(url)) {
                showDialog("Hati-hati tautan ini",
                    "Alamat ini terlihat mencurigakan. Jangan masukkan " +
                    "PIN, kata sandi, atau kode OTP. Bila ragu, tanya keluarga dulu.",
                    null, "Tetap buka", { web.loadUrl(url); true })
            } else web.loadUrl(url)
        }
        address.setOnEditorActionListener { _, _, _ -> openAddress(); true }
        val go = text("Buka", 17f, Color.WHITE, true, true).apply {
            background = rounded(teal, 18)
            setPadding(dp(22), dp(14), dp(22), dp(14))
            isClickable = true; isFocusable = true
            contentDescription = "Buka alamat"
            setOnClickListener { tapFeedback(); openAddress() }
        }
        p.addView(row(address.apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f) },
            go.apply { layoutParams = LinearLayout.LayoutParams(-2, -2)
                .apply { marginStart = dp(8) } })
            .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            // Zoom cubit dua jari, tanpa tombol zoom bawaan yang ramai.
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            // Hemat data: gambar situs tidak dimuat otomatis.
            settings.loadsImagesAutomatically =
                !prefs.getBoolean("hemat_data", false)
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            background = rounded(card, 18)
            clipToOutline = true
            // Sentuhan di halaman web tidak boleh direbut induk mana pun.
            setOnTouchListener { v, event ->
                if (event.action == MotionEvent.ACTION_DOWN)
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                false
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?, request: WebResourceRequest?
                ): WebResourceResponse? {
                    val host = request?.url?.host
                    return if (prefs.getBoolean("adblock_browser", true) &&
                        Logic.isAdHost(host))
                        WebResourceResponse("text/plain", "utf-8",
                            ByteArrayInputStream(ByteArray(0)))
                    else null
                }
                override fun shouldOverrideUrlLoading(
                    view: WebView?, request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    val url = uri.toString()
                    // Tautan telepon/email/aplikasi dibuka aplikasi aslinya.
                    if (uri.scheme != "http" && uri.scheme != "https") {
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }.onFailure { toast("Tautan itu tidak bisa dibuka.") }
                        return true
                    }
                    if (prefs.getBoolean("peringatan_penipuan", true) &&
                        Logic.suspiciousLink(url)) {
                        showDialog("Hati-hati tautan ini",
                            "Alamat ini terlihat mencurigakan. Jangan masukkan " +
                            "PIN, kata sandi, atau kode OTP.",
                            null, "Tetap buka", { view?.loadUrl(url); true })
                        return true
                    }
                    return false
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    // Kotak alamat mengikuti halaman yang sedang dibuka,
                    // kecuali keluarga sedang mengetik di sana.
                    if (!address.hasFocus() && !url.isNullOrBlank())
                        address.setText(url)
                }
            }
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f).apply {
                topMargin = dp(10)
            }
            contentDescription = "Halaman internet, geser untuk menggulir"
        }
        p.addView(web)
        setContent(p)
        browserWeb = web
        web.loadUrl(startUrl)
    }

    private fun callContact(name: String, number: String) {
        if (number.isBlank()) {
            toast("Nomor $name belum diisi. Minta keluarga mengisinya di Pengaturan keluarga.")
            return
        }
        val uri = Uri.parse("tel:$number")
        if (checkSelfPermission(android.Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            startActivity(Intent(Intent.ACTION_CALL, uri))
        } else {
            showDialog("Izin menelepon",
                "HP akan meminta izin menelepon. Layar izin itu dari sistem " +
                "HP, tampilannya tidak bisa kami ubah. Ketuk Izinkan supaya " +
                "telepon keluarga bisa langsung tersambung.",
                null, "Lanjut", {
                    requestPermissions(arrayOf(android.Manifest.permission.CALL_PHONE), 7)
                    startActivity(Intent(Intent.ACTION_DIAL, uri))
                    true
                })
        }
    }

    private fun openStockLauncher() {
        // Cari launcher lain (Samsung One UI Home) dan buka; bila NestHome
        // sedang jadi layar utama, ini pindah keluar tanpa mengubah pengaturan.
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val others = packageManager.queryIntentActivities(home, PackageManager.MATCH_ALL)
            .filter { it.activityInfo.packageName != packageName }
        val samsung = others.firstOrNull { it.activityInfo.packageName.contains("samsung") }
            ?: others.firstOrNull()
        if (samsung != null) {
            try {
                startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).apply {
                    component = ComponentName(samsung.activityInfo.packageName, samsung.activityInfo.name)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }); return
            } catch (e: Exception) { /* lanjut ke pengaturan */ }
        }
        // Batas jujur: layar pengaturan HP adalah milik sistem Samsung,
        // tampilannya tidak bisa diganti. Jelaskan dulu bahasa awam.
        showDialog("Pengaturan HP Samsung",
            "Layar berikutnya adalah pengaturan bawaan HP Samsung, " +
            "tampilannya tidak bisa kami ubah. Pilih launcher bawaan " +
            "Samsung di sana, lalu kembali ke sini.",
            null, "Lanjut", {
                try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                catch (e: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                true
            })
    }

    // ---------- Folder ----------
    private fun showFolder(key: String) {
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

    // ---------- Semua aplikasi ----------
    private fun showAllApps() {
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
        val allFolderGrid = ReorderGrid(2, dp(10),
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
    private fun gatePin(action: () -> Unit) {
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

    /** Isian Pengaturan sebagai kartu berikon, senada Beranda. */
    private fun field(label: String, value: String, iconRes: Int, color: Int,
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
    private fun settingColor(hex: String) = Color.parseColor(hex)
    private fun groupIcon(id: String): Pair<Int, Int> = when (id) {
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
    private fun folderIcon(key: String): Pair<Int, Int> = when (key) {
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
    private fun widgetIcon(id: String): Pair<Int, Int> = when (id) {
        "kata" -> R.drawable.ic_sparkle to settingColor("#C98A1B")
        "sholat" -> R.drawable.ic_mosque to teal
        "taspen" -> R.drawable.ic_wallet to settingColor("#0B6B4F")
        "kalender" -> R.drawable.ic_calendar to settingColor("#2563A8")
        "cuaca" -> R.drawable.ic_cloud to settingColor("#1E88C7")
        "kontak" -> R.drawable.ic_people to settingColor("#C13584")
        "sering" -> R.drawable.ic_star to settingColor("#D97706")
        "catatan" -> R.drawable.ic_note to settingColor("#7A5A00")
        "pengingat" -> R.drawable.ic_bell to settingColor("#B91C1C")
        "foto" -> R.drawable.ic_photo to settingColor("#7C3AED")
        "jamdunia" -> R.drawable.ic_globe to settingColor("#0F766E")
        "terakhir" -> R.drawable.ic_clock to settingColor("#2563A8")
        "senter" -> R.drawable.ic_sun to settingColor("#D97706")
        "kalkulator" -> R.drawable.ic_grid to settingColor("#5B54C7")
        "hitung" -> R.drawable.ic_star to settingColor("#0EA5A4")
        "timer" -> R.drawable.ic_clock to settingColor("#B91C1C")
        "musik" -> R.drawable.ic_chat to settingColor("#1DB954")
        "peta" -> R.drawable.ic_globe to settingColor("#34A853")
        "cerita" -> R.drawable.ic_book to settingColor("#7C3AED")
        "suara" -> R.drawable.ic_chat to settingColor("#C2487A")
        "obat" -> R.drawable.ic_heart to settingColor("#C2487A")
        "acara" -> R.drawable.ic_calendar to settingColor("#2563A8")
        else -> R.drawable.ic_battery to settingColor("#2E7D32")
    }
    private fun profileIcon(id: String): Int = when (id) {
        "pns" -> R.drawable.ic_wallet
        "ibu" -> R.drawable.ic_heart
        "petani" -> R.drawable.ic_sun
        "pedagang" -> R.drawable.ic_shopping
        "guru", "mahasiswa", "anak" -> R.drawable.ic_book
        "kantoran" -> R.drawable.ic_work
        "lansia" -> R.drawable.ic_people
        "muslim" -> R.drawable.ic_mosque
        "anakceria" -> R.drawable.ic_sun
        else -> R.drawable.ic_grid
    }
    private fun styleIcon(id: String): Int = when (id) {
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
    private fun settingsHero(title: String, desc: String, iconRes: Int, color: Int): LinearLayout =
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
    private fun sectionHeader(iconRes: Int, color: Int, title: String,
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
    private fun settingAction(label: String, desc: String, iconRes: Int, color: Int,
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
    private fun settingChoice(label: String, iconRes: Int, color: Int,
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
    /** Kotak cari berikon, input desain sendiri senada tema. */
    private fun searchField(hint: String): Pair<FrameLayout, EditText> {
        val input = themedInput(hint, 17f).apply {
            setPadding(dp(52), dp(14), dp(16), dp(14))
            layoutParams = FrameLayout.LayoutParams(-1, -2)
        }
        val box = FrameLayout(this).apply {
            addView(input)
            addView(ImageView(this@MainActivity).apply {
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
    private fun showSettings() {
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
                    ImageView(this@MainActivity).apply {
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
    private fun settingToggle(label: String, desc: String, key: String,
                              default: Boolean, group: String,
                              iconRes: Int = R.drawable.ic_settings,
                              color: Int = teal,
                              refresh: Boolean = false): LinearLayout {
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
                        BirthdayReminderReceiver.scheduleBirthdayReminder(this@MainActivity)
                    if (key == "sapaan_pagi_suara" && on) maybeMorningGreeting()
                    if (key == "auto_close_enabled") {
                        AutoCloseEngine.schedule(this@MainActivity)
                        if (on) Thread {
                            runCatching {
                                AutoCloseEngine.runAutomatic(this@MainActivity)
                            }
                        }.start()
                    }
                    if (refresh) showSettingsGroup(group)
                }
                contentDescription = "$label ${if (on) "menyala" else "mati"}"
            }))
        return box
    }

    private fun showSettingsGroup(group: String,
                                  sub: String = if (group == settingsGroup)
                                      settingsSub else "") {
        screen = "settings-group"; settingsGroup = group
        settingsSub = if (group == "tampilan") sub else ""
        val p = page()
        val def = Logic.settingsGroups.firstOrNull { it.id == group }
        val (groupIconRes, groupColor) = groupIcon(group)
        // Tampilan sudah banyak isinya: digrouping subhalaman berikon
        // supaya tidak menumpuk pusing dalam satu halaman panjang.
        val subTitles = mapOf(
            "gaya" to ("Gaya tampilan" to
                "Dua belas gaya UI beda tata letak dan bentuk."),
            "wallpaper" to ("Wallpaper Beranda" to
                "Wallpaper terang dan gelap terpisah, masing-masing 24."),
            "tema" to ("Tema dan huruf" to
                "Terang atau gelap, kontras, dan ukuran huruf."),
            "gerakan" to ("Gerakan dan animasi" to
                "Gerakan avatar, karakter anak, dan mode edit."),
            "ikon" to ("Ikon aplikasi" to
                "Paket ikon, bentuk bulat/squircle/kotak, dan ukuran ikon."))
        val hero = subTitles[settingsSub]
        p.addView(settingsHero(hero?.first ?: def?.name ?: "Pengaturan",
            hero?.second ?: def?.desc ?: "", groupIconRes, groupColor))
        if (group == "tampilan" && settingsSub.isBlank()) {
            val lightName = Logic.wallpaper(lightWallpaperId)?.name
                ?: "Tanpa wallpaper"
            val darkName = Logic.darkWallpaper(darkWallpaperId)?.name
                ?: "Tanpa wallpaper"
            listOf(
                Triple("gaya", R.drawable.ic_palette to settingColor("#C2487A"),
                    "Gaya tampilan" to "Sekarang ${style.name}. Bento, grid, " +
                        "daftar besar, majalah, neon, anak, dan lainnya."),
                Triple("wallpaper", R.drawable.ic_photo to settingColor("#0EA5A4"),
                    "Wallpaper Beranda" to "Terang: $lightName. " +
                        "Gelap: $darkName. Masing-masing 24 pilihan."),
                Triple("tema", R.drawable.ic_contrast to settingColor("#2563A8"),
                    "Tema dan huruf" to "Sekarang " +
                        (if (dark) "gelap" else "krem terang") +
                        ", kontras, ukuran huruf, pembaca layar."),
                Triple("gerakan", R.drawable.ic_motion to settingColor("#D97706"),
                    "Gerakan dan animasi" to "Avatar dan karakter anak " +
                        (if (prefs.getBoolean("animasi", true)) "bergerak. "
                         else "diam. ") +
                        "Animasi ganti screen: ${screenAnimation().name}."),
                Triple("ikon", R.drawable.ic_grid to settingColor("#2563A8"),
                    "Ikon aplikasi" to "Paket, bentuk, dan ukuran ikon aplikasi.")
            ).forEach { (subId, iconColor, titleDesc) ->
                p.addView(settingAction(titleDesc.first, titleDesc.second,
                    iconColor.first, iconColor.second) {
                    showSettingsGroup("tampilan", subId)
                }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            }
        }

        if (group == "profil") {
        // Profil: pensiunan PNS + 10 profil general, nuansa dan tata letak beda.
        p.addView(sectionHeader(R.drawable.ic_user, settingColor("#C2487A"),
            "Pilih profil",
            "Profil ini khusus pensiunan PNS. Profil lain lebih umum, nuansa " +
            "warna, sapaan, aplikasi depan, folder, dan tata letaknya berbeda. " +
            "Kontak dan isi folder tidak hilang saat profil diganti."))
        Logic.profiles.chunked(2).forEach { pair ->
            val cells = pair.map { pr ->
                val selected = pr.id == prof.id
                col(row(
                    iconBadge(profileIcon(pr.id),
                        if (selected) Color.WHITE else Color.parseColor(pr.primary), 38),
                    text(pr.name, 15f, if (selected) Color.WHITE else ink, true)
                        .apply {
                            setPadding(dp(8), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                            setLineSpacing(0f, 1.1f)
                        }),
                    text(pr.desc, 12f, if (selected) Color.WHITE else muted)
                        .apply { setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.15f) },
                    text(if (selected) "Sedang dipakai" else "Ketuk untuk memakai",
                        12f, if (selected) Color.WHITE else teal, true)
                        .apply { setPadding(0, dp(5), 0, 0) }).apply {
                    background = rounded(if (selected) teal else card, 16)
                    setPadding(dp(12), dp(11), dp(12), dp(11)); isClickable = true
                    setOnClickListener {
                        prefs.edit().putString("profile", pr.id).apply()
                        toast("Profil ${pr.name} dipakai."); showSettingsGroup(group)
                    }
                    contentDescription = "Profil ${pr.name}"
                }
            }.toMutableList<View>()
            while (cells.size < 2) cells.add(View(this))
            p.addView(gridRow(cells))
        }

        p.addView(settingAction("Avatar",
            "50 gambar diri laki-laki, perempuan, anak, lansia, dan " +
            "pekerjaan. Diatur di halaman Avatar sendiri supaya tidak bingung.",
            R.drawable.ic_user, settingColor("#D97706")) {
            showSettingsGroup("avatar", "")
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
        p.addView(settingAction("Gerakan dan animasi",
            "Avatar dan karakter anak bergerak atau diam, diatur di " +
            "Tampilan supaya tidak menumpuk di sini.",
            R.drawable.ic_motion, settingColor("#D97706")) {
            showSettingsGroup("tampilan", "gerakan")
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })

        }
        if (group == "nama") {
        p.addView(sectionHeader(R.drawable.ic_user, teal, "Nama sapaan",
            "Nama ini yang disapa di Beranda. Halaman ini khusus nama, " +
            "tidak dicampur profil atau kontak keluarga."))
        val (nameCard, father) = field("Nama sapaan", fatherName(),
            R.drawable.ic_user, teal)
        p.addView(nameCard)
        val preview = cardBox().apply {
            layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        }
        val previewText = text("", 20f, teal, true).apply {
            setLineSpacing(0f, 1.15f)
        }
        fun refreshPreview() {
            val name = father.text.toString().trim().ifBlank { prof.defaultName }
            previewText.text = "${Logic.greeting(Calendar.getInstance()
                .get(Calendar.HOUR_OF_DAY))}, $name"
        }
        preview.addView(row(iconBadge(R.drawable.ic_home, gold, 46),
            col(text("Contoh di Beranda", 13f, muted, true), previewText)
                .apply { setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
        p.addView(preview)
        refreshPreview()
        father.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) = refreshPreview()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        p.addView(row(iconBadge(R.drawable.ic_star, gold, 42),
            text("Pilihan cepat", 17f, ink, true).apply {
                setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
            }).apply { setPadding(0, dp(18), 0, dp(2)) })
        val quickHolder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL }
        fun renderQuick() {
            quickHolder.removeAllViews()
            listOf(listOf("Pak", "Bapak", "Mbah"),
                   listOf("Bu", "Ibu", "Kak")).forEach { names ->
                quickHolder.addView(gridRow(names.map { name ->
                    settingChoice(name, R.drawable.ic_user, teal,
                        father.text.toString().trim() == name) {
                        father.setText(name); father.setSelection(name.length)
                        refreshPreview(); renderQuick()
                    }
                }).apply { setPadding(0, dp(8), 0, 0) })
            }
        }
        renderQuick()
        p.addView(quickHolder)
        p.addView(settingAction("Simpan nama sapaan",
            "Sapaan di Beranda langsung memakai nama ini.",
            R.drawable.ic_check, teal, teal, Color.WHITE) {
            prefs.edit()
                .putString("father", father.text.toString().trim()
                    .ifBlank { prof.defaultName })
                .putBoolean("father_custom", true).apply()
            toast("Nama sapaan sudah disimpan."); showHome()
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
        }
        if (group == "tampilan" && settingsSub == "gaya") {
        p.addView(sectionHeader(R.drawable.ic_palette, settingColor("#C2487A"),
            "Gaya tampilan",
            "Dua belas gaya UI yang beda tata letak dan bentuk, bukan cuma " +
            "warna. Gaya dipilih terpisah dari profil dan nama, tersimpan " +
            "untuk profil ${prof.name}. Widget, folder, kontak, dan urutan " +
            "Beranda tetap sama di gaya apa pun."))
        Logic.uiStyles.chunked(2).forEach { pair ->
            val cells = pair.map { st ->
                val selected = st.id == style.id
                val previewBg = if (st.bg.isNotEmpty()) Color.parseColor(st.bg)
                    else Color.parseColor(prof.bg)
                val previewCard = if (st.card.isNotEmpty()) Color.parseColor(st.card)
                    else Color.WHITE
                val previewPrimary = if (st.primary.isNotEmpty())
                    Color.parseColor(st.primary) else teal
                val previewAccent = if (st.accent.isNotEmpty())
                    Color.parseColor(st.accent) else gold
                // Pratinjau mini: latar, kartu, dan ubin gaya itu sendiri.
                val mini = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        setColor(previewBg)
                        cornerRadius = dp(minOf(st.radius, 18)).toFloat()
                        setStroke(dp(1), cardStroke)
                    }
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    addView(View(this@MainActivity).apply {
                        background = rounded(previewPrimary, 6)
                        layoutParams = lp(dp(52), dp(9))
                    })
                    if (st.layout == 1) {
                        repeat(3) {
                            addView(View(this@MainActivity).apply {
                                background = GradientDrawable().apply {
                                    setColor(previewCard)
                                    cornerRadius = dp(minOf(st.radius, 12)).toFloat()
                                    setStroke(dp(1), cardStroke)
                                }
                                layoutParams = lp(-1, dp(16))
                                    .apply { topMargin = dp(6) }
                            })
                        }
                    } else {
                        repeat(2) { rowIdx ->
                            addView(LinearLayout(this@MainActivity).apply {
                                orientation = LinearLayout.HORIZONTAL
                                repeat(2) { colIdx ->
                                    addView(View(this@MainActivity).apply {
                                        background = GradientDrawable().apply {
                                            setColor(if (st.colorful)
                                                pastelStrong(if ((rowIdx + colIdx) % 2 == 0)
                                                    previewPrimary else previewAccent)
                                                else previewCard)
                                            cornerRadius =
                                                dp(minOf(st.radius, 14)).toFloat()
                                            setStroke(dp(1), cardStroke)
                                        }
                                        layoutParams = LinearLayout.LayoutParams(
                                            0, dp(24), 1f).apply {
                                            if (colIdx == 0) rightMargin = dp(6)
                                        }
                                    })
                                }
                                layoutParams = lp(-1, -2).apply { topMargin = dp(6) }
                            })
                        }
                    }
                }
                col(mini,
                    row(iconBadge(styleIcon(st.id),
                            if (selected) Color.WHITE else previewPrimary, 34),
                        text(st.name, 15f, if (selected) Color.WHITE else ink, true)
                            .apply {
                                setPadding(dp(8), 0, 0, 0)
                                layoutParams = lp(0, -2, 1f)
                                setLineSpacing(0f, 1.1f)
                            }).apply { setPadding(0, dp(9), 0, 0) },
                    text(st.desc, 12f, if (selected) Color.WHITE else muted)
                        .apply { setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.15f) },
                    text(if (selected) "Sedang dipakai" else "Ketuk untuk memakai",
                        12f, if (selected) Color.WHITE else teal, true)
                        .apply { setPadding(0, dp(5), 0, 0) }).apply {
                    background = rounded(if (selected) teal else card, 16)
                    setPadding(dp(11), dp(11), dp(11), dp(11)); isClickable = true
                    setOnClickListener {
                        prefs.edit().putString("style_${prof.id}", st.id).apply()
                        toast("Gaya ${st.name} dipakai untuk profil ${prof.name}.")
                        showSettingsGroup(group)
                    }
                    contentDescription = "Gaya tampilan ${st.name}"
                }
            }.toMutableList<View>()
            while (cells.size < 2) cells.add(View(this))
            p.addView(gridRow(cells))
        }
        }
        if (group == "tampilan" && settingsSub == "wallpaper") {
        // Wallpaper terang dan gelap terpisah jelas, masing-masing 24
        // hasil generate dewasa dan anak. Tema terang memakai pilihan
        // terang, tema gelap memakai pilihan gelap, tulisan tetap
        // terbaca karena ada lapisan penenang di atas gambar.
        fun wallpaperCell(id: String, name: String, darkChoice: Boolean,
                          preview: View): View {
            val selected = (if (darkChoice) darkWallpaperId
                            else lightWallpaperId) == id
            return col(preview, text(name, 11f,
                    if (selected) Color.WHITE else ink, selected, true).oneLine()
                    .apply { setPadding(dp(2), dp(6), dp(2), 0) },
                text(if (selected) "Sedang dipakai" else "Ketuk untuk memakai",
                    10f, if (selected) Color.WHITE else muted, false, true).oneLine()
                    .apply { setPadding(dp(2), dp(2), dp(2), 0) }).apply {
                background = rounded(if (selected) teal else card, 16)
                setPadding(dp(7), dp(7), dp(7), dp(9)); isClickable = true
                setOnClickListener {
                    prefs.edit().putString(
                        if (darkChoice) "wallpaper_gelap_${prof.id}"
                        else "wallpaper_${prof.id}", id).apply()
                    toast(when {
                        id == "tanpa" && darkChoice ->
                            "Wallpaper gelap dimatikan."
                        id == "tanpa" -> "Wallpaper terang dimatikan."
                        darkChoice ->
                            "Wallpaper gelap $name dipakai untuk profil ${prof.name}."
                        else ->
                            "Wallpaper terang $name dipakai untuk profil ${prof.name}."
                    })
                    showSettingsGroup(group)
                }
                contentDescription =
                    "Wallpaper ${if (darkChoice) "gelap" else "terang"} $name"
            }
        }
        fun wallpaperGrid(defs: List<Logic.WallpaperDef>, darkChoice: Boolean) {
            val cells = mutableListOf<View>()
            cells.add(wallpaperCell("tanpa", "Tanpa wallpaper", darkChoice,
                FrameLayout(this).apply {
                    background = GradientDrawable().apply {
                        setColor(if (darkChoice) Color.parseColor("#14201D")
                                 else bg)
                        cornerRadius = dp(12).toFloat()
                        setStroke(dp(1), cardStroke)
                    }
                    addView(iconBadge(R.drawable.ic_photo, teal, 40),
                        FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER))
                    layoutParams = LinearLayout.LayoutParams(-1, dp(96))
                }))
            defs.forEach { def ->
                cells.add(wallpaperCell(def.id, def.name, darkChoice,
                    ImageView(this).apply {
                        setImageResource(wallpaperResOf(def.id))
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        background = GradientDrawable().apply {
                            setColor(card); cornerRadius = dp(12).toFloat()
                            setStroke(dp(1), cardStroke)
                        }
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) =
                                o.setRoundRect(0, 0, v.width, v.height,
                                    dp(12).toFloat())
                        }
                        clipToOutline = true
                        layoutParams = LinearLayout.LayoutParams(-1, dp(96))
                        contentDescription = "Pratinjau wallpaper ${def.name}"
                    }))
            }
            cells.chunked(3).forEach { chunk ->
                val rowCells = chunk.toMutableList()
                while (rowCells.size < 3) rowCells.add(View(this))
                p.addView(gridRow(rowCells))
            }
        }
        p.addView(sectionHeader(R.drawable.ic_sun, settingColor("#D97706"),
            "Wallpaper terang",
            "Dua puluh empat wallpaper terang untuk tema krem terang. " +
            "Pilihan tersimpan untuk profil ${prof.name}. " +
            "Kontras tinggi mematikan wallpaper."))
        wallpaperGrid(Logic.wallpapers, false)
        p.addView(sectionHeader(R.drawable.ic_moon, settingColor("#5B54C7"),
            "Wallpaper gelap",
            "Dua puluh empat wallpaper gelap untuk tema gelap, jumlahnya " +
            "sama dengan yang terang. Latar gelap supaya tulisan putih " +
            "Beranda tetap terbaca."))
        wallpaperGrid(Logic.darkWallpapers, true)
        }
        if (group == "tampilan" && settingsSub == "tema") {
        p.addView(sectionHeader(R.drawable.ic_moon, settingColor("#5B54C7"),
            "Tema terang atau gelap",
            "Bawaan krem terang. Gelap hanya bila keluarga memilihnya; " +
            "tema gelap memakai wallpaper gelap pilihan keluarga."))
        p.addView(gridRow(listOf(
            settingChoice("Krem terang", R.drawable.ic_sun, settingColor("#D97706"), !dark) {
                prefs.edit().putString("theme", "terang").apply(); dark = false
                prepareEdgeToEdge(); showSettingsGroup(group)
            },
            settingChoice("Gelap", R.drawable.ic_moon, settingColor("#5B54C7"), dark) {
                prefs.edit().putString("theme", "gelap").apply(); dark = true
                prepareEdgeToEdge(); showSettingsGroup(group)
            }
        )).apply { setPadding(0, dp(8), 0, 0) })

        }
        if (group == "tampilan" && settingsSub == "tema") {
            p.addView(sectionHeader(R.drawable.ic_eye, settingColor("#0F766E"),
                "Keterbacaan", "Untuk mata yang sulit membaca warna lembut atau huruf kecil."))
            p.addView(settingToggle("Kontras tinggi",
                "Tulisan hitam pekat di latar putih, untuk mata yang sulit membaca warna lembut.",
                "kontras_tinggi", false, group,
                R.drawable.ic_contrast, settingColor("#173B35")))
            p.addView(row(iconBadge(R.drawable.ic_text_size, settingColor("#2563A8"), 42),
                text("Ukuran huruf", 17f, ink, true).apply {
                    setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                }).apply { setPadding(0, dp(16), 0, dp(2)) })
            p.addView(gridRow(listOf(1f, 1.15f, 1.3f).map { scale ->
                settingChoice(
                    when (scale) { 1f -> "Biasa"; 1.15f -> "Besar"; else -> "Sangat besar" },
                    R.drawable.ic_text_size, settingColor("#2563A8"), fontScale == scale) {
                    prefs.edit().putFloat("ukuran_huruf", scale).apply()
                    showSettingsGroup(group)
                }
            }).apply { setPadding(0, dp(8), 0, 0) })
            val talkBox = cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(R.drawable.ic_volume, settingColor("#5B54C7"), 44),
                    col(text("Pembaca layar", 16f, ink, true),
                        text("Tombol dan kartu sudah diberi nama yang dibacakan " +
                            "TalkBack. Nyalakan TalkBack di pengaturan HP bila perlu.",
                            14f, muted).apply {
                            setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.22f)
                        }).apply {
                        setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                    }))
            }
            p.addView(talkBox)
        }
        if (group == "tampilan" && settingsSub == "gerakan") {
            p.addView(sectionHeader(R.drawable.ic_motion, settingColor("#D97706"),
                "Gerakan dan animasi",
                "Gerakan halus di Beranda. Matikan bila gerakan mengganggu " +
                "atau HP terasa berat."))
            p.addView(settingToggle("Gerakan avatar dan karakter anak",
                "Avatar bergerak halus; gaya Anak Ceria Animasi matahari, " +
                "awan, bintang, kelinci, burung, dan kucingnya ikut " +
                "bergerak, tombol anak memantul, dan kartu bergoyang " +
                "pelan di mode edit. Matikan berarti semuanya diam.",
                "animasi", true, group, R.drawable.ic_motion,
                settingColor("#D97706")))
            // v0.8.4: 12 animasi ganti screen, tersimpan per profil,
            // dipilih langsung terlihat pratinjaunya di bawah ini.
            p.addView(sectionHeader(R.drawable.ic_motion,
                settingColor("#5B54C7"), "Animasi ganti screen",
                if (Logic.isParentHomeProfile(prof.id))
                    "Profil ${prof.name} hanya 1 screen scroll ke bawah, " +
                    "jadi pilihan ini tidak mengubah Berandanya. Pilihan " +
                    "tetap tersimpan untuk profil ini."
                else "Geser samping di Beranda mengikuti jari, lalu " +
                    "selesai dengan animasi ini. Pilihan tersimpan " +
                    "untuk profil ${prof.name}; ketuk pilihan untuk " +
                    "melihat pratinjaunya langsung."))
            val animIcons = mapOf(
                "geser" to R.drawable.ic_touch,
                "memudar" to R.drawable.ic_eye,
                "zoom-masuk" to R.drawable.ic_search,
                "zoom-keluar" to R.drawable.ic_resize,
                "kubus" to R.drawable.ic_grid,
                "lipat" to R.drawable.ic_book,
                "melambung" to R.drawable.ic_sparkle,
                "skala" to R.drawable.ic_resize,
                "parallax" to R.drawable.ic_palette,
                "miring" to R.drawable.ic_motion,
                "gelombang" to R.drawable.ic_sun,
                "tanpa" to R.drawable.ic_ban)
            Logic.screenAnimations.chunked(3).forEach { chunk ->
                val cells = chunk.map { anim ->
                    settingChoice(anim.name,
                        animIcons[anim.id] ?: R.drawable.ic_motion,
                        settingColor("#5B54C7"),
                        screenAnimation().id == anim.id) {
                        prefs.edit().putString(
                            "screen_anim_${prof.id}", anim.id).apply()
                        pendingScreenAnimPreview = true
                        showSettingsGroup(group)
                    }
                }.toMutableList<View>()
                while (cells.size < 3) cells.add(View(this))
                p.addView(gridRow(cells).apply { setPadding(0, dp(8), 0, 0) })
            }
            val chosenAnim = screenAnimation()
            p.addView(text("${chosenAnim.name}: ${chosenAnim.desc}",
                14f, muted).apply {
                setPadding(dp(4), dp(10), dp(4), 0)
                setLineSpacing(0f, 1.25f)
            })
            // Pratinjau langsung: dua screen mini berpindah memakai
            // transform yang sama persis dengan Beranda asli.
            val previewBox = FrameLayout(this).apply {
                background = rounded(card, 20)
                layoutParams = lp(-1, dp(158)).apply { topMargin = dp(10) }
                contentDescription = "Pratinjau animasi ${chosenAnim.name}"
            }
            fun previewPanel(label: String, fill: Int, textColor: Int) =
                col(iconBadge(R.drawable.ic_home,
                        if (fill == teal) Color.WHITE else teal, 46),
                    text(label, 19f, textColor, true).apply {
                        setPadding(0, dp(8), 0, 0)
                    },
                    text(chosenAnim.name, 13f, textColor).apply {
                        setPadding(0, dp(3), 0, 0)
                    }).apply {
                    gravity = Gravity.CENTER
                    background = rounded(fill, 18)
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                }
            val previewOld = previewPanel("Screen 1", tealSoft, ink)
            val previewNew = previewPanel("Screen 2", teal, Color.WHITE)
            previewNew.alpha = 0f
            previewBox.addView(previewOld, FrameLayout.LayoutParams(-1, -1)
                .apply { setMargins(dp(12), dp(12), dp(12), dp(12)) })
            previewBox.addView(previewNew, FrameLayout.LayoutParams(-1, -1)
                .apply { setMargins(dp(12), dp(12), dp(12), dp(12)) })
            p.addView(previewBox)
            if (pendingScreenAnimPreview) {
                pendingScreenAnimPreview = false
                previewBox.post {
                    // Pratinjau langsung terlihat, bukan di bawah lipatan.
                    currentScrollView?.smoothScrollTo(0,
                        (previewBox.top - dp(16)).coerceAtLeast(0))
                    if (chosenAnim.id == "tanpa" ||
                        !prefs.getBoolean("animasi", true)) {
                        previewOld.alpha = 0f; previewNew.alpha = 1f
                    } else ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 620
                        interpolator = if (chosenAnim.id == "melambung")
                            OvershootInterpolator(0.9f)
                        else DecelerateInterpolator(1.6f)
                        addUpdateListener {
                            val progress = it.animatedValue as Float
                            applyScreenTransform(previewOld, chosenAnim.id,
                                -progress)
                            applyScreenTransform(previewNew, chosenAnim.id,
                                1f - progress)
                        }
                        start()
                    }
                }
            }
            p.addView(settingAction("Avatar Beranda",
                "50 gambar diri dipilih di halaman Avatar sendiri.",
                R.drawable.ic_smile, settingColor("#C2487A")) {
                showSettingsGroup("avatar", "")
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(settingAction("Jumlah screen Beranda",
                if (Logic.isParentHomeProfile(prof.id))
                    "Profil ${prof.name} hanya 1 screen yang digulir " +
                    "ke bawah, seperti kebutuhan orang tua."
                else "Profil ${prof.name} sekarang ${homePageCount()} " +
                    "screen geser samping seperti launcher umum. " +
                    "Jumlahnya 2 atau 3 screen, diatur keluarga.",
                R.drawable.ic_grid, settingColor("#0EA5A4")) {
                showSettingsGroup("aplikasi")
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(sectionHeader(R.drawable.ic_touch,
                settingColor("#0EA5A4"), "Gestur layar Beranda",
                "Geser kiri atau kanan pindah screen Beranda, cubit dua " +
                "jari masuk mode edit, ketuk tiga jari menyalakan atau " +
                "mematikan senter. Screen samping pas satu layar, " +
                "tidak dicampur gulir ke bawah."))
            p.addView(settingToggle("Geser pindah screen",
                "Geser kiri ke screen berikutnya, geser kanan kembali. " +
                "Profil orang tua hanya satu screen.",
                "gestur_geser_halaman", true, group,
                R.drawable.ic_touch, settingColor("#0EA5A4")))
            p.addView(settingToggle("Cubit untuk edit Beranda",
                "Cubit dua jari di Beranda masuk mode edit posisi blok.",
                "gestur_cubit_edit", true, group,
                R.drawable.ic_resize, settingColor("#D97706")))
            p.addView(settingToggle("Ketuk tiga jari untuk senter",
                "Ketuk layar Beranda dengan tiga jari bersamaan.",
                "gestur_tiga_jari_senter", true, group,
                R.drawable.ic_sun, settingColor("#D97706")))
            p.addView(sectionHeader(R.drawable.ic_home, teal,
                "Mode satu tangan",
                "Isi Beranda turun mendekati jempol, separuh layar bawah. " +
                "Juga bisa dinyalakan dari panel geser bawah."))
            p.addView(settingToggle("Mode satu tangan",
                "Beranda turun separuh supaya mudah dijangkau satu jempol.",
                "mode_satu_tangan", false, group,
                R.drawable.ic_home, teal))
        }

        if (group == "avatar") {
            p.addView(sectionHeader(R.drawable.ic_user, settingColor("#D97706"),
                "Avatar",
                "50 gambar diri hasil generate: laki-laki, perempuan, anak, " +
                "remaja, dewasa, lansia, dan beragam pekerjaan. Halaman ini " +
                "khusus avatar, terpisah dari Profil dan Nama supaya tidak " +
                "bingung. Pilihan tersimpan untuk profil ${prof.name}."))
            p.addView(row(avatarView(84, true),
                col(text(avatarNames[avatarIndex()], 20f, ink, true),
                    text("Sedang dipakai di Beranda profil ${prof.name}. " +
                        "Avatar bergerak halus; gerakan bisa dimatikan di bawah.",
                        14f, muted).apply {
                        setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.25f)
                    }).apply {
                    setPadding(dp(14), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                }).apply {
                background = rounded(card, 20)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
            })
            // Saringan kelompok avatar, simetris dua baris.
            Logic.avatarGroups.chunked(4).forEach { chunk ->
                val cells = chunk.map { (id, name) ->
                    settingChoice(name, R.drawable.ic_user,
                        settingColor("#D97706"), avatarFilter == id) {
                        avatarFilter = id; showSettingsGroup("avatar", "")
                    }
                }.toMutableList<View>()
                while (cells.size < 4) cells.add(View(this))
                p.addView(gridRow(cells).apply { setPadding(0, dp(8), 0, 0) })
            }
            Logic.avatarIndices(avatarFilter).chunked(5).forEach { chunk ->
                val cells = chunk.map { i ->
                    val selected = i == avatarIndex()
                    col(ImageView(this).apply {
                        setImageResource(avatarRes[i])
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL; setColor(goldSoft)
                            setStroke(dp(if (selected) 4 else 1),
                                if (selected) teal else gold)
                        }
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) =
                                o.setOval(0, 0, v.width, v.height)
                        }
                        clipToOutline = true
                        layoutParams = LinearLayout.LayoutParams(dp(54), dp(54))
                    }, text(avatarNames[i], 10f, ink, selected, true).apply {
                        setPadding(0, dp(4), 0, 0); maxLines = 2
                    }).apply {
                        gravity = Gravity.CENTER_HORIZONTAL; isClickable = true
                        setPadding(dp(2), dp(6), dp(2), dp(6))
                        if (selected) background = rounded(tealSoft, 14)
                        setOnClickListener {
                            prefs.edit().putInt("avatar_${prof.id}", i).apply()
                            toast("Avatar ${avatarNames[i]} dipakai.")
                            showSettingsGroup("avatar", "")
                        }
                        contentDescription = "Avatar ${avatarNames[i]}"
                    }
                }.toMutableList<View>()
                while (cells.size < 5) cells.add(View(this))
                p.addView(gridRow(cells))
            }
            p.addView(settingToggle("Gerakan avatar",
                "Avatar Beranda bergerak halus naik-turun. Matikan bila " +
                "gerakan mengganggu atau HP terasa berat.",
                "animasi", true, group, R.drawable.ic_motion,
                settingColor("#D97706")))
        }
        if (group == "ilustrasi") {
            p.addView(sectionHeader(R.drawable.ic_photo, settingColor("#0F766E"),
                "Ilustrasi Beranda",
                "50 gambar untuk di kanan jam Beranda: masjid, rumah, " +
                "sawah, gunung, pantai, kota, anak, keluarga, hewan " +
                "lucu, bunga, dan lain-lain. Halaman ini khusus " +
                "ilustrasi, terpisah dari Avatar dan Tampilan supaya " +
                "tidak bingung. Pilihan tersimpan untuk profil " +
                "${prof.name}; ukuran gambar tetap sama dan tidak " +
                "mengganggu jam."))
            val curIlustrasi = ilustrasiIndex()
            p.addView(row(
                if (curIlustrasi == -1) iconBadge(R.drawable.ic_ban, muted, 84)
                else ilustrasiView(curIlustrasi, 117, 108),
                col(text(Logic.illustrationLabel(curIlustrasi), 20f, ink, true),
                    text("Sedang dipakai di kanan jam Beranda profil " +
                        "${prof.name}. Ketuk gambar di bawah untuk mengganti.",
                        14f, muted).apply {
                        setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.25f)
                    }).apply {
                    setPadding(dp(14), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                }).apply {
                background = rounded(card, 20)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
            })
            p.addView(gridRow(listOf(
                settingChoice("Tanpa ilustrasi", R.drawable.ic_ban, muted,
                    curIlustrasi == -1) {
                    prefs.edit().putInt("ilustrasi_${prof.id}", -1).apply()
                    toast("Beranda tanpa ilustrasi.")
                    showSettingsGroup("ilustrasi", "")
                },
                settingChoice("Garis emas bawaan", R.drawable.ic_mosque, gold,
                    curIlustrasi == -2) {
                    prefs.edit().putInt("ilustrasi_${prof.id}", -2).apply()
                    toast("Ilustrasi garis emas bawaan dipakai.")
                    showSettingsGroup("ilustrasi", "")
                })).apply { setPadding(0, dp(10), 0, 0) })
            Logic.illustrationGroups.chunked(4).forEach { chunk ->
                val cells = chunk.map { name ->
                    settingChoice(name, R.drawable.ic_photo,
                        settingColor("#0F766E"), ilustrasiFilter == name) {
                        ilustrasiFilter = name; showSettingsGroup("ilustrasi", "")
                    }
                }.toMutableList<View>()
                while (cells.size < 4) cells.add(View(this))
                p.addView(gridRow(cells).apply { setPadding(0, dp(8), 0, 0) })
            }
            Logic.illustrationIndices(ilustrasiFilter).chunked(3).forEach { chunk ->
                val cells = chunk.map { i ->
                    val selected = i == curIlustrasi
                    col(ilustrasiView(i, 96, 88),
                        text(Logic.illustrations[i].first, 11f, ink,
                            selected, true).apply {
                            setPadding(0, dp(4), 0, 0); maxLines = 2
                        }).apply {
                        gravity = Gravity.CENTER_HORIZONTAL; isClickable = true
                        setPadding(dp(3), dp(6), dp(3), dp(6))
                        if (selected) background = rounded(tealSoft, 14)
                        setOnClickListener {
                            prefs.edit().putInt("ilustrasi_${prof.id}", i).apply()
                            toast("Ilustrasi ${Logic.illustrations[i].first} dipakai.")
                            showSettingsGroup("ilustrasi", "")
                        }
                        contentDescription =
                            "Ilustrasi ${Logic.illustrations[i].first}"
                    }
                }.toMutableList<View>()
                while (cells.size < 3) cells.add(View(this))
                p.addView(gridRow(cells))
            }
        }
        if (group == "tampilan" && settingsSub == "ikon") {
            p.addView(sectionHeader(R.drawable.ic_grid, settingColor("#2563A8"),
                "Paket ikon",
                "Bawaan HP memakai ikon asli aplikasi. NestHome memakai ikon " +
                "vektor pastel sendiri. Monokrom membuat ikon abu-abu, " +
                "Lembut memudarkan warnanya. Adaptif memberi latar pastel " +
                "mengikuti gaya, wallpaper, dan tema terang atau gelap."))
            listOf(
                Triple("hp", "Bawaan HP", R.drawable.ic_grid),
                Triple("nesthome", "NestHome pastel", R.drawable.ic_home),
                Triple("monokrom", "Monokrom", R.drawable.ic_contrast),
                Triple("lembut", "Warna lembut", R.drawable.ic_palette),
                Triple("adaptif", "Adaptif wallpaper", R.drawable.ic_sparkle)
            ).chunked(2).forEach { pair ->
                p.addView(gridRow(pair.map { (id, name, icon) ->
                    settingChoice(name, icon, settingColor("#2563A8"),
                        (prefs.getString("icon_pack", "hp") ?: "hp") == id) {
                        prefs.edit().putString("icon_pack", id).apply()
                        showSettingsGroup(group)
                    }
                }).apply { setPadding(0, dp(8), 0, 0) })
            }
            p.addView(sectionHeader(R.drawable.ic_star, settingColor("#D97706"),
                "Bentuk ikon", "Bulat, squircle, atau kotak."))
            p.addView(gridRow(listOf(
                "bulat" to "Bulat", "squircle" to "Squircle",
                "kotak" to "Kotak").map { (id, name) ->
                settingChoice(name, R.drawable.ic_grid, settingColor("#D97706"),
                    (prefs.getString("icon_shape", "squircle") ?: "squircle") == id) {
                    prefs.edit().putString("icon_shape", id).apply()
                    showSettingsGroup(group)
                }
            }).apply { setPadding(0, dp(8), 0, 0) })
            p.addView(sectionHeader(R.drawable.ic_text_size, settingColor("#2563A8"),
                "Ukuran ikon", "Kecil, biasa, atau besar."))
            p.addView(gridRow(listOf(
                0.85f to "Kecil", 1f to "Biasa", 1.2f to "Besar").map { (scale, name) ->
                settingChoice(name, R.drawable.ic_grid, settingColor("#2563A8"),
                    prefs.getFloat("icon_size", 1f) == scale) {
                    prefs.edit().putFloat("icon_size", scale).apply()
                    showSettingsGroup(group)
                }
            }).apply { setPadding(0, dp(8), 0, 0) })
            p.addView(cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
                addView(row(
                    appIconViewPkg("WhatsApp", listOf("com.whatsapp"), 54,
                        R.drawable.ic_chat, settingColor("#1FA855")),
                    appIconViewPkg("Gmail", listOf("com.google.android.gm"), 54,
                        R.drawable.ic_chat, settingColor("#D93025")),
                    appIconViewPkg("Kamera",
                        listOf("com.sec.android.app.camera", "com.android.camera2"),
                        54, R.drawable.ic_camera, gold),
                    col(text("Contoh ikon", 16f, ink, true),
                        text("Angka merah adalah badge notifikasi belum dibaca.",
                            13f, muted).apply {
                            setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f)
                        }).apply {
                        setPadding(dp(12), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                    }))
            })
        }
        if (group == "aplikasi") {
        p.addView(sectionHeader(R.drawable.ic_folder, settingColor("#2563A8"),
            "Folder aplikasi",
            "Tambah aplikasi terpasang ke folder. Posisi folder dan isi folder " +
            "juga bisa diseret langsung di Beranda dan di dalam folder."))
        listOf("sering", "sosmed", "bank", "belanja", "belajar", "kerja", "keluarga").forEach { key ->
            val (fIcon, fColor) = folderIcon(key)
            val added = customApps(key)
            val box = cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(fIcon, fColor, 46),
                    col(text(folderTitle(key), 17f, ink, true)
                            .apply { setLineSpacing(0f, 1.1f) },
                        text(if (added.isEmpty()) "Belum ada aplikasi tambahan"
                             else "${added.size} aplikasi tambahan", 13f, muted)
                            .apply { setPadding(0, dp(2), 0, 0) })
                        .apply { setPadding(dp(11), 0, dp(8), 0); layoutParams = lp(0, -2, 1f) },
                    text("Tambah", 14f, Color.WHITE, true, true).oneLine().apply {
                        background = rounded(teal, 16)
                        setPadding(dp(15), dp(10), dp(15), dp(10)); isClickable = true
                        setOnClickListener { showAppPicker(key) }
                        contentDescription = "Tambah aplikasi ke folder ${folderTitle(key)}"
                    }))
            }
            added.forEach { pkg ->
                box.addView(row(
                    appIconViewPkg(appLabel(pkg), listOf(pkg), 42,
                        R.drawable.ic_grid, fColor),
                    text(appLabel(pkg), 16f, ink, true).apply {
                        setPadding(dp(10), 0, dp(6), 0); layoutParams = lp(0, -2, 1f)
                        setLineSpacing(0f, 1.12f)
                    },
                    iconBadge(R.drawable.ic_trash, settingColor("#B91C1C"), 40).apply {
                        isClickable = true
                        contentDescription = "Hapus ${appLabel(pkg)} dari folder ${folderTitle(key)}"
                        setOnClickListener {
                            saveCustomApps(key, customApps(key) - pkg); showSettingsGroup(group)
                        }
                    }
                ).apply { setPadding(0, dp(10), 0, 0) })
            }
            p.addView(box)
        }
        }
        if (group == "aplikasi") {
            p.addView(sectionHeader(R.drawable.ic_sort, settingColor("#D97706"),
                "Posisi Beranda",
                "Di Beranda, tekan lama widget, tombol depan, folder, atau kontak, " +
                "lalu seret dan lepaskan. Urutan tersimpan per profil."))
            p.addView(settingAction("Kembalikan posisi Beranda",
                "Urutan Beranda dan folder kembali seperti semula.",
                R.drawable.ic_home, teal) {
                val reset = prefs.edit().remove("home_order_${prof.id}")
                    .remove("folder_pos_${prof.id}").remove("contact_order")
                prefs.all.keys.filter {
                    it.startsWith("home_page_${prof.id}_")
                }.forEach { reset.remove(it) }
                reset.apply()
                toast("Posisi Beranda dikembalikan."); showSettingsGroup(group)
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(settingAction("Internet dengan blokir iklan",
                "Peramban bawaan NestHome, domain iklan yang dikenal diblokir.",
                R.drawable.ic_globe, settingColor("#2563A8")) { showBrowser() }
                .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(sectionHeader(R.drawable.ic_grid,
                settingColor("#2563A8"), "Jumlah screen Beranda",
                if (Logic.isParentHomeProfile(prof.id))
                    "Untuk profil ${prof.name}, Beranda hanya 1 screen " +
                    "yang digulir ke bawah. Semua blok terlihat dalam " +
                    "satu guliran, tidak ada screen samping yang " +
                    "membingungkan orang tua."
                else "Untuk profil ${prof.name}, Beranda punya 2 atau " +
                    "3 screen geser samping seperti launcher pada " +
                    "umumnya, bawaan 3 screen supaya isi tiap " +
                    "screen pas satu layar. Pilihan 2 screen lebih " +
                    "padat. Titik screen ada di bawah blok. Di mode " +
                    "edit, ketuk lencana Screen pada blok untuk " +
                    "memindahkannya ke screen berikutnya."))
            p.addView(gridRow(
                (if (Logic.isParentHomeProfile(prof.id)) listOf(1)
                 else listOf(2, 3)).map { count ->
                settingChoice("$count screen", R.drawable.ic_grid,
                    settingColor("#2563A8"), homePageCount() == count) {
                    if (Logic.isParentHomeProfile(prof.id)) {
                        toast("Profil orang tua hanya satu screen " +
                            "scroll ke bawah.")
                    } else {
                        prefs.edit().putInt("home_pages_${prof.id}", count)
                            .apply()
                        homePage = Logic.clampHomePage(homePage, count)
                        toast("Beranda profil ${prof.name} sekarang " +
                            "$count screen geser samping.")
                        showSettingsGroup(group)
                    }
                }
            }).apply { setPadding(0, dp(8), 0, 0) })
            p.addView(text(
                if (Logic.isParentHomeProfile(prof.id))
                    "Geser samping tidak dipakai di profil ini."
                else "Screen pertama untuk widget utama dan aplikasi " +
                    "depan, screen kedua untuk folder, screen ketiga " +
                    "untuk widget tambahan, kontak, Semua aplikasi, " +
                    "dock, dan Pengaturan. Tiap screen pas satu layar " +
                    "tanpa gulir ke bawah. Blok yang sudah dipindah " +
                    "keluarga tetap di screen pilihannya.",
                14f, muted).apply {
                setPadding(dp(4), dp(8), dp(4), 0)
                setLineSpacing(0f, 1.25f)
            })
            p.addView(sectionHeader(R.drawable.ic_home, teal, "Dock bawah",
                "Baris aplikasi di bawah Beranda. Aplikasi dan jumlahnya " +
                "bisa diganti keluarga, 3 sampai 5 tombol."))
            p.addView(gridRow((3..5).map { count ->
                settingChoice("$count tombol", R.drawable.ic_grid, teal,
                    Logic.dockCount(prefs.getInt(
                        "dock_count_${prof.id}", 4)) == count) {
                    prefs.edit().putInt("dock_count_${prof.id}", count).apply()
                    showSettingsGroup(group)
                }
            }).apply { setPadding(0, dp(8), 0, 0) })
            val dockNow = dockPackages()
            p.addView(settingAction("Pilih aplikasi dock",
                "Sekarang: " + dockNow.joinToString(", ") { dockLabel(it) } +
                ". Ketuk aplikasi untuk menambah atau mengurangi; urutan " +
                "mengikuti urutan memilih.",
                R.drawable.ic_home, teal) {
                showAppListPicker("dock_apps_${prof.id}",
                    "Aplikasi dock bawah",
                    "Ketuk aplikasi yang mau tampil di dock bawah " +
                    "Beranda, 3 sampai 5 tombol. Telepon dan Pesan " +
                    "besar NestHome tetap ada bila tidak diganti.",
                    "aplikasi")
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(settingAction("Kembalikan dock bawaan",
                "Telepon, Pesan, Kamera, Galeri.",
                R.drawable.ic_home, teal) {
                prefs.edit().remove("dock_apps_${prof.id}")
                    .remove("dock_count_${prof.id}").apply()
                toast("Dock bawah dikembalikan.")
                showSettingsGroup(group)
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        }
        if (group == "aplikasi") {
            p.addView(sectionHeader(R.drawable.ic_eye, settingColor("#5B54C7"),
                "Sembunyikan aplikasi",
                "Aplikasi yang disembunyikan tidak tampil di Semua " +
                "aplikasi dan pencarian. Membuka daftarnya minta PIN " +
                "keluarga lagi, dan aplikasi bisa ditampilkan kembali " +
                "dari daftar yang sama."))
            val hiddenNow = hiddenApps()
            p.addView(settingAction("Pilih aplikasi yang disembunyikan",
                if (hiddenNow.isEmpty()) "Belum ada aplikasi yang disembunyikan."
                else "${hiddenNow.size} aplikasi sedang disembunyikan.",
                R.drawable.ic_eye, settingColor("#5B54C7")) {
                gatePin {
                    showAppListPicker("hidden_apps", "Sembunyikan aplikasi",
                        "Ketuk aplikasi yang mau disembunyikan dari Semua " +
                        "aplikasi dan pencarian. Ketuk lagi untuk " +
                        "menampilkannya kembali.", "aplikasi")
                }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            val duplicates = cachedApps().filter { it.profileLabel.isNotBlank() }
            p.addView(sectionHeader(R.drawable.ic_grid, settingColor("#2563A8"),
                "Aplikasi ganda dan profil kerja",
                if (duplicates.isEmpty())
                    "HP ini belum menunjukkan aplikasi ganda atau profil " +
                    "kerja. Bila nanti diaktifkan di pengaturan HP, " +
                    "aplikasinya tampil terpisah di Semua aplikasi dan " +
                    "pencarian dengan tanda (Ganda) atau (Kerja)."
                else
                    "${duplicates.size} aplikasi ganda/profil kerja " +
                    "terdeteksi dan tampil terpisah di Semua aplikasi " +
                    "dan pencarian dengan tanda (Ganda) atau (Kerja): " +
                    duplicates.joinToString(", ") { it.displayLabel } + "."))
        }
        if (group == "aplikasi") {
            p.addView(sectionHeader(R.drawable.ic_clock,
                settingColor("#B91C1C"), "Auto close aplikasi recent",
                "Aplikasi lama ditutup sesudah jeda pilihan keluarga, " +
                "bukan langsung saat baru pindah aplikasi. Mati bawaan. " +
                "Android hanya mengizinkan NestHome meminta proses latar " +
                "ditutup; aplikasi yang sedang dipakai tidak bisa " +
                "dibunuh paksa, dan kartu recent bawaan HP tidak bisa " +
                "dihapus dari sini."))
            p.addView(settingToggle("Auto close aplikasi recent",
                "Nyalakan hanya bila keluarga mau. Aplikasi ditutup " +
                "sesudah jeda di bawah, sejak aplikasi ditinggalkan.",
                "auto_close_enabled", false, group,
                R.drawable.ic_clock, settingColor("#B91C1C"),
                refresh = true))
            p.addView(row(iconBadge(R.drawable.ic_clock,
                    settingColor("#B91C1C"), 42),
                text("Jeda sebelum ditutup", 17f, ink, true).apply {
                    setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                }).apply { setPadding(0, dp(16), 0, dp(2)) })
            p.addView(gridRow(Logic.autoCloseDelays.map { minutes ->
                settingChoice(Logic.autoCloseDelayLabel(minutes),
                    R.drawable.ic_clock, settingColor("#B91C1C"),
                    prefs.getInt("auto_close_delay_min", 30) == minutes) {
                    prefs.edit().putInt("auto_close_delay_min", minutes).apply()
                    AutoCloseEngine.schedule(this@MainActivity)
                    showSettingsGroup(group)
                }
            }).apply { setPadding(0, dp(8), 0, 0) })
            val excludedNow = AutoCloseEngine.familyExcluded(this)
            p.addView(settingAction("Aplikasi yang jangan ditutup",
                if (excludedNow.isEmpty())
                    "Belum ada pengecualian keluarga. WhatsApp dan " +
                        "komunikasi penting, keuangan, musik, navigasi, " +
                        "telepon, dan unduhan sudah dilindungi bawaan."
                else excludedNow.size.toString() +
                    " aplikasi dikecualikan keluarga, selain perlindungan bawaan.",
                R.drawable.ic_shield, teal) {
                showAppListPicker("auto_close_excluded",
                    "Jangan ditutup otomatis",
                    "Ketuk aplikasi yang tidak boleh ditutup otomatis. " +
                        "WhatsApp, keuangan, musik, navigasi, telepon, " +
                        "dan unduhan sudah dilindungi tanpa dipilih.",
                    "aplikasi")
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            val usageOn = AutoCloseEngine.hasUsageAccess(this)
            p.addView(settingAction(
                if (usageOn) "Izin data penggunaan menyala"
                else "Izinkan lihat aplikasi terakhir",
                if (usageOn)
                    "NestHome bisa tahu kapan aplikasi ditinggalkan, " +
                        "jadi jeda dihitung dengan benar."
                else
                    "Tanpa izin ini auto close tidak menutup apa pun, " +
                        "karena NestHome tidak tahu kapan aplikasi " +
                        "ditinggalkan. Tutup semua manual tetap bisa.",
                R.drawable.ic_check, teal,
                if (usageOn) card else teal,
                if (usageOn) ink else Color.WHITE) {
                if (!usageOn) showDialog("Pengaturan HP",
                    "Layar berikutnya adalah pengaturan sistem HP, " +
                    "tampilannya tidak bisa kami ubah. Cari NestHome lalu " +
                    "nyalakan izin akses data penggunaannya. Izin ini " +
                    "hanya untuk melihat aplikasi terakhir dan kapan " +
                    "ditinggalkan, di HP ini saja. Bisa dimatikan kapan saja.",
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
            val lastAt = prefs.getLong("auto_close_last_at", 0L)
            val lastCount = prefs.getInt("auto_close_last_count", 0)
            p.addView(cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(R.drawable.ic_info, gold, 42),
                    text(when {
                        !prefs.getBoolean("auto_close_enabled", false) ->
                            "Auto close sedang mati. Tombol Tutup semua " +
                                "di Terakhir dipakai tetap bisa dipakai manual."
                        prefs.getInt("auto_close_delay_min", 30) == 0 ->
                            "Pilihan manual saja: tidak ada aplikasi yang " +
                                "ditutup sendiri. Pakai Tutup semua di " +
                                "Terakhir dipakai bila perlu."
                        lastAt > 0L ->
                            "Terakhir diperiksa " +
                                Logic.recentLabel(System.currentTimeMillis(),
                                    lastAt).lowercase() + ": " + lastCount +
                                " aplikasi diminta ditutup. Aplikasi aktif " +
                                "dan yang dilindungi tidak disentuh."
                        else ->
                            "Auto close menyala. Pemeriksaan pertama " +
                                "menunggu jeda dan jadwal berkala HP."
                    }, 14f, muted).apply {
                        setPadding(dp(11), 0, 0, 0)
                        layoutParams = lp(0, -2, 1f)
                        setLineSpacing(0f, 1.22f)
                    }))
            })
        }
        if (group == "aplikasi") {
        p.addView(sectionHeader(R.drawable.ic_home, settingColor("#2563A8"),
            "Jadikan layar utama di Samsung",
            "Pilihan saja, tidak memaksa. Bisa kembali ke One UI Home kapan saja."))
        p.addView(text(
            "NestHome hanya pintasan, tidak memaksa. Bila keluarga mau, NestHome " +
            "bisa jadi layar utama HP Samsung ini:\n\n" +
            "1. Ketuk tombol di bawah ini.\n" +
            "2. Pilih NestHome, lalu ketuk Jadikan bawaan.\n" +
            "3. Tombol Home dan gestur geser ke atas dari bawah akan membuka NestHome.\n\n" +
            "Untuk kembali ke tampilan Samsung semula, ketuk tombol yang sama lalu " +
            "pilih One UI Home. Di Beranda NestHome juga ada tombol Launcher bawaan " +
            "untuk pindah keluar kapan saja tanpa mengubah pengaturan.",
            16f, ink).apply { setLineSpacing(0f, 1.25f) })
        p.addView(settingAction("Pilih layar utama Samsung",
            "Pilih NestHome atau kembali ke One UI Home.",
            R.drawable.ic_home, settingColor("#2563A8")) {
            showDialog("Pengaturan HP Samsung",
                "Layar berikutnya adalah pengaturan bawaan HP Samsung, " +
                "tampilannya tidak bisa kami ubah. Di sana pilih NestHome " +
                "lalu Jadikan bawaan, atau pilih One UI Home untuk kembali " +
                "ke tampilan Samsung semula.",
                null, "Lanjut", {
                    try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                    catch (e: Exception) {
                        toast("Buka Pengaturan Samsung, Aplikasi, Aplikasi bawaan, Aplikasi layar utama.")
                        startActivity(Intent(Settings.ACTION_SETTINGS))
                    }
                    true
                })
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })

        }
        if (group == "keluarga") {
        p.addView(sectionHeader(R.drawable.ic_people, settingColor("#C13584"),
            "Kontak keluarga",
            "Tiga kontak dekat di Beranda. Sekali ketuk langsung menelepon."))
        val contactColors = listOf(teal, settingColor("#C13584"), settingColor("#D97706"))
        val contactFields = (0..2).map { i ->
            val def = listOf("Anak", "Ibu", "Cucu")[i]
            val card = cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(R.drawable.ic_people, contactColors[i], 44),
                    col(text("Kontak ${i + 1}", 17f, ink, true),
                        text("Nama, nomor HP, dan hubungan keluarga.", 13f, muted)
                            .apply { setPadding(0, dp(2), 0, 0) })
                        .apply { setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
            }
            val (nl, name) = field("Nama",
                prefs.getString("contact_name_$i", def) ?: def,
                R.drawable.ic_user, contactColors[i])
            val (numl, number) = field("Nomor HP",
                prefs.getString("contact_number_$i", "") ?: "",
                R.drawable.ic_phone, contactColors[i], true)
            val (rell, relation) = field("Hubungan (contoh: Istri, Anak)",
                prefs.getString("contact_relation_$i", "") ?: "",
                R.drawable.ic_heart, contactColors[i])
            card.addView(nl); card.addView(numl); card.addView(rell)
            p.addView(card)
            Triple(name, number, relation)
        }
        p.addView(settingAction("Simpan kontak keluarga",
            "Tiga kontak keluarga disimpan di HP ini.",
            R.drawable.ic_check, teal, teal, Color.WHITE) {
            val e = prefs.edit()
            contactFields.forEachIndexed { i, (name, number, relation) ->
                e.putString("contact_name_$i", name.text.toString())
                e.putString("contact_number_$i", number.text.toString())
                e.putString("contact_relation_$i", relation.text.toString())
            }
            e.apply(); toast("Sudah disimpan."); showHome()
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })

        }
        if (group == "keluarga") {
            p.addView(sectionHeader(R.drawable.ic_heart, settingColor("#C2487A"),
                "Ulang tahun dan tanggal penting",
                "Tanggal ulang tahun keluarga dan tanggal penting " +
                "tampil di Beranda mulai 7 hari sebelumnya, dan " +
                "diingatkan lewat notifikasi jam 09.00 pada hari H " +
                "dan sehari sebelumnya. Tersimpan di HP ini saja."))
            val birthdaysNow = Logic.parseBirthdays(
                prefs.getString("birthdays", "") ?: "")
            val calNow = Calendar.getInstance()
            birthdaysNow.forEach { b ->
                p.addView(row(iconBadge(R.drawable.ic_heart,
                        settingColor("#C2487A"), 44),
                    col(text(b.name, 17f, ink, true),
                        text("${b.day} ${Logic.monthNames[(b.month - 1).coerceIn(0, 11)]} - " +
                            Logic.birthdayLabel(
                                Logic.daysToBirthday(calNow, b.day, b.month)),
                            13f, muted).apply { setPadding(0, dp(2), 0, 0) })
                        .apply { setPadding(dp(11), 0, dp(8), 0)
                            layoutParams = lp(0, -2, 1f) },
                    iconBadge(R.drawable.ic_trash, settingColor("#B91C1C"), 40).apply {
                        isClickable = true
                        contentDescription = "Hapus tanggal ${b.name}"
                        setOnClickListener {
                            prefs.edit().putString("birthdays",
                                Logic.serializeBirthdays(birthdaysNow - b)).apply()
                            toast("Tanggal ${b.name} dihapus.")
                            showSettingsGroup(group)
                        }
                    }).apply {
                    background = rounded(card)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
                })
            }
            val (bNameBox, bName) = field("Nama (contoh: Ibu, Hari pernikahan)",
                "", R.drawable.ic_user, settingColor("#C2487A"))
            val (bDayBox, bDay) = field("Tanggal (1-31)", "",
                R.drawable.ic_calendar, settingColor("#C2487A"), true)
            val (bMonthBox, bMonth) = field("Bulan (1-12)", "",
                R.drawable.ic_calendar, settingColor("#C2487A"), true)
            p.addView(bNameBox); p.addView(bDayBox); p.addView(bMonthBox)
            p.addView(settingAction("Tambah tanggal penting",
                "Nama, tanggal, dan bulan disimpan di HP ini.",
                R.drawable.ic_plus, settingColor("#C2487A"),
                teal, Color.WHITE) {
                val name = bName.text.toString().trim()
                val day = bDay.text.toString().trim().toIntOrNull()
                val month = bMonth.text.toString().trim().toIntOrNull()
                if (name.isBlank() || day == null || month == null ||
                    day !in 1..31 || month !in 1..12) {
                    toast("Isi nama, tanggal 1-31, dan bulan 1-12 dulu.")
                } else {
                    prefs.edit().putString("birthdays",
                        Logic.serializeBirthdays(birthdaysNow +
                            Logic.Birthday(name, day, month))).apply()
                    BirthdayReminderReceiver.scheduleBirthdayReminder(this)
                    toast("Tanggal $name disimpan.")
                    showSettingsGroup(group)
                }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
            p.addView(settingToggle("Pengingat ulang tahun",
                "Notifikasi jam 09.00 pada hari H dan sehari sebelumnya.",
                "birthday_reminder", true, group,
                R.drawable.ic_bell, settingColor("#C2487A")))
            p.addView(settingAction("Izin notifikasi pengingat",
                "Supaya pengingat ulang tahun bisa tampil di HP ini.",
                R.drawable.ic_bell, settingColor("#C2487A")) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(
                        android.Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED) {
                    showDialog("Izin notifikasi",
                        "HP akan meminta izin menampilkan notifikasi. " +
                        "Izin ini hanya untuk pengingat ulang tahun dan " +
                        "tanggal penting keluarga di HP ini.",
                        null, "Lanjut", {
                            requestPermissions(arrayOf(
                                android.Manifest.permission.POST_NOTIFICATIONS), 71)
                            true
                        })
                } else toast("Izin notifikasi sudah diberikan.")
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        }
        if (group == "keluarga") {
            p.addView(sectionHeader(R.drawable.ic_phone, teal,
                "Telepon, pesan, dan SOS",
                "Layar telepon dan pesan besar di dalam NestHome."))
            p.addView(gridRow(listOf(
                settingChoice("Telepon besar", R.drawable.ic_phone, teal, false) { showPhone() },
                settingChoice("Pesan besar", R.drawable.ic_chat,
                    settingColor("#1FA855"), false) { showMessages() }
            )).apply { setPadding(0, dp(8), 0, 0) })
            p.addView(settingToggle("Tombol SOS di Beranda",
                "Tombol merah minta tolong keluarga, pesan dan lokasi disiapkan " +
                "sebelum terkirim. Mati bawaan; nyalakan hanya bila keluarga mau.",
                "sos_aktif", false, group,
                R.drawable.ic_alert, settingColor("#B91C1C")))
        }

        if (group == "keluarga") {
            // Pengingat obat opsional per profil, mati bawaan. Profil
            // pensiunan pengguna sehat, jadi tidak dipaksa menyala.
            p.addView(sectionHeader(R.drawable.ic_heart,
                settingColor("#C2487A"), "Pengingat obat dan kesehatan",
                "Opsional untuk profil ${prof.name}, mati bawaan. " +
                "Nyalakan hanya bila keluarga memang membutuhkannya. " +
                "Pengingat tampil sebagai notifikasi dan widget " +
                "Pengingat obat di Beranda."))
            p.addView(settingToggle("Pengingat obat profil ini",
                "Notifikasi pada jam obat yang ditulis keluarga di bawah.",
                "obat_on_${prof.id}", false, group,
                R.drawable.ic_heart, settingColor("#C2487A"),
                refresh = true))
            val medsNow = Logic.parseMedicines(
                prefs.getString("obat_list_${prof.id}", "") ?: "")
            medsNow.forEach { med ->
                p.addView(row(iconBadge(R.drawable.ic_heart,
                        settingColor("#C2487A"), 44),
                    col(text(med.name, 17f, ink, true),
                        text("Jam " + med.times.joinToString(", ") +
                            if (med.note.isNotBlank()) " — ${med.note}" else "",
                            13f, muted).apply { setPadding(0, dp(2), 0, 0) })
                        .apply { setPadding(dp(11), 0, dp(8), 0)
                            layoutParams = lp(0, -2, 1f) },
                    iconBadge(R.drawable.ic_trash,
                        settingColor("#B91C1C"), 40).apply {
                        isClickable = true
                        contentDescription = "Hapus obat ${med.name}"
                        setOnClickListener {
                            prefs.edit().putString("obat_list_${prof.id}",
                                Logic.serializeMedicines(medsNow - med)).apply()
                            MedicineReminderReceiver.scheduleNext(this@MainActivity)
                            toast("Obat ${med.name} dihapus.")
                            showSettingsGroup(group)
                        }
                    }).apply {
                    background = rounded(card)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
                })
            }
            val (medNameBox, medName) = field("Nama obat (contoh: Vitamin)",
                "", R.drawable.ic_heart, settingColor("#C2487A"))
            val (medTimeBox, medTime) = field(
                "Jam minum (contoh: 07.00, 19.00)", "",
                R.drawable.ic_clock, settingColor("#C2487A"))
            val (medNoteBox, medNote) = field(
                "Catatan (contoh: sesudah makan)", "",
                R.drawable.ic_note, settingColor("#C2487A"))
            p.addView(medNameBox); p.addView(medTimeBox); p.addView(medNoteBox)
            p.addView(settingAction("Tambah jadwal obat",
                "Nama dan jam disimpan untuk profil ${prof.name} saja.",
                R.drawable.ic_plus, settingColor("#C2487A"),
                teal, Color.WHITE) {
                val med = Logic.parseMedicines(
                    "${medName.text}|${medTime.text}|${medNote.text}")
                    .firstOrNull()
                if (med == null) {
                    toast("Isi nama obat dan jam seperti 07.00 dulu.")
                } else {
                    prefs.edit().putString("obat_list_${prof.id}",
                        Logic.serializeMedicines(medsNow + med)).apply()
                    MedicineReminderReceiver.scheduleNext(this)
                    toast("Jadwal ${med.name} disimpan.")
                    showSettingsGroup(group)
                }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
            p.addView(settingAction("Izin notifikasi pengingat obat",
                "Supaya pengingat obat bisa tampil di HP ini.",
                R.drawable.ic_bell, settingColor("#C2487A")) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(
                        android.Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED) {
                    showDialog("Izin notifikasi",
                        "HP akan meminta izin menampilkan notifikasi. " +
                        "Izin ini hanya untuk pengingat obat, ulang " +
                        "tahun, dan tanggal penting keluarga di HP ini.",
                        null, "Lanjut", {
                            requestPermissions(arrayOf(
                                android.Manifest.permission.POST_NOTIFICATIONS), 71)
                            true
                        })
                } else toast("Izin notifikasi sudah diberikan.")
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })

            // Kalender acara keluarga dan jadwal sekolah anak.
            p.addView(sectionHeader(R.drawable.ic_calendar,
                settingColor("#2563A8"), "Acara keluarga dan jadwal sekolah",
                "Acara terdekat dan jadwal sekolah hari ini tampil di " +
                "widget Acara dan jadwal sekolah di Beranda."))
            val eventsNow = Logic.parseFamilyEvents(
                prefs.getString("family_events", "") ?: "")
            eventsNow.forEach { event ->
                p.addView(row(iconBadge(R.drawable.ic_calendar,
                        settingColor("#2563A8"), 44),
                    col(text(event.title, 17f, ink, true),
                        text("${event.date} ${event.time}" +
                            if (event.place.isNotBlank())
                                " — ${event.place}" else "",
                            13f, muted).apply { setPadding(0, dp(2), 0, 0) })
                        .apply { setPadding(dp(11), 0, dp(8), 0)
                            layoutParams = lp(0, -2, 1f) },
                    iconBadge(R.drawable.ic_trash,
                        settingColor("#B91C1C"), 40).apply {
                        isClickable = true
                        contentDescription = "Hapus acara ${event.title}"
                        setOnClickListener {
                            prefs.edit().putString("family_events",
                                Logic.serializeFamilyEvents(
                                    eventsNow - event)).apply()
                            toast("Acara ${event.title} dihapus.")
                            showSettingsGroup(group)
                        }
                    }).apply {
                    background = rounded(card)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
                })
            }
            val (evNameBox, evName) = field(
                "Nama acara (contoh: Arisan keluarga)", "",
                R.drawable.ic_calendar, settingColor("#2563A8"))
            val (evDateBox, evDate) = field(
                "Tanggal (tahun-bulan-tanggal, contoh 2027-01-05)", "",
                R.drawable.ic_calendar, settingColor("#2563A8"))
            val (evTimeBox, evTime) = field("Jam (contoh: 09.00)", "",
                R.drawable.ic_clock, settingColor("#2563A8"))
            val (evPlaceBox, evPlace) = field("Tempat (boleh kosong)", "",
                R.drawable.ic_globe, settingColor("#2563A8"))
            p.addView(evNameBox); p.addView(evDateBox)
            p.addView(evTimeBox); p.addView(evPlaceBox)
            p.addView(settingAction("Tambah acara keluarga",
                "Acara tampil di widget Beranda mulai mendekati harinya.",
                R.drawable.ic_plus, settingColor("#2563A8"),
                teal, Color.WHITE) {
                val event = Logic.parseFamilyEvents(
                    "${evName.text}|${evDate.text}|${evTime.text}|${evPlace.text}")
                    .firstOrNull()
                if (event == null) {
                    toast("Isi nama acara dan tanggal seperti 2027-01-05.")
                } else {
                    prefs.edit().putString("family_events",
                        Logic.serializeFamilyEvents(eventsNow + event)).apply()
                    toast("Acara ${event.title} disimpan.")
                    showSettingsGroup(group)
                }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
            val lessonsNow = Logic.parseSchoolLessons(
                prefs.getString("school_lessons", "") ?: "")
            lessonsNow.forEach { lesson ->
                p.addView(row(iconBadge(R.drawable.ic_book,
                        settingColor("#1E88C7"), 44),
                    col(text(lesson.title, 17f, ink, true),
                        text("${Logic.schoolDayNames[lesson.day - 1]} " +
                            "jam ${lesson.time}" +
                            if (lesson.place.isNotBlank())
                                " — ${lesson.place}" else "",
                            13f, muted).apply { setPadding(0, dp(2), 0, 0) })
                        .apply { setPadding(dp(11), 0, dp(8), 0)
                            layoutParams = lp(0, -2, 1f) },
                    iconBadge(R.drawable.ic_trash,
                        settingColor("#B91C1C"), 40).apply {
                        isClickable = true
                        contentDescription = "Hapus jadwal ${lesson.title}"
                        setOnClickListener {
                            prefs.edit().putString("school_lessons",
                                Logic.serializeSchoolLessons(
                                    lessonsNow - lesson)).apply()
                            toast("Jadwal ${lesson.title} dihapus.")
                            showSettingsGroup(group)
                        }
                    }).apply {
                    background = rounded(card)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = lp(-1, -2).apply { topMargin = dp(8) }
                })
            }
            val (lesNameBox, lesName) = field(
                "Mata pelajaran (contoh: Matematika)", "",
                R.drawable.ic_book, settingColor("#1E88C7"))
            val (lesDayBox, lesDay) = field(
                "Hari: 1 Senin sampai 7 Minggu", "",
                R.drawable.ic_calendar, settingColor("#1E88C7"), true)
            val (lesTimeBox, lesTime) = field("Jam mulai (contoh: 07.00)", "",
                R.drawable.ic_clock, settingColor("#1E88C7"))
            val (lesPlaceBox, lesPlace) = field("Ruang (boleh kosong)", "",
                R.drawable.ic_globe, settingColor("#1E88C7"))
            p.addView(lesNameBox); p.addView(lesDayBox)
            p.addView(lesTimeBox); p.addView(lesPlaceBox)
            p.addView(settingAction("Tambah jadwal sekolah",
                "Jadwal hari ini tampil di widget Beranda.",
                R.drawable.ic_plus, settingColor("#1E88C7"),
                teal, Color.WHITE) {
                val lesson = Logic.parseSchoolLessons(
                    "${lesName.text}|${lesDay.text}|${lesTime.text}|${lesPlace.text}")
                    .firstOrNull()
                if (lesson == null) {
                    toast("Isi mata pelajaran, hari 1-7, dan jam mulai.")
                } else {
                    prefs.edit().putString("school_lessons",
                        Logic.serializeSchoolLessons(lessonsNow + lesson)).apply()
                    toast("Jadwal ${lesson.title} disimpan.")
                    showSettingsGroup(group)
                }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
        }
        if (group == "widget") {
        // Widget Beranda: pilih, sembunyikan, urutkan, atur ukuran simetris.
        p.addView(sectionHeader(R.drawable.ic_star, settingColor("#D97706"),
            "Widget Beranda",
            "Pilih widget yang tampil di Beranda. Tidak semua orang perlu " +
            "jadwal sholat; widget bisa disembunyikan, diurutkan dengan " +
            "Naik/Turun, lebarnya Setengah (berpasangan simetris) atau " +
            "Penuh, dan tingginya Pendek, Sedang, atau Tinggi. Di Beranda, " +
            "tekan lama lalu seret pegangan resize di pojok kanan bawah " +
            "widget untuk mengubah ukurannya langsung."))
        val orderNow = widgetOrder()
        orderNow.forEachIndexed { index, id ->
            val def = Logic.widgets.first { it.id == id }
            val on = id in widgetsOn()
            fun chip(label: String, active: Boolean, action: () -> Unit) =
                text(label, 13f, if (active) Color.WHITE else ink, true, true).oneLine().apply {
                    background = rounded(if (active) teal else bg, 16)
                    setPadding(dp(6), dp(9), dp(6), dp(9)); isClickable = true
                    setOnClickListener { action() }; contentDescription = "$label ${def.name}"
                }
            val (wIcon, wColor) = widgetIcon(id)
            val box = cardBox().apply { layoutParams = lp(-1, -2).apply { topMargin = dp(8) } }
            box.addView(row(
                iconBadge(wIcon, wColor, 44),
                col(text(def.name, 16f, ink, true).apply { setLineSpacing(0f, 1.1f) },
                    text(def.desc, 12f, muted).apply {
                        setPadding(0, dp(2), 0, 0); setLineSpacing(0f, 1.18f) })
                    .apply { setPadding(dp(10), 0, dp(6), 0); layoutParams = lp(0, -2, 1f) },
                text(if (on) "Tampil" else "Sembunyi", 12f,
                    if (on) Color.WHITE else ink, true, true).oneLine().apply {
                    background = rounded(if (on) teal else bg, 14)
                    setPadding(dp(10), dp(7), dp(10), dp(7))
                }))
            box.addView(gridRow(listOf(
                chip(if (on) "Sembunyikan" else "Tampilkan", on) {
                    val cur = widgetsOn().toMutableList()
                    if (on) cur.remove(id) else cur.add(id)
                    prefs.edit().putString("widgets_on_${prof.id}", cur.joinToString(",")).apply()
                    showSettingsGroup(group)
                },
                chip("Naik", false) {
                    if (index > 0) {
                        prefs.edit().putString("widgets_order",
                            Logic.moveId(orderNow, index, index - 1).joinToString(",")).apply()
                        showSettingsGroup(group)
                    }
                },
                chip("Turun", false) {
                    if (index < orderNow.size - 1) {
                        prefs.edit().putString("widgets_order",
                            Logic.moveId(orderNow, index, index + 1).joinToString(",")).apply()
                        showSettingsGroup(group)
                    }
                },
                chip(if (widgetFull(id)) "Penuh" else "Setengah", widgetFull(id)) {
                    saveWidgetSize(id, !widgetFull(id), widgetHeight(id))
                    showSettingsGroup(group)
                }
            )).apply { setPadding(0, dp(6), 0, 0) })
            // Tinggi widget juga bisa dipilih di sini; di Beranda cukup
            // seret pegangan resize di pojok kanan bawah widget.
            box.addView(gridRow(listOf(0, 1, 2).map { level ->
                chip(Logic.widgetHeightLabel(level), widgetHeight(id) == level) {
                    saveWidgetSize(id, widgetFull(id), level)
                    showSettingsGroup(group)
                }
            }).apply { setPadding(0, dp(4), 0, 0) })
            p.addView(box)
        }

            // Cuaca asli BMKG: lokasi pilihan keluarga, sumber disebut.
            p.addView(sectionHeader(R.drawable.ic_cloud,
                settingColor("#1E88C7"), "Cuaca BMKG",
                "Prakiraan cuaca asli dari BMKG per kelurahan/desa. " +
                "Pilih kota contoh di bawah, atau tulis kode " +
                "kelurahan/desa sendiri (adm4, contoh 34.71.01.1001). " +
                "Nama lokasi yang tampil di widget selalu dari jawaban " +
                "BMKG. Gagal mengambil berarti widget berkata jujur " +
                "belum tersedia, tidak mengarang cuaca."))
            val adm4Now = weatherAdm4()
            val parsedNow = parseWeatherCache()
            p.addView(cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(R.drawable.ic_cloud,
                        settingColor("#1E88C7"), 44),
                    col(text(when {
                            !Logic.validAdm4(adm4Now) ->
                                "Lokasi cuaca belum dipilih"
                            parsedNow != null -> parsedNow.first
                            else -> "Kode lokasi $adm4Now, prakiraan " +
                                "belum terambil"
                        }, 16f, ink, true).apply {
                        setLineSpacing(0f, 1.15f) },
                        text("Sumber data prakiraan cuaca: BMKG. " +
                            "Cache di HP ini diperbarui paling cepat " +
                            "tiap jam.", 13f, muted).apply {
                            setPadding(0, dp(3), 0, 0)
                            setLineSpacing(0f, 1.2f) })
                        .apply { setPadding(dp(11), 0, 0, 0)
                            layoutParams = lp(0, -2, 1f) }))
            })
            Logic.bmkgCities.chunked(2).forEach { pair ->
                val cells = pair.map { city ->
                    settingChoice(city.name, R.drawable.ic_cloud,
                        settingColor("#1E88C7"), adm4Now == city.adm4) {
                        prefs.edit().putString("cuaca_adm4", city.adm4)
                            .remove("cuaca_cache_at").apply()
                        savePrefList("widgets_on_${prof.id}",
                            widgetsOn() + "cuaca")
                        toast("Lokasi cuaca ${city.name} dipilih. " +
                            "Mengambil dari BMKG...")
                        maybeFetchWeather { showSettingsGroup(group) }
                        showSettingsGroup(group)
                    }
                }.toMutableList<View>()
                while (cells.size < 2) cells.add(View(this))
                p.addView(gridRow(cells).apply { setPadding(0, dp(8), 0, 0) })
            }
            val (adm4Box, adm4Input) = field(
                "Kode kelurahan/desa sendiri (contoh 34.71.01.1001)",
                adm4Now, R.drawable.ic_globe, settingColor("#1E88C7"))
            p.addView(adm4Box)
            p.addView(settingAction("Pakai kode lokasi ini",
                "Kode wilayah Kemendagri tingkat kelurahan/desa. " +
                "Nama lokasi dicek dari jawaban BMKG di widget.",
                R.drawable.ic_check, settingColor("#1E88C7"),
                teal, Color.WHITE) {
                val code = adm4Input.text.toString().trim()
                if (!Logic.validAdm4(code)) {
                    toast("Kode harus seperti 34.71.01.1001.")
                } else {
                    prefs.edit().putString("cuaca_adm4", code)
                        .remove("cuaca_cache_at").apply()
                    savePrefList("widgets_on_${prof.id}", widgetsOn() + "cuaca")
                    toast("Kode lokasi disimpan. Mengambil dari BMKG...")
                    maybeFetchWeather { showSettingsGroup(group) }
                    showSettingsGroup(group)
                }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
            p.addView(settingAction("Lihat lokasi HP sekarang",
                "Nama daerah dari lokasi HP, untuk membantu memilih " +
                "kota atau kode kelurahan yang paling dekat. BMKG " +
                "memakai kode kelurahan/desa, jadi lokasi HP tidak " +
                "langsung jadi kode cuaca.",
                R.drawable.ic_globe, settingColor("#1E88C7")) {
                showGpsAreaName()
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(settingAction("Perbarui cuaca BMKG sekarang",
                "Ambil prakiraan terbaru dari BMKG untuk lokasi ini.",
                R.drawable.ic_cloud, settingColor("#1E88C7")) {
                if (!Logic.validAdm4(weatherAdm4())) {
                    toast("Pilih lokasi cuaca dulu.")
                } else {
                    prefs.edit().remove("cuaca_cache_at").apply()
                    toast("Mengambil prakiraan dari BMKG...")
                    maybeFetchWeather {
                        toast(if (parseWeatherCache() != null)
                            "Cuaca BMKG diperbarui."
                        else "BMKG belum bisa dihubungi. " +
                            "Periksa internet HP.")
                        showSettingsGroup(group)
                    }
                }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })

        }
        if (group == "keamanan") {
            p.addView(sectionHeader(R.drawable.ic_shield, settingColor("#B91C1C"),
                "Perlindungan sehari-hari",
                "Volume, sentuhan, tata letak, notifikasi, dan penipuan."))
            p.addView(settingToggle("Lindungi volume dering",
                "Bila volume dering tidak sengaja dikecilkan, dikembalikan " +
                "ke tingkat yang diatur keluarga supaya panggilan terdengar.",
                "lindungi_volume", true, group,
                R.drawable.ic_volume, settingColor("#2563A8")))
            p.addView(row(iconBadge(R.drawable.ic_volume, settingColor("#2563A8"), 42),
                text("Tingkat volume dering", 17f, ink, true).apply {
                    setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                }).apply { setPadding(0, dp(16), 0, dp(2)) })
            p.addView(gridRow(listOf(60, 80, 100).map { pct ->
                settingChoice("$pct%", R.drawable.ic_volume,
                    settingColor("#2563A8"), prefs.getInt("volume_persen", 80) == pct) {
                    prefs.edit().putInt("volume_persen", pct).apply()
                    protectRingVolume(); showSettingsGroup(group)
                }
            }).apply { setPadding(0, dp(8), 0, 0) })
            p.addView(settingToggle("Tahan untuk membuka aplikasi",
                "Membuka aplikasi harus menahan tombol sebentar, supaya tangan " +
                "gemetar tidak salah pencet.",
                "tahan_buka", false, group,
                R.drawable.ic_touch, settingColor("#D97706")))
            p.addView(settingToggle("Kunci tata letak",
                "Posisi Beranda dan folder tidak bisa diubah di luar Pengaturan.",
                "kunci_tata_letak", false, group,
                R.drawable.ic_lock, settingColor("#5B54C7")))
            p.addView(settingToggle("Notifikasi besar",
                "Panggilan dan pesan masuk ditampilkan besar di dalam NestHome. " +
                "Perlu izin akses notifikasi dari pengaturan sistem HP; isi " +
                "notifikasi disimpan di HP ini saja.",
                "notif_besar", false, group,
                R.drawable.ic_bell, settingColor("#C2487A"), refresh = true))
            if (prefs.getBoolean("notif_besar", false)) {
                p.addView(gridRow(listOf(
                    settingChoice("Beri izin", R.drawable.ic_bell,
                        settingColor("#C2487A"), false) {
                        showDialog("Pengaturan HP",
                            "Layar berikutnya adalah pengaturan sistem HP, " +
                            "tampilannya tidak bisa kami ubah. Cari NestHome " +
                            "lalu nyalakan izin akses notifikasinya.",
                            null, "Lanjut", {
                                runCatching {
                                    startActivity(Intent(
                                        "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
                                }.onFailure {
                                    startActivity(Intent(Settings.ACTION_SETTINGS))
                                }
                                true
                            })
                    },
                    settingChoice("Lihat notifikasi", R.drawable.ic_chat,
                        settingColor("#C2487A"), false) { showNotifications() }
                )).apply { setPadding(0, dp(6), 0, 0) })
            }
            p.addView(settingToggle("Peringatan penipuan",
                "Sebelum membuka aplikasi keuangan atau tautan mencurigakan, " +
                "muncul pengingat: jangan berikan PIN dan kode OTP.",
                "peringatan_penipuan", true, group,
                R.drawable.ic_alert, settingColor("#B91C1C")))
            p.addView(sectionHeader(R.drawable.ic_bell, settingColor("#C2487A"),
                "Angka notifikasi di ikon",
                "Angka merah kecil di pojok ikon WhatsApp, email, " +
                "pesan, telepon, dan aplikasi lain menunjukkan " +
                "notifikasi yang belum dibaca, dan hilang setelah " +
                "dibaca. Perlu izin akses notifikasi dari pengaturan " +
                "sistem HP; NestHome hanya menghitungnya di HP ini, " +
                "tidak dikirim ke mana pun."))
            p.addView(settingToggle("Angka badge notifikasi",
                "Tampilkan angka belum dibaca di pojok ikon aplikasi.",
                "badge_notif", true, group,
                R.drawable.ic_bell, settingColor("#C2487A")))
            p.addView(settingAction("Beri izin akses notifikasi",
                "Penjelasan bahasa awam dulu, lalu pengaturan sistem HP.",
                R.drawable.ic_bell, settingColor("#C2487A")) {
                requestNotificationAccess()
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(sectionHeader(R.drawable.ic_lock, settingColor("#5B54C7"),
                "Kunci layar dan layar kunci sederhana",
                "Ketuk dua kali area kosong Beranda untuk mengunci. " +
                "Layar kunci sederhana NestHome berisi jam besar, foto " +
                "keluarga, dan telepon keluarga; ini tidak mengganti " +
                "keamanan sistem, kunci layar bawaan HP tetap yang " +
                "menjaga HP. Android tidak mengizinkan aplikasi lain " +
                "membangunkan layar sepenuhnya tanpa kunci sistem, " +
                "jadi layar sederhana tampil setelah kunci sistem dibuka."))
            p.addView(settingToggle("Ketuk dua kali untuk mengunci",
                "Ketuk dua kali area kosong Beranda, layar langsung terkunci.",
                "ketuk_dua_kunci", false, group,
                R.drawable.ic_touch, settingColor("#5B54C7")))
            p.addView(settingAction("Aktifkan izin kunci layar",
                "Izin admin perangkat hanya untuk mengunci layar.",
                R.drawable.ic_key, settingColor("#5B54C7")) { lockScreenNow() }
                .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(settingToggle("Layar kunci sederhana NestHome",
                "Jam besar, foto keluarga, dan telepon keluarga saat " +
                "layar menyala. Kunci bawaan HP tetap menjaga keamanan.",
                "layar_kunci_sederhana", false, group,
                R.drawable.ic_lock, settingColor("#5B54C7")))
            p.addView(settingAction("Lihat layar kunci sederhana",
                "Pratinjau jam, foto keluarga, dan telepon keluarga.",
                R.drawable.ic_eye, settingColor("#5B54C7")) { showSimpleLock() }
                .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(sectionHeader(R.drawable.ic_battery, settingColor("#2E7D32"),
                "Hemat baterai, hemat data, penyimpanan",
                "Hemat baterai mengurangi gerakan avatar dan animasi. " +
                "Hemat data membuat peramban NestHome tidak memuat " +
                "gambar situs otomatis."))
            p.addView(settingToggle("Hemat baterai",
                "Gerakan avatar dan animasi dikurangi supaya baterai awet.",
                "hemat_baterai", false, group,
                R.drawable.ic_battery, settingColor("#2E7D32")))
            p.addView(settingToggle("Hemat data",
                "Gambar di peramban NestHome tidak dimuat otomatis.",
                "hemat_data", false, group,
                R.drawable.ic_globe, settingColor("#2563A8")))
            val storageNow = storageWarningText()
            p.addView(cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(
                    if (storageNow.isBlank()) R.drawable.ic_check
                    else R.drawable.ic_alert,
                    if (storageNow.isBlank()) teal else settingColor("#B91C1C"), 44),
                    text(if (storageNow.isBlank())
                        "Penyimpanan HP masih cukup. Bila hampir penuh, " +
                        "NestHome memberi tahu di Beranda dengan bahasa " +
                        "sederhana sebelum HP terasa lambat."
                        else storageNow,
                        14f, muted).apply {
                        setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                        setLineSpacing(0f, 1.25f)
                    }))
            })
            p.addView(sectionHeader(R.drawable.ic_volume, settingColor("#2563A8"),
                "Suara dan getar ketukan",
                "Bunyi dan getar kecil saat tombol diketuk, dan sapaan " +
                "pagi bersuara bila keluarga mau."))
            p.addView(settingToggle("Suara ketukan",
                "Bunyi kecil saat tombol Beranda dan navigasi diketuk.",
                "suara_ketuk", false, group,
                R.drawable.ic_volume, settingColor("#2563A8")))
            p.addView(settingToggle("Getar ketukan",
                "Getar halus saat tombol Beranda dan navigasi diketuk.",
                "getar_ketuk", true, group,
                R.drawable.ic_touch, settingColor("#2563A8")))
            p.addView(settingToggle("Bunyi sapaan pagi",
                "Sekali sehari pagi hari, NestHome menyapa dengan suara " +
                "Bahasa Indonesia bila suara HP tersedia.",
                "sapaan_pagi_suara", false, group,
                R.drawable.ic_sun, settingColor("#D97706")))
            p.addView(sectionHeader(R.drawable.ic_ban, settingColor("#B91C1C"),
                "Blokir iklan",
                "Peramban bawaan dan pilihan VPN lokal, jujur batasnya."))
            p.addView(settingToggle("Blokir iklan di peramban NestHome",
                "Domain iklan yang dikenal diblokir di peramban bawaan aplikasi ini.",
                "adblock_browser", true, group,
                R.drawable.ic_ban, settingColor("#B91C1C")))
            p.addView(settingAction("Buka internet",
                "Peramban NestHome dengan blokir iklan.",
                R.drawable.ic_globe, settingColor("#2563A8")) { showBrowser() }
                .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            val vpnOn = prefs.getBoolean("adblock_vpn_running", false)
            p.addView(settingToggle("Blokir iklan aplikasi lain (VPN lokal)",
                "Android hanya mengizinkan ini lewat VPN lokal di HP ini sendiri. " +
                "Hanya alamat situs (DNS) yang diperiksa: domain iklan dijawab " +
                "tidak ada, isi aplikasi tidak dibaca dan tidak dikirim ke server " +
                "mana pun. VPN lain tidak bisa jalan bersamaan. Mati bawaan.",
                "adblock_vpn_mau", false, group,
                R.drawable.ic_shield, settingColor("#0F766E")))
            p.addView(settingAction(
                if (vpnOn) "Matikan VPN blokir iklan" else "Nyalakan VPN blokir iklan",
                if (vpnOn) "Iklan aplikasi lain tidak lagi diblokir."
                else "Hanya alamat iklan yang diblokir, di HP ini saja.",
                R.drawable.ic_shield, settingColor("#0F766E"),
                if (vpnOn) card else teal, if (vpnOn) ink else Color.WHITE) {
                if (vpnOn) {
                    startService(Intent(this, AdBlockVpnService::class.java)
                        .setAction(AdBlockVpnService.ACTION_STOP))
                    prefs.edit().putBoolean("adblock_vpn_mau", false).apply()
                    toast("VPN blokir iklan dimatikan.")
                    mainHandler.postDelayed({ showSettingsGroup(group) }, 400)
                } else {
                    prefs.edit().putBoolean("adblock_vpn_mau", true).apply()
                    val prepare = VpnService.prepare(this)
                    if (prepare != null) {
                        showDialog("Izin VPN dari HP",
                            "HP akan meminta izin VPN. Layar izin itu dari sistem " +
                            "HP. VPN ini hanya di HP ini untuk memblokir alamat iklan.",
                            null, "Lanjut", {
                                startActivityForResult(prepare, 21); true
                            })
                    } else {
                        startService(Intent(this, AdBlockVpnService::class.java))
                        toast("VPN blokir iklan dinyalakan.")
                        mainHandler.postDelayed({ showSettingsGroup(group) }, 400)
                    }
                }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            val vpnStatus = cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(
                    if (vpnOn) R.drawable.ic_check else R.drawable.ic_info,
                    if (vpnOn) teal else gold, 42),
                    text(if (vpnOn) "VPN blokir iklan sedang menyala."
                         else "VPN blokir iklan sedang mati. Tanpa VPN, iklan di " +
                             "aplikasi lain tidak bisa diblokir; kami tidak pura-pura bisa.",
                        14f, muted).apply {
                        setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                        setLineSpacing(0f, 1.22f)
                    }))
            }
            p.addView(vpnStatus)
        }
        if (group == "bahasa") {
            p.addView(sectionHeader(R.drawable.ic_globe, teal, t("choose_language"),
                "Indonesia, English, 日本語, Español, العربية. Arab tampil kanan ke kiri."))
            Logic.languages.forEach { (code, name) ->
                p.addView(settingChoice(name, R.drawable.ic_globe, teal, lang == code) {
                    prefs.edit().putString("language", code).apply()
                    showSettingsGroup("bahasa")
                }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
            }
        }
        if (group == "keamanan") {
            p.addView(sectionHeader(R.drawable.ic_sun, settingColor("#D97706"),
                t("kid_lock"),
                "Anak hanya membuka aplikasi yang diizinkan keluarga. Semua aplikasi, Terakhir dipakai, dan Pengaturan minta PIN keluarga. Batas jujur Android: tanpa Device Owner, anak yang paham tombol sistem masih bisa keluar lewat pengaturan HP; aktifkan pinning layar di bawah untuk kunci lebih kuat."))
            p.addView(settingToggle(t("kid_lock"),
                "Nyalakan untuk profil anak. Matikan hanya dengan PIN keluarga.",
                "kid_lock", false, group, R.drawable.ic_lock, settingColor("#D97706")))
            p.addView(settingAction("Aplikasi yang boleh dibuka anak",
                "Kosong berarti semua aplikasi boleh. Pilih supaya hanya yang aman.",
                R.drawable.ic_grid, settingColor("#D97706")) {
                showAppListPicker("kid_allowed", "Aplikasi anak",
                    "Ketuk aplikasi yang boleh dibuka saat mode anak terkunci.")
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(settingAction("Kunci layar Android (pinning)",
                "Android akan meminta persetujuan sistem. Keluar pinning mengikuti cara HP, lalu PIN keluarga tetap menjaga Pengaturan.",
                R.drawable.ic_lock, settingColor("#D97706")) {
                runCatching { startLockTask() }
                    .onFailure { toast("Pinning layar tidak tersedia di HP ini.") }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(sectionHeader(R.drawable.ic_clock, settingColor("#2563A8"),
                "Batas waktu layar anak",
                "Terpakai hari ini sekitar ${kidUsedSeconds() / 60} menit di mode anak."))
            p.addView(gridRow(listOf(0, 30, 60, 120).map { minutes ->
                settingChoice(if (minutes == 0) "Tanpa batas" else "$minutes menit",
                    R.drawable.ic_clock, settingColor("#2563A8"),
                    prefs.getInt("kid_limit_min", 0) == minutes) {
                    prefs.edit().putInt("kid_limit_min", minutes).apply()
                    showSettingsGroup(group)
                }
            }).apply { setPadding(0, dp(8), 0, 0) })
            p.addView(settingToggle("Jam istirahat anak",
                "Beranda berubah jadi layar istirahat pada jam yang dipilih.",
                "kid_bedtime_on", false, group,
                R.drawable.ic_moon, settingColor("#5B54C7"), refresh = true))
            if (prefs.getBoolean("kid_bedtime_on", false)) {
                p.addView(gridRow(listOf(19, 20, 21).map { hour ->
                    settingChoice("Mulai $hour.00", R.drawable.ic_moon,
                        settingColor("#5B54C7"), prefs.getInt("kid_bed_start", 20) == hour) {
                        prefs.edit().putInt("kid_bed_start", hour).apply()
                        showSettingsGroup(group)
                    }
                }).apply { setPadding(0, dp(8), 0, 0) })
                p.addView(gridRow(listOf(5, 6, 7).map { hour ->
                    settingChoice("Selesai $hour.00", R.drawable.ic_sun,
                        settingColor("#D97706"), prefs.getInt("kid_bed_end", 6) == hour) {
                        prefs.edit().putInt("kid_bed_end", hour).apply()
                        showSettingsGroup(group)
                    }
                }).apply { setPadding(0, dp(8), 0, 0) })
            }
            p.addView(sectionHeader(R.drawable.ic_bank, settingColor("#00529C"),
                "Kunci aplikasi sensitif",
                "Aplikasi bank dan dompet digital minta PIN keluarga sebelum dibuka."))
            p.addView(settingToggle("Kunci aplikasi keuangan",
                "Bank dan dompet digital yang dikenal otomatis minta PIN.",
                "lock_finance", false, group,
                R.drawable.ic_bank, settingColor("#00529C")))
            p.addView(settingAction("Pilih aplikasi yang dikunci PIN",
                "Tambahkan aplikasi lain yang harus minta PIN keluarga.",
                R.drawable.ic_key, settingColor("#00529C")) {
                showAppListPicker("locked_apps", "Aplikasi terkunci",
                    "Ketuk aplikasi yang harus minta PIN keluarga sebelum dibuka.")
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        }
        if (group == "keamanan") {
        p.addView(sectionHeader(R.drawable.ic_key, settingColor("#B91C1C"),
            "PIN keluarga", "PIN menjaga pengaturan tidak terubah tidak sengaja."))
        p.addView(settingAction("Ganti PIN keluarga",
            "Buat PIN 4 angka yang baru. PIN lama tidak dipakai lagi.",
            R.drawable.ic_key, settingColor("#B91C1C")) {
            prefs.edit().remove("pin").apply(); gatePin { showSettingsGroup(group) }
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        p.addView(settingAction("Kembali ke Beranda", "Selesai mengatur.",
            R.drawable.ic_back, teal, teal, Color.WHITE) { showHome() }
            .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        }
        if (group == "cadangan") {
            p.addView(sectionHeader(R.drawable.ic_archive, settingColor("#5B54C7"),
                "Cadangan pengaturan keluarga",
                "Simpan pengaturan ke berkas, lalu impor di HP lain supaya tidak " +
                "mengatur ulang. PIN keluarga tidak ikut dicadangkan."))
            p.addView(gridRow(listOf(
                settingChoice("Ekspor cadangan", R.drawable.ic_upload,
                    settingColor("#5B54C7"), true) { exportBackup() },
                settingChoice("Impor cadangan", R.drawable.ic_download,
                    settingColor("#5B54C7"), false) { importBackup() }
            )).apply { setPadding(0, dp(8), 0, 0) })
            p.addView(settingToggle("Cadangan otomatis",
                "Pengaturan disimpan otomatis ke berkas di HP ini tiap aplikasi ditutup. Ekspor berkas untuk pindah HP, impor di HP baru.",
                "auto_backup", false, group,
                R.drawable.ic_archive, settingColor("#5B54C7")))
            p.addView(settingAction("Pulihkan cadangan otomatis",
                "Kembalikan pengaturan dari cadangan otomatis terakhir di HP ini.",
                R.drawable.ic_download, settingColor("#5B54C7")) {
                val f = File(filesDir, "nesthome-auto-backup.json")
                if (f.exists() && restoreBackup(f.readText(Charsets.UTF_8))) {
                    toast("Cadangan otomatis dipulihkan."); showHome()
                } else toast("Belum ada cadangan otomatis.")
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(sectionHeader(R.drawable.ic_cloud,
                settingColor("#2563A8"), "Cadangan Google Drive keluarga",
                "Opsional, tanpa akun dan tanpa login di NestHome. " +
                "Keluarga memilih Google Drive sendiri di pemilih " +
                "berkas HP; NestHome tidak tahu kata sandi dan tidak " +
                "mengunggah sendiri. Ekspor dan impor berkas biasa " +
                "di atas tetap bisa dipakai tanpa Drive."))
            p.addView(settingAction("Simpan cadangan ke Google Drive",
                "Pemilih berkas HP dibuka; pilih Google Drive dan " +
                "folder keluarga, lalu simpan nesthome-cadangan.json.",
                R.drawable.ic_cloud, settingColor("#2563A8")) {
                showDialog("Simpan ke Google Drive",
                    "Layar berikutnya adalah pemilih berkas HP. Pilih " +
                    "Google Drive, masuk dengan akun keluarga bila HP " +
                    "meminta, lalu simpan berkas cadangannya. NestHome " +
                    "tidak meminta atau menyimpan kata sandi Google.",
                    null, "Lanjut", { exportBackup(); true })
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(settingAction("Ambil cadangan dari Google Drive",
                "Pemilih berkas HP dibuka; pilih berkas cadangan " +
                "NestHome dari Google Drive keluarga.",
                R.drawable.ic_download, settingColor("#2563A8")) {
                showDialog("Ambil dari Google Drive",
                    "Layar berikutnya adalah pemilih berkas HP. Pilih " +
                    "Google Drive lalu berkas nesthome-cadangan.json " +
                    "yang pernah disimpan keluarga.",
                    null, "Lanjut", { importBackup(); true })
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(settingAction("Bagikan cadangan ke aplikasi lain",
                "Kirim isi cadangan lewat aplikasi pilihan keluarga, " +
                "misalnya Drive atau email. PIN tidak ikut.",
                R.drawable.ic_upload, settingColor("#2563A8")) {
                runCatching {
                    startActivity(Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT,
                                "Cadangan pengaturan NestHome")
                            putExtra(Intent.EXTRA_TEXT, backupJson())
                        }, "Bagikan cadangan NestHome"))
                }.onFailure { toast("Tidak ada aplikasi untuk membagikan.") }
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(settingAction("Ulangi panduan pertama",
                "Bahasa, profil, nama sapaan, dan PIN dalam empat langkah.",
                R.drawable.ic_sparkle, teal) { showOnboarding(0) }
                .apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
            p.addView(sectionHeader(R.drawable.ic_info, teal, "Tentang",
                "NestHome, launcher pintasan untuk orang tua. Hanya pintasan, " +
                "tidak memaksa mengganti launcher bawaan."))
            val about = cardBox().apply {
                layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
                addView(row(iconBadge(R.drawable.ic_home, teal, 48),
                    col(text("NestHome", 18f, ink, true),
                        text("Versi 0.8.4 — A home screen that feels like home", 14f, muted).apply { setPadding(0, dp(2), 0, 0) },
                        text("Dibuat untuk keluarga yang menyiapkan HP orang tua.",
                            14f, muted).apply {
                            setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f)
                        }).apply {
                        setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                    }))
            }
            p.addView(about)
            p.addView(settingAction("Kenapa Play Protect memperingatkan?",
                "Penjelasan jujur soal pemasangan dari tautan dan akses notifikasi.",
                R.drawable.ic_shield, settingColor("#B91C1C")) {
                showDialog("Kenapa Play Protect memperingatkan?",
                    "NestHome dipasang dari tautan APK, bukan dari Play Store, " +
                    "dan aplikasi ini menyatakan layanan akses notifikasi untuk " +
                    "fitur Notifikasi besar. Google Play Protect memang memblokir " +
                    "atau memperingatkan aplikasi dari luar Play Store yang bisa " +
                    "membaca notifikasi, karena izin itu sering disalahgunakan " +
                    "penipu untuk mencuri kode OTP.\n\n" +
                    "Di NestHome, akses notifikasi mati bawaan dan hanya jalan " +
                    "bila keluarga menyalakannya sendiri di pengaturan HP. Isinya " +
                    "disimpan di HP ini saja. VPN blokir iklan juga mati bawaan. " +
                    "Walaupun begitu, kami tidak bisa menjanjikan Play Protect " +
                    "akan meloloskan APK dari tautan. Jalan paling bersih adalah " +
                    "rilis lewat Play Store atau verifikasi pengembang Android. " +
                    "Jangan matikan Play Protect hanya karena diminta orang lain; " +
                    "pasang hanya APK yang benar-benar kamu kenal sumbernya.",
                    null, "Saya mengerti", { true })
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        }
        setContent(scroll(p))
    }

    // ---------- NestHome v0.6.0 ----------
    private var voiceRecorder: MediaRecorder? = null
    private var voicePlayer: MediaPlayer? = null
    private fun voiceFile() = File(filesDir, "pesan-suara-keluarga.m4a")

    /** Panduan pertama kali: bahasa, profil, nama, PIN. Bahasa awam. */
    private fun showOnboarding(step: Int) {
        screen = "onboarding"
        val p = page()
        p.addView(row(iconBadge(R.drawable.ic_home, teal, 64),
            col(text("NestHome", 32f, teal, true),
                text(t("tagline"), 15f, muted).apply { setPadding(0, dp(2), 0, 0) })
                .apply { setPadding(dp(14), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
        p.addView(text("${step + 1} / 4", 14f, gold, true).apply { setPadding(0, dp(16), 0, 0) })
        p.addView(row(*List(4) { i ->
            View(this).apply {
                background = rounded(if (i <= step) teal else tealSoft, 8)
                layoutParams = LinearLayout.LayoutParams(0, dp(8), 1f).apply {
                    setMargins(dp(3), dp(6), dp(3), dp(14)) }
            }
        }.toTypedArray()))
        when (step) {
            0 -> {
                p.addView(text(t("welcome"), 26f, ink, true))
                p.addView(text(t("choose_language"), 17f, muted).apply { setPadding(0, dp(8), 0, dp(6)) })
                Logic.languages.forEach { (code, name) ->
                    p.addView(settingChoice(name, R.drawable.ic_globe, teal, lang == code) {
                        prefs.edit().putString("language", code).apply(); showOnboarding(0)
                    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
                }
            }
            1 -> {
                p.addView(text(t("choose_profile"), 26f, ink, true))
                p.addView(text("Profil pensiunan PNS tetap ada, begitu juga anak, lansia, dan profil lain. Bisa diganti kapan saja di Pengaturan.",
                    16f, muted).apply { setPadding(0, dp(8), 0, dp(6)); setLineSpacing(0f, 1.25f) })
                Logic.profiles.forEach { pr ->
                    p.addView(settingChoice("${pr.name} — ${pr.desc}", profileIcon(pr.id),
                        Color.parseColor(pr.primary), prof.id == pr.id) {
                        prefs.edit().putString("profile", pr.id).apply(); showOnboarding(1)
                    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(8) } })
                }
            }
            2 -> {
                p.addView(text(t("your_name"), 26f, ink, true))
                val (box, input) = field(t("your_name"), fatherName(), R.drawable.ic_user, teal)
                p.addView(box)
                p.addView(wideButton(t("next"), R.drawable.ic_chevron, teal, Color.WHITE) {
                    val name = input.text.toString().trim()
                    if (name.isNotBlank()) prefs.edit()
                        .putString("father", name).putBoolean("father_custom", true).apply()
                    showOnboarding(3)
                }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(16) } })
            }
            else -> {
                p.addView(text(t("family_pin"), 26f, ink, true))
                p.addView(text("PIN 4 angka menjaga Pengaturan, mode anak, dan aplikasi sensitif. Ingat baik-baik, PIN tidak ikut cadangan.",
                    16f, muted).apply { setPadding(0, dp(8), 0, dp(6)); setLineSpacing(0f, 1.25f) })
                p.addView(wideButton(
                    if (prefs.getString("pin", null) == null) "Buat PIN keluarga" else "PIN sudah ada, lanjut",
                    R.drawable.ic_key, teal, Color.WHITE) {
                    if (prefs.getString("pin", null) == null) gatePin { showOnboarding(3) }
                    else {
                        prefs.edit().putBoolean("onboard_done", true).apply()
                        toast(t("welcome")); showHome()
                    }
                }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(12) } })
            }
        }
        if (step < 2) p.addView(wideButton(t("next"), R.drawable.ic_chevron, teal, Color.WHITE) {
            showOnboarding(step + 1)
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(18) } })
        if (step > 0) p.addView(wideButton(t("back"), R.drawable.ic_back, card, ink) {
            showOnboarding(step - 1)
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        if (step == 3) p.addView(wideButton("Lewati, atur nanti", R.drawable.ic_home, card, ink) {
            prefs.edit().putBoolean("onboard_done", true).apply(); showHome()
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        setContent(scroll(p))
    }

    private fun kidUsedSeconds(): Long {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR).toString() + "-" +
            Calendar.getInstance().get(Calendar.YEAR)
        if (prefs.getString("kid_used_day", "") != today) {
            prefs.edit().putString("kid_used_day", today)
                .putLong("kid_used_seconds", 0L).apply()
            return 0L
        }
        return prefs.getLong("kid_used_seconds", 0L)
    }
    private fun tickKidUsage() {
        if (!kidLock || screen != "home") return
        val used = kidUsedSeconds() + 1 // tick 500ms dihitung kasar per detik layar anak
        prefs.edit().putLong("kid_used_seconds", used).apply()
        if (kidRestNeeded()) showKidRest()
    }
    private fun kidRestNeeded(): Boolean {
        if (!::prefs.isInitialized || !kidLock) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return Logic.isBedtime(hour, prefs.getInt("kid_bed_start", 20),
                prefs.getInt("kid_bed_end", 6)) && prefs.getBoolean("kid_bedtime_on", false) ||
            Logic.screenTimeExceeded(kidUsedSeconds(), prefs.getInt("kid_limit_min", 0))
    }
    private fun showKidRest() {
        screen = "kid-rest"
        val p = page()
        p.addView(mascotArt(120).apply { layoutParams = lp(-1, dp(130)) })
        p.addView(text(t("rest_title"), 32f, teal, true, true).apply { setPadding(0, dp(14), 0, 0) })
        p.addView(text(t("rest_desc"), 17f, muted, false, true).apply {
            setPadding(dp(12), dp(10), dp(12), 0); setLineSpacing(0f, 1.3f) })
        p.addView(wideButton(t("unlock_parent"), R.drawable.ic_key, teal, Color.WHITE) {
            gatePin {
                prefs.edit().putBoolean("kid_lock", false)
                    .putLong("kid_used_seconds", 0L).apply()
                showHome()
            }
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(22) } })
        setContent(scroll(p))
    }

    /** Pilih aplikasi untuk daftar mode anak / aplikasi terkunci. */
    private fun showAppListPicker(prefKey: String, title: String, desc: String,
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

    private fun writeAutoBackup() {
        runCatching { File(filesDir, "nesthome-auto-backup.json")
            .writeText(backupJson(), Charsets.UTF_8) }
    }

    /** Widget foto keluarga: foto pilihan keluarga berganti otomatis tiap jam, ketuk foto berikutnya. */
    private fun familyPhotoWidget(): View {
        val box = cardBox()
        box.addView(row(iconBadge(R.drawable.ic_photo, settingColor("#7C3AED"), 28),
            text(t("photo_family"), 14f, ink, true).oneLine().apply {
                setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
        val photos = prefList("family_photos")
        if (photos.isEmpty()) {
            box.addView(text("Pilih foto keluarga, nanti tampil berganti otomatis di sini.",
                15f, muted).apply { setPadding(0, dp(10), 0, 0); setLineSpacing(0f, 1.25f) })
            box.addView(wideButton("Pilih foto keluarga", R.drawable.ic_photo, teal, Color.WHITE) {
                pickFamilyPhotos()
            }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
        } else {
            var index = ((System.currentTimeMillis() / 3600000L) % photos.size).toInt()
            val image = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(bg, 18)
                layoutParams = lp(-1, dp(170)).apply { topMargin = dp(10) }
                contentDescription = t("photo_family")
            }
            fun showPhoto() {
                runCatching { image.setImageURI(Uri.parse(photos[index])) }
                    .onFailure { image.setImageResource(R.drawable.ic_photo) }
            }
            showPhoto()
            image.isClickable = true
            image.setOnClickListener { index = (index + 1) % photos.size; showPhoto() }
            box.addView(image)
            box.addView(row(
                text("Ketuk foto untuk berikutnya", 12f, muted).apply { layoutParams = lp(0, -2, 1f) },
                text("Ganti foto", 13f, teal, true).apply {
                    isClickable = true; setOnClickListener { pickFamilyPhotos() } }
            ).apply { setPadding(0, dp(8), 0, 0) })
        }
        return box
    }
    private fun pickFamilyPhotos() {
        runCatching {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }, 41)
        }.onFailure { toast("Pemilih foto tidak bisa dibuka.") }
    }

    /** Widget pesan suara keluarga: rekam dan putar lokal, izin mikrofon dijelaskan. */
    private fun voiceWidget(): View {
        val box = cardBox()
        box.addView(row(iconBadge(R.drawable.ic_chat, settingColor("#C2487A"), 28),
            text(t("voice_family"), 14f, ink, true).oneLine().apply {
                setPadding(dp(7), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
        val state = text(
            if (voiceFile().exists()) "Ada pesan suara keluarga. Ketuk Putar untuk mendengar."
            else "Belum ada pesan. Keluarga bisa merekam sapaan untuk Beranda.",
            15f, muted).apply { setPadding(0, dp(10), 0, 0); setLineSpacing(0f, 1.25f) }
        box.addView(state)
        lateinit var recordBtn: TextView
        fun chip(label: String, primary: Boolean, action: () -> Unit) =
            text(label, 16f, if (primary) Color.WHITE else ink, true, true).oneLine().apply {
                background = rounded(if (primary) teal else bg, 16)
                setPadding(dp(12), dp(13), dp(12), dp(13)); isClickable = true
                setOnClickListener { action() }; contentDescription = label
            }
        recordBtn = chip(t("record"), true) {
            if (voiceRecorder != null) {
                runCatching { voiceRecorder?.stop() }
                runCatching { voiceRecorder?.release() }; voiceRecorder = null
                recordBtn.text = t("record")
                state.text = "Pesan suara tersimpan di HP ini."
                toast("Pesan suara tersimpan.")
            } else if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
                    PackageManager.PERMISSION_GRANTED) {
                showDialog("Izin mikrofon",
                    "NestHome memakai mikrofon hanya saat keluarga menekan Rekam " +
                    "untuk pesan suara di Beranda. Rekaman disimpan di HP ini saja, " +
                    "tidak dikirim ke mana pun. Layar izin berikutnya dari sistem HP.",
                    null, "Lanjut", {
                        requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 43); true })
            } else startVoiceRecord(state, recordBtn)
        }
        box.addView(gridRow(listOf(recordBtn, chip(t("play"), false) {
            if (!voiceFile().exists()) { toast("Belum ada pesan suara."); return@chip }
            runCatching {
                voicePlayer?.release()
                voicePlayer = MediaPlayer().apply {
                    setDataSource(voiceFile().absolutePath); prepare(); start()
                    setOnCompletionListener { it.release(); voicePlayer = null }
                }
                state.text = "Memutar pesan suara keluarga."
            }.onFailure { toast("Pesan suara tidak bisa diputar.") }
        })).apply { setPadding(0, dp(10), 0, 0) })
        return box
    }
    private fun startVoiceRecord(state: TextView, recordBtn: TextView) {
        runCatching {
            voiceRecorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(voiceFile().absolutePath)
                prepare(); start()
            }
            recordBtn.text = t("stop")
            state.text = "Sedang merekam. Ketuk Berhenti bila selesai."
        }.onFailure { toast("Mikrofon tidak bisa dipakai.") }
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>,
                                            grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 43) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED)
                toast("Izin mikrofon diberikan. Ketuk Rekam lagi.")
            else toast("Izin mikrofon tidak diberikan, pesan suara tetap mati.")
        }
        if (requestCode == 44) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED)
                startVoiceSearch()
            else toast("Izin mikrofon tidak diberikan, pencarian suara tetap mati.")
        }
        if (requestCode == 45) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED)
                showGpsAreaName()
            else toast("Izin lokasi tidak diberikan. Pilih kota cuaca sendiri.")
        }
    }

    // ---------- Cadangan pengaturan keluarga (berkas) ----------
    private fun exportBackup() {
        runCatching {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "nesthome-cadangan.json")
            }, 31)
        }.onFailure { toast("Penyimpanan berkas tidak bisa dibuka.") }
    }
    private fun importBackup() {
        runCatching {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }, 32)
        }.onFailure { toast("Pemilih berkas tidak bisa dibuka.") }
    }
    private fun backupJson(): String {
        val root = JSONObject().put("app", "nesthome").put("version", 1)
        val values = JSONObject()
        prefs.all.forEach { (key, value) ->
            if (key == "pin" || key == "notif_list" || key == "notif_counts") return@forEach
            values.put(key, when (value) {
                is Boolean, is Int, is Long, is Float, is String -> value
                else -> value.toString()
            })
        }
        root.put("prefs", values)
        return root.toString(2)
    }
    private fun restoreBackup(text: String): Boolean = runCatching {
        val root = JSONObject(text)
        if (root.optString("app") !in listOf("nesthome", "sapa-bapak")) return false
        val values = root.optJSONObject("prefs") ?: return false
        val editor = prefs.edit()
        val keys = values.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key == "pin" || key == "notif_list" || key == "notif_counts") continue
            when (val v = values.get(key)) {
                is Boolean -> editor.putBoolean(key, v)
                is Int -> editor.putInt(key, v)
                is Long -> editor.putLong(key, v)
                is Double -> editor.putFloat(key, v.toFloat())
                is String -> editor.putString(key, v)
            }
        }
        editor.apply()
        dark = prefs.getString("theme", "terang") == "gelap"
        true
    }.getOrDefault(false)

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) {
            if (requestCode == 21) toast("Izin VPN tidak diberikan, blokir iklan tetap mati.")
            return
        }
        when (requestCode) {
            21 -> {
                startService(Intent(this, AdBlockVpnService::class.java))
                toast("VPN blokir iklan dinyalakan.")
            }
            31 -> {
                val uri = data?.data ?: return
                runCatching {
                    contentResolver.openOutputStream(uri)?.use {
                        it.write(backupJson().toByteArray(Charsets.UTF_8))
                    } ?: error("tidak bisa menulis")
                    toast("Cadangan pengaturan sudah disimpan.")
                }.onFailure { toast("Cadangan gagal disimpan.") }
            }
            41 -> {
                val uris = mutableListOf<String>()
                data?.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let { uris.add(it.toString()) }
                }
                data?.data?.let { if (it.toString() !in uris) uris.add(it.toString()) }
                uris.forEach { u -> runCatching {
                    contentResolver.takePersistableUriPermission(Uri.parse(u),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
                if (uris.isNotEmpty()) {
                    savePrefList("family_photos", uris.take(12))
                    toast("Foto keluarga dipilih. Widget berganti otomatis.")
                    showHome()
                }
            }
            32 -> {
                val uri = data?.data ?: return
                runCatching {
                    val text = contentResolver.openInputStream(uri)?.use {
                        it.readBytes().toString(Charsets.UTF_8)
                    } ?: error("tidak bisa membaca")
                    if (restoreBackup(text)) {
                        toast("Cadangan pengaturan sudah diimpor.")
                        showHome()
                    } else toast("Berkas itu bukan cadangan NestHome.")
                }.onFailure { toast("Cadangan gagal diimpor.") }
            }
        }
    }

    private fun showAppPicker(key: String) {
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
}
