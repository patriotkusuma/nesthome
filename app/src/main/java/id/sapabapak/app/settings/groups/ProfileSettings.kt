package id.sapabapak.app.settings.groups

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import java.util.Calendar
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.home.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

import id.sapabapak.app.settings.*

/** Pengaturan Profil, Nama sapaan, Avatar, dan Ilustrasi Beranda. */
internal fun MainActivity.settingsProfil(p: LinearLayout, group: String) {
// Profil: pensiunan PNS + 10 profil general, nuansa dan tata letak beda.
p.addView(sectionHeader(R.drawable.ic_user, settingColor("#C2487A"),
    "Pilih profil",
    "Profil ini khusus pensiunan PNS. Profil lain lebih umum, nuansa " +
    "warna, sapaan, aplikasi depan, folder, dan tata letaknya berbeda. " +
    "Kontak dan isi folder tidak hilang saat profil diganti."))
Logic.profiles.chunked(2).forEach { pair ->
    val cells = pair.map { pr ->
        val selected = pr.id == prof.id
        col(row(
            iconBadge(profileIcon(pr.id),
                if (selected) Color.WHITE else Color.parseColor(pr.primary), 38),
            text(pr.name, 15f, if (selected) Color.WHITE else ink, true)
                .apply {
                    setPadding(dp(8), 0, 0, 0); layoutParams = lp(0, -2, 1f)
                    setLineSpacing(0f, 1.1f)
                }),
            text(pr.desc, 12f, if (selected) Color.WHITE else muted)
                .apply { setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.15f) },
            text(if (selected) "Sedang dipakai" else "Ketuk untuk memakai",
                12f, if (selected) Color.WHITE else teal, true)
                .apply { setPadding(0, dp(5), 0, 0) }).apply {
            background = rounded(if (selected) teal else card, 16)
            setPadding(dp(12), dp(11), dp(12), dp(11)); isClickable = true
            setOnClickListener {
                prefs.edit().putString("profile", pr.id).apply()
                toast("Profil ${pr.name} dipakai."); showSettingsGroup(group)
            }
            contentDescription = "Profil ${pr.name}"
        }
    }.toMutableList<View>()
    while (cells.size < 2) cells.add(View(this))
    p.addView(gridRow(cells))
}

p.addView(settingAction("Avatar",
    "50 gambar diri laki-laki, perempuan, anak, lansia, dan " +
    "pekerjaan. Diatur di halaman Avatar sendiri supaya tidak bingung.",
    R.drawable.ic_user, settingColor("#D97706")) {
    showSettingsGroup("avatar", "")
}.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
p.addView(settingAction("Gerakan dan animasi",
    "Avatar dan karakter anak bergerak atau diam, diatur di " +
    "Tampilan supaya tidak menumpuk di sini.",
    R.drawable.ic_motion, settingColor("#D97706")) {
    showSettingsGroup("tampilan", "gerakan")
}.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })

}

internal fun MainActivity.settingsNama(p: LinearLayout, group: String) {
p.addView(sectionHeader(R.drawable.ic_user, teal, "Nama sapaan",
    "Nama ini yang disapa di Beranda. Halaman ini khusus nama, " +
    "tidak dicampur profil atau kontak keluarga."))
val (nameCard, father) = field("Nama sapaan", fatherName(),
    R.drawable.ic_user, teal)
p.addView(nameCard)
val preview = cardBox().apply {
    layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
}
val previewText = text("", 20f, teal, true).apply {
    setLineSpacing(0f, 1.15f)
}
fun refreshPreview() {
    val name = father.text.toString().trim().ifBlank { prof.defaultName }
    previewText.text = "${Logic.greeting(Calendar.getInstance()
        .get(Calendar.HOUR_OF_DAY))}, $name"
}
preview.addView(row(iconBadge(R.drawable.ic_home, gold, 46),
    col(text("Contoh di Beranda", 13f, muted, true), previewText)
        .apply { setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f) }))
