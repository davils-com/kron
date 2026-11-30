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

import com.davils.kore.core.validation.report.ValidationReport

/**
 * What [Scheduler.schedule] did with a job.
 *
 * @since 1.0.0
 */
public sealed interface ScheduleResult {
    /**
     * The job was scheduled.
     *
     * @property job the handle of the job.
     * @since 1.0.0
     */
    public class Scheduled internal constructor(public val job: ScheduledJob) : ScheduleResult {
        /**
         * Returns the result.
         *
         * @return the result.
         * @since 1.0.0
         */
        override fun toString(): String = "Scheduled(${job.id})"
    }

    /**
     * A job with the same id is scheduled already.
     *
     * @property id the id.
     * @since 1.0.0
     */
    public class Duplicate internal constructor(public val id: JobId) : ScheduleResult {
        /**
         * Returns the result.
         *
         * @return the result.
         * @since 1.0.0
         */
        override fun toString(): String = "Duplicate($id)"
    }

    /**
     * The options or the trigger of the job are not valid.
     *
     * @property report what is wrong.
     * @since 1.0.0
     */
    public class Invalid internal constructor(public val report: ValidationReport) : ScheduleResult {
        /**
         * Returns the result.
         *
         * @return the result with the number of errors.
         * @since 1.0.0
         */
        override fun toString(): String = "Invalid(errors=${report.errors.size})"
    }

    /**
     * The scheduler already holds [SchedulerConfiguration.maxJobs] jobs.
     *
     * @since 1.0.0
     */
    public object Full : ScheduleResult {
        /**
         * Returns the result.
         *
         * @return `Full`.
         * @since 1.0.0
         */
        override fun toString(): String = "Full"
    }

    /**
     * The scheduler was stopped and takes no jobs any more.
     *
     * @since 1.0.0
     */
    public object Closed : ScheduleResult {
        /**
         * Returns the result.
         *
         * @return `Closed`.
         * @since 1.0.0
         */
        override fun toString(): String = "Closed"
    }
}
