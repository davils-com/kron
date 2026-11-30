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
 * How a run of a job ended.
 *
 * @since 1.0.0
 */
public enum class JobOutcome {
    /**
     * The action returned.
     *
     * @since 1.0.0
     */
    Succeeded,

    /**
     * The action, or a stage around it, threw.
     *
     * @since 1.0.0
     */
    Failed,

    /**
     * The action ran longer than the timeout of the job and was cancelled.
     *
     * @since 1.0.0
     */
    TimedOut,
}
