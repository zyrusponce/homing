package com.homing.messenger.data

import java.security.MessageDigest
import java.util.Locale

/**
 * Phone numbers never leave the device in raw form. Normalize PH numbers to
 * E.164 (+639XXXXXXXXX) and store only the SHA-256 hash in Supabase.
 */
object PhoneHash {

    private val PH_MOBILE = Regex("^\\+63\\d{10}$")
    private val HEX = "0123456789abcdef".toCharArray()

    /**
     * Converts a PH mobile number in common local forms to E.164:
     * "0917 555 0142", "9175550142", "639175550142" -> "+639175550142".
     * Returns null for short codes and other non-mobile numbers.
     */
    fun normalizeE164(raw: String): String? {
        val trimmed = raw.trim()
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return null

        val e164 = when {
            trimmed.startsWith("+63") -> "+$digits"
            digits.length == 12 && digits.startsWith("63") -> "+$digits"
            digits.length == 11 && digits.startsWith("0") -> "+63${digits.drop(1)}"
            digits.length == 10 && digits.startsWith("9") -> "+63$digits"
            else -> return null
        }
        return e164.takeIf { PH_MOBILE.matches(it) }
    }

    /** E.164 number for a 10-digit PH input that starts with 9, as typed on onboarding. */
    fun fromOnboardingDigits(digits: String): String? = normalizeE164(digits)

    /** SHA-256 hash of the normalized E.164 number, or null if the number is not a PH mobile. */
    fun of(rawPhone: String): String? = normalizeE164(rawPhone)?.let(::sha256Hex)

    /** Lowercase hex SHA-256 of a UTF-8 string. */
    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        val out = CharArray(digest.size * 2)
        digest.forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xFF
            out[index * 2] = HEX[value ushr 4]
            out[index * 2 + 1] = HEX[value and 0x0F]
        }
        return String(out)
    }

    /** Uppercase helper kept for UI labels that show a short hash fingerprint. */
    fun fingerprint(hash: String): String = hash.take(8).uppercase(Locale.US)
}
