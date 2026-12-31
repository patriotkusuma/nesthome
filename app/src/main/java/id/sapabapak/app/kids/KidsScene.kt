package id.sapabapak.app.kids

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.i18n.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Karakter dan animasi anak per screen Anak Ceria. */
internal fun MainActivity.mascotArt(size: Int = 104): View = object : View(this) {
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

internal fun MainActivity.kidsScene(screenIndex: Int = 0): View {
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
