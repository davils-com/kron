/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.davils.kron.core.cron.internal

import com.davils.kron.core.SchedulerLimits
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.number
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal class CronSchedule(
    private val seconds: Set<Int>,
    private val minutes: Set<Int>,
    private val hours: Set<Int>,
    private val dayOfMonth: CronFieldValues,
    private val months: Set<Int>,
    private val dayOfWeek: CronFieldValues,
) {
    private val advances: List<Pair<(LocalDateTime) -> Boolean, (LocalDateTime) -> LocalDateTime>> = listOf(
        { time: LocalDateTime -> time.month.number !in months } to CronTime::nextMonth,
        { time: LocalDateTime -> !isDay(time.date) } to CronTime::nextDay,
        { time: LocalDateTime -> time.hour !in hours } to CronTime::nextHour,
        { time: LocalDateTime -> time.minute !in minutes } to CronTime::nextMinute,
    )

    fun next(after: Instant, zone: TimeZone): Instant? {
        val start = after.toLocalDateTime(zone)
        val limit = start.year + SchedulerLimits.MAX_CRON_SEARCH_YEARS
        var time = CronTime.nextSecond(CronTime.truncated(start))
        while (time.year <= limit) {
            val instant = instantOf(time, zone)
            if (instant != null && instant > after) return instant
            time = advanced(time)
        }
        return null
    }

    private fun instantOf(time: LocalDateTime, zone: TimeZone): Instant? {
        if (!matches(time)) return null
        return time.toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE)
    }

    private fun advanced(time: LocalDateTime): LocalDateTime {
        val found = advances.firstOrNull { (isOff, _) -> isOff(time) } ?: return CronTime.nextSecond(time)
        return found.second(time)
    }

    private fun matches(time: LocalDateTime): Boolean {
        val isCalendar = time.month.number in months && isDay(time.date)
        val isClock = time.hour in hours && time.minute in minutes
        return isCalendar && isClock && time.second in seconds
    }

    private fun isDay(date: LocalDate): Boolean {
        val isBothRestricted = !dayOfMonth.isWildcard && !dayOfWeek.isWildcard
        if (isBothRestricted) return isDayOfMonth(date) || isDayOfWeek(date)
        val isDayOfMonthMet = dayOfMonth.isWildcard || isDayOfMonth(date)
        val isDayOfWeekMet = dayOfWeek.isWildcard || isDayOfWeek(date)
        return isDayOfMonthMet && isDayOfWeekMet
    }

    private fun isDayOfMonth(date: LocalDate): Boolean =
        date.day in dayOfMonth.values || dayOfMonth.rules.any { rule -> rule.matches(date) }

    private fun isDayOfWeek(date: LocalDate): Boolean =
        CronCalendar.weekdayOf(date) in dayOfWeek.values || dayOfWeek.rules.any { rule -> rule.matches(date) }
}
