package com.baseos.companion.service

import com.baseos.companion.data.api.AlertAppId
import com.baseos.companion.data.api.AppAlertRule
import com.baseos.companion.data.api.FilterMode
import com.baseos.companion.data.api.QuietHoursConfig
import com.baseos.companion.util.TimeFormat

/**
 * Pure Kotlin helper for Bank / UPI OTP extraction and notification forwarding rules.
 */
object OtpParser {
    private val otpContextRegex = Regex(
        pattern = """\b(otp|one[\s-]?time[\s-]?password|verification\s+code|auth(?:entication)?\s+code|security\s+code|upi\s+pin|cvv|passcode|login\s+code)\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val financeContextRegex = Regex(
        pattern = """\b(upi|imps|neft|rtgs|bank|hdfc|icici|sbi|axis|kotak|paytm|phonepe|gpay|razorpay|debited|credited|txn|transaction|card|a/c|account|inr|rs\.?|₹)\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val codeRegex = Regex("""(?<!\d)(\d{4,8})(?!\d)""")

    /**
     * Extracts a 4–8 digit OTP code if the message looks like a genuine OTP or Bank/UPI verification SMS.
     * Returns `null` for ordinary chat messages containing numbers.
     */
    fun extractOtp(title: String, text: String): String? {
        val combined = "$title $text"
        val hasOtpWord = otpContextRegex.containsMatchIn(combined)
        val hasFinanceWord = financeContextRegex.containsMatchIn(combined)
        if (!hasOtpWord && !(hasFinanceWord && combined.contains("code", ignoreCase = true))) {
            return null
        }
        val matches = codeRegex.findAll(text).map { it.groupValues[1] }.toList()
        if (matches.isEmpty()) return null
        // Prefer 6-digit OTPs (most Indian banks/UPI), then 4-digit, else first match
        return matches.firstOrNull { it.length == 6 }
            ?: matches.firstOrNull { it.length == 4 }
            ?: matches.first()
    }

    fun matchAppId(packageName: String, title: String, text: String): AlertAppId? {
        for (app in AlertAppId.entries) {
            if (app.packageNames.contains(packageName)) return app
        }
        if (extractOtp(title, text) != null) return AlertAppId.OTP
        return null
    }

    fun shouldForward(
        appId: AlertAppId,
        sender: String,
        isGroup: Boolean,
        rule: AppAlertRule?,
        quietHours: QuietHoursConfig,
        hour: Int,
        minute: Int
    ): Boolean {
        if (rule == null || !rule.enabled) return false
        // OTPs always bypass Quiet Hours and contact filters when Bank & UPI OTPs toggle is ON
        if (appId == AlertAppId.OTP) return true

        if (TimeFormat.isInQuietHours(quietHours, hour, minute)) return false
        if (isGroup && rule.muteGroupChats) return false

        return when (rule.mode) {
            FilterMode.ALL_CONTACTS -> true
            FilterMode.SELECTED_CONTACTS -> {
                if (rule.vipContacts.isEmpty()) false
                else rule.vipContacts.any { vip ->
                    vip.isNotBlank() && sender.contains(vip.trim(), ignoreCase = true)
                }
            }
        }
    }
}
