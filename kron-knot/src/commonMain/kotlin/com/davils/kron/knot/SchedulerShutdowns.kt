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

package com.davils.kron.knot

import com.davils.knot.shutdown.Shutdown
import com.davils.knot.shutdown.ShutdownPlanBuilder
import com.davils.knot.shutdown.ShutdownRegistration
import com.davils.kron.core.Scheduler
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val DEFAULT_NAME: String = "scheduler"
private const val DRAIN_SUFFIX: String = "-drain"
private const val CLOSE_SUFFIX: String = "-close"
private val defaultDrainTimeout: Duration = 30.seconds

/**
 * Shuts [scheduler] down as tasks of the shutdown: in the phase `Drain` it stops the scheduler, so no job fires any
 * more, and waits for the runs that run; in the phase `Release` it closes the scheduler, which cancels every run
 * that still runs.
 *
 * The tasks are named `<name>-drain` and `<name>-close`. kron registers no hook of its own: the application installs
 * the shutdown.
 *
 * @receiver the plan of the shutdown.
 * @param scheduler the scheduler.
 * @param drainTimeout the longest wait for the runs; 30 seconds by default.
 * @param name the name of the tasks without their suffix; `scheduler` by default.
 * @since 1.0.0
 */
public fun ShutdownPlanBuilder<*>.scheduler(
    scheduler: Scheduler,
    drainTimeout: Duration = defaultDrainTimeout,
    name: String = DEFAULT_NAME,
) {
    drain {
        task(name + DRAIN_SUFFIX) {
            timeout = drainTimeout
            action {
                scheduler.stop()
                scheduler.drain()
            }
        }
    }
    release {
        task(name + CLOSE_SUFFIX) {
            action { scheduler.close() }
        }
    }
}

/**
 * Registers the shutdown of [scheduler] with a running shutdown, as [scheduler] on the plan does.
 *
 * @receiver the shutdown.
 * @param scheduler the scheduler.
 * @param drainTimeout the longest wait for the runs; 30 seconds by default.
 * @param name the name of the tasks without their suffix; `scheduler` by default.
 * @return the registration, or why the shutdown refused it, such as when it already runs.
 * @since 1.0.0
 */
public fun Shutdown.adopt(
    scheduler: Scheduler,
    drainTimeout: Duration = defaultDrainTimeout,
    name: String = DEFAULT_NAME,
): ShutdownRegistration = register { scheduler(scheduler = scheduler, drainTimeout = drainTimeout, name = name) }
