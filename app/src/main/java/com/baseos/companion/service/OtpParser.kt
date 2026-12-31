package com.baseos.companion.service

import com.baseos.companion.data.api.AlertAppId
import com.baseos.companion.data.api.AppAlertRule
import com.baseos.companion.data.api.FilterMode
import com.baseos.companion.data.api.KeywordFilterRule
import com.baseos.companion.data.api.QuietHoursConfig
import com.baseos.companion.util.TimeFormat

/**
 * Pure Kotlin Bank / UPI OTP extraction, custom keyword/regex filtering,
 * duplicate deduplication, and per-app rate limiting.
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

    fun extractOtp(title: String, text: String): String? {
        val combined = "$title $text"
        val hasOtpWord = otpContextRegex.containsMatchIn(combined)
        val hasFinanceWord = financeContextRegex.containsMatchIn(combined)
        if (!hasOtpWord && !(hasFinanceWord && combined.contains("code", ignoreCase = true))) {
            return null
        }
        val matches = codeRegex.findAll(text).map { it.groupValues[1] }.toList()
        if (matches.isEmpty()) return null
        return matches.firstOrNull { it.length == 6 }
            ?: matches.firstOrNull { it.length == 4 }
            ?: matches.first()
    }

    fun matchAppId(packageName: String, title: String, text: String): AlertAppId? {
        if (extractOtp(title, text) != null) return AlertAppId.OTP
        for (app in AlertAppId.entries) {
            if (app.packageNames.contains(packageName)) return app
        }
        return null
    }

    fun matchesKeywordRules(text: String, rules: List<KeywordFilterRule>): Boolean {
        return rules.any { rule ->
            if (!rule.enabled || rule.pattern.isBlank()) return@any false
            if (rule.isRegex) {
                runCatching { Regex(rule.pattern, RegexOption.IGNORE_CASE).containsMatchIn(text) }.getOrDefault(false)
            } else {
                text.contains(rule.pattern, ignoreCase = true)
            }
        }
    }

    /** Tracks duplicate hashes & per-app timestamps for deduplication + rate limiting. */
    class RelayGate(private val dedupWindowMs: Long = 30_000L) {
        private val recentHashes = LinkedHashMap<String, Long>()
        private val appHits = HashMap<AlertAppId, MutableList<Long>>()

        @Synchronized
        fun checkDuplicate(appId: AlertAppId, sender: String, text: String, nowMs: Long): Boolean {
            val key = "${appId.wireId}|${sender.trim().lowercase()}|${text.trim().lowercase()}"
            // Prune expired
            val iter = recentHashes.entries.iterator()
            while (iter.hasNext()) {
                if (nowMs - iter.next().value > dedupWindowMs) iter.remove()
            }
            if (recentHashes.containsKey(key)) return true
            recentHashes[key] = nowMs
            return false
        }

        @Synchronized
        fun checkRateLimitExceeded(appId: AlertAppId, maxPerMinute: Int, nowMs: Long): Boolean {
            if (maxPerMinute <= 0) return false
            val hits = appHits.getOrPut(appId) { mutableListOf() }
            hits.removeAll { nowMs - it > 60_000L }
            if (hits.size >= maxPerMinute) return true
            hits.add(nowMs)
            return false
        }
    }

    data class FilterDecision(val forward: Boolean, val reason: String?)

    fun evaluate(
        appId: AlertAppId,
        sender: String,
        body: String,
        isGroup: Boolean,
        rule: AppAlertRule?,
        keywordRules: List<KeywordFilterRule>,
        quietHours: QuietHoursConfig,
        hour: Int,
        minute: Int,
        isDuplicate: Boolean = false,
        rateLimited: Boolean = false
    ): FilterDecision {
        if (isDuplicate) return FilterDecision(false, "Duplicate suppressed")
        if (rateLimited) return FilterDecision(false, "Rate limited")
        if (rule == null || !rule.enabled) return FilterDecision(false, "${appId.displayName} disabled")

        // Keyword/regex urgent match always forwards if app enabled
        val keywordHit = matchesKeywordRules("$sender $body", keywordRules)

        // Bank & UPI OTPs bypass Quiet Hours and contact filters
        if (appId == AlertAppId.OTP) return FilterDecision(true, null)

        if (TimeFormat.isInQuietHours(quietHours, hour, minute) && !keywordHit) {
            return FilterDecision(false, "Quiet hours")
        }
        if (isGroup && rule.muteGroupChats && !keywordHit) {
            return FilterDecision(false, "Group muted")
        }
        if (keywordHit) return FilterDecision(true, null)

        return when (rule.mode) {
            FilterMode.ALL_CONTACTS -> FilterDecision(true, null)
            FilterMode.SELECTED_CONTACTS -> {
                val allowed = rule.vipContacts.any { vip ->
                    vip.isNotBlank() && sender.contains(vip.trim(), ignoreCase = true)
                }
                if (allowed) FilterDecision(true, null) else FilterDecision(false, "Not in VIP list")
            }
        }
    }

    /** Backwards-compatible convenience helper. */
    fun shouldForward(
        appId: AlertAppId,
        sender: String,
        isGroup: Boolean,
        rule: AppAlertRule?,
        quietHours: QuietHoursConfig,
        hour: Int,
        minute: Int
    ): Boolean = evaluate(
        appId = appId,
        sender = sender,
        body = "",
        isGroup = isGroup,
        rule = rule,
        keywordRules = emptyList(),
        quietHours = quietHours,
        hour = hour,
        minute = minute
    ).forward
}
