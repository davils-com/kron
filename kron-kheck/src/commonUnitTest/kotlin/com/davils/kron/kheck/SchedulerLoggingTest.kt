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

package com.davils.kron.kheck

import com.davils.kheck.api.LogLevel
import com.davils.kheck.api.record.LogValue
import com.davils.kheck.testing.RecordingLogger
import com.davils.kron.core.JobId
import com.davils.kron.core.JobRecord
import com.davils.kron.core.ScheduleResult
import com.davils.kron.core.Scheduler
import com.davils.kron.core.scheduler
import com.davils.kron.core.trigger.every
import com.davils.kron.core.trigger.once
import com.davils.kron.testing.MemoryJobStore
import com.davils.kron.testing.VirtualClock
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val job: JobId = JobId("billing.nightly")
private val noon: Instant = Instant.parse("2026-11-11T12:00:00Z")

private fun TestScope.schedulerOf(store: MemoryJobStore = MemoryJobStore()): Scheduler = scheduler(backgroundScope) {
    clock = VirtualClock(testScheduler.timeSource, noon)
    timeSource = testScheduler.timeSource
    this.store = store
}

@OptIn(ExperimentalCoroutinesApi::class)
class SchedulerLoggingTest : FunSpec({
    context("records") {
        test("tell the life of a job at its levels") {
            runTest {
                val logger = RecordingLogger()
                val scheduler = schedulerOf()
                scheduler.logTo(logger, backgroundScope)

                val result = scheduler.schedule(job, every(1.seconds)) { delay(2.seconds) }
                advanceTimeBy(3.seconds)
                runCurrent()
                result.shouldBeInstanceOf<ScheduleResult.Scheduled>().job.cancel()
                runCurrent()

                logger.messages shouldContainAll listOf(
                    "scheduled a job",
                    "started a run of a job",
                    "skipped a run because the job is still running",
                    "a run of a job succeeded",
                    "cancelled a job",
                )
                logger.levels shouldContainAll listOf(LogLevel.Debug, LogLevel.Info)
                logger.events.forEach { event -> event.fields["job"] shouldBe LogValue.Text(job.value) }
            }
        }

        test("warn about a failed run with its cause and about a missed time") {
            runTest {
                val logger = RecordingLogger()
                val trigger = once(noon - 2.hours)
                val missed = JobRecord(job, trigger.fingerprint)
                val scheduler = schedulerOf(MemoryJobStore(listOf(missed)))
                scheduler.logTo(logger, backgroundScope)

                scheduler.schedule(job, trigger) { error("broken") }
                runCurrent()

                val warnings = logger.entries.filter { entry -> entry.level == LogLevel.Warn }
                warnings.map { entry -> entry.event.message } shouldBe
                    listOf("missed a run of a job", "a run of a job did not succeed")
                val failed = warnings.last().event
                failed.cause?.message shouldBe "broken"
                failed.fields["outcome"] shouldBe LogValue.Text("failed")
                logger.messages shouldContainAll listOf("a job will not fire again")
            }
        }

        test("warn about a run that timed out without a cause") {
            runTest {
                val logger = RecordingLogger()
                val scheduler = schedulerOf()
                scheduler.logTo(logger, backgroundScope)

                scheduler.schedule(job, once(1.seconds), { timeout = 1.seconds }) { delay(1.hours) }
                advanceTimeBy(3.seconds)
                runCurrent()

                val warning = logger.entries.single { entry -> entry.level == LogLevel.Warn }
                warning.event.cause shouldBe null
                warning.event.fields["outcome"] shouldBe LogValue.Text("timedout")
            }
        }
    }
})
