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

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlin.time.Instant

/**
 * The state of a job that a [JobStore] keeps, so a job resumes its schedule after a restart.
 *
 * The [fingerprint] names the trigger the record was written for; a job whose trigger changed ignores the record and
 * starts anew.
 *
 * @property id the job.
 * @property fingerprint the [fingerprint][com.davils.kron.core.trigger.Trigger.fingerprint] of its trigger.
 * @property lastFiredAt when the job last fired, or `null` if it never did.
 * @property nextFireAt when the job fires next, or `null` if it will not fire again or does not know yet.
 * @property lastOutcome how the last run ended, or `null` if none ended yet.
 * @throws IllegalArgumentException if [fingerprint] is longer than [SchedulerLimits.MAX_FINGERPRINT_LENGTH].
 * @since 1.0.0
 */
public class JobRecord(
    public val id: JobId,
    public val fingerprint: String,
    public val lastFiredAt: Instant? = null,
    public val nextFireAt: Instant? = null,
    public val lastOutcome: JobOutcome? = null,
) {
    private val fields: List<Any?> get() = listOf(id, fingerprint, lastFiredAt, nextFireAt, lastOutcome)

    init {
        require(fingerprint.length <= SchedulerLimits.MAX_FINGERPRINT_LENGTH) { TOO_LONG }
    }

    /**
     * Tells whether [other] is a record with the same values.
     *
     * @param other the object to compare with.
     * @return `true` if [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is JobRecord && fields == other.fields

    /**
     * Returns a hash code consistent with [equals].
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the record with its fingerprint escaped.
     *
     * @return the record.
     * @since 1.0.0
     */
    @OptIn(DavilsInternal::class)
    override fun toString(): String =
        "JobRecord($id, ${SafeText.quoted(fingerprint)}, lastFiredAt=${shown(lastFiredAt)}, " +
            "nextFireAt=${shown(nextFireAt)}, lastOutcome=${shown(lastOutcome)})"

    internal fun fired(at: Instant, next: Instant?): JobRecord = with(lastFiredAt = at, nextFireAt = next)

    internal fun next(at: Instant?): JobRecord = with(lastFiredAt = lastFiredAt, nextFireAt = at)

    internal fun ended(outcome: JobOutcome): JobRecord = JobRecord(
        id = id,
        fingerprint = fingerprint,
        lastFiredAt = lastFiredAt,
        nextFireAt = nextFireAt,
        lastOutcome = outcome,
    )

    private fun with(lastFiredAt: Instant?, nextFireAt: Instant?): JobRecord = JobRecord(
        id = id,
        fingerprint = fingerprint,
        lastFiredAt = lastFiredAt,
        nextFireAt = nextFireAt,
        lastOutcome = lastOutcome,
    )

    private companion object {
        const val NONE: String = "none"
        const val TOO_LONG: String =
            "The fingerprint of a job record must not be longer than ${SchedulerLimits.MAX_FINGERPRINT_LENGTH}"

        fun shown(value: Any?): String = value?.toString() ?: NONE
    }
}
