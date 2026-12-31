package id.sapabapak.app

import id.sapabapak.app.logic.*

import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.os.*
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.speech.tts.TextToSpeech
import android.speech.SpeechRecognizer
import android.hardware.camera2.CameraManager
import android.webkit.WebView
import android.view.*
import android.widget.*
import id.sapabapak.app.apps.*
import id.sapabapak.app.backup.*
import id.sapabapak.app.folder.*
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.kids.*
import id.sapabapak.app.notifications.*
import id.sapabapak.app.search.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*
import id.sapabapak.app.widgets.*

/**
 * NestHome — A home screen that feels like home.
 *
 * Activity utama hanya memegang keadaan layar, siklus hidup, navigasi,
 * dan gestur. Isi tiap fitur ada di berkas per tanggung jawab:
 * home (Beranda, screen, animasi), widgets, folder, apps, settings
 * (Pengaturan), profile (profil dan avatar), theme (gaya dan wallpaper),
 * search (pencarian), browser (peramban), security (keamanan), kids
 * (mode anak), notifications (notifikasi), backup (cadangan), i18n
 * (bahasa), phone, dan ui. Fungsi-fungsi itu adalah extension function
 * MainActivity di paket masing-masing; keadaan bersama di sini internal.
 */
class MainActivity : Activity() {
    internal lateinit var prefs: SharedPreferences
    internal val prefsInitialized get() = ::prefs.isInitialized
    internal var screen = "home"
    internal var folderKey = ""
    internal var settingsGroup = ""

    // Subhalaman Pengaturan Tampilan: gaya | wallpaper | tema | gerakan.
    internal var settingsSub = ""

    // Posisi gulir dipertahankan: mengubah saklar/pilihan di Pengaturan
    // (mis. Gerakan avatar) tidak boleh membuat layar lompat ke atas.
    // Layar yang sama dibangun ulang -> guliran sama; tombol kembali ->
    // guliran layar sebelumnya dipulihkan; layar baru mulai dari atas.
    internal var currentScrollView: ScrollView? = null
    internal var currentScrollKey = ""
    internal val scrollPositions = mutableMapOf<String, Int>()
    internal var restoreScrollOnce = false
    internal var torchOn = false
    internal var timerRefresh: (() -> Unit)? = null
    internal val timerTick = object : Runnable {
        override fun run() {
            if (screen == "home" && !dialogOpen)
                runCatching { timerRefresh?.invoke() }
            runCatching { tickKidUsage() }
            mainHandler.postDelayed(this, 500)
        }
    }

    // Grid folder yang sedang mode edit posisi (tekan lama untuk masuk).
    internal var activeFolderGrid: ReorderGrid? = null
    internal var returnHomeEdit = false
    internal var currentHomeOrder: List<String> = emptyList()

    // Akar layar: isi + navigasi melayang + pemberitahuan + dialog sendiri.
    // Tidak ada alert/input bawaan Android di alur aplikasi; semua didesain
    // senada tema profil aktif. Layar izin/pengaturan sistem HP adalah
    // batas jujur: dijelaskan bahasa awam sebelum dibuka.
    internal var rootLayout: FrameLayout? = null
    internal var toastBanner: TextView? = null
    internal var dialogOverlay: FrameLayout? = null
    internal var dialogOpen = false
    internal var dark = false
    internal var avatarFilter = "semua"
    internal var ilustrasiFilter = "Semua"
    internal var lastHomeTapAt = 0L
    internal var pullDownStartY = -1f
    internal var tts: TextToSpeech? = null

    // WebView peramban aktif, untuk tombol kembali dan dibersihkan
    // saat pindah layar supaya tidak bocor.
    internal var browserWeb: WebView? = null
    internal var screenReceiver: BroadcastReceiver? = null

    // v0.8.0: halaman Beranda aktif, grid Beranda untuk gestur cubit,
    // dan keadaan gestur layar (geser halaman, cubit edit, tiga jari).
    internal var homePage = 0
    internal var activeHomeGrid: ReorderGrid? = null
    internal var gestureStartX = 0f; private var gestureStartY = 0f
    internal var gestureStartAt = 0L; private var gesturePointers = 0
    internal var gesturePinchStart = 0f; private var gestureConsumed = false

