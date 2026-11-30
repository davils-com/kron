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

import kotlinx.datetime.LocalDate

private const val DAYS_IN_WEEK: Int = 7

internal sealed interface CronDayRule {
    fun matches(date: LocalDate): Boolean

    object LastDay : CronDayRule {
        override fun matches(date: LocalDate): Boolean = date.day == CronCalendar.lastDayOf(date)
    }

    object LastWeekday : CronDayRule {
        override fun matches(date: LocalDate): Boolean = date == CronCalendar.lastWeekdayOf(date)
    }

    class NearestWeekday(private val day: Int) : CronDayRule {
        override fun matches(date: LocalDate): Boolean = date == CronCalendar.nearestWeekday(date, day)
    }

    class LastOf(private val weekday: Int) : CronDayRule {
        override fun matches(date: LocalDate): Boolean {
            val isWeekday = CronCalendar.weekdayOf(date) == weekday
            val isLastWeek = date.day + DAYS_IN_WEEK > CronCalendar.lastDayOf(date)
            return isWeekday && isLastWeek
        }
    }

    class NthOf(private val weekday: Int, private val ordinal: Int) : CronDayRule {
        override fun matches(date: LocalDate): Boolean {
            val isWeekday = CronCalendar.weekdayOf(date) == weekday
            val isOrdinal = (date.day - 1) / DAYS_IN_WEEK + 1 == ordinal
            return isWeekday && isOrdinal
        }
    }
}
