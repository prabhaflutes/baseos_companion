package com.baseos.companion

import com.baseos.companion.data.api.AlertAppId
import com.baseos.companion.data.api.AppAlertRule
import com.baseos.companion.data.api.FilterMode
import com.baseos.companion.data.api.QuietHoursConfig
import com.baseos.companion.service.OtpParser
import com.baseos.companion.util.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpParserTest {

    @Test
    fun extractsIndianBankAndUpiOtps() {
        assertEquals(
            "482913",
            OtpParser.extractOtp("HDFC Bank", "Your OTP for UPI txn of Rs 1250.00 is 482913. Do not share.")
        )
        assertEquals(
            "7310",
            OtpParser.extractOtp("SBI", "One time password is 7310 for login.")
        )
        assertNull(
            OtpParser.extractOtp("Mum", "I will reach home around 1830 today.")
        )
    }

    @Test
    fun respectsVipGroupAndQuietHoursRules() {
        val quiet = QuietHoursConfig(enabled = true, startHour = 23, startMinute = 0, endHour = 7, endMinute = 0)
        assertTrue(TimeFormat.isInQuietHours(quiet, 23, 30))
        assertTrue(TimeFormat.isInQuietHours(quiet, 6, 45))
        assertFalse(TimeFormat.isInQuietHours(quiet, 12, 0))

        val waRule = AppAlertRule(
            appId = AlertAppId.WHATSAPP,
            enabled = true,
            mode = FilterMode.SELECTED_CONTACTS,
            vipContacts = listOf("Mum", "Dad"),
            muteGroupChats = true
        )
        assertTrue(OtpParser.shouldForward(AlertAppId.WHATSAPP, "Mum", false, waRule, quiet, 14, 0))
        assertFalse(OtpParser.shouldForward(AlertAppId.WHATSAPP, "Random Guy", false, waRule, quiet, 14, 0))
        assertFalse(OtpParser.shouldForward(AlertAppId.WHATSAPP, "Family Group", true, waRule, quiet, 14, 0))
        assertFalse(OtpParser.shouldForward(AlertAppId.WHATSAPP, "Mum", false, waRule, quiet, 2, 0))

        // Bank/UPI OTP bypasses Quiet Hours when enabled
        val otpRule = AppAlertRule(appId = AlertAppId.OTP, enabled = true)
        assertTrue(OtpParser.shouldForward(AlertAppId.OTP, "HDFC", false, otpRule, quiet, 2, 0))
    }
}
