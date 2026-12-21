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

import com.davils.kore.kheck.Logger
import com.davils.kron.core.internal.SchedulerLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Writes the events of this scheduler as records of [logger]: a scheduled, started, completed or cancelled job and a
 * run that succeeded at `debug`, a skipped run at `info`, a missed time and a run that failed or timed out at `warn`,
 * with the failure as the cause of its record.
 *
 * Every record carries the field `job` with the id of the job; ids, policies and outcomes are plain text, so nothing
 * of a job reaches the log unescaped. The logging starts at once and runs in [scope] until the returned job or
 * [scope] is cancelled; an event that comes while the logger is behind may be missed, as [Scheduler.events]
 * describes.
 *
 * @receiver the scheduler.
 * @param logger the logger of kheck.
 * @param scope the scope the logging runs in.
 * @return the job of the logging.
 * @since 1.0.0
 */
public fun Scheduler.logTo(logger: Logger, scope: CoroutineScope): Job {
    val log = SchedulerLog(logger)
    return scope.launch(start = CoroutineStart.UNDISPATCHED) {
        events.collect { event -> log.write(event) }
    }
}

internal fun SchedulerLog.write(event: JobEvent) {
    when (event) {
        is JobEvent.Scheduled -> scheduled(event)
        is JobEvent.Started -> started(event)
        is JobEvent.Finished -> finished(event)
        is JobEvent.Skipped -> skipped(event)
        is JobEvent.Misfired -> misfired(event)
        is JobEvent.Rescheduled -> rescheduled(event)
        is JobEvent.Completed -> completed(event)
        is JobEvent.Cancelled -> cancelled(event)
    }
}
