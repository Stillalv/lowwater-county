package com.lowwatercounty.game.sim

object GameClock {
    const val MINUTES_PER_DAY = 1440
    const val DAWN_MINUTE = 7 * 60 // 7:00 AM

    fun absoluteMinutes(day: Int, minuteOfDay: Int): Int =
        (day - 1) * MINUTES_PER_DAY + minuteOfDay

    fun formatTime12h(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val hour24 = normalized / 60
        val minute = normalized % 60
        val period = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "%d:%02d %s".format(java.util.Locale.US, hour12, minute, period)
    }

    fun formatDayTime(day: Int, minuteOfDay: Int): String =
        "Day $day, ${formatTime12h(minuteOfDay)}"

    fun formatWeightHalfLb(halfLb: Int): String {
        val whole = halfLb / 2
        val rem = halfLb % 2
        return if (rem == 0) "$whole" else "$whole.5"
    }

    fun formatWeightPack(currentHalfLb: Int, limitHalfLb: Int): String =
        "Pack ${formatWeightHalfLb(currentHalfLb)} / ${formatWeightHalfLb(limitHalfLb)} lb"
}
