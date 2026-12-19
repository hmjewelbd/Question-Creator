package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BENGALI_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

fun Int.toBengaliDigits(): String = toString().toBengaliDigits()

fun String.toBengaliDigits(): String {
    val sb = StringBuilder(length)
    for (ch in this) {
        if (ch in '0'..'9') {
            sb.append(BENGALI_DIGITS[ch - '0'])
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

fun formatNumberForLanguage(value: Int, useBengaliDigits: Boolean): String =
    if (useBengaliDigits) value.toBengaliDigits() else value.toString()

fun formatDateBengali(timestampMs: Long): String {
    val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.US)
    return formatter.format(Date(timestampMs)).toBengaliDigits()
}

fun formatMarksLabel(marks: Int, isEnglish: Boolean): String {
    return if (isEnglish) "$marks Marks" else "${marks.toBengaliDigits()} নম্বর"
}

fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}

fun optionLabelBengali(index: Int, isEnglish: Boolean): String {
    return if (isEnglish) {
        when (index) {
            0 -> "A"
            1 -> "B"
            2 -> "C"
            3 -> "D"
            else -> ('A' + index).toString()
        }
    } else {
        when (index) {
            0 -> "ক"
            1 -> "খ"
            2 -> "গ"
            3 -> "ঘ"
            else -> "ঙ"
        }
    }
}

fun romanLabel(index: Int): String = when (index) {
    0 -> "i"
    1 -> "ii"
    2 -> "iii"
    3 -> "iv"
    else -> "${index + 1}"
}
