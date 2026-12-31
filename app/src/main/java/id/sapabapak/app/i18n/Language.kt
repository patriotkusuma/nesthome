package id.sapabapak.app.i18n

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic

/** Bahasa antarmuka: Indonesia, Inggris, Jepang, Spanyol, Arab. */
internal val MainActivity.lang get() = prefs.getString("language", "id") ?: "id"

internal fun MainActivity.t(key: String) = Logic.tr(key, lang)