p.addView(preview)
refreshPreview()
father.addTextChangedListener(object : android.text.TextWatcher {
    override fun afterTextChanged(s: android.text.Editable?) = refreshPreview()
    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
})
p.addView(row(iconBadge(R.drawable.ic_star, gold, 42),
    text("Pilihan cepat", 17f, ink, true).apply {
        setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
    }).apply { setPadding(0, dp(18), 0, dp(2)) })
val quickHolder = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL }
fun renderQuick() {
    quickHolder.removeAllViews()
    listOf(listOf("Pak", "Bapak", "Mbah"),
           listOf("Bu", "Ibu", "Kak")).forEach { names ->
        quickHolder.addView(gridRow(names.map { name ->
            settingChoice(name, R.drawable.ic_user, teal,
                father.text.toString().trim() == name) {
                father.setText(name); father.setSelection(name.length)
                refreshPreview(); renderQuick()
            }
        }).apply { setPadding(0, dp(8), 0, 0) })
    }
}
renderQuick()
p.addView(quickHolder)
p.addView(settingAction("Simpan nama sapaan",
    "Sapaan di Beranda langsung memakai nama ini.",
    R.drawable.ic_check, teal, teal, Color.WHITE) {
    prefs.edit()
        .putString("father", father.text.toString().trim()
            .ifBlank { prof.defaultName })
        .putBoolean("father_custom", true).apply()
    toast("Nama sapaan sudah disimpan."); showHome()
}.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(14) } })
}

internal fun MainActivity.settingsAvatar(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_user, settingColor("#D97706"),
        "Avatar",
        "50 gambar diri hasil generate: laki-laki, perempuan, anak, " +
        "remaja, dewasa, lansia, dan beragam pekerjaan. Halaman ini " +
        "khusus avatar, terpisah dari Profil dan Nama supaya tidak " +
        "bingung. Pilihan tersimpan untuk profil ${prof.name}."))
    p.addView(row(avatarView(84, true),
        col(text(avatarNames[avatarIndex()], 20f, ink, true),
            text("Sedang dipakai di Beranda profil ${prof.name}. " +
                "Avatar bergerak halus; gerakan bisa dimatikan di bawah.",
                14f, muted).apply {
                setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.25f)
            }).apply {
            setPadding(dp(14), 0, 0, 0); layoutParams = lp(0, -2, 1f)
        }).apply {
        background = rounded(card, 20)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
    })
    // Saringan kelompok avatar, simetris dua baris.
    Logic.avatarGroups.chunked(4).forEach { chunk ->
        val cells = chunk.map { (id, name) ->
            settingChoice(name, R.drawable.ic_user,
                settingColor("#D97706"), avatarFilter == id) {
                avatarFilter = id; showSettingsGroup("avatar", "")
            }
        }.toMutableList<View>()
        while (cells.size < 4) cells.add(View(this))
        p.addView(gridRow(cells).apply { setPadding(0, dp(8), 0, 0) })
    }
    Logic.avatarIndices(avatarFilter).chunked(5).forEach { chunk ->
        val cells = chunk.map { i ->
            val selected = i == avatarIndex()
            col(ImageView(this).apply {
                setImageResource(avatarRes[i])
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(goldSoft)
                    setStroke(dp(if (selected) 4 else 1),
                        if (selected) teal else gold)
                }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) =
                        o.setOval(0, 0, v.width, v.height)
                }
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(dp(54), dp(54))
            }, text(avatarNames[i], 10f, ink, selected, true).apply {
                setPadding(0, dp(4), 0, 0); maxLines = 2
            }).apply {
                gravity = Gravity.CENTER_HORIZONTAL; isClickable = true
                setPadding(dp(2), dp(6), dp(2), dp(6))
                if (selected) background = rounded(tealSoft, 14)
                setOnClickListener {
                    prefs.edit().putInt("avatar_${prof.id}", i).apply()
                    toast("Avatar ${avatarNames[i]} dipakai.")
                    showSettingsGroup("avatar", "")
                }
                contentDescription = "Avatar ${avatarNames[i]}"
            }
        }.toMutableList<View>()
        while (cells.size < 5) cells.add(View(this))
        p.addView(gridRow(cells))
    }
    p.addView(settingToggle("Gerakan avatar",
        "Avatar Beranda bergerak halus naik-turun. Matikan bila " +
        "gerakan mengganggu atau HP terasa berat.",
        "animasi", true, group, R.drawable.ic_motion,
        settingColor("#D97706")))
}

