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

package com.davils.kron.knot

import com.davils.knot.failure.FailureOrigin
import com.davils.knot.failure.failures
import com.davils.knot.shutdown.ShutdownRegistration
import com.davils.knot.shutdown.report.TaskOutcome
import com.davils.knot.shutdown.shutdown
import com.davils.knot.testing.RecordingFailureSink
import com.davils.kron.core.JobId
import com.davils.kron.core.Scheduler
import com.davils.kron.core.scheduler
import com.davils.kron.core.trigger.every
import com.davils.kron.core.trigger.once
import com.davils.kron.testing.VirtualClock
import io.kotest.core.spec.style.FunSpec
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

private fun TestScope.schedulerOf(): Scheduler = scheduler(backgroundScope) {
    clock = VirtualClock(testScheduler.timeSource, noon)
    timeSource = testScheduler.timeSource
}

@OptIn(ExperimentalCoroutinesApi::class)
class KnotBindingsTest : FunSpec({
    context("shutdown") {
        test("stops, drains and closes the scheduler") {
            runTest {
                val scheduler = schedulerOf()
                var isFinished = false
                scheduler.schedule(job, once(1.seconds)) {
                    delay(2.seconds)
                    isFinished = true
                }
                advanceTimeBy(1.seconds)
                runCurrent()

                val report = shutdown(backgroundScope) { scheduler(scheduler) }.initiate()

                isFinished shouldBe true
                scheduler.isStopped shouldBe true
                report.tasks.map { task -> task.name.value } shouldBe listOf("scheduler-drain", "scheduler-close")
                report.tasks.forEach { task -> task.outcome.shouldBeInstanceOf<TaskOutcome.Completed>() }
            }
        }

        test("joins a shutdown that runs already") {
            runTest {
                val scheduler = schedulerOf()
                val shutdown = shutdown(backgroundScope)

                val other = schedulerOf()
                shutdown.adopt(scheduler, name = "jobs").shouldBeInstanceOf<ShutdownRegistration.Registered>()
                shutdown.adopt(other).shouldBeInstanceOf<ShutdownRegistration.Registered>()
                val report = shutdown.initiate()

                scheduler.isStopped shouldBe true
                other.isStopped shouldBe true
                report.tasks.map { task -> task.name.value } shouldBe
                    listOf("jobs-drain", "scheduler-drain", "jobs-close", "scheduler-close")
            }
        }
    }

    context("failures") {
        test("reports a failed run with the job as its origin") {
            runTest {
                val sink = RecordingFailureSink()
                failures(backgroundScope) { sinks { sink("recording", sink) } }.use { handler ->
                    val scheduler = schedulerOf()
                    scheduler.reportFailures(handler, backgroundScope)
                    scheduler.schedule(job, every(1.hours)) { error("broken") }
                    scheduler.schedule(JobId("fine"), every(1.hours)) { }

                    runCurrent()
                    handler.drain()

                    val report = sink.awaitCount(1).single()
                    report.failure.origin shouldBe FailureOrigin.Job(job.value)
                    report.failure.cause.message shouldBe "broken"
                }
            }
        }
    }
})
