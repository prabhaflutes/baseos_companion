package com.baseos.companion.util

import com.baseos.companion.data.api.CallLogEntry
import com.baseos.companion.data.api.ContactRecord
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ASCII-safe VCF formatting, duplicate-free diff sync, and Call Log CSV exporter
 * tailored for BaseOS v4.2's lightweight bitmap font on ESP32 (`240x240`).
 */
object VcfAndCsvUtils {

    private val nonAsciiRegex = Regex("[^\\x20-\\x7E]")
    private val phoneCleanRegex = Regex("[^0-9+*#]")

    /** Converts accented / Unicode names to crisp ASCII safe for BaseOS 240x240 bitmap fonts. */
    fun toAsciiSafeName(raw: String, maxLen: Int = 24): String {
        val normalized = Normalizer.normalize(raw.trim(), Normalizer.Form.NFKD)
        val ascii = nonAsciiRegex.replace(normalized, "")
            .replace(Regex("\\s+"), " ")
            .replace(";", " ")
            .replace(",", " ")
            .trim()
        return ascii.ifBlank { "Contact" }.take(maxLen)
    }

    fun normalizePhone(raw: String): String {
        return phoneCleanRegex.replace(raw.trim(), "")
    }

    /** Deduplicates contacts by normalized phone number (keeping last-10-digits match). */
    fun deduplicate(contacts: List<ContactRecord>): List<ContactRecord> {
        val seen = linkedSetOf<String>()
        val out = mutableListOf<ContactRecord>()
        for (c in contacts) {
            val cleanPhone = normalizePhone(c.number)
            if (cleanPhone.length < 3) continue
            val key = cleanPhone.takeLast(10)
            if (seen.add(key)) {
                out.add(ContactRecord(name = toAsciiSafeName(c.name), number = cleanPhone))
            }
        }
        return out.sortedBy { it.name.lowercase(Locale.US) }
    }

    data class SyncDiff(
        val added: List<ContactRecord>,
        val updated: List<ContactRecord>,
        val unchangedCount: Int,
        val merged: List<ContactRecord>
    )

    fun computeDiff(existing: List<ContactRecord>, incoming: List<ContactRecord>): SyncDiff {
        val existingDedup = deduplicate(existing)
        val incomingDedup = deduplicate(incoming)
        val existingByKey = existingDedup.associateBy { normalizePhone(it.number).takeLast(10) }

        val added = mutableListOf<ContactRecord>()
        val updated = mutableListOf<ContactRecord>()
        var unchanged = 0
        val mergedMap = linkedMapOf<String, ContactRecord>()
        existingDedup.forEach { mergedMap[normalizePhone(it.number).takeLast(10)] = it }

        for (c in incomingDedup) {
            val key = normalizePhone(c.number).takeLast(10)
            val prev = existingByKey[key]
            when {
                prev == null -> {
                    added.add(c)
                    mergedMap[key] = c
                }
                prev.name != c.name -> {
                    updated.add(c)
                    mergedMap[key] = c
                }
                else -> unchanged++
            }
        }

        val merged = mergedMap.values.sortedBy { it.name.lowercase(Locale.US) }
        return SyncDiff(added, updated, unchanged, merged)
    }

    fun formatVcf(contacts: List<ContactRecord>): String {
        val clean = deduplicate(contacts)
        return buildString {
            for (c in clean) {
                appendLine("BEGIN:VCARD")
                appendLine("VERSION:3.0")
                appendLine("FN:${toAsciiSafeName(c.name)}")
                appendLine("TEL:${normalizePhone(c.number)}")
                appendLine("END:VCARD")
            }
        }
    }

    fun parseVcf(raw: String): List<ContactRecord> {
        val out = mutableListOf<ContactRecord>()
        var name = ""
        var phone = ""
        for (line in raw.lineSequence()) {
            val t = line.trim()
            when {
                t.startsWith("BEGIN:VCARD", true) -> { name = ""; phone = "" }
                t.startsWith("FN:", true) -> name = t.substringAfter(':').trim()
                t.startsWith("TEL", true) && ':' in t -> phone = t.substringAfter(':').trim()
                t.startsWith("END:VCARD", true) && phone.isNotBlank() -> {
                    out.add(ContactRecord(toAsciiSafeName(name.ifBlank { phone }), normalizePhone(phone)))
                }
            }
        }
        return deduplicate(out)
    }

    fun formatCallLogCsv(entries: List<CallLogEntry>): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return buildString {
            appendLine("Timestamp,Type,Name,Number,DurationSec")
            for (e in entries) {
                val safeName = toAsciiSafeName(e.name, 40).replace("\"", "")
                appendLine("${sdf.format(Date(e.timestampMs))},${e.type},\"$safeName\",${e.number},${e.durationSec}")
            }
        }
    }
}
