package com.baseos.companion.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps live Android `Notification.Action` + `RemoteInput` references in memory so quick replies
 * or custom T9 replies from BaseOS (or Demo Mode) execute directly against WhatsApp/Telegram/Instagram.
 */
object ReplyActionCache {
    data class ReplyHandle(
        val action: Notification.Action,
        val remoteInputs: Array<RemoteInput>,
        val storedAtMs: Long = System.currentTimeMillis()
    )

    private val cache = ConcurrentHashMap<String, ReplyHandle>()
    private const val MAX_ENTRIES = 60

    fun extractReplyAction(notification: Notification): ReplyHandle? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            val inputs = action.remoteInputs
            if (inputs != null && inputs.isNotEmpty() && inputs.any { it.allowFreeFormInput }) {
                return ReplyHandle(action, inputs)
            }
        }
        return null
    }

    fun put(id: String, handle: ReplyHandle) {
        if (cache.size >= MAX_ENTRIES) {
            val oldest = cache.entries.minByOrNull { it.value.storedAtMs }?.key
            if (oldest != null) cache.remove(oldest)
        }
        cache[id] = handle
    }

    fun canReply(id: String): Boolean = cache.containsKey(id)

    fun sendReply(context: Context, id: String, replyText: String): Boolean {
        val handle = cache[id] ?: return false
        return runCatching {
            val intent = Intent()
            val bundle = Bundle()
            for (input in handle.remoteInputs) {
                bundle.putCharSequence(input.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(handle.remoteInputs, intent, bundle)
            handle.action.actionIntent.send(context, 0, intent)
            true
        }.getOrDefault(false)
    }
}
