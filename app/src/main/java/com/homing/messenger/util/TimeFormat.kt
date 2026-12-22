package com.homing.messenger.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FORMAT = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
private val WEEKDAY_FORMAT = DateTimeFormatter.ofPattern("EEE", Locale.US)
private val DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val FULL_DATE_FORMAT = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)

fun formatMessageTime(time: LocalDateTime): String = time.format(TIME_FORMAT)

fun formatInboxTime(time: LocalDateTime, now: LocalDateTime = LocalDateTime.now()): String {
    val date = time.toLocalDate()
    val today = now.toLocalDate()
    return when {
        date == today -> formatMessageTime(time)
        date == today.minusDays(1) -> "Yesterday"
        date.isAfter(today.minusDays(7)) -> date.format(WEEKDAY_FORMAT)
        else -> date.format(DATE_FORMAT)
    }
}

fun formatDayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> date.format(FULL_DATE_FORMAT)
}
