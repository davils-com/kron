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

private const val SUNDAY_AT_END: Int = 7

internal enum class CronField(
    val label: String,
    val min: Int,
    val max: Int,
    val names: List<String> = emptyList(),
    val nameOffset: Int = 0,
) {
    Second(label = "second", min = 0, max = 59),
    Minute(label = "minute", min = 0, max = 59),
    Hour(label = "hour", min = 0, max = 23),
    DayOfMonth(label = "day of month", min = 1, max = 31),
    Month(
        label = "month",
        min = 1,
        max = 12,
        names = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"),
        nameOffset = 1,
    ),
    DayOfWeek(
        label = "day of week",
        min = 0,
        max = 7,
        names = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"),
    ),
    ;

    val isDay: Boolean get() = this == DayOfMonth || this == DayOfWeek

    fun valueOf(text: String): Int? {
        val named = names.indexOf(CronText.upperAscii(text))
        if (named >= 0) return named + nameOffset
        return CronText.numberOrNull(text)?.takeIf { value -> value in min..max }
    }

    fun normalized(value: Int): Int {
        if (this == DayOfWeek && value == SUNDAY_AT_END) return 0
        return value
    }
}
