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
 * Where a scheduled job stands, as [ScheduledJob.state] shows it.
 *
 * @since 1.0.0
 */
public sealed interface JobState {
    /**
     * The job waits for its next time.
     *
     * @property next when it fires next, before jitter.
     * @since 1.0.0
     */
    public class Waiting internal constructor(public val next: Instant) : JobState {
        /**
         * Tells whether [other] waits for the same time.
         *
         * @param other the object to compare with.
         * @return `true` if [other] is equal.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Waiting && next == other.next

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = next.hashCode()

        /**
         * Returns the state.
         *
         * @return the state, such as `Waiting(2026-01-01T00:00:00Z)`.
         * @since 1.0.0
         */
        override fun toString(): String = "Waiting($next)"
    }

    /**
     * At least one run of the job is running.
     *
     * @since 1.0.0
     */
    public object Running : JobState {
        /**
         * Returns the state.
         *
         * @return `Running`.
         * @since 1.0.0
         */
        override fun toString(): String = "Running"
    }

    /**
     * The job is paused and fires only when it is resumed or run now.
     *
     * @since 1.0.0
     */
    public object Paused : JobState {
        /**
         * Returns the state.
         *
         * @return `Paused`.
         * @since 1.0.0
         */
        override fun toString(): String = "Paused"
    }

    /**
     * The job will not fire again, such as a one-time job after its run.
     *
     * @since 1.0.0
     */
    public object Completed : JobState {
        /**
         * Returns the state.
         *
         * @return `Completed`.
         * @since 1.0.0
         */
        override fun toString(): String = "Completed"
    }

    /**
     * The job was cancelled.
     *
     * @since 1.0.0
     */
    public object Cancelled : JobState {
        /**
         * Returns the state.
         *
         * @return `Cancelled`.
         * @since 1.0.0
         */
        override fun toString(): String = "Cancelled"
    }
}
