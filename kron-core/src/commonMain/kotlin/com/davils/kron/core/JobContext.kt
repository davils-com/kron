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

import kotlin.time.Instant

/**
 * What the action of a job learns about the run it performs.
 *
 * @property id the job.
 * @property scheduledAt when the run was due.
 * @property firedAt when the run fired, at or after [scheduledAt].
 * @property lastRun the run before this one, or `null` for the first run since the job was scheduled.
 * @since 1.0.0
 */
public class JobContext internal constructor(
    public val id: JobId,
    public val scheduledAt: Instant,
    public val firedAt: Instant,
    public val lastRun: JobRun?,
) {
    /**
     * Returns the context.
     *
     * @return the context.
     * @since 1.0.0
     */
    override fun toString(): String = "JobContext($id, scheduledAt=$scheduledAt, firedAt=$firedAt)"
}
