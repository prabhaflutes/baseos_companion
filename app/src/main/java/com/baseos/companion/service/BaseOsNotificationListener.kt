package com.baseos.companion.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.baseos.companion.BaseOsApp
import com.baseos.companion.data.api.AlertAppId
import com.baseos.companion.data.api.CapturedAlert
import java.util.Calendar

/**
 * Live Android NotificationListenerService capturing WhatsApp, Telegram, Instagram, and Bank/UPI OTPs.
 * Intentionally remains active even while **Demo Mode** is ON so the user can verify real capture
 * and `RemoteInput` quick replies on their phone without an ESP32 connected.
 */
class BaseOsNotificationListener : NotificationListenerService() {

    private val relayGate = OtpParser.RelayGate()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val shortText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        val body = (bigText?.takeIf { it.isNotEmpty() } ?: shortText).orEmpty()
        if (title.isEmpty() && body.isEmpty()) return

        val isGroup = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false) ||
            !extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE).isNullOrBlank()
        val sender = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() } ?: title.ifBlank { sbn.packageName }

        val otp = OtpParser.extractOtp(title, body)
        val appId = OtpParser.matchAppId(sbn.packageName, title, body) ?: return

        val replyHandle = ReplyActionCache.extractReplyAction(n)
        val alertId = "${sbn.key}_${sbn.postTime}"
        if (replyHandle != null) {
            ReplyActionCache.put(alertId, replyHandle)
        }

        val repo = (application as? BaseOsApp)?.repository ?: return
        val settings = repo.state.value.settings
        val rule = settings.rules.firstOrNull { it.appId == appId }
        val cal = Calendar.getInstance()
        val nowMs = System.currentTimeMillis()
        val isDup = settings.dedupAlerts && relayGate.checkDuplicate(appId, sender, body, nowMs)
        val isRateLimited = !isDup && relayGate.checkRateLimitExceeded(appId, rule?.maxPerMinute ?: 0, nowMs)

        val decision = OtpParser.evaluate(
            appId = appId,
            sender = if (appId == AlertAppId.OTP) title else sender,
            body = body,
            isGroup = isGroup,
            rule = rule,
            keywordRules = settings.keywordRules,
            quietHours = settings.quietHours,
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            isDuplicate = isDup,
            rateLimited = isRateLimited
        )

        repo.onIncomingNotification(
            alert = CapturedAlert(
                id = alertId,
                appId = appId,
                sender = if (appId == AlertAppId.OTP) title.ifBlank { "Bank / UPI" } else sender,
                text = body.take(220),
                otp = otp,
                timestampMs = sbn.postTime,
                isGroup = isGroup,
                canReply = replyHandle != null,
                blockReason = decision.reason
            ),
            shouldForward = decision.forward
        )
    }

    companion object {
        fun isAccessEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                ?: return false
            val expected = ComponentName(context, BaseOsNotificationListener::class.java).flattenToString()
            return flat.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
