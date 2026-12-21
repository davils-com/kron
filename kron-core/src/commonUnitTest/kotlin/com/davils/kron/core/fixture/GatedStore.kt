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

package com.davils.kron.core.fixture

import com.davils.kron.core.JobId
import com.davils.kron.core.JobRecord
import com.davils.kron.core.JobStore
import com.davils.kron.testing.MemoryJobStore
import kotlinx.coroutines.CompletableDeferred

class GatedStore : JobStore {
    private val inner: MemoryJobStore = MemoryJobStore()

    val gate: CompletableDeferred<Unit> = CompletableDeferred()

    val records: Map<JobId, JobRecord> get() = inner.records

    override suspend fun load(id: JobId): JobRecord? = inner.load(id)

    override suspend fun save(record: JobRecord) {
        if (record.lastOutcome != null) gate.await()
        inner.save(record)
    }

    override suspend fun remove(id: JobId) {
        inner.remove(id)
    }
}
