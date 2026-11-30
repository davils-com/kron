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
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal object CronTime {
    private val midnight: LocalTime = LocalTime(hour = 0, minute = 0)

    fun nextSecond(time: LocalDateTime): LocalDateTime = shifted(time, 1.seconds)

    fun nextMinute(time: LocalDateTime): LocalDateTime {
        val start = LocalDateTime(time.date, LocalTime(hour = time.hour, minute = time.minute))
        return shifted(start, 1.minutes)
    }

    fun nextHour(time: LocalDateTime): LocalDateTime {
        val start = LocalDateTime(time.date, LocalTime(hour = time.hour, minute = 0))
        return shifted(start, 1.hours)
    }

    fun nextDay(time: LocalDateTime): LocalDateTime = LocalDateTime(time.date.plus(1, DateTimeUnit.DAY), midnight)

    fun nextMonth(time: LocalDateTime): LocalDateTime {
        val first = CronCalendar.firstOfMonth(time.date)
        return LocalDateTime(first.plus(1, DateTimeUnit.MONTH), midnight)
    }

    fun truncated(time: LocalDateTime): LocalDateTime =
        LocalDateTime(time.date, LocalTime(hour = time.hour, minute = time.minute, second = time.second))

    private fun shifted(time: LocalDateTime, by: Duration): LocalDateTime {
        val instant = time.toInstant(TimeZone.UTC)
        return (instant + by).toLocalDateTime(TimeZone.UTC)
    }
}
