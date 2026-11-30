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
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.random.Entropy
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.validation.positive
import kotlinx.coroutines.CoroutineScope
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.TimeSource

/**
 * The configuration of a [Scheduler], as a [SchedulerBuilder] built it; every property is described there.
 *
 * @since 1.0.0
 */
public class SchedulerConfiguration internal constructor(builder: SchedulerBuilder) : Validatable {
    /**
     * The scope the coroutines of the scheduler run in; cancelling it stops the scheduler.
     *
     * @since 1.0.0
     */
    public val scope: CoroutineScope = builder.scope

    /**
     * The name of the scheduler.
     *
     * @since 1.0.0
     */
    public val name: String = builder.name

    /**
     * The clock that tells when jobs are due.
     *
     * @since 1.0.0
     */
    public val clock: Clock = builder.clock

    /**
     * The monotonic time source that measures runs.
     *
     * @since 1.0.0
     */
    public val timeSource: TimeSource.WithComparableMarks = builder.timeSource

    /**
     * The time zone of cron triggers without a zone of their own.
     *
     * @since 1.0.0
     */
    public val zone: TimeZone = builder.zone

    /**
     * Where the jitter of jobs comes from.
     *
     * @since 1.0.0
     */
    public val entropy: Entropy = builder.entropy

    /**
     * How many runs may run at once.
     *
     * @since 1.0.0
     */
    public val parallelism: Int = builder.parallelism

    /**
     * After how many failed runs in a row a job degrades the health.
     *
     * @since 1.0.0
     */
    public val failureThreshold: Int = builder.failureThreshold

    /**
     * How many jobs the scheduler holds at most.
     *
     * @since 1.0.0
     */
    public val maxJobs: Int = builder.maxJobs

    /**
     * How many events [Scheduler.events] buffers.
     *
     * @since 1.0.0
     */
    public val eventCapacity: Int = builder.eventCapacity

    /**
     * Where persistent jobs keep their state.
     *
     * @since 1.0.0
     */
    public val store: JobStore = builder.store

    /**
     * The event bus of the events, or `null`.
     *
     * @since 1.0.0
     */
    public val events: EventBus? = builder.events

    /**
     * The registry of the meters, or `null`.
     *
     * @since 1.0.0
     */
    public val meters: MeterRegistry? = builder.meters

    /**
     * The tracer of the runs.
     *
     * @since 1.0.0
     */
    public val tracer: Tracer = builder.tracer

    /**
     * Checks that the name is a valid [JobId] and that the numbers are positive.
     *
     * @receiver the scope that collects the violations.
     * @since 1.0.0
     */
    override fun ValidationScope.validate() {
        if (!JobId.isValid(name)) fail(::name, INVALID_NAME)
        positive(::parallelism, parallelism)
        positive(::failureThreshold, failureThreshold)
        positive(::maxJobs, maxJobs)
        positive(::eventCapacity, eventCapacity)
    }

    /**
     * Returns the configuration.
     *
     * @return the configuration with its name escaped.
     * @since 1.0.0
     */
    @OptIn(DavilsInternal::class)
    override fun toString(): String =
        "SchedulerConfiguration(${SafeText.quoted(name)}, parallelism=$parallelism, zone=$zone, store=$store)"

    private companion object {
        const val INVALID_NAME: String = "must be lower case letters, digits, dots and dashes, as a job id"
    }
}