internal fun MainActivity.settingsIlustrasi(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_photo, settingColor("#0F766E"),
        "Ilustrasi Beranda",
        "50 gambar untuk di kanan jam Beranda: masjid, rumah, " +
        "sawah, gunung, pantai, kota, anak, keluarga, hewan " +
        "lucu, bunga, dan lain-lain. Halaman ini khusus " +
        "ilustrasi, terpisah dari Avatar dan Tampilan supaya " +
        "tidak bingung. Pilihan tersimpan untuk profil " +
        "${prof.name}; ukuran gambar tetap sama dan tidak " +
        "mengganggu jam."))
    val curIlustrasi = ilustrasiIndex()
    p.addView(row(
        if (curIlustrasi == -1) iconBadge(R.drawable.ic_ban, muted, 84)
        else ilustrasiView(curIlustrasi, 117, 108),
        col(text(Logic.illustrationLabel(curIlustrasi), 20f, ink, true),
            text("Sedang dipakai di kanan jam Beranda profil " +
                "${prof.name}. Ketuk gambar di bawah untuk mengganti.",
                14f, muted).apply {
                setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.25f)
            }).apply {
            setPadding(dp(14), 0, 0, 0); layoutParams = lp(0, -2, 1f)
        }).apply {
        background = rounded(card, 20)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
    })
    p.addView(gridRow(listOf(
        settingChoice("Tanpa ilustrasi", R.drawable.ic_ban, muted,
            curIlustrasi == -1) {
            prefs.edit().putInt("ilustrasi_${prof.id}", -1).apply()
            toast("Beranda tanpa ilustrasi.")
            showSettingsGroup("ilustrasi", "")
        },
        settingChoice("Garis emas bawaan", R.drawable.ic_mosque, gold,
            curIlustrasi == -2) {
            prefs.edit().putInt("ilustrasi_${prof.id}", -2).apply()
            toast("Ilustrasi garis emas bawaan dipakai.")
            showSettingsGroup("ilustrasi", "")
        })).apply { setPadding(0, dp(10), 0, 0) })
    Logic.illustrationGroups.chunked(4).forEach { chunk ->
        val cells = chunk.map { name ->
            settingChoice(name, R.drawable.ic_photo,
                settingColor("#0F766E"), ilustrasiFilter == name) {
                ilustrasiFilter = name; showSettingsGroup("ilustrasi", "")
            }
        }.toMutableList<View>()
        while (cells.size < 4) cells.add(View(this))
        p.addView(gridRow(cells).apply { setPadding(0, dp(8), 0, 0) })
    }
    Logic.illustrationIndices(ilustrasiFilter).chunked(3).forEach { chunk ->
        val cells = chunk.map { i ->
            val selected = i == curIlustrasi
            col(ilustrasiView(i, 96, 88),
                text(Logic.illustrations[i].first, 11f, ink,
                    selected, true).apply {
                    setPadding(0, dp(4), 0, 0); maxLines = 2
                }).apply {
                gravity = Gravity.CENTER_HORIZONTAL; isClickable = true
                setPadding(dp(3), dp(6), dp(3), dp(6))
                if (selected) background = rounded(tealSoft, 14)
                setOnClickListener {
                    prefs.edit().putInt("ilustrasi_${prof.id}", i).apply()
                    toast("Ilustrasi ${Logic.illustrations[i].first} dipakai.")
                    showSettingsGroup("ilustrasi", "")
                }
                contentDescription =
                    "Ilustrasi ${Logic.illustrations[i].first}"
            }
        }.toMutableList<View>()
        while (cells.size < 3) cells.add(View(this))
        p.addView(gridRow(cells))
    }
}