    // v0.8.4 animasi ganti screen: isi Beranda mengikuti jari, lalu
    // transisi selesai halus. currentContentView hanya isi layar,
    // wallpaper dan navigasi melayang tetap tenang.
    internal var currentContentView: View? = null
    internal var pageDragActive = false
    internal var pageTransitionRunning = false
    internal var gestureLastX = 0f; private var gestureLastAt = 0L
    internal var gestureVelocityDp = 0f
    internal var pendingScreenAnimPreview = false
    internal var speechRecognizer: SpeechRecognizer? = null
    internal var weatherFetching = false


    // Cache daftar aplikasi + ikon, dimuat di latar sejak aplikasi dibuka
    // supaya Semua aplikasi langsung tampil, tidak loading lama.
    data class CachedApp(val label: String, val pkg: String,
                         val profileLabel: String = "",
                         val component: String = "",
                         val userSerial: Long = -1L) {
        val displayLabel: String get() = Logic.duplicateLabel(label, profileLabel)
        val cacheKey: String get() = "$pkg|$userSerial"
    }
    internal var appsCache: List<CachedApp>? = null
    internal var appsLoading = false
    internal val appsWaiters = mutableListOf<() -> Unit>()
    internal val iconCache = mutableMapOf<String, Drawable>()
    internal val mainHandler = Handler(Looper.getMainLooper())
    internal var renderToken = 0


    // Jam Beranda selalu sinkron waktu sistem: diperbarui di tempat tiap
    // awal menit, saat kembali ke depan, dan saat jam/zona/tanggal sistem
    // berubah. Sebelumnya jam hanya digambar sekali saat Beranda dibuat,
    // jadi berhenti di waktu lama selama layar tetap terbuka (launcher).
    internal var homeClockRefresh: (() -> Unit)? = null
    internal var clockReceiver: BroadcastReceiver? = null
    internal val clockTick = object : Runnable {
        override fun run() {
            if (screen == "home" && !dialogOpen) runCatching { homeClockRefresh?.invoke() }
            scheduleClockTick()
        }
    }
    internal fun scheduleClockTick() {
        mainHandler.removeCallbacks(clockTick)
        mainHandler.postDelayed(clockTick,
            Logic.millisToNextMinute(System.currentTimeMillis()))
    }
    internal fun refreshClockNow() {
        if (screen == "home" && !dialogOpen) runCatching { homeClockRefresh?.invoke() }
        scheduleClockTick()
    }


    // Perlindungan volume: dering dikembalikan ke tingkat keluarga bila
    // tidak sengaja dikecilkan. Diperiksa saat kembali ke depan, saat
    // volume berubah, dan berkala selama aplikasi di depan.
    internal var volumeReceiver: BroadcastReceiver? = null
    internal val volumeTick = object : Runnable {
        override fun run() { protectRingVolume(); mainHandler.postDelayed(this, 5000) }
    }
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
    internal fun prepareEdgeToEdge() {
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
    internal fun applySystemBars() {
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
    internal fun statusBarHeight(): Int {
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
    internal fun screenKey(): String = when (screen) {
        "settings-group" -> "settings-group:$settingsGroup:$settingsSub"
        "folder", "picker" -> "$screen:$folderKey"
        else -> screen
    }

    internal fun setContent(view: View) {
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
    internal fun floatingNav(): LinearLayout {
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
    internal fun goBack() {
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

    /** Beranda darurat bila pembuatan Beranda gagal: tetap bisa dipakai. */
    internal fun showFallbackHome() {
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

    internal var systemRecentCache: Map<String, Long> = emptyMap()
    internal var systemRecentAt = 0L

    // ---------- data ----------
    data class AppItem(val label: String, val packages: List<String>, val icon: Int, val color: Int)
    internal var cardTintIndex = 0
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


    // ---------- NestHome v0.6.0 ----------
    internal var voiceRecorder: MediaRecorder? = null
    internal var voicePlayer: MediaPlayer? = null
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
}
