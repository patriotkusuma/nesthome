package id.sapabapak.app.apps

import id.sapabapak.app.logic.*

import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.provider.Settings
import android.content.pm.LauncherApps
import android.os.UserManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.MainActivity.AppItem
import id.sapabapak.app.MainActivity.CachedApp
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.AutoCloseEngine
import id.sapabapak.app.folder.*
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.kids.*
import id.sapabapak.app.notifications.*
import id.sapabapak.app.security.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*


/** Membuka aplikasi terpasang dan launcher bawaan HP. */
internal fun MainActivity.hiddenApps(): List<String> = prefList("hidden_apps")

/** Buka aplikasi ganda/profil kerja lewat LauncherApps, tetap lewat kunci. */
internal fun MainActivity.launchCached(app: CachedApp) {
    if (app.component.isBlank() || app.userSerial < 0) {
        launchPackage(listOf(app.pkg), app.displayLabel); return
    }
    if (kidLock && !Logic.kidAllowed(app.pkg, prefList("kid_allowed"))) {
        showDialog(t("kid_lock"),
            "Aplikasi ini belum diizinkan keluarga untuk mode anak.",
            null, t("unlock_parent"),
            { gatePin { launchCached(app) }; true }); return
    }
    if (Logic.isLockedApp(app.pkg, prefList("locked_apps"),
            prefs.getBoolean("lock_finance", false)) &&
        !prefs.getBoolean("app_lock_unlocked_${app.pkg}", false)) {
        gatePin {
            prefs.edit().putBoolean("app_lock_unlocked_${app.pkg}", true).apply()
            launchCached(app)
        }; return
    }
    runCatching {
        val launcher = getSystemService(Context.LAUNCHER_APPS_SERVICE)
            as LauncherApps
        val userManager = getSystemService(Context.USER_SERVICE)
            as UserManager
        val user = userManager.getUserForSerialNumber(app.userSerial)
            ?: android.os.Process.myUserHandle()
        prefs.edit().putInt("count_${app.pkg}",
            prefs.getInt("count_${app.pkg}", 0) + 1).apply()
        recordRecent(app.pkg)
        launcher.startMainActivity(
            ComponentName.unflattenFromString(app.component), user, null, null)
    }.onFailure { launchPackage(listOf(app.pkg), app.displayLabel) }
}
internal fun MainActivity.launchPackage(candidates: List<String>, label: String) {
    val pkg = candidates.firstOrNull {
        runCatching { packageManager.getLaunchIntentForPackage(it) != null }
            .getOrDefault(false)
    }
    if (pkg == null) { toast("$label belum terpasang di HP ini."); return }
    if (kidLock && !Logic.kidAllowed(pkg, prefList("kid_allowed"))) {
        showDialog(t("kid_lock"),
            "Aplikasi ini belum diizinkan keluarga untuk mode anak. " +
            "Minta orang tua membuka Pengaturan dengan PIN keluarga.",
            null, t("unlock_parent"), { gatePin { launchPackage(candidates, label) }; true })
        return
    }
    if (Logic.isLockedApp(pkg, prefList("locked_apps"),
            prefs.getBoolean("lock_finance", false)) &&
        !prefs.getBoolean("app_lock_unlocked_$pkg", false)) {
        gatePin {
            prefs.edit().putBoolean("app_lock_unlocked_$pkg", true).apply()
            launchPackage(candidates, label)
        }
        return
    }
    // Peringatan penipuan untuk aplikasi keuangan: bahasa awam, sekali
    // per pembukaan, bisa dimatikan keluarga di Pengaturan.
    if (prefs.getBoolean("peringatan_penipuan", true) &&
        Logic.isFinancePackage(pkg)) {
        showDialog("Hati-hati penipuan",
            "Pastikan ini aplikasi $label yang resmi. Bank dan Taspen " +
            "tidak pernah meminta PIN, kata sandi, atau kode OTP lewat " +
            "telepon dan pesan. Bila ada yang meminta, tutup dan hubungi keluarga.",
            null, "Saya mengerti, buka $label", {
                confirmLaunch(candidates, label); true
            })
        return
    }
    confirmLaunch(candidates, label)
}

/**
 * Perlindungan sentuh tidak sengaja: bila keluarga menyalakannya,
 * membuka aplikasi harus menahan tombol besar sebentar, jadi tangan
 * gemetar tidak salah pencet. Mati bawaan supaya tetap cepat.
 */
internal fun MainActivity.launchDirect(candidates: List<String>, label: String) {
    for (pkg in candidates) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            runCatching {
                prefs.edit().putInt("count_$pkg", prefs.getInt("count_$pkg", 0) + 1).apply()
                recordRecent(pkg)
            }
            runCatching { startActivity(intent) }
                .onFailure { toast("$label tidak bisa dibuka.") }
            return
        }
    }
    toast("$label belum terpasang di HP ini.")
}

// ---------- Terakhir dipakai (UI sendiri) ----------
/**
 * Catatan lokal aplikasi yang dibuka dari NestHome, supaya daftar
 * Terakhir dipakai tetap berguna walaupun izin data penggunaan HP
 * belum diberikan keluarga. Tersimpan di HP ini saja.
 */
internal fun MainActivity.isInstalled(candidates: List<String>) =
    candidates.any {
        runCatching { packageManager.getLaunchIntentForPackage(it) != null }
            .getOrDefault(false)
    }
internal fun MainActivity.openStockLauncher() {
    // Cari launcher lain (Samsung One UI Home) dan buka; bila NestHome
    // sedang jadi layar utama, ini pindah keluar tanpa mengubah pengaturan.
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val others = packageManager.queryIntentActivities(home, PackageManager.MATCH_ALL)
        .filter { it.activityInfo.packageName != packageName }
    val samsung = others.firstOrNull { it.activityInfo.packageName.contains("samsung") }
        ?: others.firstOrNull()
    if (samsung != null) {
        try {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).apply {
                component = ComponentName(samsung.activityInfo.packageName, samsung.activityInfo.name)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }); return
        } catch (e: Exception) { /* lanjut ke pengaturan */ }
    }
    // Batas jujur: layar pengaturan HP adalah milik sistem Samsung,
    // tampilannya tidak bisa diganti. Jelaskan dulu bahasa awam.
    showDialog("Pengaturan HP Samsung",
        "Layar berikutnya adalah pengaturan bawaan HP Samsung, " +
        "tampilannya tidak bisa kami ubah. Pilih launcher bawaan " +
        "Samsung di sana, lalu kembali ke sini.",
        null, "Lanjut", {
            try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
            catch (e: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
            true
        })
}


// ---------- Semua aplikasi ----------
