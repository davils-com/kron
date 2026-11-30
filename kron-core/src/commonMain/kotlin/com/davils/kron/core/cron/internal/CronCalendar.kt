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

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

private const val WEEK: Int = 7

internal object CronCalendar {
    fun weekdayOf(date: LocalDate): Int = date.dayOfWeek.isoDayNumber % WEEK

    fun firstOfMonth(date: LocalDate): LocalDate = LocalDate(year = date.year, month = date.month.number, day = 1)

    fun lastDayOf(date: LocalDate): Int {
        val next = firstOfMonth(date).plus(1, DateTimeUnit.MONTH)
        return next.minus(1, DateTimeUnit.DAY).day
    }

    fun lastWeekdayOf(date: LocalDate): LocalDate {
        val last = LocalDate(year = date.year, month = date.month.number, day = lastDayOf(date))
        return withinMonth(last, shiftOf(last))
    }

    fun nearestWeekday(date: LocalDate, day: Int): LocalDate {
        val target = LocalDate(year = date.year, month = date.month.number, day = minOf(a = day, b = lastDayOf(date)))
        return withinMonth(target, shiftOf(target))
    }

    private fun shiftOf(date: LocalDate): Int = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> -1
        DayOfWeek.SUNDAY -> 1
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY -> 0
    }

    private fun withinMonth(date: LocalDate, shift: Int): LocalDate {
        val shifted = date.plus(shift, DateTimeUnit.DAY)
        if (shifted.month == date.month) return shifted
        return date.minus(shift * 2, DateTimeUnit.DAY)
    }
}
