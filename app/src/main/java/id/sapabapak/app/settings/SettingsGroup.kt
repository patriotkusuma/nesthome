package id.sapabapak.app.settings

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.ui.*
import id.sapabapak.app.settings.groups.*

/** Isi tiap kelompok Pengaturan, satu halaman per kelompok. */
internal fun MainActivity.showSettingsGroup(group: String,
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
    if (group == "tampilan" && settingsSub.isBlank()) settingsTampilanMenu(p, group)

    if (group == "profil") settingsProfil(p, group)
    if (group == "nama") settingsNama(p, group)
    if (group == "tampilan" && settingsSub == "gaya") settingsTampilanGaya(p, group)
    if (group == "tampilan" && settingsSub == "wallpaper") settingsTampilanWallpaper(p, group)
    if (group == "tampilan" && settingsSub == "tema") settingsTampilanTema(p, group)
    if (group == "tampilan" && settingsSub == "tema") settingsTampilanTema2(p, group)
    if (group == "tampilan" && settingsSub == "gerakan") settingsTampilanGerakan(p, group)

    if (group == "avatar") settingsAvatar(p, group)
    if (group == "ilustrasi") settingsIlustrasi(p, group)
    if (group == "tampilan" && settingsSub == "ikon") settingsTampilanIkon(p, group)
    if (group == "aplikasi") settingsAplikasi(p, group)
    if (group == "aplikasi") settingsAplikasi2(p, group)
    if (group == "aplikasi") settingsAplikasi3(p, group)
    if (group == "aplikasi") settingsAplikasi4(p, group)
    if (group == "aplikasi") settingsAplikasi5(p, group)
    if (group == "keluarga") settingsKeluarga(p, group)
    if (group == "keluarga") settingsKeluarga2(p, group)
    if (group == "keluarga") settingsKeluarga3(p, group)

    if (group == "keluarga") settingsKeluarga4(p, group)
    if (group == "widget") settingsWidget(p, group)
    if (group == "keamanan") settingsKeamanan(p, group)
    if (group == "bahasa") settingsBahasa(p, group)
    if (group == "keamanan") settingsKeamanan2(p, group)
    if (group == "keamanan") settingsKeamanan3(p, group)
    if (group == "cadangan") settingsCadangan(p, group)
    setContent(scroll(p))
}
