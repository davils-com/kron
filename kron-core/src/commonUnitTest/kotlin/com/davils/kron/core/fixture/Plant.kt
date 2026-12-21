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

package com.davils.kron.core.fixture

import com.davils.kron.core.JobEvent
import com.davils.kron.core.JobId
import com.davils.kron.core.JobState
import com.davils.kron.core.Scheduler
import com.davils.kron.core.SchedulerBuilder
import com.davils.kron.testing.VirtualClock
import io.kotest.matchers.nulls.shouldNotBeNull
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope

class Plant(val clock: VirtualClock, val scheduler: Scheduler, val events: List<JobEvent>) {
    inline fun <reified T : JobEvent> eventsOf(): List<T> = events.filterIsInstance<T>()

    fun stateOf(id: JobId = JOB_ID): JobState {
        val job = scheduler[id].shouldNotBeNull()
        return job.state.value
    }
}

fun TestScope.plantOf(configure: SchedulerBuilder.() -> Unit = {}): Plant {
    val clock = VirtualClock(testScheduler.timeSource, START)
    val scheduler = schedulerOf {
        this.clock = clock
        configure()
    }
    val events = mutableListOf<JobEvent>()
    backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
        scheduler.events.collect { event -> events += event }
    }
    return Plant(clock = clock, scheduler = scheduler, events = events)
}
