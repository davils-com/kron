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

import com.davils.kontinuity.core.Stage
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.concurrency.Guard
import com.davils.kore.core.concurrency.guard
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.random.nextFraction
import com.davils.kron.core.ClockDisruption
import com.davils.kron.core.JobContext
import com.davils.kron.core.JobId
import com.davils.kron.core.JobOutcome
import com.davils.kron.core.JobRecord
import com.davils.kron.core.JobRun
import com.davils.kron.core.JobState
import com.davils.kron.core.job.JobOptions
import com.davils.kron.core.job.Misfire
import com.davils.kron.core.job.Overlap
import com.davils.kron.core.trigger.Trigger
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.decrementAndFetch
import kotlin.concurrent.atomics.plusAssign
import kotlin.time.Duration
import kotlin.time.Instant

private const val RUN_BUFFER: Int = 64

@OptIn(DavilsInternal::class, ExperimentalAtomicApi::class)
internal class JobRunner(
    plan: JobPlan,
    private val action: suspend JobContext.() -> Unit,
    private val context: SchedulerContext,
    private val onCancelled: () -> Unit,
) {
    private val configuration = context.configuration
    private val telemetry = context.telemetry
    private val clock = configuration.clock
    private val timing = Timing(plan.trigger, (plan.trigger as? Trigger.Cron)?.zone ?: context.zone)
    private val requests = Channel<JobRequest>(Channel.UNLIMITED)
    private val paused = AtomicBoolean(false)
    private val finished = AtomicBoolean(false)
    private val active = AtomicInt(0)
    private val queue = Mutex()
    private val storage = Mutex()
    private val forgotten = AtomicBoolean(false)
    private val lastRun = AtomicReference<JobRun?>(null)
    private val lock: Guard = guard()
    private var record: JobRecord = plan.record ?: JobRecord(plan.id, plan.trigger.fingerprint)
    private val anchor = AtomicReference(anchorOf(plan))
    private val loop = AtomicReference<Job?>(null)
    private val first: Instant? = timing.initial(plan.record, clock.now())
    private val scheduled = MutableStateFlow(stateOf(first))
    private val mutableState = MutableStateFlow(stateOf(first))
    private val mutableRuns = MutableSharedFlow<JobRun>(extraBufferCapacity = RUN_BUFFER)

    val id: JobId = plan.id

    val trigger: Trigger = plan.trigger

    val options: JobOptions = plan.options

    val state: StateFlow<JobState> = mutableState.asStateFlow()

    val runs: Flow<JobRun> = mutableRuns.asSharedFlow()

    fun start() {
        val next = first
        if (next == null) {
            finished.store(true)
            telemetry.completed(id, isCounted = false)
            return
        }
        telemetry.scheduled(id, next)
        loop.store(
            context.loops.launch {
                persisted { known -> known.next(next) }
                looped(next)
            },
        )
    }

    fun pause() {
        paused.store(true)
        requests.trySend(JobRequest.Pause)
    }

    fun resume() {
        paused.store(false)
        requests.trySend(JobRequest.Resume)
    }

    fun runNow() {
        requests.trySend(JobRequest.RunNow)
    }

    fun reconcile(disruption: ClockDisruption) {
        requests.trySend(JobRequest.Reconcile(disruption))
    }

    suspend fun cancel() {
        loop.load()?.cancel()
        val isWaiting = !finished.exchange(true)
        show(JobState.Cancelled)
        telemetry.cancelled(id, isCounted = isWaiting)
        onCancelled()
        storage.withLock {
            forgotten.store(true)
            if (options.isPersistent) configuration.store.remove(id)
        }
    }

    private suspend fun looped(first: Instant) {
        var next: Instant? = first
        while (next != null) {
            next = cycle(next)
        }
        show(JobState.Completed)
        val isWaiting = !finished.exchange(true)
        telemetry.completed(id, isCounted = isWaiting)
    }

    private suspend fun cycle(due: Instant): Instant? {
        show(waitingState(due))
        val request = awaitDue(due) ?: return arrived(due)
        return handled(request, due)
    }

    private suspend fun awaitDue(due: Instant): JobRequest? {
        if (paused.load()) return requests.receive()
        return withTimeoutOrNull(waitFor(due)) { requests.receive() }
    }

    private fun waitFor(due: Instant): Duration {
        val remaining = (due - clock.now()).coerceAtLeast(Duration.ZERO)
        if (!options.jitter.isPositive()) return remaining
        return remaining + options.jitter * configuration.entropy.nextFraction()
    }

    private suspend fun handled(request: JobRequest, due: Instant): Instant? = when (request) {
        JobRequest.Pause -> due
        JobRequest.Resume -> resumedFrom(due)
        JobRequest.RunNow -> ranNow(due)
        is JobRequest.Reconcile -> reconciled(due, request.disruption)
    }

    private suspend fun reconciled(due: Instant, disruption: ClockDisruption): Instant? {
        val now = clock.now()
        val realigned = timing.realigned(due = due, now = now, anchor = anchor.load(), disruption = disruption)
        if (realigned != due) {
            telemetry.rescheduled(id = id, previous = due, next = realigned, cause = disruption)
            persisted { known -> known.next(realigned) }
        }
        if (realigned == null || paused.load() || realigned > now) return realigned
        return fired(realigned, disruption)
    }

    private suspend fun arrived(due: Instant): Instant? {
        val isEarly = timing.isOnWallClock && clock.now() < due
        if (isEarly) return due
        return fired(due, cause = null)
    }

    private fun resumedFrom(due: Instant): Instant? {
        val now = clock.now()
        if (due >= now) return due
        return timing.resumed(now)
    }

    private suspend fun ranNow(due: Instant): Instant {
        val now = clock.now()
        execute(scheduledAt = now, firedAt = now)
        return due
    }

    private suspend fun fired(due: Instant, cause: ClockDisruption?): Instant? {
        val now = clock.now()
        anchor.store(due)
        val isLate = now - due > options.misfireThreshold
        if (isLate) return misfired(due, now, cause)
        execute(scheduledAt = due, firedAt = now)
        return advanced(due)
    }

    private suspend fun misfired(due: Instant, now: Instant, cause: ClockDisruption?): Instant? {
        telemetry.misfired(id = id, scheduledAt = due, policy = options.misfire, cause = cause)
        if (options.misfire == Misfire.RunOnce) execute(scheduledAt = due, firedAt = now)
        val next = timing.resumed(now)
        persisted { known -> known.fired(due, next) }
        return next
    }

    private suspend fun advanced(due: Instant): Instant? {
        val next = timing.following(scheduled = due, finished = clock.now())
        persisted { known -> known.fired(due, next) }
        return next
    }

    private suspend fun execute(scheduledAt: Instant, firedAt: Instant) {
        val isSkipped = active.load() > 0 && options.overlap == Overlap.Skip
        if (isSkipped) {
            telemetry.skipped(id, scheduledAt)
            return
        }
        active += 1
        show(JobState.Running)
        val run = context.runs.launch { performed(scheduledAt, firedAt) }
        if (timing.isAwaitingRuns) run.join()
    }

    private suspend fun performed(scheduledAt: Instant, firedAt: Instant) {
        try {
            queued { context.permits.withPermit { ran(scheduledAt = scheduledAt, firedAt = firedAt) } }
        } finally {
            val remaining = active.decrementAndFetch()
            if (remaining == 0) mutableState.value = scheduled.value
        }
    }

    private suspend fun queued(block: suspend () -> Unit) {
        if (options.overlap != Overlap.Queue) return block()
        queue.withLock { block() }
    }

    private suspend fun ran(scheduledAt: Instant, firedAt: Instant) {
        val span = telemetry.started(id, scheduledAt)
        val mark = configuration.timeSource.markNow()
        val jobContext = JobContext(id = id, scheduledAt = scheduledAt, firedAt = firedAt, lastRun = lastRun.load())
        val result = attempted { timed(options.timeout) { staged(options.stages) { action(jobContext) } } }
        val failure = result.exceptionOrNull()
        val run = JobRun(
            id = id,
            scheduledAt = scheduledAt,
            startedAt = firedAt,
            duration = mark.elapsedNow(),
            outcome = outcomeOf(failure, isFinished = result.getOrNull() != null),
            failure = failure,
        )
        lastRun.store(run)
        mutableRuns.tryEmit(run)
        telemetry.finished(run, span)
        persisted { known -> known.ended(run.outcome) }
    }

    private suspend fun persisted(change: (JobRecord) -> JobRecord) {
        if (!options.isPersistent) return
        storage.withLock {
            if (forgotten.load()) return@withLock
            val changed = lock.locked {
                val updated = change(record)
                record = updated
                updated
            }
            configuration.store.save(changed)
        }
    }

    private fun waitingState(due: Instant): JobState {
        if (paused.load()) return JobState.Paused
        return JobState.Waiting(due)
    }

    private fun show(state: JobState) {
        scheduled.value = state
        if (active.load() == 0) mutableState.value = state
    }

    private companion object {
        fun stateOf(first: Instant?): JobState {
            if (first == null) return JobState.Completed
            return JobState.Waiting(first)
        }

        suspend fun timed(timeout: Duration, block: suspend () -> Unit): Unit? = withTimeoutOrNull(timeout) { block() }

        suspend fun staged(stages: List<Stage>, block: suspend () -> Unit) {
            val wrapped = stages.foldRight(block) { stage, inner -> suspend { stage.execute(inner) } }
            wrapped()
        }

        fun outcomeOf(failure: Throwable?, isFinished: Boolean): JobOutcome {
            if (failure != null) return JobOutcome.Failed
            return JobOutcome.Succeeded.takeIf { isFinished } ?: JobOutcome.TimedOut
        }

        fun anchorOf(plan: JobPlan): Instant? {
            val known = plan.record?.takeIf { stored -> stored.fingerprint == plan.trigger.fingerprint }
            return known?.lastFiredAt
        }
    }
}
