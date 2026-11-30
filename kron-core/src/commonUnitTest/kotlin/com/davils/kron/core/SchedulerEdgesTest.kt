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

import com.davils.kron.core.fixture.Counter
import com.davils.kron.core.fixture.JOB_ID
import com.davils.kron.core.fixture.START
import com.davils.kron.core.fixture.expression
import com.davils.kron.core.fixture.passed
import com.davils.kron.core.fixture.scheduled
import com.davils.kron.core.fixture.schedulerOf
import com.davils.kron.core.fixture.settled
import com.davils.kron.core.job.JobBuilder
import com.davils.kron.core.job.Misfire
import com.davils.kron.core.trigger.Trigger
import com.davils.kron.core.trigger.cron
import com.davils.kron.core.trigger.every
import com.davils.kron.core.trigger.once
import com.davils.kron.testing.MemoryJobStore
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private suspend fun pausedPast(test: TestScope, trigger: Trigger): ScheduledJob {
    val job = test.schedulerOf().scheduled(trigger) { }
    test.settled()
    job.pause()
    test.passed(2.hours)
    job.resume()
    test.settled()
    return job
}

class SchedulerEdgesTest : FunSpec({
    context("resuming") {
        test("drops a one-time job whose time passed while it was paused") {
            runTest {
                pausedPast(this, once(1.hours)).state.value shouldBe JobState.Completed
                pausedPast(this, once(START + 1.hours)).state.value shouldBe JobState.Completed
            }
        }

        test("continues a cron job at its next time after a pause") {
            runTest {
                val job = pausedPast(this, cron(expression("0 * * * *"), TimeZone.UTC))

                job.state.value shouldBe JobState.Waiting(START + 3.hours)
            }
        }
    }

    context("misfires") {
        test("handle a missed one-time job as their policy says") {
            runTest {
                val trigger = once(START - 1.hours)
                val counter = Counter()

                schedulerOf().scheduled(trigger) { counter.enter() }
                settled()
                schedulerOf().schedule(JobId("skipped"), trigger, { misfire = Misfire.Skip }) { counter.enter() }
                settled()

                counter.runs shouldBe 1
            }
        }
    }

    context("stored state") {
        test("starts a known job that never fired at its first time") {
            runTest {
                val trigger = every(1.hours, initialDelay = 1.hours)
                val fresh = JobRecord(JOB_ID, trigger.fingerprint)

                val job = schedulerOf { store = MemoryJobStore(listOf(fresh)) }.scheduled(trigger) { }

                job.state.value shouldBe JobState.Waiting(START + 1.hours)
            }
        }

        test("keeps when a job fired and when it fires next") {
            runTest {
                val store = MemoryJobStore()
                schedulerOf { this.store = store }.scheduled(every(1.hours)) { }

                passed(1.seconds)

                val record = store.records.getValue(JOB_ID)
                record.lastFiredAt shouldBe START
                record.nextFireAt shouldBe START + 1.hours
                record.lastOutcome shouldBe JobOutcome.Succeeded
            }
        }
    }

    context("cancelling") {
        test("cancels a completed job and one that keeps no state") {
            runTest {
                val scheduler = schedulerOf()
                val completed = scheduler.scheduled(cron(expression("0 0 30 2 *"))) { }
                val volatile = scheduler
                    .schedule(JobId("volatile"), every(1.hours), { isPersistent = false }) { }
                    .shouldBeInstanceOf<ScheduleResult.Scheduled>()

                completed.cancel()
                volatile.job.cancel()

                scheduler.jobs.value shouldBe emptyList()
            }
        }
    }

    context("details") {
        test("describe jobs, options and the configuration") {
            runTest {
                val scheduler = schedulerOf()
                val job = scheduler.scheduled(every(1.hours)) { }

                job.trigger shouldBe every(1.hours)
                job.options.toString() shouldContain "Skip"
                job.toString() shouldContain JOB_ID.value
                scheduler.configuration.toString() shouldContain "parallelism"
                scheduler.isStopped shouldBe false
                scheduler.stop()
                scheduler.toString() shouldContain "stopped=true"
                JobBuilder.DEFAULT_MISFIRE_THRESHOLD shouldBe 1.minutes
            }
        }

        test("refuse options with every problem at once") {
            runTest {
                val result = schedulerOf().schedule(JOB_ID, every(1.hours), {
                    misfireThreshold = Duration.ZERO
                    jitter = (-1).seconds
                }) { }

                val invalid = result.shouldBeInstanceOf<ScheduleResult.Invalid>()
                invalid.report.errors.size shouldBe 2
            }
        }

        test("show the results of scheduling") {
            runTest {
                val scheduler = schedulerOf()
                val scheduled = scheduler.schedule(JOB_ID, every(1.hours)) { }
                val duplicate = scheduler.schedule(JOB_ID, every(1.hours)) { }
                val invalid = scheduler.schedule(JobId("other"), every(Duration.ZERO)) { }

                scheduled.toString() shouldBe "Scheduled($JOB_ID)"
                duplicate.toString() shouldBe "Duplicate($JOB_ID)"
                invalid.toString() shouldBe "Invalid(errors=1)"
                ScheduleResult.Full.toString() shouldBe "Full"
                ScheduleResult.Closed.toString() shouldBe "Closed"
            }
        }
    }
})
