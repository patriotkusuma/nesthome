package id.sapabapak.app.settings.groups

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
import id.sapabapak.app.profile.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*
import id.sapabapak.app.widgets.*

import id.sapabapak.app.settings.*

/** Pengaturan Widget Beranda. */
internal fun MainActivity.settingsWidget(p: LinearLayout, group: String) {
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
