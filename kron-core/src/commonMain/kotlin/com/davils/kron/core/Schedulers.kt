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

import kotlinx.coroutines.CoroutineScope

/**
 * Creates a scheduler that runs its jobs in [scope].
 *
 * The scheduler starts at once and takes jobs with [Scheduler.schedule]. It starts no threads of its own: its loops
 * and runs are children of [scope], so cancelling [scope] stops it, and the dispatcher of [scope] runs the actions.
 *
 * @param scope the scope of the coroutines of the scheduler.
 * @param configure configures the scheduler.
 * @return the scheduler.
 * @throws com.davils.kore.core.validation.report.ValidationException if the configuration is not valid.
 * @since 1.0.0
 */
public fun scheduler(scope: CoroutineScope, configure: SchedulerBuilder.() -> Unit = {}): Scheduler {
    val builder = SchedulerBuilder(scope)
    builder.configure()
    return Scheduler(builder.build())
}
