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

package com.davils.kron.core.job

/**
 * What a job does when it is due while a run of it still runs.
 *
 * @since 1.0.0
 */
public enum class Overlap {
    /**
     * The new run is skipped and counted.
     *
     * @since 1.0.0
     */
    Skip,

    /**
     * The new run waits until the running one ended; runs of the job never overlap.
     *
     * @since 1.0.0
     */
    Queue,

    /**
     * The new run starts beside the running one, within the parallelism of the scheduler.
     *
     * @since 1.0.0
     */
    Concurrent,
}
