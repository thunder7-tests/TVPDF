package com.tvpdf.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class SettingsStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var fitPage by mutableStateOf(sp.getBoolean("fitPage", false)); private set
    var fade by mutableStateOf(sp.getBoolean("fade", false)); private set
    var keepAwake by mutableStateOf(sp.getBoolean("keepAwake", true)); private set

    fun setFitPage(v: Boolean) { fitPage = v; sp.edit().putBoolean("fitPage", v).apply() }
    fun setFade(v: Boolean) { fade = v; sp.edit().putBoolean("fade", v).apply() }
    fun setKeepAwake(v: Boolean) { keepAwake = v; sp.edit().putBoolean("keepAwake", v).apply() }
}
