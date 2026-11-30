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

import com.davils.knot.failure.FailureHandler
import com.davils.knot.failure.FailureOrigin
import com.davils.kron.core.JobEvent
import com.davils.kron.core.Scheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/**
 * Reports every run of a job of this scheduler that failed to [handler], with the origin
 * [FailureOrigin.Job] named after the id of the job.
 *
 * Runs that time out are no failures and are not reported. The reporting starts at once and runs in [scope] until
 * the returned job or [scope] is cancelled; a run that ends while the handler is behind may be missed, as
 * [Scheduler.events] describes.
 *
 * @receiver the scheduler.
 * @param handler the failure handler of knot.
 * @param scope the scope the reporting runs in.
 * @return the job of the reporting.
 * @since 1.0.0
 */
public fun Scheduler.reportFailures(handler: FailureHandler, scope: CoroutineScope): Job =
    scope.launch(start = CoroutineStart.UNDISPATCHED) {
        val finished = events.filterIsInstance<JobEvent.Finished>()
        finished.collect { event ->
            event.run.failure?.let { failure -> handler.submit(failure, FailureOrigin.Job(event.id.value)) }
        }
    }
