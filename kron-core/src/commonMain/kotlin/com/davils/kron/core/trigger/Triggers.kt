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

package com.davils.kron.core.trigger

import com.davils.kron.core.cron.CronExpression
import kotlinx.datetime.TimeZone
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Returns a trigger that fires once at [at].
 *
 * @param at the instant.
 * @return the trigger.
 * @since 1.0.0
 */
public fun once(at: Instant): Trigger = Trigger.Once(at)

/**
 * Returns a trigger that fires once, [after] the job was scheduled.
 *
 * @param after the delay; a negative or infinite delay makes the job [invalid][com.davils.kron.core.ScheduleResult.Invalid].
 * @return the trigger.
 * @since 1.0.0
 */
public fun once(after: Duration): Trigger = Trigger.Delayed(after)

/**
 * Returns a trigger that fires every [interval].
 *
 * @param interval the interval; one that is not positive and finite makes the job
 * [invalid][com.davils.kron.core.ScheduleResult.Invalid].
 * @param initialDelay the wait before the first run; zero by default.
 * @param mode whether the interval runs from start to start or from end to start; [EveryMode.FixedRate] by default.
 * @return the trigger.
 * @since 1.0.0
 */
public fun every(
    interval: Duration,
    initialDelay: Duration = Duration.ZERO,
    mode: EveryMode = EveryMode.FixedRate,
): Trigger = Trigger.Every(interval = interval, initialDelay = initialDelay, mode = mode)

/**
 * Returns a trigger that fires at the times [expression] names.
 *
 * @param expression the expression, from [CronExpression.parse].
 * @param zone the time zone the expression is read in; `null`, the default, for the zone of the scheduler.
 * @return the trigger.
 * @since 1.0.0
 */
public fun cron(expression: CronExpression, zone: TimeZone? = null): Trigger =
    Trigger.Cron(expression = expression, zone = zone)
