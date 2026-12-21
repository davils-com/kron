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

import com.davils.kore.kheck.Logger
import com.davils.kore.kheck.debug
import com.davils.kore.kheck.info
import com.davils.kore.kheck.warn
import com.davils.kron.core.JobEvent
import com.davils.kron.core.JobOutcome

private const val JOB: String = "job"
private const val NEXT: String = "next"
private const val SCHEDULED_AT: String = "scheduled_at"
private const val POLICY: String = "policy"
private const val OUTCOME: String = "outcome"
private const val ELAPSED: String = "elapsed"
private const val PREVIOUS: String = "previous"
private const val CAUSE: String = "cause"
private const val NONE: String = "none"

internal class SchedulerLog(private val logger: Logger) {
    fun scheduled(event: JobEvent.Scheduled) {
        logger.debug {
            field(name = JOB, value = event.id.value)
            timestamp(name = NEXT, value = event.next)
            "scheduled a job"
        }
    }

    fun started(event: JobEvent.Started) {
        logger.debug {
            field(name = JOB, value = event.id.value)
            timestamp(name = SCHEDULED_AT, value = event.scheduledAt)
            "started a run of a job"
        }
    }

    fun skipped(event: JobEvent.Skipped) {
        logger.info {
            field(name = JOB, value = event.id.value)
            timestamp(name = SCHEDULED_AT, value = event.scheduledAt)
            "skipped a run because the job is still running"
        }
    }

    fun misfired(event: JobEvent.Misfired) {
        logger.warn {
            field(name = JOB, value = event.id.value)
            field(name = POLICY, value = event.policy.name.lowercase())
            event.cause?.let { cause -> field(name = CAUSE, value = cause.kind) }
            timestamp(name = SCHEDULED_AT, value = event.scheduledAt)
            "missed a run of a job"
        }
    }

    fun rescheduled(event: JobEvent.Rescheduled) {
        logger.info {
            field(name = JOB, value = event.id.value)
            field(name = CAUSE, value = event.cause.kind)
            timestamp(name = PREVIOUS, value = event.previous)
            event.next?.let { next -> timestamp(name = NEXT, value = next) } ?: field(name = NEXT, value = NONE)
            "moved the time of a job after a change of the clock"
        }
    }

    fun completed(event: JobEvent.Completed) {
        logger.debug {
            field(name = JOB, value = event.id.value)
            "a job will not fire again"
        }
    }

    fun cancelled(event: JobEvent.Cancelled) {
        logger.debug {
            field(name = JOB, value = event.id.value)
            "cancelled a job"
        }
    }

    fun finished(event: JobEvent.Finished) {
        val run = event.run
        if (run.outcome == JobOutcome.Succeeded) {
            logger.debug {
                field(name = JOB, value = run.id.value)
                duration(name = ELAPSED, value = run.duration)
                "a run of a job succeeded"
            }
            return
        }
        logger.warn {
            field(name = JOB, value = run.id.value)
            field(name = OUTCOME, value = run.outcome.name.lowercase())
            duration(name = ELAPSED, value = run.duration)
            run.failure?.let(::cause)
            "a run of a job did not succeed"
        }
    }
}
