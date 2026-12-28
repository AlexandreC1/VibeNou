package com.vibenou.app.data

import android.content.Context
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.text.Language

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var language: Language
        get() = Language.of(prefs.getString("language", null))
        set(value) = prefs.edit().putString("language", value.code).apply()

    var photo: PhotoChoice
        get() = prefs.getString("photo", null)
            ?.let { name -> PhotoChoice.entries.firstOrNull { it.name == name } }
            ?: PhotoChoice.Hidden
        set(value) = prefs.edit().putString("photo", value.name).apply()
}
