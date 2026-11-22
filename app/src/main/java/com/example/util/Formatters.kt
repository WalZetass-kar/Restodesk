package com.example.util

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val idLocale = Locale.forLanguageTag("id-ID")

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(idLocale)
    return "Rp ${formatter.format(amount)}"
}

fun formatCompactRupiah(amount: Long): String {
    return when {
        amount >= 1_000_000L -> String.format(idLocale, "Rp %.1fjt", amount / 1_000_000.0)
        amount >= 1_000L -> String.format(idLocale, "Rp %drb", amount / 1_000L)
        else -> "Rp $amount"
    }
}

fun todayDateKey(now: Date = Date()): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(now)
}

fun lastNDaysKeys(days: Int = 7): List<Triple<String, String, String>> {
    val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val shortDayFmt = SimpleDateFormat("EEE", idLocale)
    val fullFmt = SimpleDateFormat("dd MMM yyyy", idLocale)
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
    return (0 until days).map {
        val date = cal.time
        val result = Triple(
            keyFmt.format(date),
            shortDayFmt.format(date).replaceFirstChar { c -> c.uppercase(idLocale) },
            fullFmt.format(date)
        )
        cal.add(Calendar.DAY_OF_YEAR, 1)
        result
    }
}

fun formatOrderTime(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    val fmt = SimpleDateFormat("dd MMM, HH:mm", idLocale)
    return fmt.format(date)
}

fun formatShortTime(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    val fmt = SimpleDateFormat("HH:mm", idLocale)
    return fmt.format(date)
}

fun generateOrderCode(): String {
    val suffix = (1000..9999).random()
    return "RD-$suffix"
}
