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

import com.davils.kron.core.JobId
import com.davils.kron.core.JobRecord
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest

private val job: JobId = JobId("test.job")
private val record: JobRecord = JobRecord(job, fingerprint = "once")

class MemoryJobStoreTest : FunSpec({
    context("records") {
        test("are kept, replaced and removed") {
            runTest {
                val store = MemoryJobStore()

                store.save(record)
                store.load(job) shouldBe record
                store.toString() shouldBe "MemoryJobStore(records=1)"
                store.remove(job)

                store.records shouldBe emptyMap()
            }
        }

        test("start with the records the store is given") {
            runTest {
                MemoryJobStore(listOf(record)).load(job) shouldBe record
            }
        }
    }
})
