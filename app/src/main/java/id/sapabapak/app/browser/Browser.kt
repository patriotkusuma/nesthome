package id.sapabapak.app.browser

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.net.Uri
import android.os.*
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import android.text.InputType
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Peramban Internet bawaan dengan blokir iklan domain dikenal. */

// ---------- Peramban dengan blokir iklan di dalam aplikasi ----------
internal fun MainActivity.showBrowser(startUrl: String = "https://www.google.com") {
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
