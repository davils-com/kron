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

import kotlinx.datetime.TimeZone
import kotlin.time.Duration

/**
 * A change of time that a scheduler cannot see on its own, told to it through [Scheduler.reconcile].
 *
 * A scheduler waits on a monotonic time source and reads the wall clock only when a job comes due, so it does not
 * notice when the machine sleeps, the wall clock is set or the zone of the system changes. Whoever observes such a
 * change, such as the power and clock notifications of the operating system, tells the scheduler with one of these
 * values. kron itself never watches the system.
 *
 * Every value is immutable and safe to share between threads.
 *
 * @since 2.1.0
 */
public sealed class ClockDisruption {
    internal abstract val kind: String

    /**
     * The machine slept and woke up again; the time it slept counts as time that passed.
     *
     * @property asleepFor how long the machine slept, if the observer knows it; for reports only.
     * @throws IllegalArgumentException if [asleepFor] is negative.
     * @since 2.1.0
     */
    public class Resumed(public val asleepFor: Duration? = null) : ClockDisruption() {
        override val kind: String get() = RESUMED

        init {
            require(asleepFor == null || !asleepFor.isNegative()) { NEGATIVE_SLEEP }
        }

        /**
         * Compares the disruption with [other].
         *
         * @param other the value to compare with.
         * @return `true` if [other] is a [Resumed] with the same [asleepFor].
         * @since 2.1.0
         */
        override fun equals(other: Any?): Boolean = other is Resumed && asleepFor == other.asleepFor

        /**
         * Returns the hash code of [asleepFor].
         *
         * @return the hash code.
         * @since 2.1.0
         */
        override fun hashCode(): Int = asleepFor.hashCode()

        /**
         * Returns the disruption.
         *
         * @return the disruption with how long the machine slept.
         * @since 2.1.0
         */
        override fun toString(): String = "Resumed(asleepFor=${asleepFor ?: UNKNOWN})"
    }

    /**
     * The wall clock was set by [delta] while no time passed, such as by a correction of the time service or by hand.
     *
     * Jobs on absolute times, `once` at an instant and cron expressions, keep their times on the wall clock. Jobs on
     * durations, delays and intervals, move by [delta] so that they wait as long as they would have.
     *
     * @property delta how far the wall clock moved; positive when it was set forward.
     * @since 2.1.0
     */
    public class Jumped(public val delta: Duration) : ClockDisruption() {
        override val kind: String get() = JUMPED

        /**
         * Compares the disruption with [other].
         *
         * @param other the value to compare with.
         * @return `true` if [other] is a [Jumped] with the same [delta].
         * @since 2.1.0
         */
        override fun equals(other: Any?): Boolean = other is Jumped && delta == other.delta

        /**
         * Returns the hash code of [delta].
         *
         * @return the hash code.
         * @since 2.1.0
         */
        override fun hashCode(): Int = delta.hashCode()

        /**
         * Returns the disruption.
         *
         * @return the disruption with how far the clock moved.
         * @since 2.1.0
         */
        override fun toString(): String = "Jumped(delta=$delta)"
    }

    /**
     * The zone of the system changed to [zone].
     *
     * The scheduler reads its zone from then on as [zone]: cron jobs without a zone of their own and jobs scheduled
     * later follow it, cron jobs with a zone of their own keep theirs.
     *
     * @property zone the new zone.
     * @since 2.1.0
     */
    public class ZoneChanged(public val zone: TimeZone) : ClockDisruption() {
        override val kind: String get() = ZONE_CHANGED

        /**
         * Compares the disruption with [other].
         *
         * @param other the value to compare with.
         * @return `true` if [other] is a [ZoneChanged] to the same [zone].
         * @since 2.1.0
         */
        override fun equals(other: Any?): Boolean = other is ZoneChanged && zone == other.zone

        /**
         * Returns the hash code of [zone].
         *
         * @return the hash code.
         * @since 2.1.0
         */
        override fun hashCode(): Int = zone.hashCode()

        /**
         * Returns the disruption.
         *
         * @return the disruption with the id of the new zone.
         * @since 2.1.0
         */
        override fun toString(): String = "ZoneChanged(${zone.id})"
    }

    /**
     * The time may have changed in a way the observer cannot tell, such as a gap it noticed without a cause.
     *
     * It is treated like [Resumed]: every job is checked against the wall clock as it is now.
     *
     * @since 2.1.0
     */
    public object Unknown : ClockDisruption() {
        override val kind: String get() = UNKNOWN

        /**
         * Returns the disruption.
         *
         * @return the name of the disruption.
         * @since 2.1.0
         */
        override fun toString(): String = "Unknown"
    }

    private companion object {
        const val RESUMED: String = "resumed"
        const val JUMPED: String = "jumped"
        const val ZONE_CHANGED: String = "zone_changed"
        const val UNKNOWN: String = "unknown"
        const val NEGATIVE_SLEEP: String = "The time a machine slept must not be negative"
    }
}
