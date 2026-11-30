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

import com.davils.konfetti.core.Event
import com.davils.konfetti.core.TopicKey
import com.davils.kron.core.job.Misfire
import kotlin.time.Instant

/**
 * What a scheduler tells about its jobs, on [Scheduler.events] and on the topic [TOPIC] of a konfetti event bus.
 *
 * Events carry ids, times and runs; a failure of a run shows only its type in the `toString`.
 *
 * @property id the job.
 * @since 1.0.0
 */
public sealed class JobEvent(public val id: JobId) : Event {
    /**
     * The job was scheduled and waits for its first time.
     *
     * @property next when it fires first.
     * @since 1.0.0
     */
    public class Scheduled internal constructor(id: JobId, public val next: Instant) : JobEvent(id) {
        /**
         * Returns the event.
         *
         * @return the event.
         * @since 1.0.0
         */
        override fun toString(): String = "Scheduled($id, next=$next)"
    }

    /**
     * A run of the job started.
     *
     * @property scheduledAt when the run was due.
     * @since 1.0.0
     */
    public class Started internal constructor(id: JobId, public val scheduledAt: Instant) : JobEvent(id) {
        /**
         * Returns the event.
         *
         * @return the event.
         * @since 1.0.0
         */
        override fun toString(): String = "Started($id, scheduledAt=$scheduledAt)"
    }

    /**
     * A run of the job ended.
     *
     * @property run how it ended.
     * @since 1.0.0
     */
    public class Finished internal constructor(public val run: JobRun) : JobEvent(run.id) {
        /**
         * Returns the event.
         *
         * @return the event.
         * @since 1.0.0
         */
        override fun toString(): String = "Finished($run)"
    }

    /**
     * A run was skipped because the job was still running and its overlap is
     * [Overlap.Skip][com.davils.kron.core.job.Overlap.Skip].
     *
     * @property scheduledAt when the skipped run was due.
     * @since 1.0.0
     */
    public class Skipped internal constructor(id: JobId, public val scheduledAt: Instant) : JobEvent(id) {
        /**
         * Returns the event.
         *
         * @return the event.
         * @since 1.0.0
         */
        override fun toString(): String = "Skipped($id, scheduledAt=$scheduledAt)"
    }

    /**
     * The job missed its time by more than its misfire threshold.
     *
     * @property scheduledAt when the missed run was due.
     * @property policy what the job did about it.
     * @since 1.0.0
     */
    public class Misfired internal constructor(id: JobId, public val scheduledAt: Instant, public val policy: Misfire) :
        JobEvent(id) {
        /**
         * Returns the event.
         *
         * @return the event.
         * @since 1.0.0
         */
        override fun toString(): String = "Misfired($id, scheduledAt=$scheduledAt, policy=$policy)"
    }

    /**
     * The job will not fire again.
     *
     * @since 1.0.0
     */
    public class Completed internal constructor(id: JobId) : JobEvent(id) {
        /**
         * Returns the event.
         *
         * @return the event.
         * @since 1.0.0
         */
        override fun toString(): String = "Completed($id)"
    }

    /**
     * The job was cancelled.
     *
     * @since 1.0.0
     */
    public class Cancelled internal constructor(id: JobId) : JobEvent(id) {
        /**
         * Returns the event.
         *
         * @return the event.
         * @since 1.0.0
         */
        override fun toString(): String = "Cancelled($id)"
    }

    /**
     * The topic of the events of a scheduler.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The key of the topic `kron.jobs`, which a scheduler declares on its event bus if it is not declared yet.
         *
         * @since 1.0.0
         */
        public val TOPIC: TopicKey<JobEvent> = TopicKey("kron.jobs")
    }
}
