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


/** Katalog aplikasi terpasang dan ikonnya, dimuat cache di latar. */
internal fun MainActivity.preloadApps(onReady: (() -> Unit)? = null) {
    if (appsCache != null) { onReady?.invoke(); return }
    if (onReady != null) appsWaiters.add(onReady)
    if (appsLoading) return
    appsLoading = true
    Thread {
        val list = runCatching {
            val launcher = getSystemService(Context.LAUNCHER_APPS_SERVICE)
                as LauncherApps
            val userManager = getSystemService(Context.USER_SERVICE)
                as UserManager
            val myUser = android.os.Process.myUserHandle()
            val out = mutableListOf<CachedApp>()
            launcher.profiles.forEach { user ->
                val serial = runCatching {
                    userManager.getSerialNumberForUser(user) }.getOrDefault(-1L)
                val profileLabel = when {
                    user == myUser -> ""
                    launcher.getActivityList(null, user).isEmpty() -> ""
                    else -> {
                        val name = runCatching {
                            userManager.getUserName() }.getOrNull().orEmpty()
                        if (name.contains("work", true) ||
                            name.contains("kerja", true)) "Kerja" else "Ganda"
                    }
                }
                launcher.getActivityList(null, user)
                    .filter { it.componentName.packageName != packageName }
                    .forEach { info ->
                        out.add(CachedApp(
                            info.label.toString(),
                            info.componentName.packageName,
                            profileLabel,
                            info.componentName.flattenToString(),
                            serial))
                        runCatching {
                            synchronized(iconCache) {
                                iconCache["${info.componentName.packageName}|$serial"] =
                                    info.getBadgedIcon(0)
                            }
                        }
                    }
            }
            out.distinctBy { it.cacheKey + it.component }
                .sortedWith(compareBy({ it.label.lowercase() },
                    { it.profileLabel }))
        }.getOrElse {
            runCatching {
                val intent = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                packageManager.queryIntentActivities(intent, 0)
                    .filter { it.activityInfo.packageName != packageName }
                    .distinctBy { it.activityInfo.packageName }
                    .map { CachedApp(it.loadLabel(packageManager).toString(),
                        it.activityInfo.packageName) }
                    .sortedBy { it.label.lowercase() }
            }.getOrDefault(emptyList())
        }
        mainHandler.post {
            appsCache = list; appsLoading = false
            val waiters = appsWaiters.toList(); appsWaiters.clear()
            waiters.forEach { runCatching { it() } }
        }
        list.forEach { app ->
            if (synchronized(iconCache) { iconCache[app.cacheKey] } == null)
                runCatching {
                    val d = packageManager.getApplicationIcon(app.pkg)
                    synchronized(iconCache) { iconCache[app.cacheKey] = d }
                }
        }
    }.start()
}
internal fun MainActivity.cachedApps(): List<CachedApp> {
    if (appsCache == null) preloadApps()
    return appsCache ?: emptyList()
}
internal fun MainActivity.appLabel(pkg: String): String =
    appsCache?.firstOrNull { it.pkg == pkg }?.displayLabel ?: try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }


// ---------- ikon aplikasi asli (cache, dimuat bertahap) ----------
// ---------- ikon aplikasi asli (cache, dimuat bertahap) ----------
internal fun MainActivity.cachedIcon(candidates: List<String>): Drawable? =
    synchronized(iconCache) { candidates.firstNotNullOfOrNull { iconCache[it] } }
internal fun MainActivity.appIconView(item: AppItem, size: Int): View =
    appIconViewPkg(item.label, item.packages, size, item.icon, item.color)
internal fun MainActivity.appIconViewCached(app: CachedApp, size: Int): View =
    appIconViewPkg(app.displayLabel, listOf(app.pkg), size,
        R.drawable.ic_grid, teal, app.cacheKey)
