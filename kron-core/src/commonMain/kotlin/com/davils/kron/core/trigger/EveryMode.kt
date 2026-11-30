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

package com.davils.kron.core.trigger

/**
 * How an interval trigger measures its interval.
 *
 * @since 1.0.0
 */
public enum class EveryMode {
    /**
     * From the time a run was due to the next; a run that takes longer than the interval is followed at once.
     *
     * @since 1.0.0
     */
    FixedRate,

    /**
     * From the end of a run to the start of the next; runs of the job never overlap.
     *
     * @since 1.0.0
     */
    FixedDelay,
}
