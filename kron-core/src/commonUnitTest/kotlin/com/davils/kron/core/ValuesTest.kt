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

import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import com.davils.kron.core.fixture.JOB_ID
import com.davils.kron.core.fixture.START
import com.davils.kron.core.job.Misfire
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.seconds

private const val SECRET: String = "password=hunter2"

private fun recordOf(): JobRecord = JobRecord(
    id = JOB_ID,
    fingerprint = "once",
    lastFiredAt = START,
    nextFireAt = START,
    lastOutcome = JobOutcome.Succeeded,
)

private fun runOf(failure: Throwable?): JobRun = JobRun(
    id = JOB_ID,
    scheduledAt = START,
    startedAt = START,
    duration = 2.seconds,
    outcome = failure?.let { JobOutcome.Failed } ?: JobOutcome.Succeeded,
    failure = failure,
)

class ValuesTest : FunSpec({
    context("records") {
        test("are equal when their values are") {
            val record = recordOf()

            record shouldBe recordOf()
            record shouldNotBe JobRecord(JOB_ID, "once")
            record.hashCode() shouldBe recordOf().hashCode()
            record.equals("once") shouldBe false
        }

        test("show the times and the outcome they do not know yet") {
            JobRecord(JOB_ID, "once").toString() shouldContain "nextFireAt=none"
        }

        test("refuse a fingerprint longer than the limit") {
            shouldThrow<IllegalArgumentException> {
                JobRecord(JOB_ID, "x".repeat(SchedulerLimits.MAX_FINGERPRINT_LENGTH + 1))
            }
        }

        test("show a hostile fingerprint escaped") {
            HostileFragments.all.forEach { fragment ->
                isSafeToShow(JobRecord(JOB_ID, "once$fragment").toString()) shouldBe true
            }
        }
    }

    context("runs") {
        test("show the type of a failure, never its message") {
            val run = runOf(IllegalStateException(SECRET))

            run.toString() shouldContain "IllegalStateException"
            run.toString() shouldNotContain SECRET
            JobEvent.Finished(run).toString() shouldNotContain SECRET
        }

        test("show a failure without a name") {
            val anonymous = object : IllegalStateException(SECRET) {}

            runOf(anonymous).toString() shouldNotContain SECRET
        }

        test("are equal when their values and failures are") {
            val failure = IllegalStateException(SECRET)
            val run = runOf(failure)

            run shouldBe runOf(failure)
            run shouldNotBe runOf(IllegalStateException(SECRET))
            run shouldNotBe runOf(null)
            run.hashCode() shouldBe runOf(failure).hashCode()
            runOf(null).hashCode() shouldBe
                runOf(null).hashCode()
            run.equals(JOB_ID) shouldBe false
        }
    }

    context("states and events") {
        test("show what they hold") {
            JobState.Waiting(START) shouldBe JobState.Waiting(START)
            JobState.Waiting(START).hashCode() shouldBe START.hashCode()
            JobState.Waiting(START).equals(START) shouldBe false
            JobState.Waiting(START).toString() shouldBe "Waiting($START)"
            listOf(JobState.Running, JobState.Paused, JobState.Completed, JobState.Cancelled)
                .map(JobState::toString) shouldBe listOf("Running", "Paused", "Completed", "Cancelled")
            JobEvent.Scheduled(JOB_ID, START).toString() shouldContain "next="
            JobEvent.Started(JOB_ID, START).toString() shouldContain "Started"
            JobEvent.Skipped(JOB_ID, START).toString() shouldContain "Skipped"
            val misfire = JobEvent.Misfired(id = JOB_ID, scheduledAt = START, policy = Misfire.Skip, cause = null)
            misfire.toString() shouldContain "Skip"
            JobEvent.Cancelled(JOB_ID).toString() shouldBe "Cancelled($JOB_ID)"
            JobEvent.TOPIC.name.toString() shouldContain "kron.jobs"
        }

        test("show the context of a run") {
            val context = JobContext(id = JOB_ID, scheduledAt = START, firedAt = START, lastRun = null)

            context.toString() shouldContain JOB_ID.value
        }
    }

    context("stores") {
        test("keep nothing in the empty store") {
            runTest {
                val store: JobStore = JobStore.None
                store.save(JobRecord(JOB_ID, "once"))
                store.remove(JOB_ID)

                store.load(JOB_ID) shouldBe null
                store.toString() shouldBe "JobStore.None"
            }
        }
    }
})
