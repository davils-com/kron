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
import com.davils.kollect.core.trace.SpanOutcome
import com.davils.konfetti.testing.EventRecorder
import com.davils.konfetti.testing.testEventBus
import com.davils.kron.core.fixture.RecordingTracer
import com.davils.kron.core.fixture.SCHEDULER
import com.davils.kron.core.fixture.gaugeValue
import com.davils.kron.core.fixture.passed
import com.davils.kron.core.fixture.scheduled
import com.davils.kron.core.fixture.schedulerOf
import com.davils.kron.core.fixture.settled
import com.davils.kron.core.fixture.sum
import com.davils.kron.core.trigger.every
import com.davils.kron.core.trigger.once
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

private const val RECORDED: Int = 4
private const val SCHEDULED: String = "Scheduled"
private const val STARTED: String = "Started"
private const val FINISHED: String = "Finished"
private const val BROKEN: String = "broken"

class SchedulerTelemetryTest : FunSpec({
    context("events") {
        test("tell what happens to a job") {
            runTest {
                val scheduler = schedulerOf()
                val seen = mutableListOf<String?>()
                backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    scheduler.events.collect { event -> seen += event::class.simpleName }
                }

                val job = scheduler.scheduled(every(1.seconds)) { delay(2.seconds) }
                passed(3.seconds)
                job.cancel()
                settled()

                seen shouldContainAll listOf(SCHEDULED, STARTED, "Skipped", FINISHED, "Cancelled")
            }
        }

        test("tell when a job will not fire again") {
            runTest {
                val scheduler = schedulerOf()
                val seen = mutableListOf<JobEvent>()
                backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { scheduler.events.collect(seen::add) }

                scheduler.scheduled(once(1.seconds)) { }
                passed(1.seconds)

                seen.map { event -> event::class.simpleName } shouldContainExactlyInAnyOrder
                    listOf(SCHEDULED, STARTED, FINISHED, "Completed")
                val completed = seen.filterIsInstance<JobEvent.Completed>()
                completed.single().toString() shouldBe "Completed(test.job)"
            }
        }

        test("reach the topic of the event bus when it has consumers") {
            runTest {
                val bus = testEventBus(backgroundScope) { timeSource = testScheduler.timeSource }
                val scheduler = schedulerOf { events = bus }
                val recorder = EventRecorder<JobEvent>()
                bus[JobEvent.TOPIC].consume("recorder") { handle(recorder::record) }

                scheduler.scheduled(every(1.seconds)) { }
                passed(2.seconds)

                val kinds = recorder.awaitCount(RECORDED).map { envelope -> envelope.payload::class.simpleName }
                kinds shouldContainAll listOf(SCHEDULED, STARTED, FINISHED)
            }
        }

        test("count the events a topic refuses") {
            runTest {
                val registry = meterRegistry()
                val bus = testEventBus(backgroundScope) { timeSource = testScheduler.timeSource }
                bus.declare(JobEvent.TOPIC) { orderBy { error("unordered") } }
                bus[JobEvent.TOPIC].consume("consumer") { handle { } }
                val scheduler = schedulerOf {
                    events = bus
                    meters = registry
                }

                scheduler.scheduled(every(1.hours)) { }

                registry.sum("kron.scheduler.rejected_events", SCHEDULER) shouldBeGreaterThan 0.0
            }
        }

        test("skip a topic without consumers") {
            runTest {
                val registry = meterRegistry()
                val bus = testEventBus(backgroundScope) { timeSource = testScheduler.timeSource }
                val scheduler = schedulerOf {
                    events = bus
                    meters = registry
                }

                scheduler.scheduled(every(1.hours)) { }

                registry.sum("kron.scheduler.rejected_events", SCHEDULER) shouldBe 0.0
            }
        }
    }

    context("meters") {
        test("count runs by outcome and the jobs and runs there are") {
            runTest {
                val registry = meterRegistry()
                val scheduler = schedulerOf { meters = registry }
                scheduler.scheduled(once(1.seconds)) { awaitCancellation() }
                scheduler.schedule(JobId(BROKEN), once(1.seconds)) { error(BROKEN) }

                passed(1.seconds)

                registry.gaugeValue("kron.scheduler.running", SCHEDULER) shouldBe 1.0
                registry.gaugeValue("kron.scheduler.jobs", SCHEDULER) shouldBe 0.0
                registry.sum("kron.scheduler.runs", SCHEDULER, "failed") shouldBe 1.0
                scheduler.close()
            }
        }
    }

    context("spans") {
        test("open a span around every run and end it with its outcome") {
            runTest {
                val tracer = RecordingTracer()
                val scheduler = schedulerOf { this.tracer = tracer }
                scheduler.scheduled(once(1.seconds)) { }
                scheduler.schedule(JobId(BROKEN), once(2.seconds)) { error(BROKEN) }

                passed(2.seconds)

                tracer.outcomes shouldContainExactly listOf(SpanOutcome.Ok, SpanOutcome.Error)
                tracer.attributes["kron.scheduler"] shouldBe SCHEDULER
                tracer.attributes["kron.job.outcome"] shouldBe "failed"
            }
        }
    }
})
