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

package com.davils.kron.core.job

import com.davils.kontinuity.core.Stage
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.validation.nonNegative
import com.davils.kore.core.validation.positive
import kotlin.time.Duration

/**
 * How a job runs, as a [JobBuilder] configured it.
 *
 * @since 1.0.0
 */
@OptIn(DavilsInternal::class)
public class JobOptions internal constructor(builder: JobBuilder) : Validatable {
    /**
     * What happens when the job is due while it still runs.
     *
     * @since 1.0.0
     */
    public val overlap: Overlap = builder.overlap

    /**
     * What happens when the job missed its time.
     *
     * @since 1.0.0
     */
    public val misfire: Misfire = builder.misfire

    /**
     * How late a run may fire before it counts as missed.
     *
     * @since 1.0.0
     */
    public val misfireThreshold: Duration = builder.misfireThreshold

    /**
     * How long a run may take before it is cancelled.
     *
     * @since 1.0.0
     */
    public val timeout: Duration = builder.timeout

    /**
     * The most that each wait is lengthened by a random share.
     *
     * @since 1.0.0
     */
    public val jitter: Duration = builder.jitter

    /**
     * Whether the scheduler keeps the state of the job in its store.
     *
     * @since 1.0.0
     */
    public val isPersistent: Boolean = builder.isPersistent

    /**
     * The stages of kontinuity around every run, the outermost first.
     *
     * @since 1.0.0
     */
    public val stages: List<Stage> = builder.stages.immutableList()

    /**
     * Checks that the threshold is positive and finite, the timeout positive and the jitter zero or positive and
     * finite.
     *
     * @receiver the scope that collects the violations.
     * @since 1.0.0
     */
    override fun ValidationScope.validate() {
        positive(::misfireThreshold, misfireThreshold)
        if (!timeout.isPositive()) fail(::timeout, NOT_POSITIVE)
        nonNegative(::jitter, jitter)
    }

    /**
     * Returns the options.
     *
     * @return the options.
     * @since 1.0.0
     */
    override fun toString(): String =
        "JobOptions(overlap=$overlap, misfire=$misfire, timeout=$timeout, persistent=$isPersistent)"

    private companion object {
        const val NOT_POSITIVE: String = "must be a positive duration"
    }
}
