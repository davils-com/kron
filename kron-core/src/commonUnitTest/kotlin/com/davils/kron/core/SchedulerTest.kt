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

import com.davils.kollect.core.health.Health
import com.davils.kollect.core.health.ReasonCode
import com.davils.kollect.core.meterRegistry
import com.davils.kontinuity.testing.CountingStage
import com.davils.kore.core.random.Entropy
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kron.core.fixture.Counter
import com.davils.kron.core.fixture.GatedStore
import com.davils.kron.core.fixture.JOB_ID
import com.davils.kron.core.fixture.SCHEDULER
import com.davils.kron.core.fixture.START
import com.davils.kron.core.fixture.expression
import com.davils.kron.core.fixture.passed
import com.davils.kron.core.fixture.scheduled
import com.davils.kron.core.fixture.schedulerOf
import com.davils.kron.core.fixture.settled
import com.davils.kron.core.fixture.sum
import com.davils.kron.core.job.Misfire
import com.davils.kron.core.job.Overlap
import com.davils.kron.core.trigger.EveryMode
import com.davils.kron.core.trigger.cron
import com.davils.kron.core.trigger.every
import com.davils.kron.core.trigger.once
import com.davils.kron.testing.MemoryJobStore
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.maps.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val BROKEN: String = "broken"
private const val FAILURE_THRESHOLD: Int = 3
private const val EXPECTED_RUNS: Int = 4
private const val THREE_RUNS: Int = 3

private val tenSeconds: Duration = 10.seconds
private val longRun: Duration = 5.seconds
private val slowRun: Duration = 3.seconds
private val shortRun: Duration = 2.seconds
private val overlapSpan: Duration = 5.seconds
private val fixedDelaySpan: Duration = 31.seconds

private suspend fun degradesAndRecovers(test: TestScope) {
    with(test) {
        var isBroken = true
        val scheduler = schedulerOf { failureThreshold = FAILURE_THRESHOLD }
        scheduler.scheduled(every(1.seconds)) { check(!isBroken) { BROKEN } }

        passed(1.seconds)
        scheduler.check() shouldBe Health.Up
        passed(1.seconds)
        scheduler.check() shouldBe Health.degraded(ReasonCode.ThresholdCrossed)
        scheduler.failingJobs shouldContainExactly mapOf(JOB_ID to FAILURE_THRESHOLD)
        isBroken = false
        passed(1.seconds)

        scheduler.check() shouldBe Health.Up
        scheduler.failingJobs shouldBe emptyMap()
    }
}

