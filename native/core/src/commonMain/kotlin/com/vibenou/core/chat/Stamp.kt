package com.vibenou.core.chat

data class Clock(val day: Long, val month: Int, val dayOfMonth: Int, val hour: Int, val minute: Int)

fun millisOf(stamp: String): Long {
    if (stamp.length < 19) return 0
    fun part(from: Int, to: Int) = stamp.substring(from, to).toLongOrNull() ?: 0
    val days = daysFrom(part(0, 4), part(5, 7), part(8, 10))
    val fraction = stamp.drop(19).takeIf { it.startsWith(".") }?.drop(1)?.takeWhile(Char::isDigit).orEmpty()
    val millis = fraction.padEnd(3, '0').take(3).toLongOrNull() ?: 0
    return ((days * 24 + part(11, 13)) * 60 + part(14, 16)) * 60_000 + part(17, 19) * 1000 + millis
}

fun clockOf(millis: Long, offsetMinutes: Int): Clock {
    val minutes = millis.floorDiv(60_000L) + offsetMinutes
    val day = minutes.floorDiv(1440L)
    val inDay = minutes.mod(1440L).toInt()
    val shifted = day + 719_468
    val era = shifted.floorDiv(146_097L)
    val ofEra = shifted.mod(146_097L)
    val year = (ofEra - ofEra / 1460 + ofEra / 36_524 - ofEra / 146_096) / 365
    val ofYear = ofEra - (365 * year + year / 4 - year / 100)
    val slot = (5 * ofYear + 2) / 153
    val month = (if (slot < 10) slot + 3 else slot - 9).toInt()
    check(era >= 0)
    return Clock(day, month, (ofYear - (153 * slot + 2) / 5 + 1).toInt(), inDay / 60, inDay % 60)
}

private fun daysFrom(year: Long, month: Long, day: Long): Long {
    val y = if (month <= 2) year - 1 else year
    val era = y.floorDiv(400L)
    val ofEra = y.mod(400L)
    val ofYear = (153 * (if (month > 2) month - 3 else month + 9) + 2) / 5 + day - 1
    return era * 146_097 + ofEra * 365 + ofEra / 4 - ofEra / 100 + ofYear - 719_468
}
