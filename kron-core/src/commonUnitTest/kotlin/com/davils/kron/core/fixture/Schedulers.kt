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

import com.davils.kron.core.JobContext
import com.davils.kron.core.JobId
import com.davils.kron.core.ScheduleResult
import com.davils.kron.core.ScheduledJob
import com.davils.kron.core.Scheduler
import com.davils.kron.core.SchedulerBuilder
import com.davils.kron.core.cron.CronExpression
import com.davils.kron.core.cron.CronParsing
import com.davils.kron.core.job.JobBuilder
import com.davils.kron.core.scheduler
import com.davils.kron.core.trigger.Trigger
import com.davils.kron.testing.VirtualClock
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.TimeZone
import kotlin.time.Duration
import kotlin.time.Instant

val START: Instant = Instant.parse("2026-11-11T12:00:00Z")

const val JOB: String = "test.job"

val JOB_ID: JobId = JobId(JOB)

fun TestScope.schedulerOf(configure: SchedulerBuilder.() -> Unit = {}): Scheduler = scheduler(backgroundScope) {
    clock = VirtualClock(testScheduler.timeSource, START)
    timeSource = testScheduler.timeSource
    zone = TimeZone.UTC
    configure()
}

suspend fun Scheduler.scheduled(
    trigger: Trigger,
    configure: JobBuilder.() -> Unit = {},
    action: suspend JobContext.() -> Unit,
): ScheduledJob {
    val result = schedule(id = JOB_ID, trigger = trigger, configure = configure, action = action)
    return result.shouldBeInstanceOf<ScheduleResult.Scheduled>().job
}

@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.passed(duration: Duration) {
    advanceTimeBy(duration)
    runCurrent()
}

@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.settled() {
    runCurrent()
}

fun expression(text: String): CronExpression =
    CronExpression.parse(text).shouldBeInstanceOf<CronParsing.Parsed>().expression