class SchedulerTest : FunSpec({
    context("one-time jobs") {
        test("run once at their time and complete") {
            runTest {
                val counter = Counter()
                val job = schedulerOf().scheduled(once(START + 1.minutes)) { counter.counted() }

                passed(2.minutes)

                counter.runs shouldBe 1
                job.state.value shouldBe JobState.Completed
            }
        }

        test("run after their delay") {
            runTest {
                val counter = Counter()
                schedulerOf().scheduled(once(30.seconds)) { counter.counted() }

                passed(29.seconds)
                counter.runs shouldBe 0
                passed(1.seconds)

                counter.runs shouldBe 1
            }
        }
    }

    context("repeating jobs") {
        test("run at a fixed rate") {
            runTest {
                val counter = Counter()
                schedulerOf().scheduled(every(tenSeconds)) { counter.counted() }

                passed(35.seconds)

                counter.runs shouldBe EXPECTED_RUNS
            }
        }

        test("wait for a run before the delay of a fixed delay starts") {
            runTest {
                val counter = Counter()
                schedulerOf().scheduled(every(tenSeconds, mode = EveryMode.FixedDelay)) { counter.counted(longRun) }

                passed(fixedDelaySpan)

                counter.runs shouldBe THREE_RUNS
            }
        }

        test("run on the times of a cron expression") {
            runTest {
                val counter = Counter()
                schedulerOf().scheduled(cron(expression("* * * * *"))) { counter.counted() }

                passed(3.minutes)

                counter.runs shouldBe THREE_RUNS
            }
        }
    }

    context("overlap") {
        test("skips a time while the previous run is still going") {
            runTest {
                val registry = meterRegistry()
                val counter = Counter()
                val scheduler = schedulerOf { meters = registry }
                scheduler.scheduled(every(1.seconds)) { counter.counted(slowRun) }

                passed(overlapSpan)

                counter.maxConcurrent shouldBe 1
                registry.sum("kron.scheduler.skipped", SCHEDULER) shouldBeGreaterThan 0.0
            }
        }

        test("queues runs one after another") {
            runTest {
                val counter = Counter()
                schedulerOf().scheduled(every(1.seconds), { overlap = Overlap.Queue }) { counter.counted(shortRun) }

                passed(overlapSpan)

                counter.maxConcurrent shouldBe 1
                counter.runs shouldBe THREE_RUNS
            }
        }

        test("runs concurrently up to the parallelism of the scheduler") {
            runTest {
                val counter = Counter()
                val other = Counter()
                val wide = schedulerOf()
                val narrow = schedulerOf { parallelism = 1 }

                wide.scheduled(every(1.seconds), { overlap = Overlap.Concurrent }) { counter.counted(slowRun) }
                narrow.scheduled(every(1.seconds), { overlap = Overlap.Concurrent }) { other.counted(slowRun) }
                passed(overlapSpan)

                counter.maxConcurrent shouldBeGreaterThan 1
                other.maxConcurrent shouldBe 1
            }
        }
    }

    context("outcomes") {
        test("end a failing run as failed without stopping the job") {
            runTest {
                val job = schedulerOf().scheduled(every(1.seconds)) { error(BROKEN) }
                val first = backgroundScope.launch { job.runs.first().outcome shouldBe JobOutcome.Failed }

                passed(1.seconds)

                first.isCompleted shouldBe true
                job.state.value.shouldBeInstanceOf<JobState.Waiting>()
            }
        }

        test("end a run that takes too long") {
            runTest {
                val outcomes = mutableListOf<JobOutcome>()
                val job = schedulerOf().scheduled(once(1.seconds), { timeout = 1.seconds }) { delay(1.hours) }
                backgroundScope.launch { job.runs.collect { run -> outcomes += run.outcome } }
                settled()

                passed(3.seconds)

                outcomes shouldBe listOf(JobOutcome.TimedOut)
            }
        }

        test("run a job through its resilience stages") {
            runTest {
                val stage = CountingStage()
                schedulerOf().scheduled(once(1.seconds), { stages(stage) }) { }

                passed(1.seconds)

                stage.calls shouldBe 1
            }
        }

        test("hand each run the previous one") {
            runTest {
                val previous = mutableListOf<JobRun?>()
                schedulerOf().scheduled(every(tenSeconds)) { previous += lastRun }

                passed(11.seconds)

                previous.first() shouldBe null
                previous.last()?.outcome shouldBe JobOutcome.Succeeded
            }
        }
    }

    context("health") {
        test("degrades while a job keeps failing and recovers with its next success") {
            runTest {
                degradesAndRecovers(this)
            }
        }
    }

    context("control") {
        test("pauses and resumes a job") {
            runTest {
                val counter = Counter()
                val job = schedulerOf().scheduled(every(tenSeconds, initialDelay = tenSeconds)) { counter.counted() }
                settled()

                job.pause()
                passed(1.minutes)
                job.state.value shouldBe JobState.Paused
                job.resume()
                passed(tenSeconds)

                counter.runs shouldBe 1
            }
        }

        test("resumes at the planned time when it has not passed yet") {
            runTest {
                val counter = Counter()
                val job = schedulerOf().scheduled(every(tenSeconds, initialDelay = tenSeconds)) { counter.counted() }
                settled()

                job.pause()
                settled()
                job.resume()
                passed(tenSeconds)

                counter.runs shouldBe 1
            }
        }

        test("runs a job now without changing its plan") {
            runTest {
                val counter = Counter()
                val job = schedulerOf().scheduled(every(1.hours, initialDelay = 1.hours)) { counter.counted() }
                settled()

                job.runNow()
                settled()

                counter.runs shouldBe 1
                job.state.value shouldBe JobState.Waiting(START + 1.hours)
            }
        }

        test("cancels a job and forgets it") {
            runTest {
                val store = MemoryJobStore()
                val scheduler = schedulerOf { this.store = store }
                val job = scheduler.scheduled(every(1.hours)) { }
                settled()

                job.cancel()

                job.state.value shouldBe JobState.Cancelled
                scheduler[JOB_ID] shouldBe null
                store.records shouldBe emptyMap()
            }
        }

        test("never writes the record of a cancelled job back") {
            runTest {
                val store = GatedStore()
                val scheduler = schedulerOf { this.store = store }
                val job = scheduler.scheduled(every(1.hours)) { }
                settled()

                val cancelling = launch { job.cancel() }
                settled()
                store.gate.complete(Unit)
                settled()
                cancelling.join()

                store.records shouldBe emptyMap()
            }
        }

        test("adds a random delay up to the jitter") {
            runTest {
                val counter = Counter()
                val almostWhole = Entropy { -1L }
                val scheduler = schedulerOf { entropy = almostWhole }
                scheduler.scheduled(once(1.seconds), { jitter = 2.seconds }) { counter.counted() }

                passed(2.seconds)
                counter.runs shouldBe 0
                passed(1.seconds)

                counter.runs shouldBe 1
            }
        }
    }

    context("persistence") {
        test("does not run a one-time job again that already ran") {
            runTest {
                val store = MemoryJobStore()
                val counter = Counter()
                schedulerOf { this.store = store }.scheduled(once(START + 1.seconds)) { counter.counted() }
                passed(2.seconds)

                val again = schedulerOf { this.store = store }.scheduled(once(START + 1.seconds)) { counter.counted() }
                passed(2.seconds)

                counter.runs shouldBe 1
                again.state.value shouldBe JobState.Completed
                store.records.getValue(JOB_ID).lastOutcome shouldBe JobOutcome.Succeeded
            }
        }

        test("runs a missed time once when the policy asks for it") {
            runTest {
                val registry = meterRegistry()
                val trigger = every(1.hours)
                val missed = JobRecord(JOB_ID, trigger.fingerprint, nextFireAt = START - 2.hours)
                val counter = Counter()
                val scheduler = schedulerOf {
                    store = MemoryJobStore(listOf(missed))
                    meters = registry
                }

                val job = scheduler.scheduled(trigger) { counter.counted() }
                settled()

                counter.runs shouldBe 1
                job.state.value shouldBe JobState.Waiting(START + 1.hours)
                registry.sum("kron.scheduler.misfires", SCHEDULER) shouldBe 1.0
            }
        }

        test("skips a missed time when the policy says so") {
            runTest {
                val trigger = every(1.hours)
                val missed = JobRecord(JOB_ID, trigger.fingerprint, nextFireAt = START - 2.hours)
                val counter = Counter()

                schedulerOf { store = MemoryJobStore(listOf(missed)) }
                    .scheduled(trigger, { misfire = Misfire.Skip }) { counter.counted() }
                settled()

                counter.runs shouldBe 0
            }
        }

        test("ignores the state of a trigger that changed") {
            runTest {
                val stale = JobRecord(JOB_ID, "every:2h:FixedRate", nextFireAt = START + 5.hours)
                val job = schedulerOf { store = MemoryJobStore(listOf(stale)) }
                    .scheduled(every(1.hours, initialDelay = 1.hours)) { }

                job.state.value shouldBe JobState.Waiting(START + 1.hours)
            }
        }

        test("keeps nothing for a job that is not persistent") {
            runTest {
                val store = MemoryJobStore()
                schedulerOf { this.store = store }.scheduled(once(1.seconds), { isPersistent = false }) { }

                passed(1.seconds)

                store.records shouldBe emptyMap()
            }
        }
    }

    context("scheduling") {
        test("refuses a job that is already scheduled") {
            runTest {
                val scheduler = schedulerOf()
                scheduler.scheduled(every(1.hours)) { }

                val result = scheduler.schedule(JOB_ID, every(1.hours)) { }

                result.shouldBeInstanceOf<ScheduleResult.Duplicate>().id shouldBe JOB_ID
            }
        }

        test("refuses invalid options and triggers") {
            runTest {
                val scheduler = schedulerOf()

                val options = scheduler.schedule(JOB_ID, every(1.hours), { timeout = Duration.ZERO }) { }
                val trigger = scheduler.schedule(JOB_ID, every(Duration.ZERO)) { }

                val invalid = options.shouldBeInstanceOf<ScheduleResult.Invalid>()
                invalid.report.errors.size shouldBe 1
                trigger.shouldBeInstanceOf<ScheduleResult.Invalid>()
            }
        }

        test("refuses new jobs once it stopped") {
            runTest {
                val scheduler = schedulerOf()
                scheduler.stop()

                scheduler.schedule(JOB_ID, every(1.hours)) { } shouldBe ScheduleResult.Closed
                scheduler.isStopped shouldBe true
            }
        }

        test("refuses a job beyond its limit") {
            runTest {
                val scheduler = schedulerOf { maxJobs = 1 }
                scheduler.scheduled(every(1.hours)) { }

                scheduler.schedule(JobId("other"), every(1.hours)) { } shouldBe ScheduleResult.Full
            }
        }

        test("starts with the defaults") {
            runTest {
                val scheduler = scheduler(backgroundScope)

                scheduler.configuration.name shouldBe SchedulerBuilder.DEFAULT_NAME
                scheduler.configuration.parallelism shouldBe SchedulerBuilder.DEFAULT_PARALLELISM
                scheduler.close()
            }
        }

        test("refuses an invalid configuration") {
            runTest {
                shouldThrow<ValidationException> {
                    schedulerOf {
                        name = "Not A Name"
                        parallelism = 0
                        failureThreshold = 0
                    }
                }.report.errors.size shouldBe THREE_RUNS
            }
        }

        test("completes a cron job whose expression has no further time") {
            runTest {
                val job = schedulerOf().scheduled(cron(expression("0 0 30 2 *"))) { }

                job.state.value shouldBe JobState.Completed
            }
        }
    }

    context("stopping") {
        test("lets running jobs finish when it drains and ends them when it closes") {
            runTest {
                val counter = Counter()
                val scheduler = schedulerOf()
                scheduler.scheduled(every(1.hours)) { counter.counted(1.seconds) }
                settled()

                val drained = backgroundScope.launch { scheduler.drain() }
                passed(1.seconds)
                scheduler.close()

                drained.isCompleted shouldBe true
                counter.maxConcurrent shouldBe 1
            }
        }
    }
})
