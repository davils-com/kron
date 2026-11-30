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

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableMap
import com.davils.kore.core.concurrency.Guard
import com.davils.kore.core.concurrency.guard
import com.davils.kron.core.JobId
import com.davils.kron.core.JobRecord
import com.davils.kron.core.JobStore

/**
 * A [JobStore] that keeps its records in memory, for tests.
 *
 * Thread safe.
 *
 * @param initial the records the store starts with.
 * @since 1.0.0
 */
@OptIn(DavilsInternal::class)
public class MemoryJobStore(initial: List<JobRecord> = emptyList()) : JobStore {
    private val lock: Guard = guard()
    private var stored: Map<JobId, JobRecord> = initial.associateBy { record -> record.id }

    /**
     * The records the store keeps now, by job.
     *
     * @since 1.0.0
     */
    public val records: Map<JobId, JobRecord> get() = lock.locked { stored }.immutableMap()

    /**
     * Returns the record of [id], or `null`.
     *
     * @param id the job.
     * @return the record, or `null`.
     * @since 1.0.0
     */
    override suspend fun load(id: JobId): JobRecord? = lock.locked { stored[id] }

    /**
     * Keeps [record].
     *
     * @param record the record.
     * @since 1.0.0
     */
    override suspend fun save(record: JobRecord) {
        lock.locked { stored = stored + (record.id to record) }
    }

    /**
     * Forgets the record of [id].
     *
     * @param id the job.
     * @since 1.0.0
     */
    override suspend fun remove(id: JobId) {
        lock.locked { stored = stored - id }
    }

    /**
     * Returns the store.
     *
     * @return the store with the number of its records.
     * @since 1.0.0
     */
    override fun toString(): String = "MemoryJobStore(records=${lock.locked { stored.size }})"
}
