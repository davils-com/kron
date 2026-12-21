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

import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.HealthIndicator
import com.davils.kore.core.validation.report.ValidationReport
import com.davils.kore.core.validation.validate
import com.davils.kron.core.internal.JobPlan
import com.davils.kron.core.internal.JobRunner
import com.davils.kron.core.internal.SchedulerContext
import com.davils.kron.core.job.JobBuilder
import com.davils.kron.core.trigger.Trigger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

private const val TRIGGER: String = "trigger"

/**
 * Runs jobs at the times their triggers name, created with [scheduler].
 *
 * Every job runs in the scope of the scheduler under the policies of its [JobBuilder]: its overlap and misfire
 * policy, its timeout, its jitter and the stages of kontinuity around it. At most
 * [parallelism][SchedulerConfiguration.parallelism] runs run at once. A failure of an action never stops its job or
 * the scheduler; it ends the run as [JobOutcome.Failed] and is told through [ScheduledJob.runs] and [events].
 *
 * The scheduler is a [HealthIndicator]: it is degraded while a job failed
 * [failureThreshold][SchedulerConfiguration.failureThreshold] runs in a row. It registers its meters in the kollect
 * registry of its configuration and publishes its events on a konfetti bus if one is given.
 *
 * Thread safe. To shut it down, call [stop], then [drain], then [close]; `kron-knot` registers these as tasks of a
 * knot shutdown.
 *
 * @property configuration the configuration.
 * oldest when it falls behind by more than [eventCapacity][SchedulerConfiguration.eventCapacity] events.
 * @since 1.0.0
 */
@OptIn(ExperimentalAtomicApi::class)
public class Scheduler internal constructor(public val configuration: SchedulerConfiguration) : HealthIndicator {
    private val context = SchedulerContext(configuration)
    private val guard = Mutex()
    private val stopped = AtomicBoolean(false)
    private val mutableJobs = MutableStateFlow<List<ScheduledJob>>(emptyList())

    /**
     * The jobs the scheduler holds; a cancelled job leaves it, a completed job stays.
     *
     * @since 1.0.0
     */
    public val jobs: StateFlow<List<ScheduledJob>> = mutableJobs.asStateFlow()

    /**
     * Whether [stop] was called.
     *
     * @since 1.0.0
     */
    public val isStopped: Boolean get() = stopped.load()

    /**
     * The events of all jobs; a collector sees the events after it started to collect and misses the.
     *
     * @since 1.0.0
     */
    public val events: Flow<JobEvent> get() = context.telemetry.events

    /**
     * The jobs whose last runs failed, with how many failed in a row.
     *
     * @since 1.0.0
     */
    public val failingJobs: Map<JobId, Int> get() = context.telemetry.failingJobs

    /**
     * The zone the scheduler reads cron expressions without a zone of their own in: [SchedulerConfiguration.zone]
     * until a [ClockDisruption.ZoneChanged] is told through [reconcile].
     *
     * @since 2.1.0
     */
    public val zone: TimeZone get() = context.zone

    /**
     * Schedules a job named [id] that runs [action] whenever [trigger] fires.
     *
     * A persistent job first loads its record from the [store][SchedulerConfiguration.store]: if the record was
     * written for the same trigger, the job continues its schedule, and a time it missed counts as a misfire.
     *
     * @param id the id of the job, unique in the scheduler.
     * @param trigger when the job fires.
     * @param configure configures how the job runs.
     * @param action what the job does; it runs in the scope of the scheduler and may suspend.
     * @return [ScheduleResult.Scheduled] with the handle of the job, or why it was not scheduled.
     * @since 1.0.0
     */
    public suspend fun schedule(
        id: JobId,
        trigger: Trigger,
        configure: JobBuilder.() -> Unit = {},
        action: suspend JobContext.() -> Unit,
    ): ScheduleResult = guard.withLock {
        val builder = JobBuilder()
        builder.configure()
        val refusal = refusalOf(id, listOf(builder.validate(), trigger.validate(TRIGGER)))
        if (refusal != null) return@withLock refusal
        val options = builder.build()
        val record = configuration.store.takeIf { options.isPersistent }?.load(id)
        val plan = JobPlan(id = id, trigger = trigger, options = options, record = record)
        val runner = JobRunner(plan, action, context) { removed(id) }
        val job = ScheduledJob(runner)
        mutableJobs.update { scheduled -> scheduled + job }
        runner.start()
        ScheduleResult.Scheduled(job)
    }

