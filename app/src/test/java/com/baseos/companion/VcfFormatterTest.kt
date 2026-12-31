package com.baseos.companion

import com.baseos.companion.data.api.CallLogEntry
import com.baseos.companion.data.api.CallLogType
import com.baseos.companion.data.api.ContactRecord
import com.baseos.companion.util.VcfAndCsvUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VcfFormatterTest {

    @Test
    fun convertsUnicodeNamesToAsciiSafeAndDeduplicates() {
        assertEquals("Jose Nunez", VcfAndCsvUtils.toAsciiSafeName("José Núñez  "))
        assertEquals("Contact", VcfAndCsvUtils.toAsciiSafeName("   "))

        val contacts = listOf(
            ContactRecord("Mum", "+91 98000-00002"),
            ContactRecord("Mom Dup", "9800000002"),
            ContactRecord("Dad", "+919800000003")
        )
        val dedup = VcfAndCsvUtils.deduplicate(contacts)
        assertEquals(2, dedup.size)

        val vcf = VcfAndCsvUtils.formatVcf(dedup)
        assertTrue(vcf.contains("BEGIN:VCARD"))
        assertTrue(vcf.contains("FN:Mum"))
        val reparsed = VcfAndCsvUtils.parseVcf(vcf)
        assertEquals(2, reparsed.size)
    }

    @Test
    fun computesDiffSyncAndFormatsCallLogCsv() {
        val existing = listOf(ContactRecord("Mum", "+919800000002"))
        val incoming = listOf(
            ContactRecord("Mum Home", "+919800000002"),
            ContactRecord("Dad", "+919800000003")
        )
        val diff = VcfAndCsvUtils.computeDiff(existing, incoming)
        assertEquals(1, diff.added.size)
        assertEquals(1, diff.updated.size)
        assertEquals(2, diff.merged.size)

        val csv = VcfAndCsvUtils.formatCallLogCsv(
            listOf(CallLogEntry("1", "Mum", "+919800000002", CallLogType.INCOMING, 1_700_000_000_000L, 120))
        )
        assertTrue(csv.startsWith("Timestamp,Type,Name,Number,DurationSec"))
        assertTrue(csv.contains("INCOMING,\"Mum\",+919800000002,120"))
    }
}
