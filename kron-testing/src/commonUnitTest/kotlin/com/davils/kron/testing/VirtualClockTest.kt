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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val start: Instant = Instant.parse("2026-11-11T12:00:00Z")

@OptIn(ExperimentalCoroutinesApi::class)
class VirtualClockTest : FunSpec({
    context("now") {
        test("starts at the given instant") {
            runTest {
                VirtualClock(testScheduler.timeSource, start).now() shouldBe start
            }
        }

        test("follows the virtual time of a test") {
            runTest {
                val clock = VirtualClock(testScheduler.timeSource, start)

                advanceTimeBy(3.minutes)

                clock.now() shouldBe start + 3.minutes
            }
        }

        test("counts from the moment it was created") {
            runTest {
                advanceTimeBy(5.seconds)
                val clock = VirtualClock(testScheduler.timeSource, start)

                advanceTimeBy(1.seconds)

                clock.now() shouldBe start + 1.seconds
            }
        }

        test("is set without moving its time source") {
            runTest {
                val clock = VirtualClock(testScheduler.timeSource, start)

                clock.jump(1.minutes)
                clock.jump((-1).minutes)
                clock.jump((-1).minutes)
                advanceTimeBy(1.seconds)

                clock.now() shouldBe start - 1.minutes + 1.seconds
            }
        }

        test("starts at the current time by default") {
            runTest {
                val before = Clock.System.now()

                VirtualClock(testScheduler.timeSource).start shouldBeGreaterThanOrEqualTo before
            }
        }

        test("names its start") {
            runTest {
                VirtualClock(testScheduler.timeSource, start).toString() shouldBe "VirtualClock(start=$start)"
            }
        }
    }
})
