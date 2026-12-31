package id.sapabapak.app.profile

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
import id.sapabapak.app.R
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Avatar 50 gambar diri multi gender dan umur. */

// ---------- avatar bawaan 50 hasil generate, multi gender dan umur ----------
internal val MainActivity.avatarRes get() = listOf(
    R.drawable.avatar_1_bapak_peci, R.drawable.avatar_2_ibu_hijab,
    R.drawable.avatar_3_bapak_kacamata, R.drawable.avatar_4_ibu_sanggul,
    R.drawable.avatar_5_petani, R.drawable.avatar_6_pedagang,
    R.drawable.avatar_7_guru, R.drawable.avatar_8_mahasiswi,
    R.drawable.avatar_9_anak_sekolah, R.drawable.avatar_10_kantoran,
    R.drawable.avatar_11_kakek_kacamata, R.drawable.avatar_12_nenek_sanggul,
    R.drawable.avatar_13_bapak_kumis, R.drawable.avatar_14_ibu_rambut_ikal,
    R.drawable.avatar_15_pemuda, R.drawable.avatar_16_pemudi,
    R.drawable.avatar_17_remaja_putra, R.drawable.avatar_18_remaja_putri,
    R.drawable.avatar_19_anak_putra, R.drawable.avatar_20_anak_putri,
    R.drawable.avatar_21_dokter_putra, R.drawable.avatar_22_dokter_putri,
    R.drawable.avatar_23_guru_putra, R.drawable.avatar_24_guru_putri,
    R.drawable.avatar_25_petani_putra, R.drawable.avatar_26_petani_putri,
    R.drawable.avatar_27_pedagang_putra, R.drawable.avatar_28_pedagang_putri,
    R.drawable.avatar_29_kantoran_putra, R.drawable.avatar_30_kantoran_putri,
    R.drawable.avatar_31_mahasiswa_putra, R.drawable.avatar_32_mahasiswa_putri,
    R.drawable.avatar_33_siswa_putra, R.drawable.avatar_34_siswa_putri,
    R.drawable.avatar_35_atlet_putra, R.drawable.avatar_36_atlet_putri,
    R.drawable.avatar_37_koki_putra, R.drawable.avatar_38_koki_putri,
    R.drawable.avatar_39_sopir_putra, R.drawable.avatar_40_sopir_putri,
    R.drawable.avatar_41_kakek_peci, R.drawable.avatar_42_nenek_kerudung,
    R.drawable.avatar_43_ayah_muda, R.drawable.avatar_44_ibu_muda,
    R.drawable.avatar_45_bapak_berjenggot,
    R.drawable.avatar_46_ibu_berhijab_kacamata,
    R.drawable.avatar_47_anak_keriting, R.drawable.avatar_48_anak_bob,
    R.drawable.avatar_49_balita_putra, R.drawable.avatar_50_balita_putri)

internal val MainActivity.avatarNames get() = Logic.avatars.map { it.name }

/** Avatar tersimpan per profil; pilihan lama jadi cadangan awal. */
internal fun MainActivity.avatarIndex(): Int {
    val key = "avatar_${prof.id}"
    val saved = if (prefs.contains(key)) prefs.getInt(key, prof.avatar)
        else prefs.getInt("avatar", prof.avatar)
    return saved.coerceIn(0, avatarRes.size - 1)
}

internal fun MainActivity.avatarView(size: Int, animate: Boolean): ImageView =
    ImageView(this).apply {
        setImageResource(avatarRes[avatarIndex()])
        scaleType = ImageView.ScaleType.CENTER_CROP
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL; setColor(goldSoft)
            setStroke(dp(3), gold)
        }
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) =
                o.setOval(0, 0, v.width, v.height)
        }
        clipToOutline = true
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        contentDescription = "Avatar ${avatarNames[avatarIndex()]}"
        if (animate && prefs.getBoolean("animasi", true) &&
            !prefs.getBoolean("hemat_baterai", false)) {
            post {
                runCatching {
                    ObjectAnimator.ofFloat(this, "translationY", 0f, -dp(4).toFloat()).apply {
                        duration = 1600; repeatMode = ValueAnimator.REVERSE
                        repeatCount = ValueAnimator.INFINITE; start()
                    }
                    ObjectAnimator.ofFloat(this, "scaleX", 1f, 1.03f).apply {
                        duration = 1600; repeatMode = ValueAnimator.REVERSE
                        repeatCount = ValueAnimator.INFINITE; start()
                    }
                    ObjectAnimator.ofFloat(this, "scaleY", 1f, 1.03f).apply {
                        duration = 1600; repeatMode = ValueAnimator.REVERSE
                        repeatCount = ValueAnimator.INFINITE; start()
                    }
                }
            }
        }
    }

internal fun MainActivity.profileIcon(id: String): Int = when (id) {
    "pns" -> R.drawable.ic_wallet
    "ibu" -> R.drawable.ic_heart
    "petani" -> R.drawable.ic_sun
    "pedagang" -> R.drawable.ic_shopping
    "guru", "mahasiswa", "anak" -> R.drawable.ic_book
    "kantoran" -> R.drawable.ic_work
    "lansia" -> R.drawable.ic_people
    "muslim" -> R.drawable.ic_mosque
    "anakceria" -> R.drawable.ic_sun
    else -> R.drawable.ic_grid
}
