package id.sapabapak.app.settings.groups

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
import id.sapabapak.app.R
import id.sapabapak.app.apps.*
import id.sapabapak.app.home.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

import id.sapabapak.app.settings.*

/** Pengaturan Tampilan: gaya, wallpaper, tema, gerakan, ikon. */
internal fun MainActivity.settingsTampilanMenu(p: LinearLayout, group: String) {
    val lightName = Logic.wallpaper(lightWallpaperId)?.name
        ?: "Tanpa wallpaper"
    val darkName = Logic.darkWallpaper(darkWallpaperId)?.name
        ?: "Tanpa wallpaper"
    listOf(
        Triple("gaya", R.drawable.ic_palette to settingColor("#C2487A"),
            "Gaya tampilan" to "Sekarang ${style.name}. Bento, grid, " +
                "daftar besar, majalah, neon, anak, dan lainnya."),
        Triple("wallpaper", R.drawable.ic_photo to settingColor("#0EA5A4"),
            "Wallpaper Beranda" to "Terang: $lightName. " +
                "Gelap: $darkName. Masing-masing 24 pilihan."),
        Triple("tema", R.drawable.ic_contrast to settingColor("#2563A8"),
            "Tema dan huruf" to "Sekarang " +
                (if (dark) "gelap" else "krem terang") +
                ", kontras, ukuran huruf, pembaca layar."),
        Triple("gerakan", R.drawable.ic_motion to settingColor("#D97706"),
            "Gerakan dan animasi" to "Avatar dan karakter anak " +
                (if (prefs.getBoolean("animasi", true)) "bergerak. "
                 else "diam. ") +
                "Animasi ganti screen: ${screenAnimation().name}."),
        Triple("ikon", R.drawable.ic_grid to settingColor("#2563A8"),
            "Ikon aplikasi" to "Paket, bentuk, dan ukuran ikon aplikasi.")
    ).forEach { (subId, iconColor, titleDesc) ->
        p.addView(settingAction(titleDesc.first, titleDesc.second,
            iconColor.first, iconColor.second) {
            showSettingsGroup("tampilan", subId)
        }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    }
}

internal fun MainActivity.settingsTampilanGaya(p: LinearLayout, group: String) {
    val self = this
p.addView(sectionHeader(R.drawable.ic_palette, settingColor("#C2487A"),
    "Gaya tampilan",
    "Dua belas gaya UI yang beda tata letak dan bentuk, bukan cuma " +
    "warna. Gaya dipilih terpisah dari profil dan nama, tersimpan " +
    "untuk profil ${prof.name}. Widget, folder, kontak, dan urutan " +
    "Beranda tetap sama di gaya apa pun."))
Logic.uiStyles.chunked(2).forEach { pair ->
    val cells = pair.map { st ->
        val selected = st.id == style.id
        val previewBg = if (st.bg.isNotEmpty()) Color.parseColor(st.bg)
            else Color.parseColor(prof.bg)
        val previewCard = if (st.card.isNotEmpty()) Color.parseColor(st.card)
            else Color.WHITE
        val previewPrimary = if (st.primary.isNotEmpty())
            Color.parseColor(st.primary) else teal
        val previewAccent = if (st.accent.isNotEmpty())
            Color.parseColor(st.accent) else gold
        // Pratinjau mini: latar, kartu, dan ubin gaya itu sendiri.
        val mini = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(previewBg)
                cornerRadius = dp(minOf(st.radius, 18)).toFloat()
                setStroke(dp(1), cardStroke)
            }
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(View(self).apply {
                background = rounded(previewPrimary, 6)
                layoutParams = lp(dp(52), dp(9))
            })
            if (st.layout == 1) {
                repeat(3) {
                    addView(View(self).apply {
                        background = GradientDrawable().apply {
                            setColor(previewCard)
                            cornerRadius = dp(minOf(st.radius, 12)).toFloat()
                            setStroke(dp(1), cardStroke)
                        }
                        layoutParams = lp(-1, dp(16))
                            .apply { topMargin = dp(6) }
                    })
                }
            } else {
                repeat(2) { rowIdx ->
                    addView(LinearLayout(self).apply {
                        orientation = LinearLayout.HORIZONTAL
                        repeat(2) { colIdx ->
                            addView(View(self).apply {
                                background = GradientDrawable().apply {
                                    setColor(if (st.colorful)
                                        pastelStrong(if ((rowIdx + colIdx) % 2 == 0)
                                            previewPrimary else previewAccent)
                                        else previewCard)
                                    cornerRadius =
                                        dp(minOf(st.radius, 14)).toFloat()
                                    setStroke(dp(1), cardStroke)
                                }
                                layoutParams = LinearLayout.LayoutParams(
                                    0, dp(24), 1f).apply {
                                    if (colIdx == 0) rightMargin = dp(6)
                                }
                            })
                        }
                        layoutParams = lp(-1, -2).apply { topMargin = dp(6) }
                    })
                }
            }
        }
        col(mini,
            row(iconBadge(styleIcon(st.id),
                    if (selected) Color.WHITE else previewPrimary, 34),
                text(st.name, 15f, if (selected) Color.WHITE else ink, true)
                    .apply {
                        setPadding(dp(8), 0, 0, 0)
                        layoutParams = lp(0, -2, 1f)
                        setLineSpacing(0f, 1.1f)
                    }).apply { setPadding(0, dp(9), 0, 0) },
            text(st.desc, 12f, if (selected) Color.WHITE else muted)
                .apply { setPadding(0, dp(4), 0, 0); setLineSpacing(0f, 1.15f) },
            text(if (selected) "Sedang dipakai" else "Ketuk untuk memakai",
                12f, if (selected) Color.WHITE else teal, true)
                .apply { setPadding(0, dp(5), 0, 0) }).apply {
            background = rounded(if (selected) teal else card, 16)
            setPadding(dp(11), dp(11), dp(11), dp(11)); isClickable = true
            setOnClickListener {
                prefs.edit().putString("style_${prof.id}", st.id).apply()
                toast("Gaya ${st.name} dipakai untuk profil ${prof.name}.")
                showSettingsGroup(group)
            }
            contentDescription = "Gaya tampilan ${st.name}"
        }
    }.toMutableList<View>()
    while (cells.size < 2) cells.add(View(this))
    p.addView(gridRow(cells))
}
}

