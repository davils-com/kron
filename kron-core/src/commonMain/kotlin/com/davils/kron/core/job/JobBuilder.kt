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

package com.davils.kron.core.job

import com.davils.kontinuity.core.Stage
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private const val SUBJECT: String = "job"

/**
 * Configures how a job runs, in the block of [Scheduler.schedule][com.davils.kron.core.Scheduler.schedule].
 *
 * Not thread safe: a builder is configured by one coroutine and then evaluated once.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class JobBuilder internal constructor() : ValidatingBuilder<JobOptions>() {
    internal val stages: MutableList<Stage> = mutableListOf()

    override val subject: String get() = SUBJECT

    /**
     * What happens when the job is due while it still runs; [Overlap.Skip] by default.
     *
     * @since 1.0.0
     */
    public var overlap: Overlap = Overlap.Skip

    /**
     * What happens when the job missed its time; [Misfire.RunOnce] by default.
     *
     * @since 1.0.0
     */
    public var misfire: Misfire = Misfire.RunOnce

    /**
     * How late a run may fire before it counts as missed; positive, one minute by default.
     *
     * @since 1.0.0
     */
    public var misfireThreshold: Duration = DEFAULT_MISFIRE_THRESHOLD

    /**
     * How long a run may take before it is cancelled; positive, unlimited by default.
     *
     * @since 1.0.0
     */
    public var timeout: Duration = Duration.INFINITE

    /**
     * The most that each wait is lengthened by a random share; zero or positive, zero by default.
     *
     * @since 1.0.0
     */
    public var jitter: Duration = Duration.ZERO

    /**
     * Whether the scheduler keeps the state of the job in its store; `true` by default.
     *
     * @since 1.0.0
     */
    public var isPersistent: Boolean = true

    /**
     * Wraps every run of the job in the stages of kontinuity, such as a retry or a circuit breaker; the first stage
     * is the outermost.
     *
     * A run fails with what the outermost stage throws, and the timeout of the job bounds all stages together.
     *
     * @param stages the stages, appended to those added before.
     * @since 1.0.0
     */
    public fun stages(vararg stages: Stage) {
        this.stages += stages
    }

    override fun assemble(): JobOptions = JobOptions(this)

    /**
     * The defaults of a job.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default of [misfireThreshold]: one minute.
         *
         * @since 1.0.0
         */
        public val DEFAULT_MISFIRE_THRESHOLD: Duration = 1.minutes
    }
}
