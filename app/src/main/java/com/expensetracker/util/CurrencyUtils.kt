package com.expensetracker.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

object CurrencyUtils {

    /**
     * Formats an amount in minor units (e.g., paise/cents) using exact integer/BigDecimal
     * arithmetic — never Float or Double.
     */
    fun formatAmount(amountMinor: Long, currencySymbol: String): String {
        val isNegative = amountMinor < 0
        val absMinor = abs(amountMinor)
        val major = absMinor / 100L
        val minor = absMinor % 100L
        val intFormatter = NumberFormat.getIntegerInstance(Locale.getDefault())
        val majorStr = intFormatter.format(major)
        val minorStr = minor.toString().padStart(2, '0')
        val prefix = if (isNegative) "-" else ""
        return "$prefix$currencySymbol$majorStr.$minorStr"
    }

    /**
     * Parses a user-entered decimal string (e.g. "125.50" or "500") into minor units (Long).
     * Returns null if invalid or <= 0.
     */
    fun parseToMinorUnits(input: String): Long? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val bd = BigDecimal(trimmed)
            if (bd <= BigDecimal.ZERO) return null
            val scaled = bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP)
            scaled.longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Formats minor units as plain editable decimal string (e.g., 12550L -> "125.50").
     */
    fun toEditableString(amountMinor: Long): String {
        val absMinor = abs(amountMinor)
        val major = absMinor / 100L
        val minor = absMinor % 100L
        return if (minor == 0L) {
            major.toString()
        } else {
            "$major.${minor.toString().padStart(2, '0')}"
        }
    }
}
