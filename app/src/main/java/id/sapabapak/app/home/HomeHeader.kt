package id.sapabapak.app.home

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import java.util.Calendar
import java.util.TimeZone
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.i18n.*
import id.sapabapak.app.kids.*
import id.sapabapak.app.notifications.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.search.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*


/** Kepala Beranda: sapaan, avatar, jam besar, pencarian, peringatan. */
internal class HomeHeader(val greetText: TextView, val clockText: TextView,
    val tzText: TextView, val dateText: TextView)

internal fun MainActivity.buildHomeHeader(p: LinearLayout, cal: Calendar,
    multiScreen: Boolean, firstScreen: Boolean): HomeHeader {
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

    return HomeHeader(greetText, clockText, tzText, dateText)
}
