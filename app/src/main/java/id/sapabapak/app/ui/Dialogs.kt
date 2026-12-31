package id.sapabapak.app.ui

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.theme.*

/** Dialog dan input desain sendiri senada tema, tanpa UI bawaan Android. */
internal fun MainActivity.showDialog(title: String, message: String, content: View? = null,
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

internal fun MainActivity.dismissDialog() {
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

internal fun MainActivity.themedInput(hintText: String, size: Float = 18f): EditText {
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
