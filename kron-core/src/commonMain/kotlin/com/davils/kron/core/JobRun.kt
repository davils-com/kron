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

import kotlin.time.Duration
import kotlin.time.Instant

private const val HASH_FACTOR: Int = 31

/**
 * One finished run of a job.
 *
 * The `toString` shows the type of the [failure], never its message, which may carry input.
 *
 * @property id the job.
 * @property scheduledAt when the run was due.
 * @property startedAt when the run fired.
 * @property duration how long the action ran, measured by the monotonic time source of the scheduler.
 * @property outcome how the run ended.
 * @property failure what the action threw, for [JobOutcome.Failed] only.
 * @since 1.0.0
 */
public class JobRun(
    public val id: JobId,
    public val scheduledAt: Instant,
    public val startedAt: Instant,
    public val duration: Duration,
    public val outcome: JobOutcome,
    public val failure: Throwable? = null,
) {
    private val fields: List<Any> get() = listOf(id, scheduledAt, startedAt, duration, outcome)

    /**
     * Tells whether [other] is a run with the same values; failures are compared by identity.
     *
     * @param other the object to compare with.
     * @return `true` if [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is JobRun && fields == other.fields && failure === other.failure

    /**
     * Returns a hash code consistent with [equals].
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = HASH_FACTOR * fields.hashCode() + (failure?.hashCode() ?: 0)

    /**
     * Returns the run, with the type of the failure only.
     *
     * @return the run, such as `JobRun(nightly, Failed, 2s, failure=IllegalStateException)`.
     * @since 1.0.0
     */
    override fun toString(): String {
        val shownFailure = failure?.let { thrown -> ", failure=${thrown::class.simpleName.orEmpty()}" }.orEmpty()
        return "JobRun($id, $outcome, $duration, scheduledAt=$scheduledAt$shownFailure)"
    }
}
