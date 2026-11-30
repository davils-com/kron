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

/**
 * Where the YAML texts of job records live: the persistence SPI that an application implements for a
 * [YamlJobStore], over whatever it keeps data in, such as files, a database, browser storage or a key-value store.
 *
 * kron never opens files itself; it hands texts to the storage and reads them back. A job id is a safe key of
 * lower case letters, digits, dots and dashes, so it can name a file or a row as it is. An implementation is called
 * from the coroutines of the scheduler, possibly concurrently for different jobs, and must be safe for that; it should
 * write a text atomically, so that a crash leaves either the old or the new text.
 *
 * @since 1.0.0
 */
public interface RecordStorage {
    /**
     * Returns the text kept for [id], or `null` if there is none.
     *
     * @param id the job.
     * @return the text, or `null`.
     * @since 1.0.0
     */
    public suspend fun read(id: JobId): String?

    /**
     * Keeps [text] for [id], replacing an earlier text.
     *
     * @param id the job.
     * @param text the YAML text of its record.
     * @since 1.0.0
     */
    public suspend fun write(id: JobId, text: String)

    /**
     * Forgets the text of [id], if there is one.
     *
     * @param id the job.
     * @since 1.0.0
     */
    public suspend fun delete(id: JobId)
}
