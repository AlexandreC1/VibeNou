package com.vibenou.app.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.vibenou.app.MainActivity
import com.vibenou.app.R
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.auth.needsCode
import com.vibenou.core.chat.AlertChoice
import com.vibenou.core.chat.ChatStore
import com.vibenou.core.me.Kept
import com.vibenou.core.people.People
import com.vibenou.core.text.copyFor

const val CHAT = "chat"
private const val CHANNEL = "messages"

class Alerts(
    private val context: Context,
    private val settings: Settings,
    private val vault: SessionVault,
    private val people: () -> People,
    private val chats: () -> ChatStore,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)!!
    var onScreen = false

    val allowed: Boolean get() = manager.areNotificationsEnabled()

    suspend fun arrived(to: String?, chat: String?) {
        val session = vault.read() ?: return
        val choice = settings.alerts
        if (chat.isNullOrEmpty() || session.userId != to || onScreen || !allowed || choice == AlertChoice.Off) return
        val copy = copyFor(settings.language)
        val name = if (choice == AlertChoice.Quiet || session.needsCode) null else (people().person(chat) as? Kept.Yes)?.value?.name
        val room = if (choice == AlertChoice.Full && name != null) (chats().room(chat) as? Kept.Yes)?.value else null
        val words = room?.takeIf { !it.closed && !it.lastMine }?.last
        manager.createNotificationChannel(NotificationChannel(CHANNEL, copy.messages, NotificationManager.IMPORTANCE_DEFAULT))
        val plain = notice(copy.newMessage, null, chat).build()
        val shown = if (name == null) plain else {
            notice(copy.newMessageFrom(name), words, chat).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(plain).build()
        }
        manager.notify(if (name == null) CHANNEL else chat, 1, shown)
    }

    fun clear() = manager.cancelAll()

    private fun notice(title: String, words: String?, chat: String): Notification.Builder {
        val open = Intent(context, MainActivity::class.java).putExtra(CHAT, chat)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val tap = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_alert)
            .setContentTitle(title)
            .setContentText(words)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_MESSAGE)
    }
}