internal fun MainActivity.settingsTampilanWallpaper(p: LinearLayout, group: String) {
// Wallpaper terang dan gelap terpisah jelas, masing-masing 24
// hasil generate dewasa dan anak. Tema terang memakai pilihan
// terang, tema gelap memakai pilihan gelap, tulisan tetap
// terbaca karena ada lapisan penenang di atas gambar.
fun wallpaperCell(id: String, name: String, darkChoice: Boolean,
                  preview: View): View {
    val selected = (if (darkChoice) darkWallpaperId
                    else lightWallpaperId) == id
    return col(preview, text(name, 11f,
            if (selected) Color.WHITE else ink, selected, true).oneLine()
            .apply { setPadding(dp(2), dp(6), dp(2), 0) },
        text(if (selected) "Sedang dipakai" else "Ketuk untuk memakai",
            10f, if (selected) Color.WHITE else muted, false, true).oneLine()
            .apply { setPadding(dp(2), dp(2), dp(2), 0) }).apply {
        background = rounded(if (selected) teal else card, 16)
        setPadding(dp(7), dp(7), dp(7), dp(9)); isClickable = true
        setOnClickListener {
            prefs.edit().putString(
                if (darkChoice) "wallpaper_gelap_${prof.id}"
                else "wallpaper_${prof.id}", id).apply()
            toast(when {
                id == "tanpa" && darkChoice ->
                    "Wallpaper gelap dimatikan."
                id == "tanpa" -> "Wallpaper terang dimatikan."
                darkChoice ->
                    "Wallpaper gelap $name dipakai untuk profil ${prof.name}."
                else ->
                    "Wallpaper terang $name dipakai untuk profil ${prof.name}."
            })
            showSettingsGroup(group)
        }
        contentDescription =
            "Wallpaper ${if (darkChoice) "gelap" else "terang"} $name"
    }
}
fun wallpaperGrid(defs: List<Logic.WallpaperDef>, darkChoice: Boolean) {
    val cells = mutableListOf<View>()
    cells.add(wallpaperCell("tanpa", "Tanpa wallpaper", darkChoice,
        FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(if (darkChoice) Color.parseColor("#14201D")
                         else bg)
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), cardStroke)
            }
            addView(iconBadge(R.drawable.ic_photo, teal, 40),
                FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER))
            layoutParams = LinearLayout.LayoutParams(-1, dp(96))
        }))
    defs.forEach { def ->
        cells.add(wallpaperCell(def.id, def.name, darkChoice,
            ImageView(this).apply {
                setImageResource(wallpaperResOf(def.id))
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply {
                    setColor(card); cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), cardStroke)
                }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) =
                        o.setRoundRect(0, 0, v.width, v.height,
                            dp(12).toFloat())
                }
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(-1, dp(96))
                contentDescription = "Pratinjau wallpaper ${def.name}"
            }))
    }
    cells.chunked(3).forEach { chunk ->
        val rowCells = chunk.toMutableList()
        while (rowCells.size < 3) rowCells.add(View(this))
        p.addView(gridRow(rowCells))
    }
}
p.addView(sectionHeader(R.drawable.ic_sun, settingColor("#D97706"),
    "Wallpaper terang",
    "Dua puluh empat wallpaper terang untuk tema krem terang. " +
    "Pilihan tersimpan untuk profil ${prof.name}. " +
    "Kontras tinggi mematikan wallpaper."))
