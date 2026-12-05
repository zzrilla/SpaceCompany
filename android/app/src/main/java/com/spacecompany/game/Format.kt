package com.spacecompany.game

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

private val suffixes = listOf("K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc")

/** Amounts: whole numbers with separators up to 999,999, then 1.234M style. */
fun formatAmount(value: Double): String {
    if (value.isNaN()) return "0"
    val v = abs(value)
    val sign = if (value < 0) "-" else ""
    if (v < 1_000_000) return sign + String.format(Locale.US, "%,d", floor(v).toLong())
    return sign + compact(v)
}

/** Small values keep a decimal (0.3), large ones go compact (12.4K). */
fun formatRate(value: Double): String {
    val v = abs(value)
    val sign = if (value < 0) "-" else ""
    return sign + when {
        v == 0.0 -> "0"
        v < 10 -> trimZeros(String.format(Locale.US, "%.2f", v))
        v < 1000 -> trimZeros(String.format(Locale.US, "%.1f", v))
        else -> compact(v)
    }
}

/** A cost or capacity: exact below 100,000, compact above. */
fun formatCost(value: Double): String =
    if (abs(value) < 100_000) String.format(Locale.US, "%,d", floor(value).toLong()) else compact(abs(value))

private fun compact(v: Double): String {
    var x = v
    var i = -1
    while (x >= 999.995 && i < suffixes.lastIndex) {
        x /= 1000
        i++
    }
    if (i < 0) return trimZeros(String.format(Locale.US, "%.1f", x))
    val digits = when {
        x >= 100 -> 1
        x >= 10 -> 2
        else -> 3
    }
    return trimZeros(String.format(Locale.US, "%.${digits}f", x)) + suffixes[i]
}

private fun trimZeros(s: String) = if ('.' in s) s.trimEnd('0').trimEnd('.') else s

/** "2h 14m", "45s", "3d 4h". */
fun formatDuration(seconds: Double): String {
    if (seconds.isInfinite() || seconds.isNaN()) return "∞"
    val s = seconds.toLong().coerceAtLeast(0)
    val d = s / 86400
    val h = s % 86400 / 3600
    val m = s % 3600 / 60
    val sec = s % 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${sec}s"
        else -> "${sec}s"
    }
}