/**
 * Ikon aplikasi asli dengan paket ikon, bentuk, dan ukuran pilihan
 * keluarga, plus angka badge notifikasi di pojok. Paket NestHome
 * memakai ikon vektor pastel sendiri; Monokrom membuat ikon abu-abu;
 * Lembut memudarkan warna. Bentuk bulat/squircle/kotak memotong ikon.
 */
internal fun MainActivity.appIconViewPkg(label: String, candidates: List<String>, size: Int,
                           fallbackIcon: Int, fallbackColor: Int,
                           cacheKey: String? = null): View {
    val scale = prefs.getFloat("icon_size", 1f).coerceIn(0.85f, 1.2f)
    val shown = (size * scale).toInt().coerceAtLeast(24)
    val box = FrameLayout(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(shown), dp(shown))
        contentDescription = label
    }
    val pack = prefs.getString("icon_pack", "hp") ?: "hp"
    fun shaped(view: View): View {
        val radiusPct = Logic.iconCornerPercent(
            prefs.getString("icon_shape", "squircle") ?: "squircle")
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) {
                if (radiusPct >= 50) o.setOval(0, 0, v.width, v.height)
                else o.setRoundRect(0, 0, v.width, v.height,
                    v.width * radiusPct / 100f)
            }
        }
        view.clipToOutline = true
        return view
    }
    fun addIcon(drawable: Drawable?) {
        box.removeAllViews()
        if (pack == "adaptif") {
            // Ikon adaptif: latar pastel mengikuti warna utama gaya,
            // aksen, dan wallpaper terang/gelap; ikon aplikasi tetap
            // asli di atasnya dengan bingkai senada tema.
            val palette = listOf(teal, gold,
                settingColor("#C2487A"), settingColor("#2563A8"),
                settingColor("#7C3AED"), settingColor("#0EA5A4"))
            val base = palette[Logic.adaptiveIconIndex(
                candidates.firstOrNull() ?: label, styleDark, palette.size)]
            val frame = FrameLayout(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(if (styleDark) pastelStrong(base)
                               else pastel(base),
                        if (wallpaperOn) pastel(gold) else bg))
            }
            if (drawable != null) frame.addView(ImageView(this).apply {
                setImageDrawable(drawable)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }, FrameLayout.LayoutParams(
                (shown * 0.78f).toInt(), (shown * 0.78f).toInt(),
                Gravity.CENTER))
            else frame.addView(iconBadge(fallbackIcon, base, shown),
                FrameLayout.LayoutParams(-1, -1))
            box.addView(shaped(frame), FrameLayout.LayoutParams(-1, -1))
        } else if (pack == "nesthome" || drawable == null) {
            box.addView(shaped(iconBadge(fallbackIcon, fallbackColor, shown)
                .apply { if (drawable == null && pack != "nesthome") alpha = 0.55f }),
                FrameLayout.LayoutParams(-1, -1))
        } else {
            box.addView(shaped(ImageView(this).apply {
                setImageDrawable(drawable)
                scaleType = ImageView.ScaleType.CENTER_CROP
                if (pack == "monokrom") colorFilter =
                    ColorMatrixColorFilter(ColorMatrix().apply {
                        setSaturation(0f) })
                if (pack == "lembut") alpha = 0.82f
            }), FrameLayout.LayoutParams(-1, -1))
        }
        addBadge(box, candidates)
    }
    val ready = if (cacheKey != null)
        synchronized(iconCache) { iconCache[cacheKey] }
        else cachedIcon(candidates)
    addIcon(ready)
    if (ready == null && pack != "nesthome") {
        Thread {
            val found = candidates.firstNotNullOfOrNull { pkg ->
                runCatching { pkg to packageManager.getApplicationIcon(pkg) }
                    .getOrNull()
            }
            if (found != null) {
                synchronized(iconCache) {
                    iconCache[cacheKey ?: found.first] = found.second
                    iconCache[found.first] = found.second
                }
                mainHandler.post { runCatching { addIcon(found.second) } }
            }
        }.start()
    }
    return box
}
