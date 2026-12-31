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
import id.sapabapak.app.profile.*
import id.sapabapak.app.ui.*

/** Screen Beranda: orang tua 1 screen gulir bawah, general 2-3 screen samping. */
internal fun MainActivity.homePageCount(): Int = Logic.homeScreenCount(
    if (prefs.contains("home_pages_${prof.id}"))
        prefs.getInt("home_pages_${prof.id}", 2) else null, prof.id)

internal fun MainActivity.blockPage(id: String): Int {
    val count = homePageCount()
    val key = "home_page_${prof.id}_$id"
    return if (prefs.contains(key))
        Logic.blockHomePage(prefs.getInt(key, 0), count)
    else Logic.defaultHomeScreen(id, count, prof.id)
}

internal fun MainActivity.cycleBlockPage(id: String, label: String) {
    val count = homePageCount()
    if (count <= 1) {
        toast("Profil orang tua hanya satu screen yang digulir " +
            "ke bawah, jadi blok tidak dipindah ke screen lain.")
        return
    }
    val next = (blockPage(id) + 1) % count
    prefs.edit().putInt("home_page_${prof.id}_$id", next).apply()
    homePage = next
    returnHomeEdit = true; restoreScrollOnce = true
    toast("$label pindah ke screen ${next + 1} dari $count.")
    showHome()
}

internal fun MainActivity.goHomePage(page: Int) {
    val target = Logic.clampHomePage(page, homePageCount())
    if (target == homePage || pageTransitionRunning) return
    animateHomePage(target, if (target > homePage) -1f else 1f, 0f)
}
/**
 * Gestur layar Beranda: geser kiri/kanan pindah screen mengikuti
 * jari lalu selesai halus, cubit dua jari masuk mode edit, ketuk
 * tiga jari senter. Tiap gestur bisa dimatikan di Pengaturan.
 * Ketuk biasa tidak diganggu: geseran hanya diambil alih sesudah
 * arah mendatarnya jelas, dan anak sentuh menerima pembatalan.
 * Profil orang tua 1 screen tidak terpengaruh sama sekali.
 */
