package com.example.model

import androidx.annotation.StringRes
import com.example.R
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * High-precision measurement unit system.
 * All physical coordinates and dimensions across EventStruct are stored internally in MILLIMETRES (mm).
 * Switching display units NEVER mutates the stored mm dimension.
 */
enum class MeasurementUnit(
    val code: String,
    val mmFactor: Double,
    @StringRes val labelRes: Int,
    @StringRes val shortRes: Int,
    val defaultDecimals: Int
) {
    FEET(
        code = "FT",
        mmFactor = 304.8,
        labelRes = R.string.unit_ft,
        shortRes = R.string.unit_short_ft,
        defaultDecimals = 2
    ),
    INCHES(
        code = "IN",
        mmFactor = 25.4,
        labelRes = R.string.unit_in,
        shortRes = R.string.unit_short_in,
        defaultDecimals = 1
    ),
    METRES(
        code = "M",
        mmFactor = 1000.0,
        labelRes = R.string.unit_m,
        shortRes = R.string.unit_short_m,
        defaultDecimals = 3
    ),
    CENTIMETRES(
        code = "CM",
        mmFactor = 10.0,
        labelRes = R.string.unit_cm,
        shortRes = R.string.unit_short_cm,
        defaultDecimals = 1
    );

    fun toMm(valueInUnit: Double): Double = valueInUnit * mmFactor

    fun fromMm(valueMm: Double): Double = valueMm / mmFactor

    fun formatMm(valueMm: Double, includeSymbol: Boolean = false, symbolOverride: String? = null): String {
        val converted = fromMm(valueMm)
        val roundedInt = converted.roundToLong()
        val numericText = if (abs(converted - roundedInt.toDouble()) < 0.0005) {
            roundedInt.toString()
        } else {
            String.format(Locale.US, "%.${defaultDecimals}f", converted)
                .trimEnd('0')
                .trimEnd('.')
        }
        return if (includeSymbol) {
            val suffix = symbolOverride ?: code.lowercase(Locale.US)
            "$numericText $suffix"
        } else {
            numericText
        }
    }

    fun parseInputToMm(rawText: String): Double? {
        val cleaned = rawText.trim().replace(",", "")
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (!parsed.isFinite()) return null
        return toMm(parsed)
    }

    companion object {
        fun fromCode(code: String?): MeasurementUnit {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FEET
        }
    }
}
