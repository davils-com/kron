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
import com.davils.kron.core.JobRecord
import com.davils.kron.core.JobStore
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch

/**
 * A [JobStore] that keeps every record as a YAML text in a [RecordStorage] of the application.
 *
 * A text that holds no valid record, such as one that was cut short or edited by hand, is treated as absent, so its
 * job starts anew, and is counted in [brokenRecords]; it is never trusted in part. Failures of the storage reach the
 * scheduler unchanged. Thread safe as far as the storage is.
 *
 * @property storage where the texts live.
 * @property codec how records become texts and back.
 * @since 1.0.0
 */
@OptIn(ExperimentalAtomicApi::class)
public class YamlJobStore(
    public val storage: RecordStorage,
    public val codec: JobRecordCodec = JobRecordCodec(),
) : JobStore {
    private val broken = AtomicLong(0)

    /**
     * How many texts held no valid record when they were loaded.
     *
     * @since 1.0.0
     */
    public val brokenRecords: Long get() = broken.load()

    /**
     * Reads and decodes the text of [id].
     *
     * @param id the job.
     * @return the record, or `null` if there is no text or it holds no valid record for [id].
     * @since 1.0.0
     */
    override suspend fun load(id: JobId): JobRecord? {
        val text = storage.read(id) ?: return null
        val decoded = codec.decode(text) as? RecordDecoding.Decoded
        val record = decoded?.record
        val isOwn = record?.id == id
        if (!isOwn) broken.incrementAndFetch()
        return record.takeIf { isOwn }
    }

    /**
     * Encodes [record] and writes its text.
     *
     * @param record the record.
     * @since 1.0.0
     */
    override suspend fun save(record: JobRecord) {
        storage.write(record.id, codec.encode(record))
    }

    /**
     * Deletes the text of [id].
     *
     * @param id the job.
     * @since 1.0.0
     */
    override suspend fun remove(id: JobId) {
        storage.delete(id)
    }

    /**
     * Returns the store.
     *
     * @return the store with its storage.
     * @since 1.0.0
     */
    override fun toString(): String = "YamlJobStore($storage, brokenRecords=$brokenRecords)"
}
