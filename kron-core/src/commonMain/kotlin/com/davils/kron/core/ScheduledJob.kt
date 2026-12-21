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

import com.davils.kron.core.internal.JobRunner
import com.davils.kron.core.job.JobOptions
import com.davils.kron.core.trigger.Trigger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The handle of a job that a [Scheduler] holds.
 *
 * Thread safe.
 *
 * oldest.
 * @since 1.0.0
 */
public class ScheduledJob internal constructor(private val runner: JobRunner) {
    /**
     * The id of the job.
     *
     * @since 1.0.0
     */
    public val id: JobId get() = runner.id

    /**
     * When the job fires.
     *
     * @since 1.0.0
     */
    public val trigger: Trigger get() = runner.trigger

    /**
     * How the job runs.
     *
     * @since 1.0.0
     */
    public val options: JobOptions get() = runner.options

    /**
     * Where the job stands.
     *
     * @since 1.0.0
     */
    public val state: StateFlow<JobState> get() = runner.state

    /**
     * The runs of the job as they end; a collector that falls behind by more than 64 runs misses the.
     *
     * @since 1.0.0
     */
    public val runs: Flow<JobRun> get() = runner.runs

    /**
     * Pauses the job: it fires only when it is resumed or run now; a run that runs goes on.
     *
     * @since 1.0.0
     */
    public fun pause() {
        runner.pause()
    }

    /**
     * Resumes a paused job; a time it missed while paused is not caught up, the schedule continues from now.
     *
     * @since 1.0.0
     */
    public fun resume() {
        runner.resume()
    }

    /**
     * Runs the job once now, beside its schedule, under its overlap policy.
     *
     * @since 1.0.0
     */
    public fun runNow() {
        runner.runNow()
    }

    /**
     * Cancels the job: it fires no more, leaves the scheduler and its record leaves the store. A run that runs goes on
     * until the scheduler is closed.
     *
     * @since 1.0.0
     */
    public suspend fun cancel() {
        runner.cancel()
    }

    internal fun reconcile(disruption: ClockDisruption) {
        runner.reconcile(disruption)
    }

    /**
     * Returns the job.
     *
     * @return the job, such as `ScheduledJob(nightly, Every(1h, ...))`.
     * @since 1.0.0
     */
    override fun toString(): String = "ScheduledJob($id, $trigger)"
}