wallpaperGrid(Logic.wallpapers, false)
p.addView(sectionHeader(R.drawable.ic_moon, settingColor("#5B54C7"),
    "Wallpaper gelap",
    "Dua puluh empat wallpaper gelap untuk tema gelap, jumlahnya " +
    "sama dengan yang terang. Latar gelap supaya tulisan putih " +
    "Beranda tetap terbaca."))
wallpaperGrid(Logic.darkWallpapers, true)
}

internal fun MainActivity.settingsTampilanTema(p: LinearLayout, group: String) {
p.addView(sectionHeader(R.drawable.ic_moon, settingColor("#5B54C7"),
    "Tema terang atau gelap",
    "Bawaan krem terang. Gelap hanya bila keluarga memilihnya; " +
    "tema gelap memakai wallpaper gelap pilihan keluarga."))
p.addView(gridRow(listOf(
    settingChoice("Krem terang", R.drawable.ic_sun, settingColor("#D97706"), !dark) {
        prefs.edit().putString("theme", "terang").apply(); dark = false
        prepareEdgeToEdge(); showSettingsGroup(group)
    },
    settingChoice("Gelap", R.drawable.ic_moon, settingColor("#5B54C7"), dark) {
        prefs.edit().putString("theme", "gelap").apply(); dark = true
        prepareEdgeToEdge(); showSettingsGroup(group)
    }
)).apply { setPadding(0, dp(8), 0, 0) })

}

internal fun MainActivity.settingsTampilanTema2(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_eye, settingColor("#0F766E"),
        "Keterbacaan", "Untuk mata yang sulit membaca warna lembut atau huruf kecil."))
    p.addView(settingToggle("Kontras tinggi",
        "Tulisan hitam pekat di latar putih, untuk mata yang sulit membaca warna lembut.",
        "kontras_tinggi", false, group,
        R.drawable.ic_contrast, settingColor("#173B35")))
    p.addView(row(iconBadge(R.drawable.ic_text_size, settingColor("#2563A8"), 42),
        text("Ukuran huruf", 17f, ink, true).apply {
            setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
        }).apply { setPadding(0, dp(16), 0, dp(2)) })
    p.addView(gridRow(listOf(1f, 1.15f, 1.3f).map { scale ->
        settingChoice(
            when (scale) { 1f -> "Biasa"; 1.15f -> "Besar"; else -> "Sangat besar" },
            R.drawable.ic_text_size, settingColor("#2563A8"), fontScale == scale) {
            prefs.edit().putFloat("ukuran_huruf", scale).apply()
            showSettingsGroup(group)
        }
    }).apply { setPadding(0, dp(8), 0, 0) })
    val talkBox = cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(10) }
        addView(row(iconBadge(R.drawable.ic_volume, settingColor("#5B54C7"), 44),
            col(text("Pembaca layar", 16f, ink, true),
                text("Tombol dan kartu sudah diberi nama yang dibacakan " +
                    "TalkBack. Nyalakan TalkBack di pengaturan HP bila perlu.",
                    14f, muted).apply {
                    setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.22f)
                }).apply {
                setPadding(dp(11), 0, 0, 0); layoutParams = lp(0, -2, 1f)
            }))
    }
    p.addView(talkBox)
}

