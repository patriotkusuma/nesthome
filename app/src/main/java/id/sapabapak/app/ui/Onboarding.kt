package id.sapabapak.app.ui

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*

/** Panduan pertama kali bahasa awam, empat langkah keluarga mengatur. */

/** Panduan pertama kali: bahasa, profil, nama, PIN. Bahasa awam. */
internal fun MainActivity.showOnboarding(step: Int) {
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
