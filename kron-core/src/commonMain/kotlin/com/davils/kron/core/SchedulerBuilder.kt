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

import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.trace.Tracer
import com.davils.konfetti.core.EventBus
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.core.random.Entropy
import com.davils.kore.core.random.SecureEntropy
import kotlinx.coroutines.CoroutineScope
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlin.time.Clock
import kotlin.time.TimeSource

private const val SUBJECT: String = "scheduler"

/**
 * Configures a [Scheduler], in the block of [scheduler].
 *
 * Not thread safe: a builder is configured by one coroutine and then evaluated once.
 *
 * its spans; a valid [JobId], `default` by default.
 * [SchedulerLimits.DEFAULT_MAX_JOBS] by default.
 * positive, 64 by default.
 * @since 1.0.0
 */
@DavilsDsl
public class SchedulerBuilder internal constructor(internal val scope: CoroutineScope) :
    ValidatingBuilder<SchedulerConfiguration>() {
    override val subject: String get() = SUBJECT

    /**
     * The name of the scheduler, the value of the label `scheduler` of its meters and an attribute of.
     *
     * @since 1.0.0
     */
    public var name: String = DEFAULT_NAME

    /**
     * The clock that tells when jobs are due; the system clock by default.
     *
     * @since 1.0.0
     */
    public var clock: Clock = Clock.System

    /**
     * The monotonic time source that measures runs.
     *
     * @since 1.0.0
     */
    public var timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic

    /**
     * The time zone of cron triggers without a zone of their own; the zone of the system by default.
     *
     * @since 1.0.0
     */
    public var zone: TimeZone = TimeZoneContext.System.currentTimeZone()

    /**
     * Where the jitter of jobs comes from; [SecureEntropy] by default.
     *
     * @since 1.0.0
     */
    public var entropy: Entropy = SecureEntropy

    /**
     * How many runs may run at once across all jobs; positive, 4 by default.
     *
     * @since 1.0.0
     */
    public var parallelism: Int = DEFAULT_PARALLELISM

    /**
     * After how many failed runs in a row a job degrades the health; positive, 3 by default.
     *
     * @since 1.0.0
     */
    public var failureThreshold: Int = DEFAULT_FAILURE_THRESHOLD

    /**
     * How many jobs the scheduler holds at most; positive,.
     *
     * @since 1.0.0
     */
    public var maxJobs: Int = SchedulerLimits.DEFAULT_MAX_JOBS

    /**
     * How many events [Scheduler.events] buffers for a slow collector before it drops the oldest;.
     *
     * @since 1.0.0
     */
    public var eventCapacity: Int = DEFAULT_EVENT_CAPACITY

    /**
     * Where persistent jobs keep their state; [JobStore.None] by default.
     *
     * @since 1.0.0
     */
    public var store: JobStore = JobStore.None

    /**
     * The konfetti event bus whose topic [JobEvent.TOPIC] receives the events, or `null` for none.
     *
     * @since 1.0.0
     */
    public var events: EventBus? = null

    /**
     * The kollect registry the meters of the scheduler are registered in, or `null` for none.
     *
     * @since 1.0.0
     */
    public var meters: MeterRegistry? = null

    /**
     * The kollect tracer that opens a span around every run; [Tracer.None] by default.
     *
     * @since 1.0.0
     */
    public var tracer: Tracer = Tracer.None

    override fun assemble(): SchedulerConfiguration = SchedulerConfiguration(this)

    /**
     * The defaults of a scheduler.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default of [name].
         *
         * @since 1.0.0
         */
        public const val DEFAULT_NAME: String = "default"

        /**
         * The default of [parallelism].
         *
         * @since 1.0.0
         */
        public const val DEFAULT_PARALLELISM: Int = 4

        /**
         * The default of [failureThreshold].
         *
         * @since 1.0.0
         */
        public const val DEFAULT_FAILURE_THRESHOLD: Int = 3

        /**
         * The default of [eventCapacity].
         *
         * @since 1.0.0
         */
        public const val DEFAULT_EVENT_CAPACITY: Int = 64
    }
}
