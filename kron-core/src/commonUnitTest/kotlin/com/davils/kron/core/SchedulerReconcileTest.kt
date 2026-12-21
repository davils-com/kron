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

import com.davils.kollect.core.meterRegistry
import com.davils.kron.core.fixture.Counter
import com.davils.kron.core.fixture.JOB_ID
import com.davils.kron.core.fixture.SCHEDULER
import com.davils.kron.core.fixture.START
import com.davils.kron.core.fixture.expression
import com.davils.kron.core.fixture.passed
import com.davils.kron.core.fixture.plantOf
import com.davils.kron.core.fixture.scheduled
import com.davils.kron.core.fixture.settled
import com.davils.kron.core.fixture.sum
import com.davils.kron.core.job.Misfire
import com.davils.kron.core.trigger.EveryMode
import com.davils.kron.core.trigger.cron
import com.davils.kron.core.trigger.every
import com.davils.kron.core.trigger.once
import com.davils.kron.testing.MemoryJobStore
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val OTHER: String = "test.other"
private const val LATER: String = "test.later"
private const val EVERY_MINUTE: String = "* * * * *"
private const val FIVE_PAST: String = "5 * * * *"
private const val THREE_PM: String = "0 15 * * *"
private const val RECONCILIATIONS: String = "kron.scheduler.reconciliations"
private const val ZONE_HOURS: Int = 2

private val plusTwo: TimeZone = UtcOffset(hours = ZONE_HOURS).asTimeZone()
private val fiveSeconds: Duration = 5.seconds
private val tenSeconds: Duration = 10.seconds
private val halfMinute: Duration = 30.seconds
private val beforeTheMinute: Duration = 55.seconds
private val minuteAndTen: Duration = 70.seconds
private val minuteAndHalf: Duration = 90.seconds
private val setBackWait: Duration = 145.seconds
private val fiveMinutes: Duration = 5.minutes
private val eightMinutes: Duration = 8.minutes
private val tenMinutes: Duration = 10.minutes
private val fifteenMinutes: Duration = 15.minutes
private val halfHour: Duration = 30.minutes
private val hourAndTen: Duration = 70.minutes
private val sixPast: Instant = START + 6.minutes
private val fivePast: Instant = START + 5.minutes
private val fivePastEarlier: Instant = fivePast - 1.hours
private val tenPastLater: Instant = START + hourAndTen
private val elevenPastEarlier: Instant = START + 11.minutes - 1.hours
private val halfPast: Instant = START + halfHour
private val onePm: Instant = START + 1.hours
private val threePm: Instant = START + 3.hours

