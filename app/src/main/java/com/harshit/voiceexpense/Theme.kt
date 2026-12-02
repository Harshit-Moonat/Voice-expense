package com.harshit.voiceexpense

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

/** Calm green palette, light + dark. */
class Palette(val dark: Boolean) {
    val bg = if (dark) 0xFF0F1A15.toInt() else 0xFFF2F7F4.toInt()
    val surface = if (dark) 0xFF182620.toInt() else Color.WHITE
    val text = if (dark) 0xFFE5EFE9.toInt() else 0xFF1B2B22.toInt()
    val subtext = if (dark) 0xFF8FA69A.toInt() else 0xFF66786E.toInt()
    val primary = if (dark) 0xFF5DBE92.toInt() else 0xFF2F7D5B.toInt()
    val onPrimary = if (dark) 0xFF08281A.toInt() else Color.WHITE
    val chip = if (dark) 0xFF22372D.toInt() else 0xFFDDEEE4.toInt()
    val card = if (dark) 0xFF1F5C42.toInt() else 0xFF2F7D5B.toInt()
    val onCard = if (dark) 0xFFE8F5EE.toInt() else Color.WHITE
    val scrim = 0x66000000
}

fun Context.palette(): Palette =
    Palette((resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)

fun Context.dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

fun rounded(color: Int, radiusPx: Int): GradientDrawable {
    val g = GradientDrawable()
    g.setColor(color)
    g.cornerRadius = radiusPx.toFloat()
    return g
}

/** Rounded background with a ripple that respects the rounded corners. */
fun Context.btnBg(color: Int, radiusPx: Int): Drawable =
    RippleDrawable(ColorStateList.valueOf(0x33808080), rounded(color, radiusPx), rounded(Color.WHITE, radiusPx))

fun Context.tv(text: String, size: Float, color: Int, bold: Boolean = false): TextView {
    val t = TextView(this)
    t.text = text
    t.textSize = size
    t.setTextColor(color)
    if (bold) t.typeface = Typeface.DEFAULT_BOLD
    return t
}

/** Tinted vector icon of a fixed size (padding shrinks the glyph inside the box). */
fun Context.icon(res: Int, sizeDp: Int, tint: Int, padDp: Int = 0): ImageView {
    val v = ImageView(this)
    v.setImageResource(res)
    v.imageTintList = ColorStateList.valueOf(tint)
    v.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
    v.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    return v
}

/** Applies the user's Light / Dark choice by overriding the night-mode flag. Use from attachBaseContext. */
fun themedContext(base: Context): Context {
    val mode = Prefs.theme(base)
    if (mode == Prefs.THEME_SYSTEM) return base
    val cfg = Configuration(base.resources.configuration)
    val night = if (mode == Prefs.THEME_DARK) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
    return base.createConfigurationContext(cfg)
}