    /**
     * Returns the job with [id], or `null` if the scheduler holds none.
     *
     * @param id the id.
     * @return the job, or `null`.
     * @since 1.0.0
     */
    public operator fun get(id: JobId): ScheduledJob? = jobs.value.firstOrNull { job -> job.id == id }

    /**
     * Tells the scheduler of a change of time it cannot see on its own, such as a sleep of the machine, a wall clock
     * that was set or a new zone of the system, and checks the time of every job against it.
     *
     * A scheduler waits on a monotonic time source, so without this call a job fires late after the machine slept and
     * at the wrong wall time after the clock was set. After it, every waiting job is due as its trigger says on the
     * wall clock as it is now:
     *
     * - A job whose time passed by more than its misfire threshold misfires once: it runs once or is skipped by its
     *   [Misfire][com.davils.kron.core.job.Misfire] policy, then continues from now; missed times are never caught up
     *   one by one. A time that passed by less runs at once.
     * - Jobs on absolute times, `once` at an instant and cron expressions, keep their times on the wall clock; a cron
     *   job never fires twice for a time it already fired at, even when the clock went back before it.
     * - Jobs on durations move with a [ClockDisruption.Jumped], and after any other disruption never wait longer than
     *   their delay or interval from now.
     * - [ClockDisruption.ZoneChanged] moves the cron jobs that follow the zone of the scheduler and the jobs scheduled
     *   later to the new zone.
     *
     * A job whose time moved emits [JobEvent.Rescheduled], a miss emits [JobEvent.Misfired] with the disruption as its
     * cause. Paused jobs keep their new time until they resume; runs that run are not touched and their overlap policy
     * still holds. A stopped scheduler ignores the call. It is safe to call from any thread and as often as changes are
     * observed; a call that changes nothing moves no job.
     *
     * @param disruption the change of time.
     * @since 2.1.0
     */
    public suspend fun reconcile(disruption: ClockDisruption): Unit = guard.withLock {
        if (stopped.load()) return@withLock
        context.telemetry.reconciled()
        if (disruption is ClockDisruption.ZoneChanged) context.rezone(disruption.zone)
        jobs.value.forEach { job -> job.reconcile(disruption) }
    }

    /**
     * Stops the scheduler: no job fires any more and [schedule] answers [ScheduleResult.Closed]; runs that run go on.
     *
     * @since 1.0.0
     */
    public fun stop() {
        stopped.store(true)
        context.stopLoops()
    }

    /**
     * Waits until every run that runs now has ended.
     *
     * @since 1.0.0
     */
    public suspend fun drain() {
        context.drainRuns()
    }

    /**
     * Stops the scheduler and cancels every run that still runs.
     *
     * @since 1.0.0
     */
    public fun close() {
        stop()
        context.cancelRuns()
    }

    /**
     * Returns [Health.Up], or a degraded health with [ReasonCode.ThresholdCrossed][com.davils.kollect.core.health.ReasonCode.ThresholdCrossed]
     * while a job failed [failureThreshold][SchedulerConfiguration.failureThreshold] runs in a row.
     *
     * @return the health.
     * @since 1.0.0
     */
    override suspend fun check(): Health = context.telemetry.health()

    /**
     * Returns the scheduler.
     *
     * @return the scheduler with the number of its jobs.
     * @since 1.0.0
     */
    override fun toString(): String = "Scheduler(jobs=${jobs.value.size}, stopped=${stopped.load()})"

    private fun refusalOf(id: JobId, reports: List<ValidationReport>): ScheduleResult? {
        val failed = reports.firstOrNull { report -> !report.isValid }
        val invalid = failed?.let { report -> ScheduleResult.Invalid(report) }
        val closed = ScheduleResult.Closed.takeIf { stopped.load() }
        val duplicate = ScheduleResult.Duplicate(id).takeIf { get(id) != null }
        val full = ScheduleResult.Full.takeIf { jobs.value.size >= configuration.maxJobs }
        return invalid ?: closed ?: duplicate ?: full
    }

    private fun removed(id: JobId) {
        mutableJobs.update { scheduled -> scheduled.filterNot { job -> job.id == id } }
    }
}
