package com.aftab234.yakitate.data.remote

import java.time.LocalDate

/**
 * ID-free active-user count. The first update check of each day adds `daily=1` and the first of
 * each month `monthly=1` to the request, so the server can count active users by tallying those
 * flags. Nothing identifies the phone: no ID, no device data, nothing about what is logged.
 * Days and months are UTC, matching how the server files the counts.
 */
object UsageCount {

    data class Flags(val daily: Boolean, val monthly: Boolean) {
        val any: Boolean get() = daily || monthly

        companion object {
            val NONE = Flags(daily = false, monthly = false)
        }
    }

    /** Which flags today's check should carry, given the days the flags were last counted. */
    fun flagsFor(today: LocalDate, lastDailyIso: String?, lastMonth: String?): Flags =
        Flags(
            daily = lastDailyIso != today.toString(),
            monthly = lastMonth != monthOf(today)
        )

    fun monthOf(day: LocalDate): String = day.toString().substring(0, 7)

    /** [baseUrl] with the flags as query parameters (unchanged when there are none). */
    fun urlWith(baseUrl: String, flags: Flags): String {
        val params = buildList {
            if (flags.daily) add("daily=1")
            if (flags.monthly) add("monthly=1")
        }
        if (params.isEmpty()) return baseUrl
        val sep = if ('?' in baseUrl) '&' else '?'
        return baseUrl + sep + params.joinToString("&")
    }
}
