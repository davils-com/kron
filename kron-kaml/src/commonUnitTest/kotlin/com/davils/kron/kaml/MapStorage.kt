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

class MapStorage : RecordStorage {
    val texts: MutableMap<JobId, String> = mutableMapOf()

    override suspend fun read(id: JobId): String? = texts[id]

    override suspend fun write(id: JobId, text: String) {
        texts[id] = text
    }

    override suspend fun delete(id: JobId) {
        texts -= id
    }

    override fun toString(): String = "MapStorage"
}
