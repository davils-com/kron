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

package com.davils.kron.kaml

import com.davils.kron.core.JobId
import com.davils.kron.core.JobOutcome
import com.davils.kron.core.JobRecord
import com.davils.kron.core.ScheduleResult
import com.davils.kron.core.scheduler
import com.davils.kron.core.trigger.every
import com.davils.kron.testing.VirtualClock
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val job: JobId = JobId("billing.nightly")
private val noon: Instant = Instant.parse("2026-11-11T12:00:00Z")

@OptIn(ExperimentalCoroutinesApi::class)
class YamlJobStoreTest : FunSpec({
    context("records") {
        test("are written as YAML, read back and deleted") {
            runTest {
                val storage = MapStorage()
                val store = YamlJobStore(storage)
                val record = JobRecord(
                    id = job,
                    fingerprint = "once",
                    lastFiredAt = noon,
                    lastOutcome = JobOutcome.Succeeded,
                )

                store.save(record)
                storage.texts.getValue(job) shouldContain "fingerprint"
                store.load(job) shouldBe record
                store.remove(job)

                store.load(job) shouldBe null
                store.brokenRecords shouldBe 0L
            }
        }

        test("are treated as absent and counted when broken or of another job") {
            runTest {
                val storage = MapStorage()
                val store = YamlJobStore(storage)
                storage.texts[job] = "version: 1\nid: other\nfingerprint: once"
                store.load(job) shouldBe null
                storage.texts[job] = "{"

                store.load(job) shouldBe null
                store.brokenRecords shouldBe 2L
                store.toString() shouldContain "brokenRecords=2"
            }
        }
    }

    context("a scheduler") {
        test("resumes a job from the texts of its storage") {
            runTest {
                val storage = MapStorage()
                val first = scheduler(backgroundScope) {
                    clock = VirtualClock(testScheduler.timeSource, noon)
                    timeSource = testScheduler.timeSource
                    store = YamlJobStore(storage)
                }
                first.schedule(job, every(1.hours)) { }.shouldBeInstanceOf<ScheduleResult.Scheduled>()
                advanceTimeBy(1.seconds)
                runCurrent()
                first.close()

                val record = YamlJobStore(storage).load(job)

                record?.nextFireAt shouldBe noon + 1.hours
                record?.lastOutcome shouldBe JobOutcome.Succeeded
            }
        }
    }
})
