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

package com.davils.kron.core.trigger

import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.core.validation.nonNegative
import com.davils.kore.core.validation.positive
import com.davils.kron.core.cron.CronExpression
import kotlinx.datetime.TimeZone
import kotlin.time.Duration
import kotlin.time.Instant

private const val HASH_FACTOR: Int = 31

/**
 * When a job fires, built with [once], [every] and [cron].
 *
 * of a persistent job so that a changed trigger starts anew.
 * @since 1.0.0
 */
public sealed interface Trigger : Validatable {
    /**
     * A stable text that names the trigger, kept in the [JobRecord][com.davils.kron.core.JobRecord].
     *
     * @since 1.0.0
     */
    public val fingerprint: String

    /**
     * Fires once at a fixed instant; an instant in the past fires at once, or counts as missed.
     *
     * @property at the instant.
     * @since 1.0.0
     */
    public class Once internal constructor(public val at: Instant) : Trigger {
        override val fingerprint: String get() = "once:$at"

        /**
         * Accepts every instant.
         *
         * @receiver the scope that collects the violations.
         * @since 1.0.0
         */
        override fun ValidationScope.validate(): Unit = Unit

        /**
         * Tells whether [other] fires at the same instant.
         *
         * @param other the object to compare with.
         * @return `true` if [other] is equal.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Once && at == other.at

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = at.hashCode()

        /**
         * Returns the trigger.
         *
         * @return the trigger.
         * @since 1.0.0
         */
        override fun toString(): String = "Once($at)"
    }

    /**
     * Fires once, a delay after the job was scheduled.
     *
     * @property after the delay; zero or positive and finite.
     * @since 1.0.0
     */
    public class Delayed internal constructor(public val after: Duration) : Trigger {
        override val fingerprint: String get() = "delayed:$after"

        /**
         * Checks that the delay is zero or positive and finite.
         *
         * @receiver the scope that collects the violations.
         * @since 1.0.0
         */
        override fun ValidationScope.validate() {
            nonNegative(::after, after)
        }

        /**
         * Tells whether [other] fires after the same delay.
         *
         * @param other the object to compare with.
         * @return `true` if [other] is equal.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Delayed && after == other.after

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = after.hashCode()

        /**
         * Returns the trigger.
         *
         * @return the trigger.
         * @since 1.0.0
         */
        override fun toString(): String = "Delayed($after)"
    }

    /**
     * Fires again and again, an interval apart.
     *
     * @property interval the interval; positive and finite.
     * @property initialDelay the wait before the first run; zero or positive and finite.
     * @property mode whether the interval runs from start to start or from end to start.
     * @since 1.0.0
     */
    public class Every internal constructor(
        public val interval: Duration,
        public val initialDelay: Duration,
        public val mode: EveryMode,
    ) : Trigger {
        override val fingerprint: String get() = "every:$interval:$mode"

        /**
         * Checks that the interval is positive and the initial delay zero or positive, both finite.
         *
         * @receiver the scope that collects the violations.
         * @since 1.0.0
         */
        override fun ValidationScope.validate() {
            positive(::interval, interval)
            nonNegative(::initialDelay, initialDelay)
        }

        /**
         * Tells whether [other] fires with the same interval, delay and mode.
         *
         * @param other the object to compare with.
         * @return `true` if [other] is equal.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Every && interval == other.interval && initialDelay == other.initialDelay && mode == other.mode

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int {
            val timing = interval.hashCode() * HASH_FACTOR + initialDelay.hashCode()
            return timing * HASH_FACTOR + mode.hashCode()
        }

        /**
         * Returns the trigger.
         *
         * @return the trigger.
         * @since 1.0.0
         */
        override fun toString(): String = "Every($interval, initialDelay=$initialDelay, $mode)"
    }

    /**
     * Fires at the times a cron expression names, in a time zone.
     *
     * @property expression the expression.
     * @property zone the time zone the expression is read in, or `null` for the zone of the scheduler.
     * @since 1.0.0
     */
    public class Cron internal constructor(public val expression: CronExpression, public val zone: TimeZone?) :
        Trigger {
        override val fingerprint: String get() = "cron:${expression.text}@${zone?.id.orEmpty()}"

        /**
         * Accepts every expression, which was checked when it was parsed.
         *
         * @receiver the scope that collects the violations.
         * @since 1.0.0
         */
        override fun ValidationScope.validate(): Unit = Unit

        /**
         * Tells whether [other] has the same expression and zone.
         *
         * @param other the object to compare with.
         * @return `true` if [other] is equal.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Cron && expression == other.expression && zone == other.zone

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = expression.hashCode() * HASH_FACTOR + zone.hashCode()

        /**
         * Returns the trigger.
         *
         * @return the trigger with its expression escaped.
         * @since 1.0.0
         */
        override fun toString(): String = "Cron($expression, zone=${zone?.id.orEmpty()})"
    }
}
