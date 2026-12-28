package com.vibenou.app.data

import android.content.Context
import com.vibenou.core.chat.Outbox
import com.vibenou.core.chat.Pending
import com.vibenou.core.chat.decodePending
import com.vibenou.core.chat.encodePending
import com.vibenou.core.me.DraftKeeper
import com.vibenou.core.me.MyProfile
import com.vibenou.core.me.decodeProfile
import com.vibenou.core.me.encodeProfile
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.text.Language

class Settings(context: Context) : DraftKeeper, Outbox {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var language: Language
        get() = Language.of(prefs.getString("language", null))
        set(value) = prefs.edit().putString("language", value.code).apply()

    override fun read(): MyProfile? = prefs.getString("draft", null)?.let(::decodeProfile)

    override fun write(profile: MyProfile?) =
        prefs.edit().putString("draft", profile?.let(::encodeProfile)).apply()

    override fun read(owner: String): List<Pending> = decodePending(prefs.getString("outbox-$owner", null))

    override fun write(owner: String, waiting: List<Pending>) =
        prefs.edit().putString("outbox-$owner", if (waiting.isEmpty()) null else encodePending(waiting)).apply()

    var photo: PhotoChoice
        get() = prefs.getString("photo", null)
            ?.let { name -> PhotoChoice.entries.firstOrNull { it.name == name } }
            ?: PhotoChoice.Hidden
        set(value) = prefs.edit().putString("photo", value.name).apply()
}
