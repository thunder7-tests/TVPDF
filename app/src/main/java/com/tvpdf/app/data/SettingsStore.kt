package com.tvpdf.app.data

import android.content.Context
import androidx.compose.runtime.mutableStateOf

class SettingsStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _fitPage = mutableStateOf(sp.getBoolean("fitPage", false))
    private val _fade = mutableStateOf(sp.getBoolean("fade", false))
    private val _keepAwake = mutableStateOf(sp.getBoolean("keepAwake", true))

    val fitPage: Boolean get() = _fitPage.value
    val fade: Boolean get() = _fade.value
    val keepAwake: Boolean get() = _keepAwake.value

    fun setFitPage(v: Boolean) { _fitPage.value = v; sp.edit().putBoolean("fitPage", v).apply() }
    fun setFade(v: Boolean) { _fade.value = v; sp.edit().putBoolean("fade", v).apply() }
    fun setKeepAwake(v: Boolean) { _keepAwake.value = v; sp.edit().putBoolean("keepAwake", v).apply() }
}
