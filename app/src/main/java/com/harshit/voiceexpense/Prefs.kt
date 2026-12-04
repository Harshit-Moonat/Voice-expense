package com.harshit.voiceexpense

import android.content.Context

object Prefs {
    const val THEME_SYSTEM = 0
    const val THEME_LIGHT = 1
    const val THEME_DARK = 2

    const val VOICE_ENGLISH = 0   // en-IN: Hinglish usually comes back in English letters
    const val VOICE_HINDI = 1     // hi-IN: may come back in Devanagari (the parser reads that too)
    const val VOICE_BOTH = 2      // en-IN plus hi-IN

    const val VOICEUI_APP = 0     // the app's own listening screen
    const val VOICEUI_GOOGLE = 1  // Google's system popup (classic)

    private fun sp(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun theme(ctx: Context): Int = sp(ctx).getInt("theme", THEME_SYSTEM)

    fun saveTheme(ctx: Context, value: Int) {
        sp(ctx).edit().putInt("theme", value).apply()
    }

    fun voiceLang(ctx: Context): Int = sp(ctx).getInt("voice_lang", VOICE_ENGLISH)

    fun saveVoiceLang(ctx: Context, value: Int) {
        sp(ctx).edit().putInt("voice_lang", value).apply()
    }

    fun voiceUi(ctx: Context): Int = sp(ctx).getInt("voice_ui", VOICEUI_APP)

    fun saveVoiceUi(ctx: Context, value: Int) {
        sp(ctx).edit().putInt("voice_ui", value).apply()
    }
}