internal fun MainActivity.settingsTampilanGerakan(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_motion, settingColor("#D97706"),
        "Gerakan dan animasi",
        "Gerakan halus di Beranda. Matikan bila gerakan mengganggu " +
        "atau HP terasa berat."))
    p.addView(settingToggle("Gerakan avatar dan karakter anak",
        "Avatar bergerak halus; gaya Anak Ceria Animasi matahari, " +
        "awan, bintang, kelinci, burung, dan kucingnya ikut " +
        "bergerak, tombol anak memantul, dan kartu bergoyang " +
        "pelan di mode edit. Matikan berarti semuanya diam.",
        "animasi", true, group, R.drawable.ic_motion,
        settingColor("#D97706")))
    // v0.8.4: 12 animasi ganti screen, tersimpan per profil,
    // dipilih langsung terlihat pratinjaunya di bawah ini.
    p.addView(sectionHeader(R.drawable.ic_motion,
        settingColor("#5B54C7"), "Animasi ganti screen",
        if (Logic.isParentHomeProfile(prof.id))
            "Profil ${prof.name} hanya 1 screen scroll ke bawah, " +
            "jadi pilihan ini tidak mengubah Berandanya. Pilihan " +
            "tetap tersimpan untuk profil ini."
        else "Geser samping di Beranda mengikuti jari, lalu " +
            "selesai dengan animasi ini. Pilihan tersimpan " +
            "untuk profil ${prof.name}; ketuk pilihan untuk " +
            "melihat pratinjaunya langsung."))
    val animIcons = mapOf(
        "geser" to R.drawable.ic_touch,
        "memudar" to R.drawable.ic_eye,
        "zoom-masuk" to R.drawable.ic_search,
        "zoom-keluar" to R.drawable.ic_resize,
        "kubus" to R.drawable.ic_grid,
        "lipat" to R.drawable.ic_book,
        "melambung" to R.drawable.ic_sparkle,
        "skala" to R.drawable.ic_resize,
        "parallax" to R.drawable.ic_palette,
        "miring" to R.drawable.ic_motion,
        "gelombang" to R.drawable.ic_sun,
        "tanpa" to R.drawable.ic_ban)
    Logic.screenAnimations.chunked(3).forEach { chunk ->
        val cells = chunk.map { anim ->
            settingChoice(anim.name,
                animIcons[anim.id] ?: R.drawable.ic_motion,
                settingColor("#5B54C7"),
                screenAnimation().id == anim.id) {
                prefs.edit().putString(
                    "screen_anim_${prof.id}", anim.id).apply()
                pendingScreenAnimPreview = true
                showSettingsGroup(group)
            }
        }.toMutableList<View>()
        while (cells.size < 3) cells.add(View(this))
        p.addView(gridRow(cells).apply { setPadding(0, dp(8), 0, 0) })
    }
    val chosenAnim = screenAnimation()
    p.addView(text("${chosenAnim.name}: ${chosenAnim.desc}",
        14f, muted).apply {
        setPadding(dp(4), dp(10), dp(4), 0)
        setLineSpacing(0f, 1.25f)
    })
    // Pratinjau langsung: dua screen mini berpindah memakai
    // transform yang sama persis dengan Beranda asli.
    val previewBox = FrameLayout(this).apply {
        background = rounded(card, 20)
        layoutParams = lp(-1, dp(158)).apply { topMargin = dp(10) }
        contentDescription = "Pratinjau animasi ${chosenAnim.name}"
    }
    fun previewPanel(label: String, fill: Int, textColor: Int) =
        col(iconBadge(R.drawable.ic_home,
                if (fill == teal) Color.WHITE else teal, 46),
            text(label, 19f, textColor, true).apply {
                setPadding(0, dp(8), 0, 0)
            },
            text(chosenAnim.name, 13f, textColor).apply {
                setPadding(0, dp(3), 0, 0)
            }).apply {
            gravity = Gravity.CENTER
            background = rounded(fill, 18)
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
    val previewOld = previewPanel("Screen 1", tealSoft, ink)
    val previewNew = previewPanel("Screen 2", teal, Color.WHITE)
    previewNew.alpha = 0f
    previewBox.addView(previewOld, FrameLayout.LayoutParams(-1, -1)
        .apply { setMargins(dp(12), dp(12), dp(12), dp(12)) })
    previewBox.addView(previewNew, FrameLayout.LayoutParams(-1, -1)
        .apply { setMargins(dp(12), dp(12), dp(12), dp(12)) })
    p.addView(previewBox)
    if (pendingScreenAnimPreview) {
        pendingScreenAnimPreview = false
        previewBox.post {
            // Pratinjau langsung terlihat, bukan di bawah lipatan.
            currentScrollView?.smoothScrollTo(0,
                (previewBox.top - dp(16)).coerceAtLeast(0))
            if (chosenAnim.id == "tanpa" ||
                !prefs.getBoolean("animasi", true)) {
                previewOld.alpha = 0f; previewNew.alpha = 1f
            } else ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 620
                interpolator = if (chosenAnim.id == "melambung")
                    OvershootInterpolator(0.9f)
                else DecelerateInterpolator(1.6f)
                addUpdateListener {
                    val progress = it.animatedValue as Float
                    applyScreenTransform(previewOld, chosenAnim.id,
                        -progress)
                    applyScreenTransform(previewNew, chosenAnim.id,
                        1f - progress)
                }
                start()
            }
        }
    }
    p.addView(settingAction("Avatar Beranda",
        "50 gambar diri dipilih di halaman Avatar sendiri.",
        R.drawable.ic_smile, settingColor("#C2487A")) {
        showSettingsGroup("avatar", "")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(settingAction("Jumlah screen Beranda",
        if (Logic.isParentHomeProfile(prof.id))
            "Profil ${prof.name} hanya 1 screen yang digulir " +
            "ke bawah, seperti kebutuhan orang tua."
        else "Profil ${prof.name} sekarang ${homePageCount()} " +
            "screen geser samping seperti launcher umum. " +
            "Jumlahnya 2 atau 3 screen, diatur keluarga.",
        R.drawable.ic_grid, settingColor("#0EA5A4")) {
        showSettingsGroup("aplikasi")
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(10) } })
    p.addView(sectionHeader(R.drawable.ic_touch,
        settingColor("#0EA5A4"), "Gestur layar Beranda",
        "Geser kiri atau kanan pindah screen Beranda, cubit dua " +
        "jari masuk mode edit, ketuk tiga jari menyalakan atau " +
        "mematikan senter. Screen samping pas satu layar, " +
        "tidak dicampur gulir ke bawah."))
    p.addView(settingToggle("Geser pindah screen",
        "Geser kiri ke screen berikutnya, geser kanan kembali. " +
        "Profil orang tua hanya satu screen.",
        "gestur_geser_halaman", true, group,
        R.drawable.ic_touch, settingColor("#0EA5A4")))
    p.addView(settingToggle("Cubit untuk edit Beranda",
        "Cubit dua jari di Beranda masuk mode edit posisi blok.",
        "gestur_cubit_edit", true, group,
        R.drawable.ic_resize, settingColor("#D97706")))
    p.addView(settingToggle("Ketuk tiga jari untuk senter",
        "Ketuk layar Beranda dengan tiga jari bersamaan.",
        "gestur_tiga_jari_senter", true, group,
        R.drawable.ic_sun, settingColor("#D97706")))
    p.addView(sectionHeader(R.drawable.ic_home, teal,
        "Mode satu tangan",
        "Isi Beranda turun mendekati jempol, separuh layar bawah. " +
        "Juga bisa dinyalakan dari panel geser bawah."))
    p.addView(settingToggle("Mode satu tangan",
        "Beranda turun separuh supaya mudah dijangkau satu jempol.",
        "mode_satu_tangan", false, group,
        R.drawable.ic_home, teal))
}

