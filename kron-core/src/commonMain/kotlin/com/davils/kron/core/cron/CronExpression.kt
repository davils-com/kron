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

package com.davils.kron.core.cron

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import com.davils.kron.core.cron.internal.CronParser
import com.davils.kron.core.cron.internal.CronSchedule
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

/**
 * A parsed cron expression, read by [parse].
 *
 * An expression has five fields, `minute hour day-of-month month day-of-week`, or six with a leading `second`; the
 * five fields fire at second zero. A field is `*`, or a list of items separated by commas, each a value, a range
 * `a-b`, a value or range with a step `/n`, or `*` with a step. Months and weekdays may be named, `JAN` to `DEC` and
 * `SUN` to `SAT`; Sunday is `0` or `7`. In the day fields `?` means any; the day of month also takes `L` for the last
 * day, `LW` for the last weekday and `nW` for the weekday nearest day `n`, the day of week takes `dL` for the last
 * weekday `d` of the month and `d#n` for its `n`th occurrence. When both day fields are restricted, a day matches if
 * either matches. The macros `@yearly`, `@annually`, `@monthly`, `@weekly`, `@daily`, `@midnight` and `@hourly`
 * stand for their usual expressions.
 *
 * Expressions are equal when their texts are equal. Immutable and thread safe.
 *
 * @property text the text the expression was parsed from, trimmed.
 * @since 1.0.0
 */
public class CronExpression internal constructor(public val text: String, private val schedule: CronSchedule) {
    /**
     * Returns the first time after [after] that the expression names, read in [zone].
     *
     * A local time that a change to summer time skips fires at the instant the change moves it to; one that the
     * change back repeats fires at its first occurrence.
     *
     * @param after the instant to search after; the result is strictly later.
     * @param zone the time zone the fields are read in.
     * @return the next time, or `null` if there is none within [SchedulerLimits.MAX_CRON_SEARCH_YEARS][com.davils.kron.core.SchedulerLimits.MAX_CRON_SEARCH_YEARS]
     * years, such as for the 30th of February.
     * @since 1.0.0
     */
    public fun next(after: Instant, zone: TimeZone): Instant? = schedule.next(after, zone)

    /**
     * Tells whether [other] is an expression with the same text.
     *
     * @param other the object to compare with.
     * @return `true` if [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is CronExpression && other.text == text

    /**
     * Returns a hash code consistent with [equals].
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = text.hashCode()

    /**
     * Returns the expression with its text escaped.
     *
     * @return the expression, such as `CronExpression("0 3 * * *")`.
     * @since 1.0.0
     */
    @OptIn(DavilsInternal::class)
    override fun toString(): String = "CronExpression(${SafeText.quoted(text)})"

    /**
     * The parsing of expressions.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * Parses [text] as a cron expression.
         *
         * Never throws: a text that is no expression, or longer than
         * [SchedulerLimits.MAX_CRON_LENGTH][com.davils.kron.core.SchedulerLimits.MAX_CRON_LENGTH], is
         * [CronParsing.Invalid] with the reason.
         *
         * @param text the text of the expression.
         * @return the expression, or why the text is none.
         * @since 1.0.0
         */
        public fun parse(text: String): CronParsing = CronParser.parse(text)
    }
}
