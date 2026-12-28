package com.vibenou.app.data

import android.content.Context
import com.vibenou.core.chat.AlertChoice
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
import java.util.UUID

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

    var alerts: AlertChoice
        get() = prefs.getString("alerts", null)
            ?.let { name -> AlertChoice.entries.firstOrNull { it.name == name } }
            ?: AlertChoice.Quiet
        set(value) = prefs.edit().putString("alerts", value.name).apply()

    var askedAlerts: Boolean
        get() = prefs.getBoolean("asked_alerts", false)
        set(value) = prefs.edit().putBoolean("asked_alerts", value).apply()

    var registered: String?
        get() = prefs.getString("registered", null)
        set(value) = prefs.edit().putString("registered", value).apply()

    val deviceId: String
        get() = prefs.getString("device", null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString("device", it).apply() }

    fun forget(owner: String) {
        prefs.edit().remove("outbox-$owner").remove("draft").remove("photo").remove("alerts").remove("registered").apply()
    }
}
