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

package com.davils.kron.testing

import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.plusAssign
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant
import kotlin.time.TimeSource

/**
 * A clock that follows a monotonic time source, such as the virtual time of `kotlinx-coroutines-test`, so that a
 * scheduler under test sees its jobs come due as the test advances its time.
 *
 * The clock reads [start] when it is created and moves on with [timeSource] from then. [jump] sets it like a person or
 * a time service sets a wall clock, and stands in for a sleep of the machine, which moves the wall clock but not a
 * monotonic time source. It is safe to read and to set from any thread.
 *
 * @param timeSource the time source to follow, such as `testScheduler.timeSource`.
 * @property start the instant the clock shows when it is created; the system time by default.
 * @since 1.0.0
 */
@OptIn(ExperimentalAtomicApi::class)
public class VirtualClock(
    timeSource: TimeSource.WithComparableMarks,
    public val start: Instant = Clock.System.now(),
) : Clock {
    private val origin = timeSource.markNow()
    private val offset = AtomicLong(0L)

    /**
     * Returns [start] plus the time that passed on the time source since the clock was created and every [jump].
     *
     * @return the current instant.
     * @since 1.0.0
     */
    override fun now(): Instant = start + origin.elapsedNow() + offset.load().nanoseconds

    /**
     * Sets the clock by [by] without moving the time source, so that a scheduler waiting on the time source sees the
     * wall clock change under it, as after a sleep of the machine or a correction of the time.
     *
     * @param by how far to set the clock; negative to set it back.
     * @since 2.1.0
     */
    public fun jump(by: Duration) {
        offset += by.inWholeNanoseconds
    }

    /**
     * Returns the clock.
     *
     * @return the clock with its start.
     * @since 1.0.0
     */
    override fun toString(): String = "VirtualClock(start=$start)"
}
