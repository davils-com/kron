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

package com.davils.kron.core.internal

import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.ReasonCode
import com.davils.kollect.core.trace.Span
import com.davils.kollect.core.trace.SpanOutcome
import com.davils.konfetti.core.EventBus
import com.davils.konfetti.core.Topic
import com.davils.konfetti.core.publish.PublishResult
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableMap
import com.davils.kore.core.concurrency.Guard
import com.davils.kore.core.concurrency.guard
import com.davils.kore.core.failure.isolated
import com.davils.kron.core.ClockDisruption
import com.davils.kron.core.JobEvent
import com.davils.kron.core.JobId
import com.davils.kron.core.JobOutcome
import com.davils.kron.core.JobRun
import com.davils.kron.core.SchedulerConfiguration
import com.davils.kron.core.job.Misfire
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.minusAssign
import kotlin.concurrent.atomics.plusAssign
import kotlin.time.Instant

private const val JOB_SPAN: String = "kron.job"
private const val JOB_ATTRIBUTE: String = "kron.job.id"
private const val SCHEDULER_ATTRIBUTE: String = "kron.scheduler"
private const val OUTCOME_ATTRIBUTE: String = "kron.job.outcome"

@OptIn(DavilsInternal::class, ExperimentalAtomicApi::class)
internal class SchedulerTelemetry(private val configuration: SchedulerConfiguration) {
    private val local: MutableSharedFlow<JobEvent> = MutableSharedFlow(
        extraBufferCapacity = configuration.eventCapacity,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val topic: Topic<JobEvent>? = configuration.events?.let { bus -> topicOf(bus) }
    private val meters: SchedulerMeters? =
        configuration.meters?.let { registry -> SchedulerMeters(registry, configuration.name) }
    private val jobCount: AtomicInt = AtomicInt(0)
    private val runningCount: AtomicInt = AtomicInt(0)
    private val lock: Guard = guard()
    private var failing: Map<JobId, Int> = emptyMap()

    val events: Flow<JobEvent> = local.asSharedFlow()

    val failingJobs: Map<JobId, Int> get() = lock.locked { failing }.immutableMap()

    fun scheduled(id: JobId, next: Instant) {
        jobCount += 1
        counted()
        emit(JobEvent.Scheduled(id, next))
    }

    fun started(id: JobId, scheduledAt: Instant): Span {
        runningCount += 1
        counted()
        emit(JobEvent.Started(id, scheduledAt))
        val span = configuration.tracer.start(JOB_SPAN)
        span.attribute(key = JOB_ATTRIBUTE, value = id.value)
        span.attribute(key = SCHEDULER_ATTRIBUTE, value = configuration.name)
        return span
    }

    fun finished(run: JobRun, span: Span) {
        runningCount -= 1
        counted()
        meters?.finished(run.outcome, run.duration)
        lock.locked { failing = countsAfter(failing, run) }
        span.attribute(key = OUTCOME_ATTRIBUTE, value = run.outcome.name.lowercase())
        span.end(spanOutcomeOf(run.outcome))
        emit(JobEvent.Finished(run))
    }

    fun skipped(id: JobId, scheduledAt: Instant) {
        meters?.skipped()
        emit(JobEvent.Skipped(id, scheduledAt))
    }

    fun misfired(id: JobId, scheduledAt: Instant, policy: Misfire, cause: ClockDisruption?) {
        meters?.misfired()
        emit(JobEvent.Misfired(id = id, scheduledAt = scheduledAt, policy = policy, cause = cause))
    }

    fun rescheduled(id: JobId, previous: Instant, next: Instant?, cause: ClockDisruption) {
        meters?.rescheduled()
        emit(JobEvent.Rescheduled(id = id, previous = previous, next = next, cause = cause))
    }

    fun reconciled() {
        meters?.reconciled()
    }

    fun completed(id: JobId, isCounted: Boolean) {
        if (isCounted) jobCount -= 1
        counted()
        emit(JobEvent.Completed(id))
    }

    fun cancelled(id: JobId, isCounted: Boolean) {
        if (isCounted) jobCount -= 1
        counted()
        lock.locked { failing = failing - id }
        emit(JobEvent.Cancelled(id))
    }

    fun health(): Health {
        val threshold = configuration.failureThreshold
        val counts = lock.locked { failing }
        val isBroken = counts.values.any { count -> count >= threshold }
        if (!isBroken) return Health.Up
        return Health.degraded(ReasonCode.ThresholdCrossed)
    }

    private fun counted() {
        meters?.counts(jobCount = jobCount.load(), runningCount = runningCount.load())
    }

    private fun emit(event: JobEvent) {
        local.tryEmit(event)
        val target = topic?.takeIf { listened -> listened.hasConsumers } ?: return
        val result = isolated { target.offer(event) }.getOrNull()
        if (result is PublishResult.Published<*>) return
        meters?.rejectedEvent()
    }

    private fun countsAfter(counts: Map<JobId, Int>, run: JobRun): Map<JobId, Int> {
        if (run.outcome == JobOutcome.Succeeded) return counts - run.id
        val previous = counts[run.id] ?: 0
        return counts + (run.id to previous + 1)
    }

    private fun spanOutcomeOf(outcome: JobOutcome): SpanOutcome {
        if (outcome == JobOutcome.Succeeded) return SpanOutcome.Ok
        return SpanOutcome.Error
    }

    private companion object {
        fun topicOf(bus: EventBus): Topic<JobEvent> {
            if (JobEvent.TOPIC !in bus) bus.declare(JobEvent.TOPIC)
            return bus[JobEvent.TOPIC]
        }
    }
}
