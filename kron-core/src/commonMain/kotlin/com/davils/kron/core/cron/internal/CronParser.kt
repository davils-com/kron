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
import com.davils.kron.core.cron.CronExpression
import com.davils.kron.core.cron.CronParsing

private const val SECONDS_FIELDS: Int = 6
private const val MINUTES_FIELDS: Int = 5
private const val ZERO_SECONDS: String = "0"
private const val TOO_LONG: String = "an expression is at most ${SchedulerLimits.MAX_CRON_LENGTH} characters long"

internal object CronParser {
    private val macros: Map<String, String> = mapOf(
        "@YEARLY" to "0 0 1 1 *",
        "@ANNUALLY" to "0 0 1 1 *",
        "@MONTHLY" to "0 0 1 * *",
        "@WEEKLY" to "0 0 * * 0",
        "@DAILY" to "0 0 * * *",
        "@MIDNIGHT" to "0 0 * * *",
        "@HOURLY" to "0 * * * *",
    )

    fun parse(text: String): CronParsing {
        if (text.length > SchedulerLimits.MAX_CRON_LENGTH) return CronParsing.Invalid(text, TOO_LONG)
        val trimmed = text.trim(' ', '\t')
        val expanded = macros[CronText.upperAscii(trimmed)] ?: trimmed
        val parts = withSeconds(CronText.fieldsOf(expanded))
        val miscounted = CronParsing.Invalid(text, "an expression has five or six fields, not ${parts.size}")
        return miscounted.takeIf { parts.size != SECONDS_FIELDS } ?: parsed(text, trimmed, CronField.entries.zip(parts))
    }

    private fun withSeconds(parts: List<String>): List<String> {
        if (parts.size == MINUTES_FIELDS) return listOf(ZERO_SECONDS) + parts
        return parts
    }

    private fun parsed(text: String, trimmed: String, fields: List<Pair<CronField, String>>): CronParsing {
        val values = mutableMapOf<CronField, CronFieldValues>()
        fields.forEach { (field, part) ->
            when (val parsing = CronFields.parse(field, part)) {
                is CronFieldParsing.Failed -> return CronParsing.Invalid(text, parsing.reason)
                is CronFieldParsing.Parsed -> values[field] = parsing.values
            }
        }
        return CronParsing.Parsed(CronExpression(trimmed, scheduleOf(values)))
    }

    private fun scheduleOf(values: Map<CronField, CronFieldValues>): CronSchedule = CronSchedule(
        seconds = values.getValue(CronField.Second).values,
        minutes = values.getValue(CronField.Minute).values,
        hours = values.getValue(CronField.Hour).values,
        dayOfMonth = values.getValue(CronField.DayOfMonth),
        months = values.getValue(CronField.Month).values,
        dayOfWeek = values.getValue(CronField.DayOfWeek),
    )
}