class SchedulerReconcileTest : FunSpec({
    context("without being told") {
        test("a cron job waits for its wall time when the clock went back") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(cron(expression(EVERY_MINUTE))) { counter.counted() }

                passed(tenSeconds)
                plant.clock.jump(-halfMinute)
                passed(beforeTheMinute)
                counter.runs shouldBe 0
                passed(halfMinute)

                counter.runs shouldBe 1
            }
        }

        test("a job at an instant waits for its wall time when the clock went back") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(once(START + 1.minutes)) { counter.counted() }

                plant.clock.jump((-1).minutes)
                passed(1.minutes)
                counter.runs shouldBe 0
                passed(1.minutes)

                counter.runs shouldBe 1
            }
        }

        test("an interval job keeps its monotonic time when the clock went back") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(every(tenMinutes, initialDelay = tenMinutes)) { counter.counted() }
                settled()

                plant.clock.jump((-1).hours)
                passed(tenMinutes)

                counter.runs shouldBe 1
            }
        }
    }

    context("after a sleep") {
        test("a long sleep misfires once and runs once by default") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(cron(expression(EVERY_MINUTE))) { counter.counted() }
                settled()

                plant.clock.jump(fiveMinutes)
                plant.scheduler.reconcile(ClockDisruption.Resumed(fiveMinutes))
                settled()

                counter.runs shouldBe 1
                val misfire = plant.eventsOf<JobEvent.Misfired>().single()
                misfire.scheduledAt shouldBe START + 1.minutes
                misfire.policy shouldBe Misfire.RunOnce
                misfire.cause shouldBe ClockDisruption.Resumed(fiveMinutes)
                plant.stateOf() shouldBe JobState.Waiting(sixPast)
                passed(1.minutes)
                counter.runs shouldBe 2
            }
        }

        test("a long sleep is skipped when the job says so") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(cron(expression(EVERY_MINUTE)), { misfire = Misfire.Skip }) {
                    counter.counted()
                }

                plant.clock.jump(fiveMinutes)
                plant.scheduler.reconcile(ClockDisruption.Resumed())
                settled()

                counter.runs shouldBe 0
                plant.eventsOf<JobEvent.Misfired>().single().policy shouldBe Misfire.Skip
            }
        }

        test("a short sleep runs the job at once without a misfire") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(cron(expression(EVERY_MINUTE))) { counter.counted() }

                plant.clock.jump(minuteAndTen)
                plant.scheduler.reconcile(ClockDisruption.Unknown)
                settled()

                counter.runs shouldBe 1
                plant.eventsOf<JobEvent.Misfired>().shouldBeEmpty()
                plant.eventsOf<JobEvent.Started>().single().scheduledAt shouldBe START + 1.minutes
            }
        }

        test("an interval job that slept past its time misfires once") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(every(tenMinutes, initialDelay = tenMinutes)) { counter.counted() }

                plant.clock.jump(halfHour)
                plant.scheduler.reconcile(ClockDisruption.Resumed(halfHour))
                settled()

                counter.runs shouldBe 1
                plant.eventsOf<JobEvent.Misfired>() shouldHaveSize 1
            }
        }
    }

    context("after the clock was set") {
        test("a cron job never fires twice for a time it fired at") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(cron(expression(EVERY_MINUTE))) { counter.counted() }
                passed(1.minutes)
                counter.runs shouldBe 1

                plant.clock.jump(-minuteAndHalf)
                plant.scheduler.reconcile(ClockDisruption.Jumped(-minuteAndHalf))
                passed(setBackWait)
                counter.runs shouldBe 1
                passed(fiveSeconds)

                counter.runs shouldBe 2
                plant.eventsOf<JobEvent.Rescheduled>().shouldBeEmpty()
            }
        }

        test("a cron job that never fired takes an earlier time the clock went back to") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(cron(expression(FIVE_PAST))) { counter.counted() }

                plant.clock.jump(-hourAndTen)
                plant.scheduler.reconcile(ClockDisruption.Jumped(-hourAndTen))
                settled()

                val moved = plant.eventsOf<JobEvent.Rescheduled>().single()
                moved.previous shouldBe fivePast
                moved.next shouldBe fivePastEarlier
                moved.cause shouldBe ClockDisruption.Jumped(-hourAndTen)
                passed(fifteenMinutes)
                counter.runs shouldBe 1
            }
        }

        test("an interval job moves with a clock set forward instead of misfiring") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(every(tenMinutes, initialDelay = tenMinutes)) { counter.counted() }
                passed(1.minutes)

                plant.clock.jump(1.hours)
                plant.scheduler.reconcile(ClockDisruption.Jumped(1.hours))
                passed(eightMinutes)
                counter.runs shouldBe 0
                passed(1.minutes)

                counter.runs shouldBe 1
                plant.eventsOf<JobEvent.Misfired>().shouldBeEmpty()
                plant.eventsOf<JobEvent.Rescheduled>().single().next shouldBe tenPastLater
            }
        }

        test("a delayed job never waits longer than its delay after an unknown change") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(once(tenMinutes)) { counter.counted() }
                passed(1.minutes)

                plant.clock.jump((-1).hours)
                plant.scheduler.reconcile(ClockDisruption.Unknown)
                passed(tenMinutes)

                counter.runs shouldBe 1
                plant.eventsOf<JobEvent.Rescheduled>().single().next shouldBe elevenPastEarlier
            }
        }

        test("an interval job never waits longer than its interval after an unknown change") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(every(tenMinutes, mode = EveryMode.FixedDelay)) { counter.counted() }
                settled()
                counter.runs shouldBe 1

                plant.clock.jump((-1).hours)
                plant.scheduler.reconcile(ClockDisruption.Unknown)
                passed(tenMinutes)

                counter.runs shouldBe 2
            }
        }

        test("an interval job before its first run never waits longer than its initial delay") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(every(1.hours, initialDelay = tenMinutes)) { counter.counted() }
                settled()

                plant.clock.jump((-1).hours)
                plant.scheduler.reconcile(ClockDisruption.Unknown)
                passed(tenMinutes)

                counter.runs shouldBe 1
            }
        }

        test("a job at an instant keeps it") {
            runTest {
                val plant = plantOf()
                plant.scheduler.scheduled(once(halfPast)) { }

                plant.clock.jump(-tenMinutes)
                plant.scheduler.reconcile(ClockDisruption.Jumped(-tenMinutes))
                settled()

                plant.eventsOf<JobEvent.Rescheduled>().shouldBeEmpty()
                plant.stateOf() shouldBe JobState.Waiting(halfPast)
            }
        }
    }

    context("a new zone") {
        test("moves the cron jobs that follow the scheduler and the jobs scheduled later") {
            runTest {
                val plant = plantOf()
                plant.scheduler.scheduled(cron(expression(THREE_PM))) { }
                plant.scheduler.schedule(JobId(OTHER), cron(expression(THREE_PM), TimeZone.UTC)) { }

                plant.scheduler.reconcile(ClockDisruption.ZoneChanged(plusTwo))
                settled()
                plant.scheduler.schedule(JobId(LATER), cron(expression(THREE_PM))) { }

                plant.scheduler.zone shouldBe plusTwo
                plant.eventsOf<JobEvent.Rescheduled>().single().next shouldBe onePm
                plant.stateOf(JobId(OTHER)) shouldBe JobState.Waiting(threePm)
                plant.stateOf(JobId(LATER)) shouldBe JobState.Waiting(onePm)
            }
        }

        test("leaves jobs without a zone alone and runs a due cron job at once") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(cron(expression(EVERY_MINUTE))) { counter.counted() }
                plant.scheduler.schedule(JobId(OTHER), every(1.hours, initialDelay = 1.hours)) { }

                plant.clock.jump(1.minutes)
                plant.scheduler.reconcile(ClockDisruption.ZoneChanged(plusTwo))
                settled()

                counter.runs shouldBe 1
                plant.eventsOf<JobEvent.Rescheduled>().shouldBeEmpty()
            }
        }
    }

    context("the scheduler") {
        test("keeps the new time of a paused job until it resumes") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                val job = plant.scheduler.scheduled(cron(expression(EVERY_MINUTE))) { counter.counted() }
                job.pause()
                settled()

                plant.clock.jump(fiveMinutes)
                plant.scheduler.reconcile(ClockDisruption.Resumed())
                settled()
                counter.runs shouldBe 0
                job.resume()
                settled()

                counter.runs shouldBe 0
                job.state.value shouldBe JobState.Waiting(sixPast)
            }
        }

        test("stores the new time of a persistent job") {
            runTest {
                val store = MemoryJobStore()
                val plant = plantOf { this.store = store }
                plant.scheduler.scheduled(cron(expression(FIVE_PAST))) { }

                plant.clock.jump(-hourAndTen)
                plant.scheduler.reconcile(ClockDisruption.Jumped(-hourAndTen))
                settled()

                store.load(JOB_ID).shouldNotBeNull().nextFireAt shouldBe fivePastEarlier
            }
        }

        test("counts what it was told and what moved") {
            runTest {
                val registry = meterRegistry()
                val plant = plantOf { meters = registry }
                plant.scheduler.scheduled(cron(expression(FIVE_PAST))) { }

                plant.clock.jump(-hourAndTen)
                plant.scheduler.reconcile(ClockDisruption.Jumped(-hourAndTen))
                plant.scheduler.reconcile(ClockDisruption.Unknown)
                settled()

                registry.sum(RECONCILIATIONS, SCHEDULER) shouldBe 2.0
                registry.sum("kron.scheduler.rescheduled", SCHEDULER) shouldBe 1.0
            }
        }

        test("ignores what it is told once it stopped") {
            runTest {
                val registry = meterRegistry()
                val plant = plantOf { meters = registry }
                plant.scheduler.stop()

                plant.scheduler.reconcile(ClockDisruption.ZoneChanged(plusTwo))

                registry.sum(RECONCILIATIONS, SCHEDULER) shouldBe 0.0
                plant.scheduler.zone shouldBe TimeZone.UTC
            }
        }

        test("leaves running jobs alone") {
            runTest {
                val counter = Counter()
                val plant = plantOf()
                plant.scheduler.scheduled(every(1.minutes)) { counter.counted(halfMinute) }
                settled()

                plant.scheduler.reconcile(ClockDisruption.Unknown)
                passed(halfMinute)

                counter.runs shouldBe 1
                counter.maxConcurrent shouldBe 1
                val finished = plant.eventsOf<JobEvent.Finished>().single()
                finished.run.outcome shouldBe JobOutcome.Succeeded
            }
        }
    }
})
