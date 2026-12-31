package id.sapabapak.app.profile

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic

/** Profil aktif dan nama sapaan keluarga. */

// Palette mengikuti profil + gaya UI terpilih; gelap hanya pilihan
// keluarga. Gaya dipilih terpisah dari profil dan nama, tersimpan
// per profil, dan mengubah tata letak/bentuk, bukan cuma warna.
internal val MainActivity.prof get() = Logic.profile(prefs.getString("profile", "pns") ?: "pns")

internal fun MainActivity.fatherName() = if (prefs.getBoolean("father_custom", false))
    (prefs.getString("father", prof.defaultName) ?: prof.defaultName) else prof.defaultName
