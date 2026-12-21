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

package com.davils.kron.core.internal

import com.davils.kron.core.SchedulerConfiguration
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.datetime.TimeZone
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

@OptIn(ExperimentalAtomicApi::class)
internal class SchedulerContext(val configuration: SchedulerConfiguration) {
    private val parent: Job? = configuration.scope.coroutineContext[Job]
    private val loopJob: CompletableJob = SupervisorJob(parent)
    private val runJob: CompletableJob = SupervisorJob(parent)

    val loops: CoroutineScope = CoroutineScope(configuration.scope.coroutineContext + loopJob)

    val runs: CoroutineScope = CoroutineScope(configuration.scope.coroutineContext + runJob)

    val permits: Semaphore = Semaphore(configuration.parallelism)

    val telemetry: SchedulerTelemetry = SchedulerTelemetry(configuration)

    private val currentZone: AtomicReference<TimeZone> = AtomicReference(configuration.zone)

    val zone: TimeZone get() = currentZone.load()

    fun rezone(zone: TimeZone) {
        currentZone.store(zone)
    }

    fun stopLoops() {
        loopJob.cancel()
    }

    suspend fun drainRuns() {
        val running = runJob.children.toList()
        running.joinAll()
    }

    fun cancelRuns() {
        runJob.cancel()
    }
}
