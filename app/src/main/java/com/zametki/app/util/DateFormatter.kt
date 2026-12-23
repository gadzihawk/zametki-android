package com.zametki.app.util

import java.util.Calendar
import java.util.Locale

object DateFormatter {

    private val russianMonthsGenitive = arrayOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря"
    )

    fun formatNoteTimestamp(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val target = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }

        val targetYear = target.get(Calendar.YEAR)
        val targetDayOfYear = target.get(Calendar.DAY_OF_YEAR)
        val nowYear = now.get(Calendar.YEAR)
        val nowDayOfYear = now.get(Calendar.DAY_OF_YEAR)

        if (targetYear == nowYear && targetDayOfYear == nowDayOfYear) {
            val hour = target.get(Calendar.HOUR_OF_DAY)
            val minute = target.get(Calendar.MINUTE)
            return String.format(Locale.US, "Сегодня, %02d:%02d", hour, minute)
        }

        val yesterday = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (
            targetYear == yesterday.get(Calendar.YEAR) &&
            targetDayOfYear == yesterday.get(Calendar.DAY_OF_YEAR)
        ) {
            return "Вчера"
        }

        val day = target.get(Calendar.DAY_OF_MONTH)
        val month = russianMonthsGenitive[target.get(Calendar.MONTH).coerceIn(0, 11)]
        return if (targetYear == nowYear) {
            "$day $month"
        } else {
            "$day $month $targetYear"
        }
    }
}
