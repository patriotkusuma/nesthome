package id.sapabapak.app.home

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
import id.sapabapak.app.profile.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Ilustrasi kepala Beranda di kanan jam, 50 pilihan. */
// ---------- 50 ilustrasi kepala Beranda di kanan jam ----------
internal val MainActivity.ilustrasiRes get() = listOf(
    R.drawable.ilustrasi_01_masjid_kubah_emas,
    R.drawable.ilustrasi_02_rumah_matahari,
    R.drawable.ilustrasi_03_sawah_terasering,
    R.drawable.ilustrasi_04_gunung_terbit,
    R.drawable.ilustrasi_05_pantai_kelapa,
    R.drawable.ilustrasi_06_kota,
    R.drawable.ilustrasi_07_anak_layang,
    R.drawable.ilustrasi_08_keluarga_rumah,
    R.drawable.ilustrasi_09_kucing_oranye,
    R.drawable.ilustrasi_10_bunga_matahari,
    R.drawable.ilustrasi_11_masjid_senja,
    R.drawable.ilustrasi_12_desa_jalan,
    R.drawable.ilustrasi_13_jembatan_sungai,
    R.drawable.ilustrasi_14_gunung_berapi,
    R.drawable.ilustrasi_15_mercusuar,
    R.drawable.ilustrasi_16_kereta_desa,
    R.drawable.ilustrasi_17_anak_membaca,
    R.drawable.ilustrasi_18_kakek_nenek_cucu,
    R.drawable.ilustrasi_19_kelinci_putih,
    R.drawable.ilustrasi_20_tulip,
    R.drawable.ilustrasi_21_masjid_malam,
    R.drawable.ilustrasi_22_peternakan,
    R.drawable.ilustrasi_23_air_terjun,
    R.drawable.ilustrasi_24_gurun_kaktus,
    R.drawable.ilustrasi_25_perahu_nelayan,
    R.drawable.ilustrasi_26_balon_udara,
    R.drawable.ilustrasi_27_anak_sepak_bola,
    R.drawable.ilustrasi_28_ibu_anak_memasak,
    R.drawable.ilustrasi_29_panda_bambu,
    R.drawable.ilustrasi_30_mawar,
    R.drawable.ilustrasi_31_kakbah,
    R.drawable.ilustrasi_32_rumah_pohon,
    R.drawable.ilustrasi_33_hutan_bambu,
    R.drawable.ilustrasi_34_pondok_salju,
    R.drawable.ilustrasi_35_ikan_karang,
    R.drawable.ilustrasi_36_sepeda_bunga,
    R.drawable.ilustrasi_37_anak_layang_pelangi,
    R.drawable.ilustrasi_38_ayah_anak_memancing,
    R.drawable.ilustrasi_39_burung_hantu,
    R.drawable.ilustrasi_40_sakura,
    R.drawable.ilustrasi_41_roket,
    R.drawable.ilustrasi_42_gajah,
    R.drawable.ilustrasi_43_jerapah,
    R.drawable.ilustrasi_44_kupu_kupu,
    R.drawable.ilustrasi_45_pelangi,
    R.drawable.ilustrasi_46_kopi_buku,
    R.drawable.ilustrasi_47_gitar,
    R.drawable.ilustrasi_48_pesawat,
    R.drawable.ilustrasi_49_kura_kura,
    R.drawable.ilustrasi_50_matahari_bulan)

/** -1 tanpa ilustrasi, -2 garis emas bawaan, 0..49 gambar pilihan. */
internal fun MainActivity.ilustrasiIndex(): Int =
    prefs.getInt("ilustrasi_${prof.id}", -2).coerceIn(-2, ilustrasiRes.size - 1)

internal fun MainActivity.ilustrasiView(index: Int, w: Int = 104, h: Int = 96): View =
    if (index in ilustrasiRes.indices) ImageView(this).apply {
        setImageResource(ilustrasiRes[index])
        scaleType = ImageView.ScaleType.CENTER_CROP
        background = rounded(card, 18)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) =
                o.setRoundRect(0, 0, v.width, v.height, dp(18).toFloat())
        }
        clipToOutline = true
        layoutParams = LinearLayout.LayoutParams(dp(w), dp(h))
        contentDescription = "Ilustrasi ${Logic.illustrationLabel(index)}"
    } else mosqueArt()
