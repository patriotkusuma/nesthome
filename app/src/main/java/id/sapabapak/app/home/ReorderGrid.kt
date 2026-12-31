package id.sapabapak.app.home

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.i18n.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Grid drag and drop: tekan lama, seret, lepaskan; resize widget; pindah screen. */
internal class ReorderGrid(
    private val activity: MainActivity,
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
) : ViewGroup(activity) {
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
        return if (level != null) activity.dp(Logic.widgetHeightDp(level))
        else activity.dp(minHeightDp?.invoke(key) ?: 0)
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
        // v0.8.5: kartu TIDAK direntangkan mengisi layar.
        // Rentangan proporsional membuat folder/widget kosong
        // besar dan baris lain menyusut sampai label terpotong
        // (video pengguna). Sisa ruang menjadi jarak antar baris
        // yang rata; bila isi melebihi ruang, baris menyusut
        // proporsional tetapi tidak di bawah 84% tinggi alaminya
        // supaya ikon + label tetap utuh terbaca.
        var extraGap = 0
        val rowHeights = if (targetHeight == null || rows.isEmpty()) {
            natural
        } else {
            val available = (targetHeight - gap * (rows.size - 1))
                .coerceAtLeast(rows.size)
            val total = natural.sum().coerceAtLeast(1)
            if (total <= available) {
                extraGap = (available - total) / (rows.size + 1)
                natural
            } else {
                val floors = natural.map { (it * 0.84f).toInt() }
                val floorTotal = floors.sum().coerceAtLeast(1)
                if (floorTotal >= available) floors
                else natural.mapIndexed { i, h ->
                    floors[i] + ((h - floors[i]).toDouble() *
                        (available - floorTotal) /
                        (total - floorTotal).coerceAtLeast(1)).toInt()
                }
            }
        }
        val result = arrayOfNulls<Rect>(order.size)
        var y = extraGap
        rows.forEachIndexed { rowNumber, rowIdx ->
            val rowH = rowHeights[rowNumber]
            var x = 0
            rowIdx.forEach { idx ->
                val span = effective[idx]
                val w = span * colW + (span - 1) * gap
                result[idx] = Rect(x, y, x + w, y + rowH); x += w + gap
            }
            y += rowH + gap + extraGap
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
        if (activity.prefs.getBoolean("kunci_tata_letak", false)) {
            activity.toast("Tata letak dikunci keluarga. Buka kuncinya di Pengaturan.")
            return
        }
        editMode = true; activity.activeFolderGrid = this
        order.forEach { child ->
            child.foreground = GradientDrawable().apply {
                setColor(Color.TRANSPARENT); cornerRadius = activity.dp(18).toFloat()
                setStroke(activity.dp(2), activity.teal)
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
        if (activity.activeFolderGrid == this) activity.activeFolderGrid = null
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
        if (!activity.prefs.getBoolean("animasi", true)) return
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
        val zone = activity.dp(56).toFloat()
        return x >= rect.right - zone && x < rect.right &&
            y >= rect.top && y < rect.top + zone
    }
    /** Lencana halaman di tengah atas blok, hanya mode edit Beranda. */
    private fun inPageZone(child: View?, x: Float, y: Float): Boolean {
        if (onPageCycle == null || child == null) return false
        val rect = slots[child] ?: return false
        val zoneW = activity.dp(96).toFloat(); val zoneH = activity.dp(48).toFloat()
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
        val zone = activity.dp(64).toFloat()
        return x >= rect.right - zone && x < rect.right &&
            y >= rect.bottom - zone && y < rect.bottom
    }
    /** Ikon pegangan seret di pojok kiri atas tiap blok. */
    private fun inDragZone(child: View?, x: Float, y: Float): Boolean {
        if (child == null) return false
        val rect = slots[child] ?: return false
        val zone = activity.dp(56).toFloat()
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
                    activity.mainHandler.postDelayed(longPress,
                        ViewConfiguration.getLongPressTimeout().toLong())
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (pendingChild != null) return true
                if (kotlin.math.abs(ev.x - downX) > slop ||
                    kotlin.math.abs(ev.y - downY) > slop)
                    activity.mainHandler.removeCallbacks(longPress)
                return false
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activity.mainHandler.removeCallbacks(longPress)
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
                activity.mainHandler.removeCallbacks(longPress)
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
        child.elevation = activity.dp(10).toFloat()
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
        child.elevation = activity.dp(10).toFloat()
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