internal fun MainActivity.settingsTampilanIkon(p: LinearLayout, group: String) {
    p.addView(sectionHeader(R.drawable.ic_grid, settingColor("#2563A8"),
        "Paket ikon",
        "Bawaan HP memakai ikon asli aplikasi. NestHome memakai ikon " +
        "vektor pastel sendiri. Monokrom membuat ikon abu-abu, " +
        "Lembut memudarkan warnanya. Adaptif memberi latar pastel " +
        "mengikuti gaya, wallpaper, dan tema terang atau gelap."))
    listOf(
        Triple("hp", "Bawaan HP", R.drawable.ic_grid),
        Triple("nesthome", "NestHome pastel", R.drawable.ic_home),
        Triple("monokrom", "Monokrom", R.drawable.ic_contrast),
        Triple("lembut", "Warna lembut", R.drawable.ic_palette),
        Triple("adaptif", "Adaptif wallpaper", R.drawable.ic_sparkle)
    ).chunked(2).forEach { pair ->
        p.addView(gridRow(pair.map { (id, name, icon) ->
            settingChoice(name, icon, settingColor("#2563A8"),
                (prefs.getString("icon_pack", "hp") ?: "hp") == id) {
                prefs.edit().putString("icon_pack", id).apply()
                showSettingsGroup(group)
            }
        }).apply { setPadding(0, dp(8), 0, 0) })
    }
    p.addView(sectionHeader(R.drawable.ic_star, settingColor("#D97706"),
        "Bentuk ikon", "Bulat, squircle, atau kotak."))
    p.addView(gridRow(listOf(
        "bulat" to "Bulat", "squircle" to "Squircle",
        "kotak" to "Kotak").map { (id, name) ->
        settingChoice(name, R.drawable.ic_grid, settingColor("#D97706"),
            (prefs.getString("icon_shape", "squircle") ?: "squircle") == id) {
            prefs.edit().putString("icon_shape", id).apply()
            showSettingsGroup(group)
        }
    }).apply { setPadding(0, dp(8), 0, 0) })
    p.addView(sectionHeader(R.drawable.ic_text_size, settingColor("#2563A8"),
        "Ukuran ikon", "Kecil, biasa, atau besar."))
    p.addView(gridRow(listOf(
        0.85f to "Kecil", 1f to "Biasa", 1.2f to "Besar").map { (scale, name) ->
        settingChoice(name, R.drawable.ic_grid, settingColor("#2563A8"),
            prefs.getFloat("icon_size", 1f) == scale) {
            prefs.edit().putFloat("icon_size", scale).apply()
            showSettingsGroup(group)
        }
    }).apply { setPadding(0, dp(8), 0, 0) })
    p.addView(cardBox().apply {
        layoutParams = lp(-1, -2).apply { topMargin = dp(12) }
        addView(row(
            appIconViewPkg("WhatsApp", listOf("com.whatsapp"), 54,
                R.drawable.ic_chat, settingColor("#1FA855")),
            appIconViewPkg("Gmail", listOf("com.google.android.gm"), 54,
                R.drawable.ic_chat, settingColor("#D93025")),
            appIconViewPkg("Kamera",
                listOf("com.sec.android.app.camera", "com.android.camera2"),
                54, R.drawable.ic_camera, gold),
            col(text("Contoh ikon", 16f, ink, true),
                text("Angka merah adalah badge notifikasi belum dibaca.",
                    13f, muted).apply {
                    setPadding(0, dp(3), 0, 0); setLineSpacing(0f, 1.2f)
                }).apply {
                setPadding(dp(12), 0, 0, 0); layoutParams = lp(0, -2, 1f)
            }))
    })
}
