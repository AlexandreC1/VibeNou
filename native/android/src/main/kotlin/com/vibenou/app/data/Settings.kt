package com.vibenou.app.data

import android.content.Context
import com.vibenou.core.people.ShutterLevel
import com.vibenou.core.text.Language

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var language: Language
        get() = Language.of(prefs.getString("language", null))
        set(value) = prefs.edit().putString("language", value.code).apply()

    var shutters: ShutterLevel
        get() = prefs.getString("shutters", null)
            ?.let { name -> ShutterLevel.entries.firstOrNull { it.name == name } }
            ?: ShutterLevel.Half
        set(value) = prefs.edit().putString("shutters", value.name).apply()
}
