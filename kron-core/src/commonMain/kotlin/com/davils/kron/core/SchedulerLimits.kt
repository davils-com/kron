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

package com.davils.kron.core

/**
 * The limits that kron checks before it does work that grows with its input.
 *
 * Input above a limit is refused, never shortened: a job id with [JobId], a cron text with a
 * [CronParsing.Invalid][com.davils.kron.core.cron.CronParsing.Invalid], a record with [JobRecord] and a further job
 * with [ScheduleResult.Full].
 *
 * @since 1.0.0
 */
public object SchedulerLimits {
    /**
     * The longest id of a job, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_JOB_ID_LENGTH: Int = 128

    /**
     * The longest text of a cron expression, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_CRON_LENGTH: Int = 256

    /**
     * The most items, separated by commas, in one field of a cron expression.
     *
     * @since 1.0.0
     */
    public const val MAX_CRON_ITEMS: Int = 64

    /**
     * The longest fingerprint of a trigger, in characters, as a [JobRecord] holds it.
     *
     * @since 1.0.0
     */
    public const val MAX_FINGERPRINT_LENGTH: Int = 512

    /**
     * How many years ahead a cron expression is searched for its next time; an expression that matches no time in
     * them, such as the 30th of February, never fires.
     *
     * @since 1.0.0
     */
    public const val MAX_CRON_SEARCH_YEARS: Int = 30

    /**
     * The default of [SchedulerBuilder.maxJobs].
     *
     * @since 1.0.0
     */
    public const val DEFAULT_MAX_JOBS: Int = 10_000
}
