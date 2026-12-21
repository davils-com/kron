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

import com.davils.kollect.core.Family
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.meter.Counter
import com.davils.kollect.core.meter.Gauge
import com.davils.kollect.core.meter.Timer
import com.davils.kron.core.JobOutcome
import kotlin.time.Duration

private const val SCHEDULER: String = "scheduler"
private const val OUTCOME: String = "outcome"

internal class SchedulerMeters(registry: MeterRegistry, private val name: String) {
    private val runs: Family<Counter> = runsOf(registry)
    private val durations: Family<Timer> = durationsOf(registry)
    private val skipped: Counter =
        counterOf(registry = registry, metric = "kron.scheduler.skipped", text = SKIPPED_TEXT)
    private val misfires: Counter =
        counterOf(registry = registry, metric = "kron.scheduler.misfires", text = MISFIRES_TEXT)
    private val rescheduled: Counter =
        counterOf(registry = registry, metric = "kron.scheduler.rescheduled", text = RESCHEDULED_TEXT)
    private val reconciliations: Counter =
        counterOf(registry = registry, metric = "kron.scheduler.reconciliations", text = RECONCILIATIONS_TEXT)
    private val rejectedEvents: Counter =
        counterOf(registry = registry, metric = "kron.scheduler.rejected_events", text = REJECTED_TEXT)
    private val jobs: Gauge =
        gaugeOf(registry = registry, metric = "kron.scheduler.jobs", text = JOBS_TEXT)
    private val running: Gauge =
        gaugeOf(registry = registry, metric = "kron.scheduler.running", text = RUNNING_TEXT)

    fun finished(outcome: JobOutcome, elapsed: Duration) {
        val label = outcome.name.lowercase()
        val counter = runs.with(name, label)
        counter.increment()
        val timer = durations.with(name, label)
        timer.record(elapsed)
    }

    fun skipped() {
        skipped.increment()
    }

    fun misfired() {
        misfires.increment()
    }

    fun rescheduled() {
        rescheduled.increment()
    }

    fun reconciled() {
        reconciliations.increment()
    }

    fun rejectedEvent() {
        rejectedEvents.increment()
    }

    fun counts(jobCount: Int, runningCount: Int) {
        jobs.set(jobCount.toDouble())
        running.set(runningCount.toDouble())
    }

    private fun counterOf(registry: MeterRegistry, metric: String, text: String): Counter {
        val registration = registry.counter(metric) {
            description = text
            labelKeys(SCHEDULER)
        }
        return registration.family.with(name)
    }

    private fun gaugeOf(registry: MeterRegistry, metric: String, text: String): Gauge {
        val registration = registry.gauge(metric) {
            description = text
            labelKeys(SCHEDULER)
        }
        return registration.family.with(name)
    }

    private fun runsOf(registry: MeterRegistry): Family<Counter> {
        val registration = registry.counter("kron.scheduler.runs") {
            description = "The runs of scheduled jobs, by how they ended."
            labelKeys(SCHEDULER, OUTCOME)
        }
        return registration.family
    }

    private fun durationsOf(registry: MeterRegistry): Family<Timer> {
        val registration = registry.timer("kron.scheduler.run.duration") {
            description = "How long the runs of scheduled jobs took, by how they ended."
            labelKeys(SCHEDULER, OUTCOME)
        }
        return registration.family
    }

    private companion object {
        const val SKIPPED_TEXT: String = "The runs of scheduled jobs that were skipped because the job still ran."
        const val MISFIRES_TEXT: String = "The times scheduled jobs missed their time."
        const val RESCHEDULED_TEXT: String = "The times of scheduled jobs that moved after a change of the clock."
        const val RECONCILIATIONS_TEXT: String = "The changes of the clock a scheduler was told about."
        const val REJECTED_TEXT: String = "The events of a scheduler that its event bus did not take."
        const val JOBS_TEXT: String = "The jobs a scheduler holds that will fire again."
        const val RUNNING_TEXT: String = "The runs of scheduled jobs that run now."
    }
}
