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

/**
 * Where a [Scheduler] keeps the [JobRecord] of every persistent job, so its schedule survives a restart.
 *
 * This is the persistence SPI of kron; kron itself never touches files. An implementation is called from the
 * coroutines of the scheduler, possibly concurrently for different jobs, and must be safe for that. A failure it
 * throws fails the operation of the scheduler that called it, so an implementation that may fail for reasons of its
 * own, such as an unreachable database, should report them and return instead. `kron-kaml` writes records as YAML
 * through a storage the application provides.
 *
 * @since 1.0.0
 */
public interface JobStore {
    /**
     * Returns the record of [id], or `null` if there is none.
     *
     * @param id the job.
     * @return the record, or `null`.
     * @since 1.0.0
     */
    public suspend fun load(id: JobId): JobRecord?

    /**
     * Keeps [record], replacing an earlier record of its job.
     *
     * @param record the record.
     * @since 1.0.0
     */
    public suspend fun save(record: JobRecord)

    /**
     * Forgets the record of [id], if there is one.
     *
     * @param id the job.
     * @since 1.0.0
     */
    public suspend fun remove(id: JobId)

    /**
     * The store that keeps nothing: every job starts anew.
     *
     * @since 1.0.0
     */
    public companion object None : JobStore {
        /**
         * Returns `null`.
         *
         * @param id the job.
         * @return `null`.
         * @since 1.0.0
         */
        override suspend fun load(id: JobId): JobRecord? = null

        /**
         * Does nothing.
         *
         * @param record the record.
         * @since 1.0.0
         */
        override suspend fun save(record: JobRecord): Unit = Unit

        /**
         * Does nothing.
         *
         * @param id the job.
         * @since 1.0.0
         */
        override suspend fun remove(id: JobId): Unit = Unit

        /**
         * Returns the name of the store.
         *
         * @return `JobStore.None`.
         * @since 1.0.0
         */
        override fun toString(): String = "JobStore.None"
    }
}
