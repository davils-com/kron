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

private const val WILDCARD: String = "*"
private const val ANY: String = "?"
private const val RANGE: Char = '-'
private const val STEP: Char = '/'
private const val NTH: Char = '#'
private const val WEEKDAY_SUFFIX: Char = 'W'
private const val LAST_SUFFIX: Char = 'L'
private const val MAX_NTH: Int = 5
private const val MAX_DAY_DIGITS: Int = 2

internal object CronItems {
    private val fixedDayRules: Map<String, CronDayRule> = mapOf(
        "L" to CronDayRule.LastDay,
        "LW" to CronDayRule.LastWeekday,
    )

    fun of(field: CronField, text: String): CronItem {
        val special = when (field) {
            CronField.DayOfMonth -> dayOfMonth(text)
            CronField.DayOfWeek -> lastOf(text) ?: nthOf(text)
            CronField.Second, CronField.Minute, CronField.Hour, CronField.Month -> null
        }
        return special ?: stepped(field, text)
    }

    private fun dayOfMonth(text: String): CronItem? =
        fixedDayRules[text]?.let { rule -> CronItem.Rule(rule) } ?: nearestWeekday(text)

    private fun nearestWeekday(text: String): CronItem? {
        val day = text.dropLast(1)
        val isDay = day.isNotEmpty() && day.length <= MAX_DAY_DIGITS && day.all(CronText::isDigit)
        if (text.lastOrNull() != WEEKDAY_SUFFIX || !isDay) return null
        return nearest(day)
    }

    private fun nearest(day: String): CronItem {
        val value = CronField.DayOfMonth.valueOf(day) ?: return failed(CronField.DayOfMonth, day)
        return CronItem.Rule(CronDayRule.NearestWeekday(value))
    }

    private fun lastOf(text: String): CronItem? {
        val day = text.dropLast(1)
        val isShaped = text.lastOrNull() == LAST_SUFFIX && CronText.isWord(day)
        if (!isShaped) return null
        return weekday(day) { weekday -> CronDayRule.LastOf(weekday) }
    }

    private fun nthOf(text: String): CronItem? {
        val day = text.substringBefore(NTH)
        val nth = text.substringAfter(NTH, missingDelimiterValue = "")
        val isShaped = CronText.isWord(day) && nth.length == 1 && CronText.isDigit(nth.first())
        if (!isShaped) return null
        return ordinal(day, nth.first() - '0')
    }

    private fun ordinal(day: String, ordinal: Int): CronItem {
        if (ordinal !in 1..MAX_NTH) return CronItem.Failed("the weekday of the month $ordinal is not between 1 and 5")
        return weekday(day) { weekday -> CronDayRule.NthOf(weekday, ordinal) }
    }

    private fun weekday(text: String, rule: (Int) -> CronDayRule): CronItem {
        val value = CronField.DayOfWeek.valueOf(text) ?: return failed(CronField.DayOfWeek, text)
        return CronItem.Rule(rule(CronField.DayOfWeek.normalized(value)))
    }

    private fun stepped(field: CronField, text: String): CronItem {
        val base = text.substringBefore(STEP)
        val hasStep = text.indexOf(STEP) >= 0
        val stepText = text.substringAfter(STEP, missingDelimiterValue = "")
        val step = stepOf(stepText, hasStep) ?: return CronItem.Failed(
            "the step ${CronText.quoted(stepText)} of the ${field.label} is not a positive number",
        )
        return valuesOf(field = field, base = base, hasStep = hasStep, step = step)
    }

    private fun valuesOf(field: CronField, base: String, hasStep: Boolean, step: Int): CronItem {
        val range = rangeOf(field, base, hasStep) ?: return failed(field, base)
        val values = (range step step).map(field::normalized)
        return CronItem.Values(values.toSet())
    }

    private fun stepOf(text: String, hasStep: Boolean): Int? {
        if (!hasStep) return 1
        return CronText.numberOrNull(text)?.takeIf { step -> step > 0 }
    }

    private fun rangeOf(field: CronField, text: String, hasStep: Boolean): IntRange? {
        if (isAll(field, text)) return field.min..field.max
        val start = field.valueOf(text.substringBefore(RANGE))
        val end = start?.let { first -> endOf(field = field, text = text, start = first, hasStep = hasStep) }
        return rangeOrNull(start, end)
    }

    private fun rangeOrNull(start: Int?, end: Int?): IntRange? {
        if (start == null || end == null) return null
        return (start..end).takeUnless { range -> range.isEmpty() }
    }

    private fun isAll(field: CronField, text: String): Boolean {
        val isAny = field.isDay && text == ANY
        return text == WILDCARD || isAny
    }

    private fun endOf(field: CronField, text: String, start: Int, hasStep: Boolean): Int? {
        val hasRange = text.indexOf(RANGE) >= 0
        if (hasRange) return field.valueOf(text.substringAfter(RANGE))
        return field.max.takeIf { hasStep } ?: start
    }

    private fun failed(field: CronField, text: String): CronItem =
        CronItem.Failed("the ${field.label} does not accept ${CronText.quoted(text)}")
}
