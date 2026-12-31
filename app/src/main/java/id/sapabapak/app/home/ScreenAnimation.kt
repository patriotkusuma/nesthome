package id.sapabapak.app.home

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.profile.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Animasi ganti screen mengikuti jari, dua belas pilihan gaya transisi. */
/** Animasi ganti screen pilihan profil ini (v0.8.4). */
internal fun MainActivity.screenAnimation(): Logic.ScreenAnimation =
    Logic.screenAnimation(prefs.getString(
        "screen_anim_${prof.id}", "geser"))

internal fun MainActivity.resetScreenTransform(view: View) {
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

internal fun MainActivity.applyScreenTransform(view: View, styleId: String,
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
            view.translationX = signed * w
            view.translationY = a * dp(36)
            view.rotation = signed * 7f
        }
        "gelombang" -> {
            view.translationX = signed * w
            view.translationY =
                kotlin.math.sin(signed * Math.PI).toFloat() * dp(26)
            view.rotation =
                kotlin.math.sin(signed * Math.PI).toFloat() * 4f
            val scale = 1f - a * 0.06f
            view.scaleX = scale; view.scaleY = scale
        }
        else -> { // geser halus: buram penuh, teks tidak bertumpuk
            view.translationX = signed * w
        }
    }
}
/**
 * Selesaikan pindah screen dengan dua screen terlihat bersama:
 * screen lama ditangkap sebagai gambar sekali, screen baru dibangun
 * di bawahnya, lalu keduanya dianimasikan berlawanan sampai pas.
 * Tanpa ini screen lama hilang seketika dan animasinya terasa jelek.
 */

internal fun MainActivity.animateHomePage(target: Int, direction: Float,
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
            // Lapisan lama harus buram penuh: latar + wallpaper +
            // penenang digambar dulu, baru isi screen. Tanpa ini
            // screen baru terlihat menembus dan teks bertumpuk.
            val canvas = Canvas(bmp)
            canvas.drawColor(bg)
            if (wallpaperOn) runCatching {
                val d = resources.getDrawable(
                    wallpaperResOf(wallpaperId), theme)
                val scale = maxOf(
                    bmp.width.toFloat() / d.intrinsicWidth.coerceAtLeast(1),
                    bmp.height.toFloat() / d.intrinsicHeight.coerceAtLeast(1))
                val dw = (d.intrinsicWidth * scale).toInt()
                val dh = (d.intrinsicHeight * scale).toInt()
                d.setBounds((bmp.width - dw) / 2, (bmp.height - dh) / 2,
                    (bmp.width + dw) / 2, (bmp.height + dh) / 2)
                d.draw(canvas)
                val def = wallpaperDefOf(wallpaperId)
                canvas.drawColor(Color.argb(
                    if (def?.dark == true) 96 else 118,
                    Color.red(bg), Color.green(bg), Color.blue(bg)))
            }
            oldView.draw(canvas)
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
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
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
    newView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
    frame(start)
    pageTransitionRunning = true
    ValueAnimator.ofFloat(start, 1f).apply {
        duration = (170 + (1f - start) * 210).toLong()
        interpolator = if (style.id == "melambung")
            OvershootInterpolator(0.9f)
        else android.view.animation.PathInterpolator(0.22f, 1f, 0.36f, 1f)
        addUpdateListener { frame(it.animatedValue as Float) }
        addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
                overlay?.let { root?.removeView(it) }
                bitmap?.recycle()
                if (currentContentView === newView) {
                    resetScreenTransform(newView)
                    newView.setLayerType(View.LAYER_TYPE_NONE, null)
                }
                pageTransitionRunning = false
            }
            override fun onAnimationCancel(animation: android.animation.Animator) {
                overlay?.let { root?.removeView(it) }
                bitmap?.recycle()
                if (currentContentView === newView) {
                    resetScreenTransform(newView)
                    newView.setLayerType(View.LAYER_TYPE_NONE, null)
                }
                pageTransitionRunning = false
            }
        })
        start()
    }
}

internal fun MainActivity.animateHomePageBack(dxDp: Float) {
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
